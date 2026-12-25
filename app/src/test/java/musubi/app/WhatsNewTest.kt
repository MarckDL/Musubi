package musubi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WhatsNewTest {
    private val news = mapOf(3 to listOf("c"), 4 to listOf("d"))

    @Test fun `says nothing on a new install or when already seen`() {
        assertNull(pendingNews(seen = 0, code = 3, updated = false, all = news))
        assertNull(pendingNews(seen = 3, code = 3, updated = true, all = news))
    }

    @Test fun `tells an update from a version that kept no record only the current news`() =
        assertEquals(listOf("d"), pendingNews(seen = 0, code = 4, updated = true, all = news))

    @Test fun `adds up the versions that were skipped`() =
        assertEquals(listOf("c", "d"), pendingNews(seen = 2, code = 4, updated = true, all = news))

    @Test fun `says nothing for a version without news`() =
        assertNull(pendingNews(seen = 4, code = 5, updated = true, all = news))

    @Test fun `the version being built has its news written`() {
        val code = Regex("""versionCode = (\d+)""").find(File("build.gradle.kts").readText())!!.groupValues[1].toInt()
        assertTrue("add versionCode $code to NEWS", !NEWS[code].isNullOrEmpty())
    }
}
