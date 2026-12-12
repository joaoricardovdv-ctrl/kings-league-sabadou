package com.example

import androidx.compose.ui.graphics.Color
import com.example.ui.components.CrestColorAnalyzer
import com.example.ui.theme.SabadouIce
import com.example.ui.theme.SabadouNavy
import com.example.ui.theme.contrastingTextColor
import com.example.ui.theme.parseHexColor
import com.example.ui.theme.resolveSafeClubAccent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrestColorAnalyzerAndThemeTest {

    @Test
    fun `analyzeBitmapColors ignores transparent and white background and extracts dominant crest colors`() {
        val white = 0xFFFFFFFF.toInt()
        val transparent = 0x00000000
        val navy = 0xFF132054.toInt()
        val red = 0xFFE11D2E.toInt()

        // 500 white/transparent background pixels, 300 navy pixels, 150 red pixels
        val pixels = IntArray(950) { idx ->
            when {
                idx < 300 -> white
                idx < 500 -> transparent
                idx < 800 -> navy
                else -> red
            }
        }

        val extracted = CrestColorAnalyzer.analyzeBitmapColors(pixels)
        assertNotEquals("#FFFFFF", extracted.primaryHex)
        assertNotEquals("#000000", extracted.primaryHex)
        // Primary should be close to navy (#132054) and secondary close to red (#E11D2E)
        val primaryColor = parseHexColor(extracted.primaryHex)
        val secondaryColor = parseHexColor(extracted.secondaryHex)
        assertTrue("Primary blue channel should dominate", primaryColor.blue > primaryColor.red)
        assertTrue("Secondary red channel should dominate", secondaryColor.red > secondaryColor.blue)
    }

    @Test
    fun `analyzeBitmapColors falls back gracefully on empty or fully transparent arrays`() {
        val emptyResult = CrestColorAnalyzer.analyzeBitmapColors(intArrayOf())
        assertEquals("#132054", emptyResult.primaryHex)
        assertEquals("#E11D2E", emptyResult.secondaryHex)

        val transparentResult = CrestColorAnalyzer.analyzeBitmapColors(IntArray(64) { 0x00112233 })
        assertEquals("#132054", transparentResult.primaryHex)
    }

    @Test
    fun `resolveSafeClubAccent protects contrast for white and black club palettes`() {
        // Pure white club primary on light mode should resolve safely to secondary or navy, never white
        val lightSurfaceAccent = resolveSafeClubAccent(
            primary = Color.White,
            secondary = Color.White,
            isDarkSurface = false
        )
        assertEquals(SabadouNavy, lightSurfaceAccent)

        // Pure black club primary with no bright secondary on dark mode resolves safely to SabadouIce
        val darkSurfaceAccent = resolveSafeClubAccent(
            primary = Color.Black,
            secondary = Color(0xFF050505),
            isDarkSurface = true
        )
        assertEquals(SabadouIce, darkSurfaceAccent)

        // Contrast text check
        assertEquals(Color.White, contrastingTextColor(SabadouNavy))
        assertEquals(Color(0xFF0B1120), contrastingTextColor(Color(0xFFFACC15)))
    }
}
