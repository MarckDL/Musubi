package musubi.protocol

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

interface WsSocket {
    fun send(text: String): Boolean
    fun close()
}

sealed interface WsEvent {
    /** [fingerprint] identifies the certificate the other side showed. */
    data class Open(val fingerprint: String) : WsEvent
    data class Text(val text: String) : WsEvent
    data class Closed(val error: Throwable?) : WsEvent
}

fun interface WsTransport {
    /** [pin] is the only certificate accepted; null accepts any, for the first pairing. */
    fun open(url: String, pin: String?, on: (WsEvent) -> Unit): WsSocket
}

private fun fingerprint(certificate: X509Certificate) =
    MessageDigest.getInstance("SHA-256").digest(certificate.publicKey.encoded).joinToString("") { "%02x".format(it) }

class OkHttpTransport : WsTransport {
    private val base = OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).pingInterval(10, TimeUnit.SECONDS).build()

    override fun open(url: String, pin: String?, on: (WsEvent) -> Unit): WsSocket {
        var seen = ""
        // The TV's certificate is self-signed, so it is checked by pinning, as for Android TV.
        val trust = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) =
                throw CertificateException("No se usa como servidor")

            override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
                seen = fingerprint(chain[0])
                if (pin != null && seen != pin) throw CertificateException("El certificado no es el del televisor emparejado")
            }

            override fun getAcceptedIssuers() = emptyArray<X509Certificate>()
        }
        val context = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trust), null) }
        // The TV is addressed by IP and its certificate names nothing: the pin is the identity check.
        val client = base.newBuilder().sslSocketFactory(context.socketFactory, trust).hostnameVerifier { _, _ -> true }.build()
        val socket = client.newWebSocket(
            Request.Builder().url(url).build(),
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) = on(WsEvent.Open(seen))
                override fun onMessage(webSocket: WebSocket, text: String) = on(WsEvent.Text(text))
                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                    on(WsEvent.Closed(null))
                }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = on(WsEvent.Closed(t))
            },
        )
        return object : WsSocket {
            override fun send(text: String) = socket.send(text)
            override fun close() = socket.cancel()
        }
    }
}
