package musubi.protocol

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

private val MAC = Regex("([0-9a-fA-F]{2}[:-]){5}[0-9a-fA-F]{2}")

/** What wakes the network card with that address; null when it is not an address. */
fun magicPacket(mac: String): ByteArray? {
    if (!MAC.matches(mac)) return null
    val address = mac.split(':', '-').map { it.toInt(16).toByte() }.toByteArray()
    return ByteArray(6) { -1 } + ByteArray(16 * address.size) { address[it % address.size] }
}

/**
 * Asks a sleeping TV to turn on. A TV that is off may have no address to answer from, so it is broadcast;
 * one in standby may only hear what is sent to it. Repeated, since nothing says a packet arrived. Blocking.
 */
fun wakeOnLan(macs: List<String>, host: String) {
    DatagramSocket().use { socket ->
        socket.broadcast = true
        // shortcut: assumes a /24 home network; take the real mask if a TV on a wider one does not wake.
        val targets = listOf("255.255.255.255", host.substringBeforeLast('.') + ".255", host)
            .filter { it.count { char -> char == '.' } == 3 }.map(InetAddress::getByName)
        val packets = macs.mapNotNull(::magicPacket)
        repeat(SENDS) {
            for (packet in packets) {
                for (target in targets) {
                    for (port in listOf(9, 7)) {
                        // A network may refuse one of them; the others still go out.
                        runCatching { socket.send(DatagramPacket(packet, packet.size, target, port)) }
                    }
                }
            }
            Thread.sleep(BETWEEN_SENDS_MS)
        }
    }
}

private const val SENDS = 5
private const val BETWEEN_SENDS_MS = 200L
