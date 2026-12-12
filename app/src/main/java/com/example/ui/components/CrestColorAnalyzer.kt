package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ExtractedCrestColors(
    val primaryHex: String,
    val secondaryHex: String
)

object CrestColorAnalyzer {

    suspend fun analyzeCrestImage(context: Context, crestImageKey: String): ExtractedCrestColors =
        withContext(Dispatchers.Default) {
            val bitmap = decodeDownsampledBitmap(context, crestImageKey)
                ?: return@withContext ExtractedCrestColors("#132054", "#E11D2E")
            try {
                val width = bitmap.width
                val height = bitmap.height
                val pixels = IntArray(width * height)
                bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
                analyzeBitmapColors(pixels)
            } finally {
                bitmap.recycle()
            }
        }

    fun analyzeBitmapColors(pixels: IntArray): ExtractedCrestColors {
        if (pixels.isEmpty()) return ExtractedCrestColors("#132054", "#E11D2E")

        data class Bucket(
            var count: Int = 0,
            var rSum: Long = 0,
            var gSum: Long = 0,
            var bSum: Long = 0,
            var satSum: Double = 0.0
        ) {
            fun avgRgb(): Triple<Int, Int, Int> = Triple(
                (rSum / count).toInt().coerceIn(0, 255),
                (gSum / count).toInt().coerceIn(0, 255),
                (bSum / count).toInt().coerceIn(0, 255)
            )

            fun score(): Double {
                val avgSat = satSum / count.coerceAtLeast(1)
                return count.toDouble() * (0.45 + avgSat * 1.4)
            }
        }

        val chromaticBuckets = HashMap<Int, Bucket>()
        val darkOrNeutralBuckets = HashMap<Int, Bucket>()

        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            if (a < 128) continue
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF

            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val sat = if (maxC == 0) 0.0 else (maxC - minC).toDouble() / maxC.toDouble()
            val lum = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0

            // Skip near-white canvas backgrounds
            if (lum > 0.90 && sat < 0.16) continue

            val key = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
            val targetMap = if (sat >= 0.22 && lum in 0.06..0.88) chromaticBuckets else darkOrNeutralBuckets
            val bucket = targetMap.getOrPut(key) { Bucket() }
            bucket.count++
            bucket.rSum += r
            bucket.gSum += g
            bucket.bSum += b
            bucket.satSum += sat
        }

        val rankedChromatic = chromaticBuckets.values
            .sortedByDescending { it.score() }
            .map { it.avgRgb() }

        val rankedDark = darkOrNeutralBuckets.values
            .filter {
                val (r, g, b) = it.avgRgb()
                val lum = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
                lum < 0.85
            }
            .sortedByDescending { it.count }
            .map { it.avgRgb() }

        val combined = rankedChromatic + rankedDark
        if (combined.isEmpty()) {
            return ExtractedCrestColors("#132054", "#E11D2E")
        }

        val primaryRgb = combined.first()
        val secondaryRgb = combined.drop(1).firstOrNull { candidate ->
            colorDistance(primaryRgb, candidate) >= 95.0
        } ?: fallbackContrastingRgb(primaryRgb)

        return ExtractedCrestColors(
            primaryHex = rgbToHex(primaryRgb),
            secondaryHex = rgbToHex(secondaryRgb)
        )
    }

    private fun colorDistance(a: Triple<Int, Int, Int>, b: Triple<Int, Int, Int>): Double {
        val dr = (a.first - b.first).toDouble()
        val dg = (a.second - b.second).toDouble()
        val db = (a.third - b.third).toDouble()
        return sqrt(dr * dr + dg * dg + db * db)
    }

    private fun fallbackContrastingRgb(primary: Triple<Int, Int, Int>): Triple<Int, Int, Int> {
        val lum = (0.2126 * primary.first + 0.7152 * primary.second + 0.0722 * primary.third) / 255.0
        return if (lum < 0.35) Triple(212, 175, 55) else Triple(19, 32, 84)
    }

    private fun rgbToHex(rgb: Triple<Int, Int, Int>): String =
        String.format("#%02X%02X%02X", rgb.first, rgb.second, rgb.third)

    private fun decodeDownsampledBitmap(context: Context, crestImageKey: String): Bitmap? {
        val drawableRes = resolveBundledCrestDrawable(crestImageKey)
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }

        if (drawableRes != null) {
            BitmapFactory.decodeResource(context.resources, drawableRes, boundsOpts)
            val sample = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 96, 96)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            return BitmapFactory.decodeResource(context.resources, drawableRes, decodeOpts)
        }

        val uri = runCatching { Uri.parse(crestImageKey) }.getOrNull() ?: return null
        return runCatching {
            val openStream: () -> java.io.InputStream? = {
                if (uri.scheme == "file" && uri.path != null) {
                    File(uri.path!!).takeIf { it.exists() }?.inputStream()
                } else {
                    context.contentResolver.openInputStream(uri)
                }
            }
            openStream()?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            val sample = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 96, 96)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            openStream()?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        }.getOrNull()
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
