package com.yemot.offlinemusic.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.yemot.offlinemusic.data.prefs.BackgroundMode

data class AccentPreset(val name: String, val hex: Long)

val AccentPresets = listOf(
    AccentPreset("כתום", 0xFFFF7A00),
    AccentPreset("אדום", 0xFFE53935),
    AccentPreset("ורוד", 0xFFEC407A),
    AccentPreset("סגול", 0xFF8E24AA),
    AccentPreset("כחול", 0xFF1E88E5),
    AccentPreset("ירוק", 0xFF43A047),
    AccentPreset("טורקיז", 0xFF00ACC1),
    AccentPreset("צהוב", 0xFFFDD835),
    AccentPreset("לבן", 0xFFFFFFFF)
)

data class MusicColors(
    val background: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val accent: Color,
    val accentPressed: Color,
    val onAccent: Color,
    val accentGradient: Brush,
    val textPrimary: Color,
    val textSecondary: Color,
    val isDark: Boolean
)

val LocalMusicColors = staticCompositionLocalOf {
    buildMusicColors(0xFFFF7A00, BackgroundMode.DARK, systemDark = true)
}

fun contrastTextFor(background: Color): Color {
    return if (background.luminance() > 0.45f) Color(0xFF0A0A0A) else Color.White
}

fun adjustBrightness(color: Color, factor: Float): Color {
    return Color(
        red = (color.red * factor).coerceIn(0f, 1f),
        green = (color.green * factor).coerceIn(0f, 1f),
        blue = (color.blue * factor).coerceIn(0f, 1f),
        alpha = color.alpha
    )
}

fun buildMusicColors(accentHex: Long, mode: BackgroundMode, systemDark: Boolean): MusicColors {
    val isDark = when (mode) {
        BackgroundMode.DARK, BackgroundMode.AMOLED -> true
        BackgroundMode.LIGHT -> false
        BackgroundMode.SYSTEM -> systemDark
    }
    val accent = Color(accentHex)
    val accentDarker = adjustBrightness(accent, 0.85f)
    val accentLighter = Color(
        red = (accent.red + 0.15f).coerceAtMost(1f),
        green = (accent.green + 0.15f).coerceAtMost(1f),
        blue = (accent.blue + 0.08f).coerceAtMost(1f),
        alpha = 1f
    )

    val bg = when {
        !isDark -> Color(0xFFF7F5F2)
        mode == BackgroundMode.AMOLED -> Color(0xFF000000)
        else -> Color(0xFF0A0A0A)
    }
    val card = if (isDark) Color(0xFF161618) else Color(0xFFFFFFFF)
    val elevated = if (isDark) Color(0xFF1F1F22) else Color(0xFFEEECE8)

    return MusicColors(
        background = bg,
        surfaceCard = card,
        surfaceElevated = elevated,
        accent = accent,
        accentPressed = accentDarker,
        onAccent = contrastTextFor(accent),
        accentGradient = Brush.linearGradient(listOf(accentDarker, accentLighter)),
        textPrimary = if (isDark) Color.White else Color(0xFF141414),
        textSecondary = if (isDark) Color(0xFF9A9A9F) else Color(0xFF66666B),
        isDark = isDark
    )
}

@Composable
fun OfflineMusicTheme(
    accentHex: Long,
    backgroundMode: BackgroundMode,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val colors = remember(accentHex, backgroundMode, systemDark) {
        buildMusicColors(accentHex, backgroundMode, systemDark)
    }

    val m3Scheme = if (colors.isDark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.background,
            surface = colors.surfaceCard,
            onBackground = colors.textPrimary,
            onSurface = colors.textPrimary,
            secondary = colors.accentPressed
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.background,
            surface = colors.surfaceCard,
            onBackground = colors.textPrimary,
            onSurface = colors.textPrimary,
            secondary = colors.accentPressed
        )
    }

    CompositionLocalProvider(LocalMusicColors provides colors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content
        )
    }
}
