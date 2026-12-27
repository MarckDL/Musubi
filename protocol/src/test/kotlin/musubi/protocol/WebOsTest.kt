@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package musubi.protocol

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode
import java.security.cert.CertificateException
import javax.net.ssl.SSLHandshakeException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A TV that answers each message; [accept] is what it does after showing its prompt. */
private class FakeTv(
    val accept: Boolean? = true,
    val rejectsSignature: Boolean = false,
    val pointerAddress: String = "wss://tv:3001/pointer",
    val failure: Throwable? = null,
    /** It no longer knows the key it gave, so it prompts again. */
    val forgot: Boolean = false,
) : WsTransport {
    val sent = mutableListOf<String>()
    val buttons = mutableListOf<String>()
    val pins = mutableListOf<String?>()
    private lateinit var main: (WsEvent) -> Unit

    private fun say(type: String, id: String, payload: String = "{}", error: String = "") =
        main(WsEvent.Text("""{"type":"$type","id":"$id","error":"$error","payload":$payload}"""))

    override fun open(url: String, pin: String?, on: (WsEvent) -> Unit): WsSocket {
        pins += pin
        val pointer = url.endsWith("/pointer")
        if (!pointer) main = on
        if (failure != null) on(WsEvent.Closed(failure)) else on(WsEvent.Open("finger"))
        return object : WsSocket {
            override fun send(text: String): Boolean {
                if (pointer) buttons += text else answer(JSONObject(text).also { sent += text })
                return true
            }
            override fun close() = Unit
        }
    }

    private fun answer(message: JSONObject) {
        val id = message.getString("id")
        if (message.getString("type") == "register") {
            val payload = message.getJSONObject("payload")
            when {
                rejectsSignature && payload.getJSONObject("manifest").has("signatures") -> say("error", id, error = "403")
                payload.has("client-key") && !forgot -> say("registered", id, """{"client-key":"${payload.getString("client-key")}"}""")
                else -> {
                    say("response", id, """{"pairingType":"PROMPT"}""")
                    if (accept == true) say("registered", id, """{"client-key":"secret"}""")
                    if (accept == false) say("error", id, error = "403 cancelled")
                }
            }
            return
        }
        when (id) {
            "reply" -> say("response", id, """{"socketPath":"$pointerAddress"}""")
            "volume" -> say("response", id, """{"volumeStatus":{"volume":7,"maxVolume":100,"muteStatus":true}}""")
            "apps" -> say("response", id, """{"launchPoints":[{"id":"netflix","title":"Netflix"}]}""")
            "software" -> say("response", id, """{"device_id":"02:00:00:00:00:02"}""")
            "inputs" -> say("error", id, error = "401 insufficient permissions")
            "network" -> say(
                "response", id,
                """{"wiredInfo":{"macAddress":"02:00:00:00:00:01"},"wifiInfo":{"macAddress":"no"}}""",
            )
        }
    }

    val downloads = mutableListOf<Pair<String, String>>()
    override fun download(url: String, pin: String): ByteArray {
        downloads += url to pin
        return byteArrayOf(1)
    }

    fun drop() = main(WsEvent.Closed(null))
}

class WebOsTest {
    private val log = mutableListOf<String>()
    private var saved: Pair<String, String>? = null

    private fun TestScope.controller(tv: FakeTv, key: String? = null, pin: String? = null) = WebOsController(
        backgroundScope,
        { WebOsTarget("tv", key ?: saved?.first, pin ?: saved?.second) },
        tv,
        { k, p -> saved = k to p },
        StandardTestDispatcher(testScheduler),
        log = { log += it },
        now = { testScheduler.currentTime },
    )

    @Test fun `pairs after the prompt and publishes what the TV lists`() = runTest {
        val tv = FakeTv()
        val controller = controller(tv)
        controller.start()
        runCurrent()
        assertEquals("secret" to "finger", saved)
        assertEquals(
            LinkState.Connected(
                true, Volume(7, 100, true), vendor = "LG", apps = listOf(TvEntry("netflix", "Netflix")),
                macs = listOf("02:00:00:00:00:01", "02:00:00:00:00:02"),
            ),
            controller.state.value,
        )
        // The second socket is held to the same certificate.
        assertEquals(listOf(null, "finger"), tv.pins)
    }

    @Test fun `reconnects with the saved key and without a prompt`() = runTest {
        val tv = FakeTv(accept = null)
        val controller = controller(tv, key = "secret", pin = "finger")
        controller.start()
        runCurrent()
        assertTrue(controller.state.value is LinkState.Connected)
        tv.drop()
        runCurrent()
        assertEquals(LinkState.Waiting(Failure.CONNECTION_LOST), controller.state.value)
        advanceTimeBy(1_001)
        assertTrue(controller.state.value is LinkState.Connected)
        assertFalse(log.any { "aviso" in it })
    }

    @Test fun `tries without signature when the TV rejects the signed manifest`() = runTest {
        val controller = controller(FakeTv(rejectsSignature = true))
        controller.start()
        runCurrent()
        assertTrue(controller.state.value is LinkState.Connected)
    }

    @Test fun `a refused or ignored prompt fails once, without asking again`() = runTest {
        for (accept in listOf(false, null)) {
            val tv = FakeTv(accept)
            val controller = controller(tv)
            controller.start()
            runCurrent()
            if (accept == null) assertEquals(LinkState.Prompting, controller.state.value)
            advanceTimeBy(120_000)
            assertEquals(LinkState.Failed(Failure.NOT_PAIRED), controller.state.value)
            assertEquals(1, tv.sent.count { "register" in it })
        }
        assertNull(saved)
    }

    @Test fun `a TV that forgot the key prompts once and hands out a new one`() = runTest {
        val accepted = controller(FakeTv(forgot = true), key = "old", pin = "finger")
        accepted.start()
        runCurrent()
        assertEquals("secret", saved?.first)

        val tv = FakeTv(accept = null, forgot = true)
        val ignored = controller(tv, key = "old", pin = "finger")
        ignored.start()
        advanceTimeBy(300_000)
        assertEquals(LinkState.Failed(Failure.NOT_PAIRED), ignored.state.value)
        assertEquals(1, tv.sent.count { "register" in it })
    }

    @Test fun `keys go to the buttons socket and power asks the TV to turn off`() = runTest {
        val tv = FakeTv()
        val controller = controller(tv)
        controller.start()
        runCurrent()
        controller.sendKey(RemoteKeyCode.KEYCODE_DPAD_UP)
        controller.sendKey(RemoteKeyCode.KEYCODE_5)
        controller.sendKey(RemoteKeyCode.KEYCODE_DPAD_CENTER, RemoteDirection.START_LONG)
        controller.sendKey(RemoteKeyCode.KEYCODE_DPAD_CENTER, RemoteDirection.END_LONG)
        controller.sendKey(RemoteKeyCode.KEYCODE_POWER)
        controller.launchApp("input:HDMI_1")
        controller.editText("hola")
        controller.editText("hol")
        runCurrent()
        assertTrue(tv.sent.any { "deleteCharacters" in it })
        assertEquals(listOf("UP", "5", "ENTER").map { "type:button\nname:$it\n\n" }, tv.buttons)
        assertTrue(tv.sent.any { "turnOff" in it })
        assertTrue(tv.sent.any { "switchInput" in it && "HDMI_1" in it })
        assertTrue(tv.sent.any { "insertText" in it && "hola" in it })
        assertFalse(log.any { "secret" in it || "hola" in it })
    }

    @Test fun `another certificate is another TV, and an unencrypted buttons socket is refused`() = runTest {
        val other = controller(FakeTv(failure = SSLHandshakeException("x").apply { initCause(CertificateException()) }))
        other.start()
        runCurrent()
        assertEquals(LinkState.Failed(Failure.WRONG_TV), other.state.value)

        val plain = FakeTv(pointerAddress = "ws://tv:3000/pointer")
        val controller = controller(plain)
        controller.start()
        runCurrent()
        assertEquals(LinkState.Waiting(Failure.PROTOCOL), controller.state.value)
    }

    @Test fun `an app picture is asked to the paired TV, encrypted, whatever host the TV names`() = runTest {
        val tv = FakeTv()
        val controller = controller(tv, key = "secret", pin = "finger")
        val app = TvEntry("x", "X", icon = "http://elsewhere:3000/resources/a%20b/icon.png")
        assertEquals(1, controller.icon(app)?.size)
        assertEquals(listOf("https://tv:3001/resources/a%20b/icon.png" to "finger"), tv.downloads)
        assertNull(controller.icon(TvEntry("y", "Y")))
        assertNull(controller(tv, key = "secret").icon(app))
    }

    @Test fun `a magic packet is six FF bytes and the address sixteen times`() {
        val packet = magicPacket("02:00:00:0a:0B:ff")!!
        assertEquals(102, packet.size)
        assertEquals(List(6) { -1 }, packet.take(6).map { it.toInt() })
        val address = listOf(2, 0, 0, 10, 11, -1)
        assertEquals(address, packet.slice(6..11).map { it.toInt() })
        assertEquals(address, packet.slice(96..101).map { it.toInt() })
        assertNull(magicPacket("no"))
        assertNull(magicPacket("02:00:00:00:00"))
    }

    @Test fun `builds registration and requests`() {
        val first = JSONObject(registerMessage(null, signed = true))
        assertEquals("register", first.getString("type"))
        assertFalse(first.getJSONObject("payload").has("client-key"))
        val again = JSONObject(registerMessage("a\"b", signed = false)).getJSONObject("payload")
        assertEquals("a\"b", again.getString("client-key"))
        assertFalse(again.getJSONObject("manifest").has("signatures"))
        assertEquals("ssap://system/turnOff", JSONObject(requestMessage("1", "system/turnOff")).getString("uri"))
        assertNull(buttonFor(RemoteKeyCode.KEYCODE_SEARCH))
        assertEquals("0", buttonFor(RemoteKeyCode.KEYCODE_0))
    }
}
