package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Official Sabadou FC & Kings League Sabadou Tokens
val SabadouNavy = Color(0xFF132054)
val SabadouRed = Color(0xFFE11D2E)
val SabadouIce = Color(0xFF94A7CE)
val KingsBlack = Color(0xFF0A0D14)
val KingsSurfaceDark = Color(0xFF121722)
val KingsSurfaceElevated = Color(0xFF1A2130)
val KingsGold = Color(0xFFD4AF37)
val KingsGoldLight = Color(0xFFF3D56D)

val SofascoreDarkBg = Color(0xFF0E131B)
val SofascoreDarkCard = Color(0xFF161D28)
val SofascoreDarkBorder = Color(0xFF263142)

val LightBg = Color(0xFFF4F6FA)
val LightCard = Color(0xFFFFFFFF)
val LightBorder = Color(0xFFDCE3EE)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF475569)

val DarkTextPrimary = Color(0xFFF8FAFC)
val DarkTextSecondary = Color(0xFF94A3B8)

val StatusWinGreen = Color(0xFF16A34A)
val StatusShootoutBlue = Color(0xFF2563EB)
val CardYellowColor = Color(0xFFFACC15)
val CardRedColor = Color(0xFFEF4444)

fun parseHexColor(hex: String?, fallback: Color = SabadouNavy): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        val cleaned = hex.trim().removePrefix("#")
        val colorInt = when (cleaned.length) {
            6 -> (0xFF000000L or cleaned.toLong(16)).toInt()
            8 -> cleaned.toLong(16).toInt()
            else -> return fallback
        }
        Color(colorInt)
    }.getOrDefault(fallback)
}

fun Color.toHexString(): String {
    val r = (red * 255).toInt().coerceIn(0, 255)
    val g = (green * 255).toInt().coerceIn(0, 255)
    val b = (blue * 255).toInt().coerceIn(0, 255)
    return String.format("#%02X%02X%02X", r, g, b)
}

fun Color.isLightColor(): Boolean = this.luminance() > 0.45f

fun contrastingTextColor(background: Color): Color =
    if (background.isLightColor()) Color(0xFF0B1120) else Color.White

/**
 * Ensures club primary/secondary colors remain legible on dark or light surfaces
 * without letting white/yellow/black wash out UI controls.
 */
fun resolveSafeClubAccent(
    primary: Color,
    secondary: Color,
    isDarkSurface: Boolean
): Color {
    val pLum = primary.luminance()
    val sLum = secondary.luminance()
    return if (isDarkSurface) {
        when {
            pLum in 0.12f..0.78f -> primary
            sLum in 0.14f..0.85f -> secondary
            pLum < 0.12f && sLum >= 0.12f -> secondary
            else -> SabadouIce
        }
    } else {
        when {
            pLum in 0.04f..0.55f -> primary
            sLum in 0.04f..0.55f -> secondary
            else -> SabadouNavy
        }
    }
}
