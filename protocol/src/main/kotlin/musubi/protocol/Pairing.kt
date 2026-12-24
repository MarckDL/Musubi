package musubi.protocol

import com.google.polo.wire.protobuf.PoloProto.Configuration
import com.google.polo.wire.protobuf.PoloProto.Options
import com.google.polo.wire.protobuf.PoloProto.OuterMessage
import com.google.polo.wire.protobuf.PoloProto.PairingRequest
import com.google.polo.wire.protobuf.PoloProto.Secret
import com.google.protobuf.ByteString
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.security.MessageDigest
import java.security.interfaces.RSAPublicKey

class ProtocolException(message: String) : Exception(message)

// The hash is defined over unsigned big-endian integers: drop BigInteger's sign byte.
private fun BigInteger.unsigned() = toByteArray().let { if (it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it }

/** Secret for the code shown on the TV, or null if the code is mistyped. */
fun pairingSecret(client: RSAPublicKey, tv: RSAPublicKey, code: String): ByteArray? {
    if (code.length != 6 || code.any { it.digitToIntOrNull(16) == null }) return null
    val hash = MessageDigest.getInstance("SHA-256").run {
        update(client.modulus.unsigned())
        update(client.publicExponent.unsigned())
        update(tv.modulus.unsigned())
        update(tv.publicExponent.unsigned())
        update(code.substring(2).chunked(2).map { it.toInt(16).toByte() }.toByteArray())
        digest()
    }
    // The first two characters of the code are a checksum over the hash.
    return hash.takeIf { (it[0].toInt() and 0xFF) == code.substring(0, 2).toInt(16) }
}

/** Pairing handshake (port 6467). [start] makes the TV show a code, [finish] submits it. */
class Pairing(
    private val input: InputStream,
    private val output: OutputStream,
    private val clientKey: RSAPublicKey,
    private val tvKey: RSAPublicKey,
) {
    private val hexCode = Options.Encoding.newBuilder()
        .setType(Options.Encoding.EncodingType.ENCODING_TYPE_HEXADECIMAL)
        .setSymbolLength(6)

    fun start() {
        send {
            setPairingRequest(PairingRequest.newBuilder().setServiceName("atvremote").setClientName("Musubi"))
        }
        expect { it.hasPairingRequestAck() }
        send {
            setOptions(
                Options.newBuilder().setPreferredRole(Options.RoleType.ROLE_TYPE_INPUT).addInputEncodings(hexCode),
            )
        }
        expect { it.hasOptions() }
        send {
            setConfiguration(
                Configuration.newBuilder().setClientRole(Options.RoleType.ROLE_TYPE_INPUT).setEncoding(hexCode),
            )
        }
        expect { it.hasConfigurationAck() }
    }

    fun finish(code: String) {
        val secret = pairingSecret(clientKey, tvKey, code) ?: throw ProtocolException("El código no es válido")
        send { setSecret(Secret.newBuilder().setSecret(ByteString.copyFrom(secret))) }
        expect { it.hasSecretAck() }
    }

    private fun send(fill: OuterMessage.Builder.() -> Unit) {
        OuterMessage.newBuilder().setProtocolVersion(2).setStatus(OuterMessage.Status.STATUS_OK)
            .apply(fill).build().writeDelimitedTo(output)
        output.flush()
    }

    private fun expect(wanted: (OuterMessage) -> Boolean) {
        val reply = OuterMessage.parseDelimitedFrom(input) ?: throw ProtocolException("El TV cerró la conexión")
        if (reply.status != OuterMessage.Status.STATUS_OK) throw ProtocolException("El TV respondió ${reply.status}")
        if (!wanted(reply)) throw ProtocolException("Respuesta inesperada del TV")
    }
}
