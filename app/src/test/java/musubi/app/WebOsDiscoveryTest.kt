package musubi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebOsDiscoveryTest {
    private fun answer(vararg headers: String) =
        (listOf("HTTP/1.1 200 OK", "ST: $WEBOS_SERVICE") + headers).joinToString("\r\n", postfix = "\r\n\r\n")

    @Test fun `reads the name and the id of an LG TV`() = assertEquals(
        Found("LG cuarto", "10.0.0.5", TvKind.WEBOS, "abc-1"),
        parseWebOs(answer("USN: uuid:abc-1::$WEBOS_SERVICE", "DLNADeviceName.lge.com: LG%20cuarto"), "10.0.0.5"),
    )

    @Test fun `names it by address when it gives no name, and ignores other devices`() {
        assertEquals("LG (10.0.0.5)", parseWebOs(answer(), "10.0.0.5")!!.name)
        assertNull(parseWebOs("HTTP/1.1 200 OK\r\nST: upnp:rootdevice\r\n\r\n", "10.0.0.6"))
    }
}
