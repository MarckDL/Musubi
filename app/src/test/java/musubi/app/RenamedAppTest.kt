package musubi.app

import org.junit.Assert.assertEquals
import org.junit.Test

class RenamedAppTest {
    @Test fun `la app guardada como Max sigue en su sitio`() {
        assertEquals(listOf("HBO Max", "Netflix"), listOf("Max", "Netflix").map(::renamed))
    }
}
