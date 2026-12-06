package app.mnemosyne.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.mnemosyne.R
import app.mnemosyne.coursepackage.model.Tone
import app.mnemosyne.data.ReadingFont
import app.mnemosyne.data.ThemeMode

/*
 * The whole visual identity lives in this file. Course packages only name semantic tones
 * ("sage", "clay"…), so changing a colour here restyles every course without re-importing.
 */

// ---------- Palette ----------

private object Palette {
    val paper = Color(0xFFF6F2EA)
    val paperRaised = Color(0xFFFFFCF6)
    val paperSunk = Color(0xFFEDE7DC)
    val ink = Color(0xFF1E2230)
    val inkMuted = Color(0xFF585C68)
    val indigo = Color(0xFF2F3E6B)
    val indigoSoft = Color(0xFFDDE3F3)
    val clay = Color(0xFFA9553A)
    val claySoft = Color(0xFFF2DDD3)
    val sage = Color(0xFF4F7A5E)
    val sageSoft = Color(0xFFDDE8DF)
    val line = Color(0xFFD9D1C3)
    val error = Color(0xFF9E3426)

    val night = Color(0xFF15171D)
    val nightRaised = Color(0xFF1D2028)
    val nightSunk = Color(0xFF272B35)
    val moon = Color(0xFFECE7DD)
    val moonMuted = Color(0xFFA9ABB3)
    val periwinkle = Color(0xFFB4C3F0)
    val apricot = Color(0xFFE6A98F)
    val mint = Color(0xFFA9C9B3)
    val nightLine = Color(0xFF3A3F4B)
}

private val LightColors = lightColorScheme(
    primary = Palette.indigo, onPrimary = Color.White,
    primaryContainer = Palette.indigoSoft, onPrimaryContainer = Palette.indigo,
    secondary = Palette.clay, onSecondary = Color.White,
    secondaryContainer = Palette.claySoft, onSecondaryContainer = Color(0xFF5C2A19),
    tertiary = Palette.sage, onTertiary = Color.White,
    tertiaryContainer = Palette.sageSoft, onTertiaryContainer = Color(0xFF223A2A),
    background = Palette.paper, onBackground = Palette.ink,
    surface = Palette.paper, onSurface = Palette.ink,
    surfaceVariant = Palette.paperSunk, onSurfaceVariant = Palette.inkMuted,
    surfaceContainerLowest = Palette.paperRaised,
    surfaceContainerLow = Color(0xFFF9F5EE),
    surfaceContainer = Color(0xFFF1ECE3),
    surfaceContainerHigh = Palette.paperSunk,
    surfaceContainerHighest = Color(0xFFE6DFD2),
    outline = Color(0xFF9A9486), outlineVariant = Palette.line,
    error = Palette.error, onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Palette.periwinkle, onPrimary = Color(0xFF15203F),
    primaryContainer = Color(0xFF2C375A), onPrimaryContainer = Color(0xFFDDE3F3),
    secondary = Palette.apricot, onSecondary = Color(0xFF4A1F10),
    secondaryContainer = Color(0xFF5A3426), onSecondaryContainer = Color(0xFFF6DCD0),
    tertiary = Palette.mint, onTertiary = Color(0xFF14301F),
    tertiaryContainer = Color(0xFF2C4535), onTertiaryContainer = Color(0xFFD5EADB),
    background = Palette.night, onBackground = Palette.moon,
    surface = Palette.night, onSurface = Palette.moon,
    surfaceVariant = Palette.nightSunk, onSurfaceVariant = Palette.moonMuted,
    surfaceContainerLowest = Color(0xFF101217),
    surfaceContainerLow = Palette.nightRaised,
    surfaceContainer = Color(0xFF21242D),
    surfaceContainerHigh = Palette.nightSunk,
    surfaceContainerHighest = Color(0xFF30343F),
    outline = Color(0xFF7D808A), outlineVariant = Palette.nightLine,
    error = Color(0xFFF2A194), onError = Color(0xFF4F120A),
)

/** Warm paper and brown ink: lower blue content and glare for long reading sessions. */
private val SepiaColors = lightColorScheme(
    primary = Color(0xFF6E4A2A), onPrimary = Color.White,
    primaryContainer = Color(0xFFEADBC2), onPrimaryContainer = Color(0xFF4A2F17),
    secondary = Color(0xFF9A4E30), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0D8C8), onSecondaryContainer = Color(0xFF5C2A19),
    tertiary = Color(0xFF55693A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDEE5C9), onTertiaryContainer = Color(0xFF253014),
    background = Color(0xFFF4ECDA), onBackground = Color(0xFF3A2E21),
    surface = Color(0xFFF4ECDA), onSurface = Color(0xFF3A2E21),
    surfaceVariant = Color(0xFFE8DCC4), onSurfaceVariant = Color(0xFF6A5A45),
    surfaceContainerLowest = Color(0xFFFAF4E6),
    surfaceContainerLow = Color(0xFFF7F0E0),
    surfaceContainer = Color(0xFFEFE5D0),
    surfaceContainerHigh = Color(0xFFE8DCC4),
    surfaceContainerHighest = Color(0xFFE1D3B8),
    outline = Color(0xFF9C8B70), outlineVariant = Color(0xFFD8C8AA),
    error = Color(0xFF9E3426), onError = Color.White,
)

/** True black for OLED screens, with slightly dimmed text to reduce halation. */
private val BlackColors = DarkColors.copy(
    background = Color.Black, surface = Color.Black,
    onBackground = Color(0xFFDDD8CE), onSurface = Color(0xFFDDD8CE),
    surfaceVariant = Color(0xFF1A1C21),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0E0F12),
    surfaceContainer = Color(0xFF15161A),
    surfaceContainerHigh = Color(0xFF1C1E23),
    surfaceContainerHighest = Color(0xFF24262C),
    outlineVariant = Color(0xFF2C2F37),
)

// ---------- Semantic tones for visuals ----------

/** [soft] fills areas, [strong] draws lines/text on [soft] or on the background. */
@Immutable
data class ToneColors(val soft: Color, val strong: Color)

@Immutable
class TonePalette(private val map: Map<Tone, ToneColors>) {
    operator fun get(tone: Tone?): ToneColors = map.getValue(tone ?: Tone.NEUTRAL)
    /** Cycles through the non-neutral tones, for series/columns without an explicit tone. */
    fun auto(index: Int): ToneColors = get(AUTO_ORDER[index % AUTO_ORDER.size])

    companion object {
        val AUTO_ORDER = listOf(Tone.ACCENT, Tone.CLAY, Tone.SAGE, Tone.OCHRE, Tone.SKY, Tone.PLUM)
    }
}

private val LightTones = TonePalette(
    mapOf(
        Tone.NEUTRAL to ToneColors(Color(0xFFE9E4DA), Color(0xFF585C68)),
        Tone.ACCENT to ToneColors(Color(0xFFDDE3F3), Color(0xFF2F3E6B)),
        Tone.SAGE to ToneColors(Color(0xFFDDE8DF), Color(0xFF46705A)),
        Tone.CLAY to ToneColors(Color(0xFFF2DDD3), Color(0xFFA14F35)),
        Tone.SKY to ToneColors(Color(0xFFD9E9F2), Color(0xFF346A8A)),
        Tone.OCHRE to ToneColors(Color(0xFFF3E6C8), Color(0xFF85631C)),
        Tone.PLUM to ToneColors(Color(0xFFEADFEC), Color(0xFF734879)),
    ),
)

private val DarkTones = TonePalette(
    mapOf(
        Tone.NEUTRAL to ToneColors(Color(0xFF2B2F39), Color(0xFFC3C5CC)),
        Tone.ACCENT to ToneColors(Color(0xFF283252), Color(0xFFB4C3F0)),
        Tone.SAGE to ToneColors(Color(0xFF243A2E), Color(0xFFA9C9B3)),
        Tone.CLAY to ToneColors(Color(0xFF4A2C22), Color(0xFFE6A98F)),
        Tone.SKY to ToneColors(Color(0xFF1F3542), Color(0xFF9CC7DF)),
        Tone.OCHRE to ToneColors(Color(0xFF41361C), Color(0xFFE0C47F)),
        Tone.PLUM to ToneColors(Color(0xFF3B2A3E), Color(0xFFD1ADD6)),
    ),
)

private val SepiaTones = TonePalette(
    mapOf(
        Tone.NEUTRAL to ToneColors(Color(0xFFE6D9C0), Color(0xFF6A5A45)),
        Tone.ACCENT to ToneColors(Color(0xFFEADBC2), Color(0xFF6E4A2A)),
        Tone.SAGE to ToneColors(Color(0xFFDFE3C8), Color(0xFF4E6136)),
        Tone.CLAY to ToneColors(Color(0xFFF0D8C8), Color(0xFF9A4E30)),
        Tone.SKY to ToneColors(Color(0xFFDCE2DD), Color(0xFF3A6474)),
        Tone.OCHRE to ToneColors(Color(0xFFF0DFB8), Color(0xFF7E5C17)),
        Tone.PLUM to ToneColors(Color(0xFFE8D8DC), Color(0xFF6E4560)),
    ),
)

val LocalTones = staticCompositionLocalOf { LightTones }

/** Whether [mode] renders a dark theme (used for system bar icon colours). */
@Composable
fun isDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT, ThemeMode.SEPIA -> false
    ThemeMode.DARK, ThemeMode.BLACK -> true
}

/** Reading preferences that components need but Material does not model. */
@Immutable
data class ReadingPrefs(val reduceMotion: Boolean = false, val serifReading: Boolean = true)

val LocalReadingPrefs = staticCompositionLocalOf { ReadingPrefs() }

// ---------- Typography ----------

private fun literata(weight: Int, italic: Boolean = false, opsz: Float = 12f) = Font(
    resId = if (italic) R.font.literata_italic else R.font.literata,
    weight = FontWeight(weight),
    style = if (italic) FontStyle.Italic else FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.Setting("opsz", opsz)),
)

/** Literata (SIL OFL) at text optical size: the reading face. */
val ReadingSerif = FontFamily(
    literata(400), literata(500), literata(600), literata(700),
    literata(400, italic = true), literata(600, italic = true),
)

/** Literata at display optical size: tighter, more contrast, for titles. */
val DisplaySerif = FontFamily(
    literata(400, opsz = 48f), literata(500, opsz = 48f), literata(600, opsz = 36f),
    literata(400, italic = true, opsz = 48f),
)

private fun typography(serifBody: Boolean, wideLines: Boolean): Typography {
    val body = if (serifBody) ReadingSerif else FontFamily.SansSerif
    // Reading text only; UI labels keep their compact metrics.
    val lh = if (wideLines) 1.2f else 1f
    val ui = FontFamily.SansSerif
    return Typography(
        displayLarge = TextStyle(fontFamily = DisplaySerif, fontWeight = FontWeight(400), fontSize = 44.sp, lineHeight = 50.sp, letterSpacing = (-0.01).em),
        displayMedium = TextStyle(fontFamily = DisplaySerif, fontWeight = FontWeight(400), fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.01).em),
        displaySmall = TextStyle(fontFamily = DisplaySerif, fontWeight = FontWeight(400), fontSize = 30.sp, lineHeight = 36.sp),
        headlineLarge = TextStyle(fontFamily = DisplaySerif, fontWeight = FontWeight(500), fontSize = 28.sp, lineHeight = 34.sp),
        headlineMedium = TextStyle(fontFamily = DisplaySerif, fontWeight = FontWeight(500), fontSize = 24.sp, lineHeight = 30.sp),
        headlineSmall = TextStyle(fontFamily = DisplaySerif, fontWeight = FontWeight(500), fontSize = 21.sp, lineHeight = 27.sp),
        titleLarge = TextStyle(fontFamily = ReadingSerif, fontWeight = FontWeight(600), fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = ReadingSerif, fontWeight = FontWeight(600), fontSize = 17.sp, lineHeight = 23.sp),
        titleSmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.01.em),
        bodyLarge = TextStyle(fontFamily = body, fontWeight = FontWeight(400), fontSize = 18.sp, lineHeight = (29 * lh).sp),
        bodyMedium = TextStyle(fontFamily = body, fontWeight = FontWeight(400), fontSize = 16.sp, lineHeight = (25 * lh).sp),
        bodySmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
        labelLarge = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.01.em),
        labelMedium = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.04.em),
        labelSmall = TextStyle(fontFamily = ui, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.08.em),
    )
}

private val MnemosyneShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun MnemosyneTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    readingFont: ReadingFont = ReadingFont.SERIF,
    textScale: Float = 1f,
    reduceMotion: Boolean = false,
    wideLineSpacing: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = isDarkTheme(themeMode)
    val colors: ColorScheme = when {
        themeMode == ThemeMode.SEPIA -> SepiaColors
        themeMode == ThemeMode.BLACK -> BlackColors
        dark -> DarkColors
        else -> LightColors
    }
    val tones = when {
        themeMode == ThemeMode.SEPIA -> SepiaTones
        dark -> DarkTones
        else -> LightTones
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalTones provides tones,
        LocalReadingPrefs provides ReadingPrefs(reduceMotion = reduceMotion, serifReading = readingFont == ReadingFont.SERIF),
        // App-level text size multiplier on top of the system font scale.
        LocalDensity provides Density(density.density, density.fontScale * textScale),
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = typography(readingFont == ReadingFont.SERIF, wideLineSpacing),
            shapes = MnemosyneShapes,
        ) {
            // Default text colour for screens drawn outside a Surface (reader, review):
            // without it, text would fall back to black, unreadable in the dark theme.
            CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
        }
    }
}
