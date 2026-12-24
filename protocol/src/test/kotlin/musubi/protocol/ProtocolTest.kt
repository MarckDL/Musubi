package musubi.protocol

import com.google.polo.wire.protobuf.PoloProto.ConfigurationAck
import com.google.polo.wire.protobuf.PoloProto.Options
import com.google.polo.wire.protobuf.PoloProto.OuterMessage
import com.google.polo.wire.protobuf.PoloProto.PairingRequestAck
import com.google.polo.wire.protobuf.PoloProto.SecretAck
import com.google.protobuf.ByteString
import remote.Remotemessage.RemoteConfigure
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode
import remote.Remotemessage.RemoteMessage
import remote.Remotemessage.RemotePingRequest
import remote.Remotemessage.RemoteSetActive
import remote.Remotemessage.RemoteStart
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.math.BigInteger
import java.security.interfaces.RSAPublicKey
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

private fun rsa(modulus: BigInteger) = object : RSAPublicKey {
    override fun getModulus() = modulus
    override fun getPublicExponent() = BigInteger.valueOf(65537)
    override fun getAlgorithm() = "RSA"
    override fun getFormat(): String? = null
    override fun getEncoded(): ByteArray? = null
}

// Vector computed independently with the Python reference algorithm.
private val client = rsa(BigInteger.valueOf(0x80).shiftLeft(2040).or(BigInteger.valueOf(12345)))
private val tv = rsa(BigInteger.valueOf(0xC1).shiftLeft(2040).or(BigInteger.valueOf(999)))
private const val CODE = "E0BEEF"
private const val SECRET = "e05bfc733cb153b5bc06a3901d477011f051311f8dad0cbb25f250f0162f5966"

private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

private fun polo(fill: OuterMessage.Builder.() -> Unit) = OuterMessage.newBuilder()
    .setProtocolVersion(2).setStatus(OuterMessage.Status.STATUS_OK).apply(fill).build()

private fun stream(vararg messages: com.google.protobuf.MessageLite) = ByteArrayInputStream(
    ByteArrayOutputStream().also { out -> messages.forEach { it.writeDelimitedTo(out) } }.toByteArray(),
)

private fun <T> read(out: ByteArrayOutputStream, parse: (ByteArrayInputStream) -> T?): List<T> {
    val input = ByteArrayInputStream(out.toByteArray())
    return generateSequence { parse(input) }.toList()
}

class PairingSecretTest {
    @Test fun `matches the reference vector`() =
        assertEquals(SECRET, hex(pairingSecret(client, tv, CODE)!!))

    @Test fun `accepts lowercase code`() =
        assertEquals(SECRET, hex(pairingSecret(client, tv, CODE.lowercase())!!))

    @Test fun `rejects a mistyped or malformed code`() {
        assertNull(pairingSecret(client, tv, "E1BEEF"))
        assertNull(pairingSecret(client, tv, "E0BEE"))
        assertNull(pairingSecret(client, tv, "E0BEEZ"))
    }
}

class PairingTest {
    private val replies = arrayOf(
        polo { setPairingRequestAck(PairingRequestAck.getDefaultInstance()) },
        polo { setOptions(Options.getDefaultInstance()) },
        polo { setConfigurationAck(ConfigurationAck.getDefaultInstance()) },
    )

    @Test fun `runs the handshake and sends the secret`() {
        val out = ByteArrayOutputStream()
        val ack = polo { setSecretAck(SecretAck.newBuilder().setSecret(ByteString.EMPTY)) }
        val pairing = Pairing(stream(*replies, ack), out, client, tv)
        pairing.start()
        pairing.finish(CODE)

        val sent = read(out) { OuterMessage.parseDelimitedFrom(it) }
        assertEquals(4, sent.size)
        assertEquals("atvremote", sent[0].pairingRequest.serviceName)
        assertEquals(6, sent[1].options.getInputEncodings(0).symbolLength)
        assertEquals(Options.RoleType.ROLE_TYPE_INPUT, sent[2].configuration.clientRole)
        assertEquals(SECRET, hex(sent[3].secret.secret.toByteArray()))
    }

    @Test fun `fails when the TV reports an error status`() {
        val bad = OuterMessage.newBuilder().setProtocolVersion(2)
            .setStatus(OuterMessage.Status.STATUS_BAD_CONFIGURATION).build()
        assertFailsWith<ProtocolException> { Pairing(stream(bad), ByteArrayOutputStream(), client, tv).start() }
    }

    @Test fun `does not send anything for a mistyped code`() {
        val out = ByteArrayOutputStream()
        val pairing = Pairing(stream(*replies), out, client, tv)
        pairing.start()
        val before = out.size()
        assertFailsWith<ProtocolException> { pairing.finish("E1BEEF") }
        assertContentEquals(intArrayOf(before), intArrayOf(out.size()))
    }
}

class RemoteSessionTest {
    private fun msg(fill: RemoteMessage.Builder.() -> Unit) = RemoteMessage.newBuilder().apply(fill).build()

    @Test fun `answers configure, set active and ping until the TV starts`() {
        val out = ByteArrayOutputStream()
        val session = RemoteSession(
            stream(
                msg { setRemoteConfigure(RemoteConfigure.newBuilder().setCode1(1 or 2 or 64)) },
                msg { setRemoteSetActive(RemoteSetActive.getDefaultInstance()) },
                msg { setRemotePingRequest(RemotePingRequest.newBuilder().setVal1(7)) },
                msg { setRemoteStart(RemoteStart.newBuilder().setStarted(true)) },
            ),
            out,
        )
        session.awaitStart()

        val sent = read(out) { RemoteMessage.parseDelimitedFrom(it) }
        assertEquals(3, sent.size)
        // Only what both sides support: we ask for PING|KEY|POWER|VOLUME|APP_LINK.
        assertEquals(1 or 2 or 64, sent[0].remoteConfigure.code1)
        assertEquals(1 or 2 or 64, sent[1].remoteSetActive.active)
        assertEquals(7, sent[2].remotePingResponse.val1)
        assertEquals(1 or 2 or 64, session.tvFeatures)
    }

    @Test fun `sends a short key press`() {
        val out = ByteArrayOutputStream()
        RemoteSession(stream(), out).sendKey(RemoteKeyCode.KEYCODE_DPAD_DOWN)
        val sent = read(out) { RemoteMessage.parseDelimitedFrom(it) }.single().remoteKeyInject
        assertEquals(RemoteKeyCode.KEYCODE_DPAD_DOWN, sent.keyCode)
        assertEquals(RemoteDirection.SHORT, sent.direction)
    }

    @Test fun `reports a closed connection`() {
        assertFailsWith<EOFException> { RemoteSession(stream(), ByteArrayOutputStream()).awaitStart() }
    }
}
