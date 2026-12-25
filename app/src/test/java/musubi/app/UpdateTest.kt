package musubi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {
    @Test fun `compares versions number by number`() {
        assertTrue(isNewer("0.10", "0.9"))
        assertTrue(isNewer("v1.0", "0.9"))
        assertTrue(isNewer("0.2.1", "0.2"))
        assertFalse(isNewer("0.2", "0.2"))
        assertFalse(isNewer("0.2", "0.2.0"))
        assertFalse(isNewer("0.1", "0.2"))
    }

    @Test fun `offers only a newer version that was not put off`() {
        val found = Release("0.5", "url")
        assertEquals(found, offer(found, current = "0.4", putOff = null))
        assertEquals(found, offer(found, current = "0.4", putOff = "0.4.1"))
        assertNull(offer(found, current = "0.4", putOff = "0.5"))
        assertNull(offer(found, current = "0.5", putOff = null))
        assertNull(offer(null, current = "0.4", putOff = null))
    }

    private fun release(url: String) =
        """{"tag_name":"v0.3","assets":[{"browser_download_url":"https://github.com/x/notes.txt"},
            {"browser_download_url":"$url"}]}"""

    @Test fun `takes the version and the apk of a release`() {
        val found = parseRelease(release("https://github.com/MarckDL/Musubi/releases/download/v0.3/Musubi.apk"))!!
        assertEquals("0.3", found.version)
        assertTrue(found.apkUrl.endsWith("Musubi.apk"))
    }

    @Test fun `keeps the notes of a release, or none`() {
        val apk = """"assets":[{"browser_download_url":"https://github.com/x/Musubi.apk"}]"""
        assertEquals("- Algo nuevo", parseRelease("""{"tag_name":"v0.3","body":"- Algo nuevo\r\n",$apk}""")!!.notes)
        assertEquals("", parseRelease("""{"tag_name":"v0.3","body":null,$apk}""")!!.notes)
        assertEquals("", parseRelease("""{"tag_name":"v0.3",$apk}""")!!.notes)
    }

    @Test fun `ignores an apk hosted anywhere else`() {
        assertNull(parseRelease(release("https://example.com/Musubi.apk")))
        assertNull(parseRelease("""{"tag_name":"v0.3","assets":[]}"""))
    }
}
