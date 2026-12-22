package com.kanjidojo.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

val PaperBg = Color(0xFFF6F2EA)
val PaperSurface = Color(0xFFFFFDF8)
val PaperSurface2 = Color(0xFFEFE9DD)
val InkFg = Color(0xFF1F1B16)
val InkMuted = Color(0xFF6B6357)
val PaperLine = Color(0xFFE2D9C8)
val VermilionLight = Color(0xFFB8402F)
val MatchaOkLight = Color(0xFF2D6B47)
val IndigoLight = Color(0xFF1F6F86)
val AmberWarnLight = Color(0xFFB46914)

val SumiBg = Color(0xFF141311)
val SumiSurface = Color(0xFF1D1C19)
val SumiSurface2 = Color(0xFF262420)
val WashiFg = Color(0xFFEFE9DE)
val SumiMuted = Color(0xFFA39A8B)
val SumiLine = Color(0xFF34302A)
val VermilionDark = Color(0xFFE8735F)
val MatchaOkDark = Color(0xFF59A87A)
val IndigoDark = Color(0xFF55ADC6)
val AmberWarnDark = Color(0xFFE09A3E)

@Immutable
data class KanjiColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val fg: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val accentSoft: Color,
    val ok: Color,
    val okSoft: Color,
    val indigo: Color,
    val indigoSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val isDark: Boolean,
)

val LightKanjiColors = KanjiColors(
    bg = PaperBg,
    surface = PaperSurface,
    surface2 = PaperSurface2,
    fg = InkFg,
    muted = InkMuted,
    line = PaperLine,
    accent = VermilionLight,
    accentSoft = VermilionLight.copy(alpha = 0.12f),
    ok = MatchaOkLight,
    okSoft = MatchaOkLight.copy(alpha = 0.12f),
    indigo = IndigoLight,
    indigoSoft = IndigoLight.copy(alpha = 0.12f),
    warn = AmberWarnLight,
    warnSoft = AmberWarnLight.copy(alpha = 0.12f),
    isDark = false,
)

val DarkKanjiColors = KanjiColors(
    bg = SumiBg,
    surface = SumiSurface,
    surface2 = SumiSurface2,
    fg = WashiFg,
    muted = SumiMuted,
    line = SumiLine,
    accent = VermilionDark,
    accentSoft = VermilionDark.copy(alpha = 0.16f),
    ok = MatchaOkDark,
    okSoft = MatchaOkDark.copy(alpha = 0.16f),
    indigo = IndigoDark,
    indigoSoft = IndigoDark.copy(alpha = 0.16f),
    warn = AmberWarnDark,
    warnSoft = AmberWarnDark.copy(alpha = 0.16f),
    isDark = true,
)
