package com.kanjidojo.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = VermilionLight,
    onPrimary = Color.White,
    primaryContainer = VermilionLight.copy(alpha = 0.14f),
    onPrimaryContainer = VermilionLight,
    secondary = IndigoLight,
    onSecondary = Color.White,
    secondaryContainer = IndigoLight.copy(alpha = 0.14f),
    onSecondaryContainer = IndigoLight,
    tertiary = MatchaOkLight,
    onTertiary = Color.White,
    background = PaperBg,
    onBackground = InkFg,
    surface = PaperSurface,
    onSurface = InkFg,
    surfaceVariant = PaperSurface2,
    onSurfaceVariant = InkMuted,
    outline = PaperLine,
    outlineVariant = PaperLine,
)

private val DarkColorScheme = darkColorScheme(
    primary = VermilionDark,
    onPrimary = SumiBg,
    primaryContainer = VermilionDark.copy(alpha = 0.2f),
    onPrimaryContainer = VermilionDark,
    secondary = IndigoDark,
    onSecondary = SumiBg,
    secondaryContainer = IndigoDark.copy(alpha = 0.2f),
    onSecondaryContainer = IndigoDark,
    tertiary = MatchaOkDark,
    onTertiary = SumiBg,
    background = SumiBg,
    onBackground = WashiFg,
    surface = SumiSurface,
    onSurface = WashiFg,
    surfaceVariant = SumiSurface2,
    onSurfaceVariant = SumiMuted,
    outline = SumiLine,
    outlineVariant = SumiLine,
)

val LocalKanjiColors = staticCompositionLocalOf { LightKanjiColors }

object KanjiDojoTheme {
    val colors: KanjiColors
        @Composable
        @ReadOnlyComposable
        get() = LocalKanjiColors.current
}

@Composable
fun KanjiDojoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val kanjiColors = if (darkTheme) DarkKanjiColors else LightKanjiColors
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalKanjiColors provides kanjiColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
