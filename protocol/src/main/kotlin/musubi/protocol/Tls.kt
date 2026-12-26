package musubi.protocol

import java.net.InetSocketAddress
import java.net.Socket
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

const val PAIRING_PORT = 6467
const val REMOTE_PORT = 6466

/**
 * TLS with our client certificate. The TV's certificate is self-signed, so it is checked
 * by pinning: [pinned] is the one seen while pairing. Null only during pairing, where the
 * on-screen code authenticates both keys.
 */
fun connectTls(host: String, port: Int, keys: Array<KeyManager>, pinned: X509Certificate?): SSLSocket {
    val trust = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) =
            throw CertificateException("No se usa como servidor")

        override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
            if (pinned != null && !chain[0].publicKey.encoded.contentEquals(pinned.publicKey.encoded)) {
                throw CertificateException("El certificado no es el del televisor emparejado")
            }
        }

        override fun getAcceptedIssuers() = emptyArray<X509Certificate>()
    }
    val context = SSLContext.getInstance("TLS").apply { init(keys, arrayOf(trust), null) }
    val plain = Socket().apply {
        // Key presses are tiny: without this each can wait for the previous one to be acknowledged.
        tcpNoDelay = true
        connect(InetSocketAddress(host, port), 5_000)
    }
    return try {
        (context.socketFactory.createSocket(plain, host, port, true) as SSLSocket).apply {
            // The TV pings every 5 s; 16 s of silence means the link is gone.
            soTimeout = 16_000
            startHandshake()
        }
    } catch (e: Exception) {
        plain.close()
        throw e
    }
}
