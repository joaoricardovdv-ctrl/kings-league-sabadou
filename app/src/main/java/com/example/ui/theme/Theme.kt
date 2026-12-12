package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.local.ThemePreference
import com.example.data.remote.TeamDoc

@Immutable
data class KingsPaletteTokens(
    val accent: Color = KingsGold,
    val onAccent: Color = Color(0xFF0B1120),
    val secondaryAccent: Color = SabadouRed,
    val onSecondaryAccent: Color = Color.White,
    val clubPrimaryRaw: Color = SabadouNavy,
    val clubSecondaryRaw: Color = SabadouRed,
    val isDark: Boolean = true,
    val cardBorder: Color = SofascoreDarkBorder,
    val tableHeaderBg: Color = KingsSurfaceElevated,
    val subtleBannerBg: Color = Color(0xFF151C2B),
    val watermarkTeam: TeamDoc? = null
)

val LocalKingsPalette = staticCompositionLocalOf { KingsPaletteTokens() }

@Composable
fun KingsSabadouTheme(
    themePreference: ThemePreference,
    playerTeam: TeamDoc?,
    isPlayerLoggedIn: Boolean,
    content: @Composable () -> Unit
) {
    val effectivePreference = if (!isPlayerLoggedIn && themePreference == ThemePreference.CLUB_CHAMELEON) {
        ThemePreference.CLASSIC_KINGS
    } else {
        themePreference
    }

    val isLight = effectivePreference == ThemePreference.LIGHT
    val isDarkSurface = !isLight

    val (accent, secondaryAccent, clubPrimary, clubSecondary, watermarkTeam) = when {
        effectivePreference == ThemePreference.CLUB_CHAMELEON && playerTeam != null -> {
            val rawPrimary = parseHexColor(playerTeam.primaryColorHex, SabadouNavy)
            val rawSecondary = parseHexColor(playerTeam.secondaryColorHex, SabadouRed)
            val safeAccent = resolveSafeClubAccent(rawPrimary, rawSecondary, isDarkSurface)
            val safeSecondary = if (rawSecondary == safeAccent) {
                if (rawPrimary != safeAccent) rawPrimary else KingsGold
            } else {
                resolveSafeClubAccent(rawSecondary, rawPrimary, isDarkSurface)
            }
            Quintuple(safeAccent, safeSecondary, rawPrimary, rawSecondary, playerTeam)
        }
        effectivePreference == ThemePreference.CLASSIC_KINGS -> {
            Quintuple(KingsGold, SabadouRed, SabadouNavy, KingsGold, null)
        }
        effectivePreference == ThemePreference.DARK -> {
            Quintuple(SabadouIce, SabadouRed, SabadouNavy, SabadouIce, null)
        }
        else -> {
            Quintuple(SabadouNavy, SabadouRed, SabadouNavy, SabadouRed, null)
        }
    }

    val onAccent = contrastingTextColor(accent)
    val onSecondary = contrastingTextColor(secondaryAccent)

    val colorScheme = if (isLight) {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accent.copy(alpha = 0.14f),
            onPrimaryContainer = accent,
            secondary = secondaryAccent,
            onSecondary = onSecondary,
            secondaryContainer = secondaryAccent.copy(alpha = 0.14f),
            onSecondaryContainer = secondaryAccent,
            tertiary = KingsGold,
            onTertiary = Color(0xFF0B1120),
            background = LightBg,
            onBackground = LightTextPrimary,
            surface = LightCard,
            onSurface = LightTextPrimary,
            surfaceVariant = Color(0xFFE9EEF6),
            onSurfaceVariant = LightTextSecondary,
            outline = LightBorder,
            error = CardRedColor,
            onError = Color.White
        )
    } else {
        val bg = if (effectivePreference == ThemePreference.CLASSIC_KINGS) KingsBlack else SofascoreDarkBg
        val card = if (effectivePreference == ThemePreference.CLASSIC_KINGS) KingsSurfaceDark else SofascoreDarkCard
        val elevated = if (effectivePreference == ThemePreference.CLASSIC_KINGS) KingsSurfaceElevated else Color(0xFF1F2837)
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accent.copy(alpha = 0.22f),
            onPrimaryContainer = DarkTextPrimary,
            secondary = secondaryAccent,
            onSecondary = onSecondary,
            secondaryContainer = secondaryAccent.copy(alpha = 0.20f),
            onSecondaryContainer = DarkTextPrimary,
            tertiary = KingsGold,
            onTertiary = Color(0xFF0B1120),
            background = bg,
            onBackground = DarkTextPrimary,
            surface = card,
            onSurface = DarkTextPrimary,
            surfaceVariant = elevated,
            onSurfaceVariant = DarkTextSecondary,
            outline = SofascoreDarkBorder,
            error = CardRedColor,
            onError = Color.White
        )
    }

    val tokens = KingsPaletteTokens(
        accent = accent,
        onAccent = onAccent,
        secondaryAccent = secondaryAccent,
        onSecondaryAccent = onSecondary,
        clubPrimaryRaw = clubPrimary,
        clubSecondaryRaw = clubSecondary,
        isDark = isDarkSurface,
        cardBorder = if (isLight) LightBorder else SofascoreDarkBorder,
        tableHeaderBg = if (isLight) Color(0xFFE8EEF7) else KingsSurfaceElevated,
        subtleBannerBg = if (isLight) accent.copy(alpha = 0.08f) else accent.copy(alpha = 0.14f),
        watermarkTeam = watermarkTeam
    )

    CompositionLocalProvider(LocalKingsPalette provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KingsTypography,
            content = content
        )
    }
}

private data class Quintuple<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)
