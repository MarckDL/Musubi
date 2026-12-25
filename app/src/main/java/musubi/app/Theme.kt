package musubi.app

import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/** Amber, yellow leaning to orange, over warm black. [Amber] fills OK in both themes; tertiary is what stays readable as text. */
val Amber = Color(0xFFFFAE33)
val OnAmber = Color(0xFF331E00)

val MusubiDark = darkColorScheme(
    background = Color(0xFF111110),
    surface = Color(0xFF111110),
    surfaceContainerLow = Color(0xFF171715),
    surfaceContainer = Color(0xFF1C1B19),
    surfaceContainerHigh = Color(0xFF252420),
    surfaceContainerHighest = Color(0xFF2E2C27),
    secondaryContainer = Color(0xFF272622),
    onSecondaryContainer = Color(0xFFF2EEE3),
    secondary = Color(0xFFFFAE33),
    onSecondary = Color(0xFF331E00),
    primary = Color(0xFFFFAE33),
    onPrimary = Color(0xFF331E00),
    primaryContainer = Color(0xFF5A3A08),
    onPrimaryContainer = Color(0xFFFFDDB0),
    tertiary = Color(0xFFFFAE33),
    onTertiary = Color(0xFF331E00),
    tertiaryContainer = Color(0xFF46300F),
    onTertiaryContainer = Color(0xFFFFDDB0),
    onSurface = Color(0xFFEDEBE4),
    onSurfaceVariant = Color(0xFFC9C5B8),
    outline = Color(0xFF948F80),
    outlineVariant = Color(0xFF48453B),
)

// Light stays neutral: amber only fills (OK, switches, power), because darkened for text it turns brown.
val MusubiLight = lightColorScheme(
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F8F9),
    surfaceContainer = Color(0xFFF4F4F5),
    surfaceContainerHigh = Color(0xFFEEEEF0),
    surfaceContainerHighest = Color(0xFFE8E8EB),
    secondaryContainer = Color(0xFFEFEFF1),
    onSecondaryContainer = Color(0xFF1C1C1F),
    secondary = Color(0xFF1C1C1F),
    onSecondary = Color(0xFFFFFFFF),
    primary = Color(0xFF1C1C1F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDDB0),
    onPrimaryContainer = Color(0xFF331E00),
    tertiary = Color(0xFFA85800),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE3B8),
    onTertiaryContainer = Color(0xFF3A2200),
    onSurface = Color(0xFF1C1C1F),
    onSurfaceVariant = Color(0xFF4A4A50),
    outline = Color(0xFF77777E),
    outlineVariant = Color(0xFFD4D4D9),
)

@OptIn(ExperimentalTextApi::class)
private val Lexend = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold).map {
        Font(R.font.lexend, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

val MusubiType = Typography().run {
    Typography(
        displayLarge.copy(fontFamily = Lexend), displayMedium.copy(fontFamily = Lexend),
        displaySmall.copy(fontFamily = Lexend), headlineLarge.copy(fontFamily = Lexend),
        headlineMedium.copy(fontFamily = Lexend, fontWeight = FontWeight.SemiBold),
        headlineSmall.copy(fontFamily = Lexend), titleLarge.copy(fontFamily = Lexend),
        titleMedium.copy(fontFamily = Lexend), titleSmall.copy(fontFamily = Lexend),
        bodyLarge.copy(fontFamily = Lexend), bodyMedium.copy(fontFamily = Lexend),
        bodySmall.copy(fontFamily = Lexend), labelLarge.copy(fontFamily = Lexend),
        labelMedium.copy(fontFamily = Lexend), labelSmall.copy(fontFamily = Lexend),
    )
}
