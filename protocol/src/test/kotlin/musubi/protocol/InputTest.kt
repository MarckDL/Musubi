package musubi.protocol

import com.google.protobuf.MessageLite
import remote.Remotemessage.RemoteAppInfo
import remote.Remotemessage.RemoteConfigure
import remote.Remotemessage.RemoteDeviceInfo
import remote.Remotemessage.RemoteImeBatchEdit
import remote.Remotemessage.RemoteImeKeyInject
import remote.Remotemessage.RemoteImeShowRequest
import remote.Remotemessage.RemoteKeyCode
import remote.Remotemessage.RemoteMessage
import remote.Remotemessage.RemoteTextFieldStatus
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals

private fun msg(fill: RemoteMessage.Builder.() -> Unit) = RemoteMessage.newBuilder().apply(fill).build()

private fun session(out: ByteArrayOutputStream, vararg incoming: MessageLite): RemoteSession {
    val bytes = ByteArrayOutputStream().also { o -> incoming.forEach { it.writeDelimitedTo(o) } }.toByteArray()
    val session = RemoteSession(ByteArrayInputStream(bytes), out)
    repeat(incoming.size) { session.handleNext() }
    return session
}

private fun sent(out: ByteArrayOutputStream): List<RemoteMessage> {
    val input = ByteArrayInputStream(out.toByteArray())
    return generateSequence { RemoteMessage.parseDelimitedFrom(input) }.toList()
}

private val focus = msg {
    setRemoteImeKeyInject(
        RemoteImeKeyInject.newBuilder()
            .setAppInfo(RemoteAppInfo.newBuilder().setCounter(3).setAppPackage("com.netflix.ninja"))
            .setTextFieldStatus(RemoteTextFieldStatus.newBuilder().setCounterField(5)),
    )
}

class TextTest {
    @Test fun `asks for the IME and voice features`() {
        val out = ByteArrayOutputStream()
        session(out, msg { setRemoteConfigure(RemoteConfigure.newBuilder().setCode1(639)) })
        assertEquals(1 or 2 or 4 or 8 or 32 or 64 or 512, sent(out).single().remoteConfigure.code1)
    }

    @Test fun `keeps the maker the TV reports`() {
        val info = RemoteDeviceInfo.newBuilder().setVendor("Hisense")
        val configure = msg { setRemoteConfigure(RemoteConfigure.newBuilder().setDeviceInfo(info)) }
        assertEquals("Hisense", session(ByteArrayOutputStream(), configure).tvVendor)
    }

    @Test fun `reports the app on screen`() =
        assertEquals("com.netflix.ninja", session(ByteArrayOutputStream(), focus).currentApp)

    @Test fun `echoes the TV's counters and puts the cursor after the text`() {
        val out = ByteArrayOutputStream()
        session(out, focus).sendText("año 😀")
        val edit = sent(out).single().remoteImeBatchEdit
        assertEquals(3, edit.imeCounter)
        assertEquals(5, edit.fieldCounter)
        val field = edit.getEditInfo(0).textFieldStatus
        assertEquals("año 😀", field.value)
        assertEquals("año 😀".length, field.start)
        assertEquals("año 😀".length, field.end)
        assertEquals(1, edit.getEditInfo(0).insert)
    }

    @Test fun `takes counters from a show request and only falls back to batch edit`() {
        val out = ByteArrayOutputStream()
        val show = msg {
            setRemoteImeShowRequest(
                RemoteImeShowRequest.newBuilder()
                    .setRemoteTextFieldStatus(RemoteTextFieldStatus.newBuilder().setCounterField(9)),
            )
        }
        val batch = msg { setRemoteImeBatchEdit(RemoteImeBatchEdit.newBuilder().setImeCounter(2).setFieldCounter(1)) }
        session(out, show, batch).sendText("a")
        val edit = sent(out).single().remoteImeBatchEdit
        assertEquals(2, edit.imeCounter)
        assertEquals(9, edit.fieldCounter)
    }

    @Test fun `sends nothing for empty text`() {
        val out = ByteArrayOutputStream()
        session(out).sendText("")
        assertEquals(0, out.size())
    }
}

class TouchpadTest {
    private val pad = Touchpad(step = 10f)

    @Test fun `one key per step along the dominant axis`() {
        assertEquals(null, pad.drag(6f, 1f))
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_RIGHT, pad.drag(6f, 1f))
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_LEFT, pad.drag(-12f, 0f))
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_DOWN, pad.drag(2f, 11f))
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_UP, pad.drag(0f, -11f))
    }

    @Test fun `a huge jump does not queue extra keys`() {
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_RIGHT, pad.drag(500f, 0f))
        assertEquals(null, pad.drag(1f, 0f))
    }

    @Test fun `lifting the finger forgets the leftover`() {
        pad.drag(9f, 0f)
        pad.reset()
        assertEquals(null, pad.drag(2f, 0f))
    }
}
