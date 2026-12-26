package musubi.protocol

import kotlinx.coroutines.runBlocking
import remote.Remotemessage.RemoteKeyCode
import java.io.File
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import javax.net.ssl.KeyManagerFactory
import kotlin.concurrent.thread
import kotlin.system.exitProcess

// Desktop harness for a real TV. The keystore holds a throwaway identity and lives outside the repo.
private val PASSWORD = "musubi".toCharArray()
private const val USAGE = "uso: <keystore.p12> pair <ip> | <keystore.p12> key <ip> DPAD_DOWN... | <keystore.p12> watch <ip>"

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
        // Diagnostics: prints what the TV says and takes "text ...", "key DEL" or "app <link>" or "voice <file.pcm>" lines.
        "watch" -> {
            val tv = store.getCertificate("tv") as X509Certificate? ?: error("Primero hay que emparejar")
            connectTls(host, REMOTE_PORT, keys, tv).use { socket ->
                val session = RemoteSession(socket.inputStream, socket.outputStream)
                thread(isDaemon = true) {
                    while (true) {
                        val message = session.handleNext()
                        if (!message.hasRemotePingRequest()) println("<< $message")
                    }
                }
                while (true) {
                    val line = readlnOrNull() ?: break
                    val (verb, value) = line.split(" ", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
                    when (verb) {
                        "text" -> session.sendText(value)
                        "key" -> session.sendKey(RemoteKeyCode.valueOf("KEYCODE_$value"))
                        "app" -> session.launchApp(value)
                        // Raw 16-bit mono PCM at 8 kHz, spoken to the TV the way the app does it.
                        "voice" -> {
                            val before = session.voiceBegins
                            session.sendKey(RemoteKeyCode.KEYCODE_SEARCH)
                            for (i in 1..30) if (session.voiceBegins == before) Thread.sleep(100)
                            println("sesión de voz: ${session.voiceBegins > before}")
                            val heard = session.voiceHeard
                            fun stream(data: ByteArray) {
                                session.sendVoice(data.copyOf(VOICE_CHUNK))
                                Thread.sleep(640)
                            }
                            File(value).readBytes().asSequence().chunked(VOICE_CHUNK).forEach { stream(it.toByteArray()) }
                            runBlocking { finishVoice({ session.voiceHeard > heard }, session::sendVoice) }
                            println("la tele oyó el final: ${session.voiceHeard > heard}")
                            session.endVoice()
                        }
                    }
                    println(">> $line")
                }
            }
        }
        else -> println(USAGE)
    }
}
