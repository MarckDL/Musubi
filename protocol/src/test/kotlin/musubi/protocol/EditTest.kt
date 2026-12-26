@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package musubi.protocol

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import remote.Remotemessage.RemoteAppInfo
import remote.Remotemessage.RemoteImeKeyInject
import remote.Remotemessage.RemoteImeShowRequest
import remote.Remotemessage.RemoteKeyCode
import remote.Remotemessage.RemoteMessage
import remote.Remotemessage.RemoteStart
import remote.Remotemessage.RemoteTextFieldStatus
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.SequenceInputStream
import kotlin.test.Test
import kotlin.test.assertEquals

private fun msg(fill: RemoteMessage.Builder.() -> Unit) = RemoteMessage.newBuilder().apply(fill).build()

private fun focus(counter: Int, value: String) = msg {
    setRemoteImeKeyInject(
        RemoteImeKeyInject.newBuilder().setAppInfo(RemoteAppInfo.newBuilder().setCounter(1))
            .setTextFieldStatus(RemoteTextFieldStatus.newBuilder().setCounterField(counter).setValue(value)),
    )
}

private fun bytes(vararg messages: RemoteMessage) =
    ByteArrayOutputStream().also { out -> messages.forEach { it.writeDelimitedTo(out) } }.toByteArray()

class EditTest {
    @Test fun `deletes what changed from the end and inserts the rest`() {
        assertEquals(TextEdit(0, "hola", " mundo"), textEdit("hola", "hola mundo"))
        assertEquals(TextEdit(3, "h", "ielo"), textEdit("hola", "hielo"))
        assertEquals(TextEdit(4, "", ""), textEdit("hola", ""))
        assertEquals(TextEdit(0, "hola", ""), textEdit("hola", "hola"))
        // One emoji is two chars but a single delete, and is never split.
        assertEquals(TextEdit(1, "a", "😂"), textEdit("a😀", "a😂"))
    }

    @Test fun `tracks the text of the focused field`() {
        val show = msg {
            setRemoteImeShowRequest(
                RemoteImeShowRequest.newBuilder()
                    .setRemoteTextFieldStatus(RemoteTextFieldStatus.newBuilder().setCounterField(9).setValue("hola año")),
            )
        }
        val session = RemoteSession(ByteArrayInputStream(bytes(focus(5, "hola"), show, focus(0, ""))), ByteArrayOutputStream())
        assertEquals(null, session.fieldText)
        session.handleNext()
        assertEquals("hola", session.fieldText)
        session.handleNext()
        assertEquals("hola año", session.fieldText)
        session.handleNext()
        assertEquals(null, session.fieldText)
    }

    @Test fun `text becomes the keys of a keyboard, without accents`() {
        assertEquals(
            listOf(
                RemoteKeyCode.KEYCODE_N, RemoteKeyCode.KEYCODE_I, RemoteKeyCode.KEYCODE_N, RemoteKeyCode.KEYCODE_O,
                RemoteKeyCode.KEYCODE_SPACE, RemoteKeyCode.KEYCODE_2,
            ),
            keysFor("Niño 2¿"),
        )
    }

    @Test fun `typing letter by letter presses keys, as a keyboard would, when the TV reports no field`() = runTest {
        val sent = ByteArrayOutputStream()
        lateinit var controller: RemoteController
        val end = object : InputStream() {
            override fun read(): Int {
                for (text in listOf("a", "ab", "a")) {
                    controller.editText(text)
                    testScheduler.advanceTimeBy(5_000)
                }
                return -1
            }
        }
        val start = msg { setRemoteStart(RemoteStart.newBuilder().setStarted(true)) }
        val incoming = SequenceInputStream(ByteArrayInputStream(bytes(start)), end)
        controller = RemoteController(backgroundScope, { Link(incoming, sent) {} }, StandardTestDispatcher(testScheduler))
        controller.start()
        runCurrent()

        val input = ByteArrayInputStream(sent.toByteArray())
        val messages = generateSequence { RemoteMessage.parseDelimitedFrom(input) }.toList()
        assertEquals(
            listOf(RemoteKeyCode.KEYCODE_A, RemoteKeyCode.KEYCODE_B, RemoteKeyCode.KEYCODE_DEL),
            messages.map { it.remoteKeyInject.keyCode },
        )
    }

    @Test fun `edits the TV field with deletes followed by the new text`() = runTest {
        val sent = ByteArrayOutputStream()
        lateinit var controller: RemoteController
        val end = object : InputStream() {
            override fun read(): Int {
                controller.editText("hos")
                testScheduler.advanceTimeBy(5_000)
                return -1
            }
        }
        val start = msg { setRemoteStart(RemoteStart.newBuilder().setStarted(true)) }
        val incoming = SequenceInputStream(ByteArrayInputStream(bytes(focus(5, "hola"), start)), end)
        controller = RemoteController(backgroundScope, { Link(incoming, sent) {} }, StandardTestDispatcher(testScheduler))
        controller.start()
        runCurrent()

        val input = ByteArrayInputStream(sent.toByteArray())
        val messages = generateSequence { RemoteMessage.parseDelimitedFrom(input) }.toList()
        assertEquals(List(2) { RemoteKeyCode.KEYCODE_DEL }, messages.take(2).map { it.remoteKeyInject.keyCode })
        assertEquals("s", messages[2].remoteImeBatchEdit.getEditInfo(0).textFieldStatus.value)
    }
}
