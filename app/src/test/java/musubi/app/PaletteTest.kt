package musubi.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    private fun contrast(a: Color, b: Color): Float {
        val (high, low) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (high + 0.05f) / (low + 0.05f)
    }

    private fun readable(what: String, text: Color, on: Color) =
        assertTrue("$what ${contrast(text, on)}", contrast(text, on) >= 4.5f)

    @Test fun `text stays readable with any accent in both themes`() {
        val accents = (0 until 360 step 5).flatMap { hue -> AccentStyle.entries.map { it.color(hue.toFloat()) } } +
            listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF808080.toInt(), 0xFF0000FF.toInt())
        for (accent in accents) for (dark in listOf(true, false)) {
            val s = schemeFor(accent, dark)
            val id = "${accent.toUInt().toString(16)} dark=$dark"
            readable("accent fill $id", s.onPrimaryContainer, s.primaryContainer)
            readable("power $id", s.onTertiaryContainer, s.tertiaryContainer)
            readable("filled button $id", s.onPrimary, s.primary)
            readable("button $id", s.onSecondaryContainer, s.secondaryContainer)
            for (ground in listOf(s.background, s.surfaceContainer, s.surfaceContainerHigh)) {
                readable("accent text $id", s.primary, ground)
                readable("note $id", s.tertiary, ground)
                readable("soft text $id", s.onSurfaceVariant, ground)
            }
        }
    }

    @Test fun `filled controls have an edge that stands out from their surroundings`() {
        for (hue in 0 until 360 step 5) for (style in AccentStyle.entries) for (dark in listOf(true, false)) {
            val s = schemeFor(style.color(hue.toFloat()), dark)
            for (ground in listOf(s.background, s.secondaryContainer)) {
                val ratio = contrast(s.inversePrimary, ground)
                assertTrue("$style $hue dark=$dark $ratio", ratio >= 3f)
            }
        }
    }

    @Test fun `picture colors come back most frequent first and grays are ignored`() {
        val red = 0xFFD02020.toInt()
        val blue = 0xFF2040D0.toInt()
        val gray = 0xFF888888.toInt()
        val pixels = IntArray(100) { if (it < 50) gray else if (it < 80) blue else red }
        assertEquals(listOf(blue, red), dominantColors(pixels))
        assertEquals(emptyList<Int>(), dominantColors(IntArray(10) { gray }))
    }

    @Test fun `hue survives the round trip`() {
        for (hue in 0 until 360 step 15) assertEquals(hue.toFloat(), hueOf(AccentStyle.VIVID.color(hue.toFloat())), 1.5f)
        assertEquals(0xFFFFFFFF.toInt(), Color.White.toArgb())
    }
}
