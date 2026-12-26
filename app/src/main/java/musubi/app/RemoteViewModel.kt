package musubi.app

import android.app.Application
import android.hardware.ConsumerIrManager
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import musubi.protocol.Link
import musubi.protocol.LinkState
import musubi.protocol.PAIRING_PORT
import musubi.protocol.RemoteController
import musubi.protocol.Pairing
import musubi.protocol.REMOTE_PORT
import musubi.protocol.STALE_KEY_MS
import musubi.protocol.connectTls
import musubi.protocol.finishVoice
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import javax.net.ssl.SSLSocket

private const val VOICE_WAIT_MS = 2_000L

/** Progress of the one-time pairing; the live connection is [RemoteViewModel.link]. */
enum class Step { IDLE, CONNECTING, WAITING_CODE }

class RemoteViewModel(app: Application) : AndroidViewModel(app) {
    var step by mutableStateOf(Step.IDLE)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Name to IP of the TVs announced on the network. */
    val found = mutableStateMapOf<String, String>()

    val settings = Settings(app)
    private val prefs = app.getSharedPreferences("tv", 0)

    /** Name the user gave the TV; blank shows the one it announces. */
    var alias by mutableStateOf(prefs.getString("alias", "").orEmpty())
        private set
    val announcedName get() = prefs.getString("name", null) ?: "Televisor"

    fun rename(value: String) {
        alias = value
        prefs.edit().putString("alias", value).apply()
    }
    var host by mutableStateOf(prefs.getString("host", "").orEmpty())
    var paired by mutableStateOf(prefs.contains("cert"))
        private set

    private val identity by lazy { Identity() }
    private val controller = RemoteController(viewModelScope, ::openLink, retries = { settings.reconnect })
    val link = controller.state

    private val blaster = app.getSystemService(ConsumerIrManager::class.java)?.takeIf { it.hasIrEmitter() }
    val hasInfrared = blaster != null

    /** Controlling by infrared: no network, no pairing and nothing heard back from the TV. */
    var infrared by mutableStateOf(hasInfrared && settings.infrared)
        private set

    // Transmitting blocks for the length of the signal; one at a time and in order.
    private val irQueue = Dispatchers.IO.limitedParallelism(1)

    fun useInfrared(on: Boolean) {
        settings.setInfraredEnabled(on)
        infrared = on && hasInfrared
        error = null
        if (infrared) {
            cancel()
            pause()
        } else {
            resume()
        }
    }

    private fun emit(pattern: IntArray) {
        val pressed = SystemClock.elapsedRealtime()
        viewModelScope.launch(irQueue) {
            // A slow emitter must not pile up repeats that play after the finger left.
            if (SystemClock.elapsedRealtime() - pressed > STALE_KEY_MS) return@launch
            // Some phones reject the frequency or have no working emitter.
            runCatching { blaster?.transmit(IR_CARRIER_HZ, pattern) }
        }
    }

    /** For the keys that have no key code, such as the app buttons. */
    fun sendInfrared(command: Int) = emit(irCommand(command))

    private var socket: SSLSocket? = null
    private var pairing: Pairing? = null
    private var pairingJob: Job? = null
    private var tvCert: X509Certificate? = null

    /** A newer version found when the app started. */
    var update by mutableStateOf<Release?>(null)
        private set

    init {
        viewModelScope.launch {
            // Silent on failure: the button in settings is the one that reports errors.
            val latest = withContext(Dispatchers.IO) { runCatching { latestRelease() }.getOrNull() }
            val current = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
            update = offer(latest, current, settings.putOffUpdate)
        }
    }

    fun closeUpdate(putOff: Boolean) {
        if (putOff) update?.let { settings.putOff(it.version) }
        update = null
    }

    private val nsd = app.getSystemService(NsdManager::class.java)
    private var discovery: NsdManager.DiscoveryListener? = null

    /** Called when the app comes to the foreground. */
    fun resume() {
        if (infrared) return
        discover()
        if (paired) controller.start()
    }

    /** Called when the app leaves the foreground. */
    fun pause() {
        voice?.cancel()
        controller.stop()
        discovery?.let { nsd.stopServiceDiscovery(it) }
        discovery = null
        found.clear()
    }

    private fun discover() {
        if (discovery != null) return
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) = Unit
            override fun onDiscoveryStopped(type: String) = Unit
            override fun onStartDiscoveryFailed(type: String, code: Int) {
                discovery = null
            }
            override fun onStopDiscoveryFailed(type: String, code: Int) = Unit
            override fun onServiceLost(info: NsdServiceInfo) {
                found.remove(info.serviceName)
            }
            override fun onServiceFound(info: NsdServiceInfo) = resolve(info)
        }
        discovery = listener
        nsd.discoverServices("_androidtvremote2._tcp", NsdManager.PROTOCOL_DNS_SD, listener)
    }

    // shortcut: resolveService handles one request at a time; with several TVs use registerServiceInfoCallback.
    @Suppress("DEPRECATION")
    private fun resolve(info: NsdServiceInfo) = nsd.resolveService(
        info,
        object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, code: Int) = Unit
            override fun onServiceResolved(info: NsdServiceInfo) {
                val ip = info.host?.hostAddress ?: return
                found[info.serviceName] = ip
                if (paired && ip == host && !prefs.contains("name")) {
                    prefs.edit().putString("name", info.serviceName).apply()
                }
                // The paired TV got a new address: follow it and reconnect now.
                if (info.serviceName == prefs.getString("name", null) && ip != host) {
                    host = ip
                    prefs.edit().putString("host", ip).apply()
                    if (link.value != LinkState.Stopped) reconnect()
                }
            }
        },
    )

    fun reconnect() {
        controller.stop()
        controller.start()
    }

    fun disconnect() = controller.stop()

    fun send(key: RemoteKeyCode, direction: RemoteDirection) {
        if (infrared) irPattern(key, direction)?.let { emit(it) } else controller.sendKey(networkKey(key), direction)
    }

    fun launchApp(link: String) = controller.launchApp(link)

    /** True while the phone's microphone is being sent to the TV. */
    var listening by mutableStateOf(false)
        private set
    private var voice: Job? = null
    @Volatile private var stopTalking = false

    /** Asks the TV to listen and streams to it; needs the microphone permission. */
    fun talk() {
        if (voice?.isActive == true) return
        val start = link.value as? LinkState.Connected ?: return
        fun heard() = ((link.value as? LinkState.Connected)?.voiceHeard ?: 0) > start.voiceHeard
        error = null
        stopTalking = false
        voice = viewModelScope.launch {
            controller.sendKey(RemoteKeyCode.KEYCODE_SEARCH)
            val opened = withTimeoutOrNull(VOICE_WAIT_MS) {
                link.first { it is LinkState.Connected && it.voiceBegins > start.voiceBegins }
            }
            if (opened == null) {
                error = "El televisor no abrió el micrófono."
                return@launch
            }
            listening = true
            try {
                // Stops by itself when the TV hears the end, like talking to it directly.
                withContext(Dispatchers.IO) {
                    recordVoice({ isActive && !stopTalking && !heard() }, controller::sendVoice)
                }
                listening = false
                finishVoice(::heard, controller::sendVoice)
            } catch (e: Exception) {
                ensureActive()
                Log.w("Musubi", e.javaClass.simpleName)
                error = "No se pudo usar el micrófono."
            } finally {
                controller.endVoice()
                listening = false
            }
        }
    }

    fun finishTalking() {
        stopTalking = true
    }

    fun microphoneDenied() {
        error = "Sin permiso de micrófono no se puede hablar. Actívalo en los ajustes de Android."
    }

    fun editText(text: String) = controller.editText(text)

    fun searchYouTube(query: String) =
        controller.launchApp("https://www.youtube.com/results?search_query=" + Uri.encode(query))

    fun pair() {
        cancel()
        step = Step.CONNECTING
        error = null
        pairingJob = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val s = connectTls(host, PAIRING_PORT, identity.keyManagers, null)
                    socket = s
                    val cert = s.session.peerCertificates[0] as X509Certificate
                    tvCert = cert
                    pairing = Pairing(s.inputStream, s.outputStream, identity.publicKey, cert.publicKey as RSAPublicKey)
                        .also { it.start() }
                    s.soTimeout = 0
                }
                step = Step.WAITING_CODE
            } catch (e: Exception) {
                // Cancelling closes the socket, which surfaces here; that is not an error.
                ensureActive()
                fail(e)
                cancel()
            }
        }
    }

    fun submitCode(code: String) {
        val current = pairing ?: return
        error = null
        pairingJob = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { current.finish(code.trim()) }
                val cert = tvCert!!
                prefs.edit()
                    .putString("cert", Base64.encodeToString(cert.encoded, Base64.NO_WRAP))
                    .putString("host", host)
                    .putString("name", found.entries.firstOrNull { it.value == host }?.key)
                    .apply()
                cancel()
                paired = true
                controller.start()
            } catch (e: Exception) {
                ensureActive()
                fail(e)
                // A mistyped code is rejected locally: the TV keeps showing it and it can be retried.
                if (e.message != "El código no es válido") abandonPairing()
            }
        }
    }

    fun cancel() {
        pairingJob?.cancel()
        abandonPairing()
    }

    private fun abandonPairing() {
        val old = socket
        // Closing a TLS socket writes to the network, which Android forbids on the main thread.
        Thread { runCatching { old?.close() } }.start()
        socket = null
        pairing = null
        step = Step.IDLE
    }

    fun forget() {
        controller.stop()
        cancel()
        prefs.edit().clear().apply()
        paired = false
        alias = ""
        error = null
    }

    private fun openLink(): Link {
        val saved = prefs.getString("cert", null) ?: error("No hay televisor emparejado")
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(Base64.decode(saved, Base64.NO_WRAP).inputStream()) as X509Certificate
        val s = connectTls(host, REMOTE_PORT, identity.keyManagers, cert)
        return Link(s.inputStream, s.outputStream, s)
    }

    private fun fail(e: Exception) {
        // Only the type: messages can carry the TV address.
        Log.w("Musubi", e.javaClass.simpleName)
        error = e.message ?: e.javaClass.simpleName
    }

    override fun onCleared() {
        cancel()
        pause()
    }
}
