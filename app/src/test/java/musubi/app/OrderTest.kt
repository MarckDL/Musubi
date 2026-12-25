package musubi.app

import org.junit.Assert.assertEquals
import org.junit.Test

class OrderTest {
    private val all = listOf("Netflix", "YouTube", "Max")

    @Test fun `keeps the saved order and appends apps it does not know yet`() =
        assertEquals(listOf("Max", "Netflix", "YouTube"), arrange(all, listOf("Max", "Gone", "Netflix")))

    @Test fun `a drag moves a place once it passes half a row and stops at the ends`() {
        assertEquals(0, dragSteps(offset = 29f, rowHeight = 60, index = 1, count = 3))
        assertEquals(1, dragSteps(offset = 31f, rowHeight = 60, index = 1, count = 3))
        assertEquals(-1, dragSteps(offset = -200f, rowHeight = 60, index = 1, count = 3))
        assertEquals(2, dragSteps(offset = 500f, rowHeight = 60, index = 0, count = 3))
        assertEquals(0, dragSteps(offset = 50f, rowHeight = 0, index = 0, count = 3))
    }

    @Test fun `moves one place and stops at the ends`() {
        assertEquals(listOf("YouTube", "Netflix", "Max"), move(all, "YouTube", -1))
        assertEquals(listOf("Netflix", "Max", "YouTube"), move(all, "YouTube", 1))
        assertEquals(all, move(all, "Netflix", -1))
        assertEquals(all, move(all, "Max", 1))
    }
}
