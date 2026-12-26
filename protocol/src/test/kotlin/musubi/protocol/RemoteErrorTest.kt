package musubi.protocol

import remote.Remotemessage.RemoteError
import remote.Remotemessage.RemoteMessage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals

class RemoteErrorTest {
    // The TV answers this way to an app link it cannot open; the connection is still good.
    @Test fun `an error reply does not end the session`() {
        val error = RemoteMessage.newBuilder().setRemoteError(RemoteError.newBuilder().setValue(true)).build()
        val incoming = ByteArrayOutputStream().also { error.writeDelimitedTo(it) }.toByteArray()
        val out = ByteArrayOutputStream()

        val message = RemoteSession(ByteArrayInputStream(incoming), out).handleNext()

        assertEquals(true, message.remoteError.value)
        assertEquals(0, out.size())
    }
}
