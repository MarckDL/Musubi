package musubi.app

import musubi.protocol.Volume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeWheelTest {
    @Test fun `deslizar hacia arriba sube un paso por tramo y guarda el resto`() {
        assertEquals(0 to -9f, volumeSteps(-9f, 10f))
        assertEquals(2 to -5f, volumeSteps(-25f, 10f))
        assertEquals(-1 to 3f, volumeSteps(13f, 10f))
    }

    @Test fun `en los extremos ya no hay mas, salvo silenciada`() {
        val full = Volume(100, 100, false)
        assertTrue(atVolumeEnd(full, up = true))
        assertFalse(atVolumeEnd(full, up = false))
        assertTrue(atVolumeEnd(Volume(0, 100, false), up = false))
        assertFalse(atVolumeEnd(Volume(0, 100, true), up = false))
        assertFalse(atVolumeEnd(null, up = true))
        assertEquals(0f, volumeFill(Volume(50, 100, true)), 0f)
        assertEquals(0.5f, volumeFill(Volume(50, 100, false)), 0f)
    }
}
