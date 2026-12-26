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

/** Asks a sleeping TV to turn on. A TV that is off has no address to answer from, so it is broadcast. Blocking. */
fun wakeOnLan(macs: List<String>, host: String) {
    DatagramSocket().use { socket ->
        socket.broadcast = true
        // shortcut: assumes a /24 home network; take the real mask if a TV on a wider one does not wake.
        val targets = listOf("255.255.255.255", host.substringBeforeLast('.') + ".255").map(InetAddress::getByName)
        for (packet in macs.mapNotNull(::magicPacket)) {
            for (target in targets) {
                // A network may refuse one of the two addresses; the other still goes out.
                runCatching { socket.send(DatagramPacket(packet, packet.size, target, 9)) }
            }
        }
    }
}
