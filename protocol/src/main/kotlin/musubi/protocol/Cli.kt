package musubi.protocol

import remote.Remotemessage.RemoteKeyCode
import java.io.File
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import javax.net.ssl.KeyManagerFactory
import kotlin.system.exitProcess

// Desktop harness for a real TV. The keystore holds a throwaway identity and lives outside the repo.
private val PASSWORD = "musubi".toCharArray()
private const val USAGE = "uso: <keystore.p12> pair <ip> | <keystore.p12> key <ip> DPAD_DOWN..."

fun main(args: Array<String>) {
    if (args.size < 3) {
        println(USAGE)
        exitProcess(2)
    }
    val (path, command, host) = args
    val file = File(path)
    val store = KeyStore.getInstance("PKCS12").apply { file.inputStream().use { load(it, PASSWORD) } }
    val keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        .apply { init(store, PASSWORD) }.keyManagers

    when (command) {
        "pair" -> connectTls(host, PAIRING_PORT, keys, pinned = null).use { socket ->
            val tv = socket.session.peerCertificates[0] as X509Certificate
            val client = store.getCertificate("client").publicKey as RSAPublicKey
            val pairing = Pairing(socket.inputStream, socket.outputStream, client, tv.publicKey as RSAPublicKey)
            pairing.start()
            println("Escribe el código que muestra el televisor:")
            // The TV waits for a person here, not for the network.
            socket.soTimeout = 0
            pairing.finish(readln().trim())
            store.setCertificateEntry("tv", tv)
            file.outputStream().use { store.store(it, PASSWORD) }
            println("Emparejado")
        }
        "key" -> {
            val tv = store.getCertificate("tv") as X509Certificate? ?: error("Primero hay que emparejar")
            connectTls(host, REMOTE_PORT, keys, tv).use { socket ->
                val session = RemoteSession(socket.inputStream, socket.outputStream)
                session.awaitStart()
                println("Conectado. Funciones que declara el TV: ${session.tvFeatures}")
                for (name in args.drop(3)) {
                    session.sendKey(RemoteKeyCode.valueOf("KEYCODE_$name"))
                    println("Enviada $name")
                    Thread.sleep(700)
                }
            }
        }
        else -> println(USAGE)
    }
}
