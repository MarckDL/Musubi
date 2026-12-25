@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package musubi.protocol

import com.google.protobuf.InvalidProtocolBufferException
import com.google.protobuf.MessageLite
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import remote.Remotemessage.RemoteAppLinkLaunchRequest
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode
import remote.Remotemessage.RemoteMessage
import remote.Remotemessage.RemoteSetVolumeLevel
import remote.Remotemessage.RemoteStart
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.SequenceInputStream
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.security.cert.CertificateException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLProtocolException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun message(fill: RemoteMessage.Builder.() -> Unit) = RemoteMessage.newBuilder().apply(fill).build()
private val started = message { setRemoteStart(RemoteStart.newBuilder().setStarted(true)) }
private val volume = message {
    setRemoteSetVolumeLevel(RemoteSetVolumeLevel.newBuilder().setVolumeLevel(8).setVolumeMax(100).setVolumeMuted(true))
}

private fun bytes(vararg messages: MessageLite) =
    ByteArrayOutputStream().also { out -> messages.forEach { it.writeDelimitedTo(out) } }.toByteArray()

/** A connection that delivers [messages], then runs [atEnd] and reports the peer closed it. */
private class FakeLink(vararg messages: MessageLite, atEnd: () -> Unit = {}) {
    var closed = false
    val sent = ByteArrayOutputStream()
    private val end = object : InputStream() {
        override fun read(): Int {
            atEnd()
            return -1
        }
    }
    val link = Link(SequenceInputStream(ByteArrayInputStream(bytes(*messages)), end), sent) { closed = true }
}

class ControllerTest {
    private fun TestScope.controller(open: () -> Link) =
        RemoteController(backgroundScope, open, StandardTestDispatcher(testScheduler))

    @Test fun `publishes power and volume while connected`() = runTest {
        var seen: LinkState? = null
        lateinit var controller: RemoteController
        controller = controller { FakeLink(started, volume) { seen = controller.state.value }.link }
        controller.start()
        runCurrent()
        assertEquals(LinkState.Connected(true, Volume(8, 100, true)), seen)
    }

    @Test fun `reconnects after a drop and closes the old link`() = runTest {
        val links = mutableListOf<FakeLink>()
        val controller = controller { FakeLink(started).also(links::add).link }
        controller.start()
        runCurrent()
        assertEquals(LinkState.Waiting(Failure.CONNECTION_LOST), controller.state.value)
        assertTrue(links[0].closed)
        advanceTimeBy(1_001)
        assertEquals(2, links.size)
        // A successful connection resets the backoff.
        advanceTimeBy(1_001)
        assertEquals(3, links.size)
    }

    @Test fun `backs off up to 30 seconds while the TV is unreachable`() = runTest {
        val attempts = mutableListOf<Long>()
        val controller = controller {
            attempts += testScheduler.currentTime
            throw ConnectException("refused")
        }
        controller.start()
        advanceTimeBy(91_001)
        assertEquals(listOf(0L, 1_000, 3_000, 7_000, 15_000, 31_000, 61_000, 91_000), attempts)
        assertEquals(LinkState.Waiting(Failure.UNREACHABLE), controller.state.value)
    }

    @Test fun `does not retry when the certificate is not the paired one`() = runTest {
        var attempts = 0
        val controller = controller {
            attempts++
            throw SSLHandshakeException("x").apply { initCause(CertificateException("otro")) }
        }
        controller.start()
        advanceTimeBy(60_000)
        assertEquals(1, attempts)
        assertEquals(LinkState.Failed(Failure.WRONG_TV), controller.state.value)
    }

    @Test fun `does not retry when automatic reconnection is off`() = runTest {
        var attempts = 0
        val controller = RemoteController(
            backgroundScope,
            {
                attempts++
                throw ConnectException("refused")
            },
            StandardTestDispatcher(testScheduler),
            retries = { false },
        )
        controller.start()
        advanceTimeBy(60_000)
        assertEquals(1, attempts)
        assertEquals(LinkState.Failed(Failure.UNREACHABLE), controller.state.value)
    }

    @Test fun `stop cancels the pending retry`() = runTest {
        var attempts = 0
        val controller = controller {
            attempts++
            throw ConnectException("refused")
        }
        controller.start()
        runCurrent()
        controller.stop()
        advanceTimeBy(60_000)
        assertEquals(1, attempts)
        assertEquals(LinkState.Stopped, controller.state.value)
    }

    @Test fun `sends keys and app links over the live connection`() = runTest {
        lateinit var controller: RemoteController
        var queued = false
        val fake = FakeLink(started) {
            controller.sendKey(RemoteKeyCode.KEYCODE_DPAD_UP, RemoteDirection.START_LONG)
            controller.launchApp("netflix://")
            queued = true
            testScheduler.runCurrent()
        }
        controller = controller { fake.link }
        controller.start()
        runCurrent()
        assertTrue(queued)
        val input = ByteArrayInputStream(fake.sent.toByteArray())
        val sent = generateSequence { RemoteMessage.parseDelimitedFrom(input) }.toList()
        assertEquals(RemoteDirection.START_LONG, sent[0].remoteKeyInject.direction)
        assertEquals(
            RemoteAppLinkLaunchRequest.newBuilder().setAppLink("netflix://").build(),
            sent[1].remoteAppLinkLaunchRequest,
        )
    }

    // Protobuf wraps the socket error it hits while reading; this is what the real TV produces.
    @Test fun `recognises a forgotten pairing wrapped by protobuf`() {
        val alert = SSLHandshakeException("(certificate_unknown) Received fatal alert: certificate_unknown")
        assertEquals(Failure.NOT_PAIRED, classify(InvalidProtocolBufferException(IOException(alert.message, alert))))
    }

    @Test fun `classifies connection errors`() {
        assertEquals(Failure.UNREACHABLE, classify(SocketTimeoutException("connect timed out")))
        assertEquals(Failure.UNREACHABLE, classify(ConnectException()))
        assertEquals(Failure.CONNECTION_LOST, classify(EOFException()))
        assertEquals(Failure.NOT_PAIRED, classify(SSLProtocolException("Received fatal alert: bad_certificate")))
        assertEquals(Failure.NOT_PAIRED, classify(SSLHandshakeException("SSLV3_ALERT_CERTIFICATE_UNKNOWN")))
        assertEquals(Failure.CONNECTION_LOST, classify(SSLProtocolException("Connection reset")))
        assertEquals(Failure.PROTOCOL, classify(ProtocolException("x")))
    }
}
