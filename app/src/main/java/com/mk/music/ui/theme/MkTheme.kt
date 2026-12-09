package com.mk.music.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.mk.music.data.model.ThemeMode

@Immutable
data class MkPalette(
    val isDark: Boolean,
    val background: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val textSoft: Color,
    val glassSurface: Color,
    val glassElevated: Color,
    val glassPill: Color,
    val sheetSurface: Color,
    val segmentedTrack: Color,
    val segmentedActive: Color,
    val chipInactive: Color,
    val chipActiveBg: Color,
    val chipActiveFg: Color,
    val playButtonBg: Color,
    val playButtonFg: Color,
    val liquidTrack: Color,
    val liquidFill: Color,
    val liquidFillDragging: Color,
    val heartAccent: Color,
    val liveAccent: Color
)

private val LightCloudMist = MkPalette(
    isDark = false,
    background = Color(0xFFE4E7EC),
    textPrimary = Color(0xFF14161A),
    textMuted = Color(0x8014161A),
    textSoft = Color(0x4D14161A),
    glassSurface = Color(0x78FFFFFF),
    glassElevated = Color(0xB5FFFFFF),
    glassPill = Color(0xEBFFFFFF),
    sheetSurface = Color(0xEBEEF1F6),
    segmentedTrack = Color(0x1214161A),
    segmentedActive = Color(0xD9FFFFFF),
    chipInactive = Color(0x7AFFFFFF),
    chipActiveBg = Color(0xFF14161A),
    chipActiveFg = Color(0xFFF8F9FB),
    playButtonBg = Color(0xFF14161A),
    playButtonFg = Color(0xFFF8F9FB),
    liquidTrack = Color(0x1814161A),
    liquidFill = Color(0x3B14161A),
    liquidFillDragging = Color(0x5414161A),
    heartAccent = Color(0xFFEB576C),
    liveAccent = Color(0xFFE5534B)
)

private val DarkSmokedGlass = MkPalette(
    isDark = true,
    background = Color(0xFF0C0D10),
    textPrimary = Color(0xFFF2F4F8),
    textMuted = Color(0x85F2F4F8),
    textSoft = Color(0x4AF2F4F8),
    glassSurface = Color(0x16FFFFFF),
    glassElevated = Color(0x24FFFFFF),
    glassPill = Color(0xE010131A),
    sheetSurface = Color(0xF0151820),
    segmentedTrack = Color(0x14FFFFFF),
    segmentedActive = Color(0x2BFFFFFF),
    chipInactive = Color(0x17FFFFFF),
    chipActiveBg = Color(0xFFF2F4F8),
    chipActiveFg = Color(0xFF0C0D10),
    playButtonBg = Color(0xFFF2F4F8),
    playButtonFg = Color(0xFF0C0D10),
    liquidTrack = Color(0x1AFFFFFF),
    liquidFill = Color(0x42FFFFFF),
    liquidFillDragging = Color(0x5EFFFFFF),
    heartAccent = Color(0xFFEB576C),
    liveAccent = Color(0xFFFF645A)
)

val LocalMkColors = staticCompositionLocalOf { LightCloudMist }

@Composable
fun MkMusicTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = if (isDark) DarkSmokedGlass else LightCloudMist
    val m3Scheme = if (isDark) {
        darkColorScheme(
            primary = palette.playButtonBg,
            onPrimary = palette.playButtonFg,
            background = palette.background,
            surface = palette.sheetSurface,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        lightColorScheme(
            primary = palette.playButtonBg,
            onPrimary = palette.playButtonFg,
            background = palette.background,
            surface = palette.sheetSurface,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }

    CompositionLocalProvider(LocalMkColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = Typography(),
            content = content
        )
    }
}
