package musubi.app

import org.junit.Assert.assertEquals
import org.junit.Test

class VolumeWheelTest {
    @Test fun `deslizar hacia arriba sube un paso por tramo y guarda el resto`() {
        assertEquals(0 to -9f, volumeSteps(-9f, 10f))
        assertEquals(2 to -5f, volumeSteps(-25f, 10f))
        assertEquals(-1 to 3f, volumeSteps(13f, 10f))
    }
}
