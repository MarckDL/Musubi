package musubi.app

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URLDecoder

const val WEBOS_SERVICE = "urn:lge-com:service:webos-second-screen:1"

/** A TV seen on the network; [uid] survives a change of address. */
data class Found(val name: String, val host: String, val kind: TvKind, val uid: String? = null)

/** An answer to the SSDP search, or null when it is not from a webOS TV. */
fun parseWebOs(answer: String, host: String): Found? {
    if (WEBOS_SERVICE !in answer) return null
    val headers = answer.lineSequence().filter { ':' in it }
        .associate { it.substringBefore(':').trim().lowercase() to it.substringAfter(':').trim() }
    val name = headers["dlnadevicename.lge.com"]?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
    val uid = headers["usn"]?.substringAfter("uuid:", "")?.substringBefore("::")?.ifEmpty { null }
    return Found(name?.ifBlank { null } ?: "LG ($host)", host, TvKind.WEBOS, uid)
}

private const val SEARCH = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n" +
    "MAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $WEBOS_SERVICE\r\n\r\n"

/** Asks the network for webOS TVs again and again until cancelled. Blocking. */
suspend fun searchWebOs(found: suspend (Found) -> Unit) = DatagramSocket().use { socket ->
    socket.soTimeout = 1_000
    val search = SEARCH.toByteArray()
    val group = InetAddress.getByName("239.255.255.250")
    val buffer = ByteArray(2048)
    var waited = 0
    while (true) {
        currentCoroutineContext().ensureActive()
        if (waited % 5 == 0) socket.send(DatagramPacket(search, search.size, group, 1900))
        try {
            val packet = DatagramPacket(buffer, buffer.size)
            socket.receive(packet)
            val host = packet.address.hostAddress ?: continue
            parseWebOs(String(packet.data, 0, packet.length), host)?.let { found(it) }
        } catch (e: SocketTimeoutException) {
            waited++
        }
    }
}
