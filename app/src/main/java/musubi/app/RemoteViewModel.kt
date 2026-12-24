package musubi.app

import android.app.Application
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Base64
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import musubi.protocol.PAIRING_PORT
import musubi.protocol.Pairing
import musubi.protocol.REMOTE_PORT
import musubi.protocol.RemoteSession
import musubi.protocol.connectTls
import remote.Remotemessage.RemoteKeyCode
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import javax.net.ssl.SSLSocket

enum class State { DISCONNECTED, CONNECTING, WAITING_CODE, CONNECTED }

class RemoteViewModel(app: Application) : AndroidViewModel(app) {
    var state by mutableStateOf(State.DISCONNECTED)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Name to IP of the TVs announced on the network. */
    val found = mutableStateMapOf<String, String>()

    private val prefs = app.getSharedPreferences("tv", 0)
    var host by mutableStateOf(prefs.getString("host", "").orEmpty())
    val paired get() = prefs.contains("cert")

    private val identity by lazy { Identity() }
    private var socket: SSLSocket? = null
    private var session: RemoteSession? = null
    private var pairing: Pairing? = null
    private var tvCert: X509Certificate? = null

    private val nsd = app.getSystemService(NsdManager::class.java)
    private var discovery: NsdManager.DiscoveryListener? = null

    fun discover() {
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
                info.host?.hostAddress?.let { found[info.serviceName] = it }
            }
        },
    )

    fun connect() = io(State.CONNECTING) {
        val saved = prefs.getString("cert", null)
        if (saved == null) startPairing() else openSession(decode(saved))
    }

    fun forget() {
        close()
        prefs.edit().clear().apply()
        state = State.DISCONNECTED
    }

    fun submitCode(code: String) {
        val current = pairing ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { current.finish(code.trim()) }
                val cert = tvCert!!
                prefs.edit()
                    .putString("cert", Base64.encodeToString(cert.encoded, Base64.NO_WRAP))
                    .putString("host", host)
                    .apply()
                close()
                connect()
            } catch (e: Exception) {
                // A mistyped code is rejected locally: the TV keeps showing it and it can be retried.
                fail(e)
                if (e.message != "El código no es válido") cancel()
            }
        }
    }

    fun cancel() {
        close()
        state = State.DISCONNECTED
    }

    fun send(key: RemoteKeyCode) {
        val current = session ?: return
        viewModelScope.launch(Dispatchers.IO) {
            // A failed write also breaks the read loop, which reports the disconnection.
            runCatching { current.sendKey(key) }
        }
    }

    private suspend fun startPairing() {
        val s = withContext(Dispatchers.IO) { connectTls(host, PAIRING_PORT, identity.keyManagers, null) }
        socket = s
        withContext(Dispatchers.IO) {
            val cert = s.session.peerCertificates[0] as X509Certificate
            tvCert = cert
            pairing = Pairing(s.inputStream, s.outputStream, identity.publicKey, cert.publicKey as RSAPublicKey)
                .also { it.start() }
            s.soTimeout = 0
        }
        state = State.WAITING_CODE
    }

    private suspend fun openSession(cert: X509Certificate) {
        val s = withContext(Dispatchers.IO) { connectTls(host, REMOTE_PORT, identity.keyManagers, cert) }
        socket = s
        val opened = RemoteSession(s.inputStream, s.outputStream)
        withContext(Dispatchers.IO) { opened.awaitStart() }
        session = opened
        prefs.edit().putString("host", host).apply()
        Log.i("Musubi", "Conectado, funciones del TV: ${opened.tvFeatures}")
        state = State.CONNECTED
        // Keeps answering the TV's pings until the link drops.
        withContext(Dispatchers.IO) { while (true) opened.handleNext() }
    }

    private fun io(starting: State, block: suspend () -> Unit) {
        close()
        state = starting
        error = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                val current = socket
                // close() on purpose also ends the read loop; that is not an error.
                if (current == null || !current.isClosed) {
                    fail(e)
                    cancel()
                }
            }
        }
    }

    private fun fail(e: Exception) {
        Log.w("Musubi", e.javaClass.simpleName + ": " + e.message)
        error = e.message ?: e.javaClass.simpleName
    }

    private fun decode(base64: String) = CertificateFactory.getInstance("X.509")
        .generateCertificate(Base64.decode(base64, Base64.NO_WRAP).inputStream()) as X509Certificate

    private fun close() {
        runCatching { socket?.close() }
        socket = null
        session = null
        pairing = null
    }

    override fun onCleared() {
        close()
        discovery?.let { nsd.stopServiceDiscovery(it) }
    }
}
