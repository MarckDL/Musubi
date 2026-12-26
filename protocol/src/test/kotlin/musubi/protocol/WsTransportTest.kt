package musubi.protocol

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import java.net.InetAddress
import java.security.cert.CertificateException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The real transport against a local server with a self-signed certificate, as the TV's. */
class WsTransportTest {
    private val certificate = HeldCertificate.Builder().commonName("tv").build()

    private fun open(server: MockWebServer, pin: String?): Pair<WsSocket, LinkedBlockingQueue<WsEvent>> {
        val events = LinkedBlockingQueue<WsEvent>()
        val socket = OkHttpTransport().open("wss://127.0.0.1:${server.port}/", pin) { events.add(it) }
        return socket to events
    }

    private fun LinkedBlockingQueue<WsEvent>.next() = poll(10, TimeUnit.SECONDS)!!

    @Test fun `accepts the pinned certificate and no other`() {
        val server = MockWebServer()
        server.useHttps(HandshakeCertificates.Builder().heldCertificate(certificate).build().sslSocketFactory())
        repeat(2) {
            server.enqueue(
                MockResponse.Builder().webSocketUpgrade(object : WebSocketListener() {
                    override fun onMessage(webSocket: WebSocket, text: String) {
                        webSocket.send("eco $text")
                    }
                }).build(),
            )
        }
        // By address, as the app does: a name with two of them would hide the first error behind the second.
        server.start(InetAddress.getByName("127.0.0.1"), 0)
        val (first, firstEvents) = open(server, null)
        val pin = (firstEvents.next() as WsEvent.Open).fingerprint
        first.send("hola")
        assertEquals(WsEvent.Text("eco hola"), firstEvents.next())
        first.close()

        val (again, againEvents) = open(server, pin)
        assertTrue(againEvents.next() is WsEvent.Open)
        again.close()

        val (_, refused) = open(server, "0".repeat(64))
        val error = (refused.next() as WsEvent.Closed).error
        assertTrue(generateSequence(error) { it.cause }.any { it is CertificateException })
        server.close()
    }
}
