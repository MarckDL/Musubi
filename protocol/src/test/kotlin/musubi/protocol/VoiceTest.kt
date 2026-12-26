package musubi.protocol

import remote.Remotemessage.RemoteMessage
import remote.Remotemessage.RemoteVoiceBegin
import remote.Remotemessage.RemoteVoicePayload
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals

class VoiceTest {
    private fun sent(out: ByteArrayOutputStream): List<RemoteMessage> {
        val input = ByteArrayInputStream(out.toByteArray())
        return generateSequence { RemoteMessage.parseDelimitedFrom(input) }.toList()
    }

    @Test fun `counts the TV reporting that the speaker finished`() {
        val heard = RemoteMessage.newBuilder()
            .setRemoteVoicePayload(RemoteVoicePayload.newBuilder().setSessionId(7)).build()
        val incoming = ByteArrayOutputStream().also { heard.writeDelimitedTo(it) }.toByteArray()
        val session = RemoteSession(ByteArrayInputStream(incoming), ByteArrayOutputStream())

        session.handleNext()

        assertEquals(1, session.voiceHeard)
    }

    @Test fun `answers the TV voice session and sends audio under its id`() {
        val begin = RemoteMessage.newBuilder()
            .setRemoteVoiceBegin(RemoteVoiceBegin.newBuilder().setSessionId(7)).build()
        val incoming = ByteArrayOutputStream().also { begin.writeDelimitedTo(it) }.toByteArray()
        val out = ByteArrayOutputStream()
        val session = RemoteSession(ByteArrayInputStream(incoming), out)
        assertEquals(0, session.voiceBegins)

        session.handleNext()
        session.sendVoice(byteArrayOf(1, 2, 3))
        session.endVoice()
        // Nothing left to send to: the session is over.
        session.sendVoice(byteArrayOf(4))
        session.endVoice()

        assertEquals(1, session.voiceBegins)
        val (answer, audio, end) = sent(out)
        assertEquals(3, sent(out).size)
        assertEquals(7, answer.remoteVoiceBegin.sessionId)
        assertEquals(7, audio.remoteVoicePayload.sessionId)
        assertEquals(listOf<Byte>(1, 2, 3), audio.remoteVoicePayload.samples.toByteArray().toList())
        assertEquals(7, end.remoteVoiceEnd.sessionId)
    }
}
