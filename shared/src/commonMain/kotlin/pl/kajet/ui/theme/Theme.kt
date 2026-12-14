package pl.kajet.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import pl.kajet.model.AppSettings
import pl.kajet.model.ThemeMode
import pl.kajet.platform.dynamicColorScheme

// ---------- Fallback colour scheme (used when Material You is off/unavailable) ----------
// Seed: vivid violet. Tones follow the M3 tonal palette for a punchy "expressive" look.
private val LightScheme = lightColorScheme(
    primary = Color(0xFF6A3FD6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE9DDFF),
    onPrimaryContainer = Color(0xFF22005D),
    secondary = Color(0xFF8A4E00),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDCBE),
    onSecondaryContainer = Color(0xFF2C1600),
    tertiary = Color(0xFF006A62),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF72F7E8),
    onTertiaryContainer = Color(0xFF00201D),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    background = Color(0xFFFEF7FF),
    onBackground = Color(0xFF1D1A22),
    surface = Color(0xFFFEF7FF),
    onSurface = Color(0xFF1D1A22),
    surfaceVariant = Color(0xFFE7E0EC),
    onSurfaceVariant = Color(0xFF49454F),
    outline = Color(0xFF7A757F),
    outlineVariant = Color(0xFFCBC4CF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F1FA),
    surfaceContainer = Color(0xFFF2ECF4),
    surfaceContainerHigh = Color(0xFFECE6EE),
    surfaceContainerHighest = Color(0xFFE6E0E9),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF3B0B93),
    primaryContainer = Color(0xFF5225BD),
    onPrimaryContainer = Color(0xFFE9DDFF),
    secondary = Color(0xFFFFB870),
    onSecondary = Color(0xFF4A2800),
    secondaryContainer = Color(0xFF693C00),
    onSecondaryContainer = Color(0xFFFFDCBE),
    tertiary = Color(0xFF51DBCC),
    onTertiary = Color(0xFF003732),
    tertiaryContainer = Color(0xFF005049),
    onTertiaryContainer = Color(0xFF72F7E8),
    background = Color(0xFF15121A),
    onBackground = Color(0xFFE7E0E9),
    surface = Color(0xFF15121A),
    onSurface = Color(0xFFE7E0E9),
    surfaceVariant = Color(0xFF49454F),
    onSurfaceVariant = Color(0xFFCBC4CF),
    outline = Color(0xFF948F99),
    outlineVariant = Color(0xFF49454F),
    surfaceContainerLowest = Color(0xFF0F0D14),
    surfaceContainerLow = Color(0xFF1D1A22),
    surfaceContainer = Color(0xFF211E26),
    surfaceContainerHigh = Color(0xFF2C2931),
    surfaceContainerHighest = Color(0xFF37333C),
)

// Extra-round shape scale – Expressive leans into big corners.
private val KajetShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(40.dp),
)

@Composable
private fun kajetTypography(): Typography {
    val base = Typography()
    return base.copy(
        displayLarge = base.displayLargeEmphasized,
        displayMedium = base.displayMediumEmphasized,
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Black),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    )
}

@Composable
fun KajetTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val scheme: ColorScheme =
        (if (settings.dynamicColor) dynamicColorScheme(dark) else null) ?: if (dark) DarkScheme else LightScheme
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive(),
        shapes = KajetShapes,
        typography = kajetTypography(),
        content = content,
    )
}

// ---------- Subject palette ----------
@Immutable
data class SubjectColor(val name: String, val light: Color, val dark: Color) {
    fun container(isDark: Boolean) = if (isDark) dark else light
    fun onContainer(isDark: Boolean): Color = if (container(isDark).luminance() > 0.45f) Color(0xFF1B1B1F) else Color.White
}

val SubjectColors = listOf(
    SubjectColor("Fiolet", Color(0xFFD9C8FF), Color(0xFF5B3FA8)),
    SubjectColor("Niebieski", Color(0xFFBFD8FF), Color(0xFF2B5797)),
    SubjectColor("Turkus", Color(0xFFA6EEE5), Color(0xFF136B63)),
    SubjectColor("Zielony", Color(0xFFC3EFA4), Color(0xFF3E6B1F)),
    SubjectColor("Limonka", Color(0xFFE6F28B), Color(0xFF5F6A00)),
    SubjectColor("Żółty", Color(0xFFFFE08A), Color(0xFF7A5900)),
    SubjectColor("Pomarańcz", Color(0xFFFFC796), Color(0xFF8A4600)),
    SubjectColor("Czerwony", Color(0xFFFFB4A9), Color(0xFF9C2A1D)),
    SubjectColor("Róż", Color(0xFFFFB6D9), Color(0xFF8E2A5E)),
    SubjectColor("Grafit", Color(0xFFD5D3DC), Color(0xFF4A4858)),
)

fun subjectColor(index: Int) = SubjectColors[index.mod(SubjectColors.size)]

/** Material Shapes used as subject "badges" – the heart of the Expressive look. */
val SubjectShapes: List<RoundedPolygon> = listOf(
    MaterialShapes.Cookie9Sided,
    MaterialShapes.Clover4Leaf,
    MaterialShapes.Sunny,
    MaterialShapes.Flower,
    MaterialShapes.Cookie6Sided,
    MaterialShapes.Pentagon,
    MaterialShapes.Gem,
    MaterialShapes.Burst,
    MaterialShapes.Puffy,
    MaterialShapes.Arch,
    MaterialShapes.Heart,
    MaterialShapes.Ghostish,
)

fun subjectShape(index: Int) = SubjectShapes[index.mod(SubjectShapes.size)]

/** Ink colours typical for school notebooks. */
val InkColors = listOf(
    0xFF1B1B1F, // czarny
    0xFF1E4FD8, // niebieski
    0xFFD32F2F, // czerwony
    0xFF2E7D32, // zielony
    0xFF7B1FA2, // fiolet
    0xFFEF6C00, // pomarańcz
)

val HighlighterColors = listOf(
    0xFFFFEB3B,
    0xFF76FF03,
    0xFF40C4FF,
    0xFFFF4081,
    0xFFFFAB40,
)
