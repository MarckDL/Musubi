@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package musubi.protocol

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode
import remote.Remotemessage.RemoteMessage
import remote.Remotemessage.RemoteStart
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.SequenceInputStream
import kotlin.test.Test
import kotlin.test.assertEquals

class StaleKeyTest {
    @Test fun `a press that waited too long is dropped, a release never`() = runTest {
        var now = 0L
        val sent = ByteArrayOutputStream()
        lateinit var controller: RemoteController
        val end = object : InputStream() {
            override fun read(): Int {
                // Queued while the writer could not keep up.
                controller.sendKey(RemoteKeyCode.KEYCODE_DPAD_DOWN)
                controller.sendKey(RemoteKeyCode.KEYCODE_DPAD_CENTER, RemoteDirection.END_LONG)
                now = 1_000
                controller.sendKey(RemoteKeyCode.KEYCODE_DPAD_UP)
                testScheduler.runCurrent()
                controller.stop()
                return -1
            }
        }
        val start = RemoteMessage.newBuilder().setRemoteStart(RemoteStart.newBuilder().setStarted(true)).build()
        val bytes = ByteArrayOutputStream().also { start.writeDelimitedTo(it) }.toByteArray()
        val incoming = SequenceInputStream(ByteArrayInputStream(bytes), end)
        controller = RemoteController(backgroundScope, { Link(incoming, sent) {} }, StandardTestDispatcher(testScheduler), now = { now })

        controller.start()
        testScheduler.runCurrent()

        val input = ByteArrayInputStream(sent.toByteArray())
        val keys = generateSequence { RemoteMessage.parseDelimitedFrom(input) }.map { it.remoteKeyInject.keyCode }.toList()
        assertEquals(listOf(RemoteKeyCode.KEYCODE_DPAD_CENTER, RemoteKeyCode.KEYCODE_DPAD_UP), keys)
    }
}
