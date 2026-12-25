package musubi.app

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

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
