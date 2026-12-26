package musubi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccentSummaryTest {
    @Test fun `names the family and the hue of a swatch`() {
        assertEquals(AccentStyle.VIVID, styleOf(DEFAULT_ACCENT))
        assertEquals("Ámbar", hueName(DEFAULT_ACCENT))
        assertEquals(AccentStyle.PASTEL, styleOf(AccentStyle.PASTEL.color(265f)))
        assertEquals("Lavanda", hueName(AccentStyle.PASTEL.color(270f)))
        // Red sits across the end of the circle from pink, nearer to coral.
        assertEquals("Coral", hueName(AccentStyle.VIVID.color(2f)))
    }

    @Test fun `a color from a picture belongs to no family`() = assertNull(styleOf(0xFF2A6B3C.toInt()))
}
