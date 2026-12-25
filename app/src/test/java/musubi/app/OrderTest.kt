package musubi.app

import org.junit.Assert.assertEquals
import org.junit.Test

class OrderTest {
    private val all = listOf("Netflix", "YouTube", "Max")

    @Test fun `keeps the saved order and appends apps it does not know yet`() =
        assertEquals(listOf("Max", "Netflix", "YouTube"), arrange(all, listOf("Max", "Gone", "Netflix")))

    @Test fun `moves one place and stops at the ends`() {
        assertEquals(listOf("YouTube", "Netflix", "Max"), move(all, "YouTube", -1))
        assertEquals(listOf("Netflix", "Max", "YouTube"), move(all, "YouTube", 1))
        assertEquals(all, move(all, "Netflix", -1))
        assertEquals(all, move(all, "Max", 1))
    }
}
