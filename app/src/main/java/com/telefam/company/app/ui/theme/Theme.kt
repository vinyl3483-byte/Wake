package com.telefam.company.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

enum class ThemeMode(val nativeCode: Int, val apiName: String) {
    SYSTEM(0, "SYSTEM"),
    DARK(1, "DARK"),
    LIGHT(2, "LIGHT");

    companion object {
        fun fromCode(code: Int): ThemeMode = entries.firstOrNull { it.nativeCode == code } ?: SYSTEM
        fun fromApi(name: String?): ThemeMode = entries.firstOrNull { it.apiName == name } ?: SYSTEM
    }
}

private val TelefamLightColorScheme = lightColorScheme(
    primary = TelefamCrimson,
    onPrimary = TelefamWhite,
    secondary = TelefamEmeraldBright,
    onSecondary = TelefamWhite,
    background = TelefamWhite,
    onBackground = TelefamInkDark,
    surface = TelefamWhite,
    onSurface = TelefamInkDark,
    surfaceVariant = TelefamWhite,
    onSurfaceVariant = TelefamSlateText,
    outline = TelefamDividerGray,
    error = TelefamErrorRed,
    onError = TelefamWhite
)

private val ColorErrorDark = androidx.compose.ui.graphics.Color(0xFFF87171)

private val TelefamDarkColorScheme = darkColorScheme(
    primary = TelefamCrimson,
    onPrimary = TelefamWhite,
    secondary = TelefamEmeraldBright,
    onSecondary = TelefamWhite,
    background = TelefamDarkBg,
    onBackground = TelefamDarkTextPrimary,
    surface = TelefamDarkSurface,
    onSurface = TelefamDarkTextPrimary,
    surfaceVariant = TelefamDarkPill,
    onSurfaceVariant = TelefamDarkTextSecondary,
    outline = TelefamDarkPillBorder,
    error = ColorErrorDark,
    onError = TelefamWhite
)

@Composable
fun TelefamTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    MaterialTheme(
        colorScheme = if (useDark) TelefamDarkColorScheme else TelefamLightColorScheme,
        typography = TelefamTypography,
        content = content
    )
}
