package musubi.app

import musubi.protocol.TvEntry
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import android.graphics.BitmapFactory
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import musubi.protocol.Failure
import musubi.protocol.Link
import musubi.protocol.LinkState
import musubi.protocol.PAIRING_PORT
import musubi.protocol.RemoteController
import musubi.protocol.Pairing
import musubi.protocol.REMOTE_PORT
import musubi.protocol.STALE_KEY_MS
import musubi.protocol.TvRemote
import musubi.protocol.WEBOS_PORT
import musubi.protocol.WebOsController
import musubi.protocol.WebOsTarget
import musubi.protocol.connectTls
import musubi.protocol.finishVoice
import musubi.protocol.wakeOnLan
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.UUID
import javax.net.ssl.SSLSocket

private const val VOICE_WAIT_MS = 2_000L

/** Progress of the one-time pairing; the live connection is [RemoteViewModel.link]. */
enum class Step { IDLE, CONNECTING, WAITING_CODE, WAITING_PROMPT }

/** Whose brand is being asked: a TV about to be added, or the selected one. */
enum class BrandFor { NEW, CURRENT }

class RemoteViewModel(app: Application) : AndroidViewModel(app) {
    var step by mutableStateOf(Step.IDLE)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** TVs announced on the network, by system and name. */
    private val seen = mutableStateMapOf<Pair<TvKind, String>, Found>()
    val found get() = seen.values.sortedBy { it.name }

    val settings = Settings(app)
    private val prefs = app.getSharedPreferences("tv", 0)

    var tvs by mutableStateOf(
        prefs.getString("tvs", null)?.let(::decodeTvs)
            ?: migrateTvs(prefs.all, app.getSharedPreferences("settings", 0).all).also(::write),
    )
        private set
    private var currentId by mutableStateOf(prefs.getString("current", null))
    /** The selected TV; null before the first one is saved. */
    val current get() = tvs.find { it.id == currentId } ?: tvs.firstOrNull()

    /** True while looking for another TV, with one already saved. */
    var adding by mutableStateOf(false)
        private set
    /** The saved infrared TV that the running search is giving Wi-Fi to. */
    var linking by mutableStateOf<String?>(null)
        private set
    var choosingBrand by mutableStateOf<BrandFor?>(null)
        private set

    private fun write(list: List<SavedTv>) {
        prefs.edit().putString("tvs", encodeTvs(list)).apply()
    }

    private fun save(list: List<SavedTv>) {
        tvs = list
        write(list)
    }

    private fun update(id: String?, change: (SavedTv) -> SavedTv) =
        save(tvs.map { if (it.id == id) change(it) else it })

    fun rename(value: String) = update(current?.id) { it.copy(alias = value) }

    /** The address typed or picked while searching. */
    var host by mutableStateOf("")
    private val identity by lazy { Identity() }
    /** What happened over Wi-Fi, to debug a TV that is somewhere else. Kinds of messages and errors only. */
    private val connectionLog = ArrayDeque<String>()

    private fun note(line: String) = synchronized(connectionLog) {
        connectionLog.addLast(line)
        if (connectionLog.size > 100) connectionLog.removeFirst()
    }

    fun connectionLogText() = synchronized(connectionLog) { connectionLog.joinToString("\n") }

    private val androidTv = RemoteController(viewModelScope, ::openLink, retries = { settings.reconnect })
    private val webOs: WebOsController = WebOsController(
        viewModelScope, ::webOsTarget, paired = { key, _ -> keepKey(key) },
        retries = { settings.reconnect }, log = ::note,
    )
    /** The one that speaks the selected TV's system. */
    private val controller: TvRemote get() = if (current?.kind == TvKind.WEBOS) webOs else androidTv
    // Only one of the two runs at a time, so the other one is Stopped.
    val link = combine(androidTv.state, webOs.state) { a, b -> if (a != LinkState.Stopped) a else b }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LinkState.Stopped)

    /** A TV that forgot this phone hands out a new key once its prompt is accepted again. */
    private fun keepKey(key: String) {
        viewModelScope.launch {
            val tv = current?.takeIf { it.kind == TvKind.WEBOS } ?: return@launch
            if (tv.key?.let(SecretBox::open) != key) update(tv.id) { it.copy(key = SecretBox.seal(key)) }
        }
    }

    private fun webOsTarget(): WebOsTarget {
        val tv = current?.takeIf { it.kind == TvKind.WEBOS && it.cert != null }
        val key = tv?.key?.let(SecretBox::open) ?: error("No hay televisor LG emparejado")
        return WebOsTarget(tv.host.orEmpty(), key, tv.cert)
    }

    private val blaster = app.getSystemService(ConsumerIrManager::class.java)?.takeIf { it.hasIrEmitter() }
    val hasInfrared = blaster != null

    /** Controlling by infrared: no network, no pairing and nothing heard back from the TV. */
    val infrared get() = hasInfrared && current?.let { it.infrared && it.brand != null } == true

    /** Switches the selected TV between infrared and Wi-Fi, asking for whatever that way still lacks. */
    fun useInfrared(on: Boolean) {
        val tv = current ?: return
        error = null
        if (on && tv.brand == null) {
            choosingBrand = BrandFor.CURRENT
            return
        }
        if (!on && tv.cert == null) {
            startAdding(link = tv.id)
            return
        }
        stopLink()
        update(tv.id) { it.copy(infrared = on) }
        resume()
    }

    fun askBrand() {
        choosingBrand = BrandFor.NEW
    }

    fun askCurrentBrand() {
        choosingBrand = BrandFor.CURRENT
    }

    fun cancelBrand() {
        choosingBrand = null
    }

    fun chooseBrand(brand: IrBrand) {
        val target = choosingBrand
        choosingBrand = null
        if (target == BrandFor.CURRENT) {
            update(current?.id) { it.copy(brand = brand) }
            useInfrared(true)
        } else {
            val tv = SavedTv(UUID.randomUUID().toString(), brand = brand, infrared = true)
            save(tvs + tv)
            select(tv.id)
        }
    }

    /** Changes which TV the keys go to. */
    fun select(id: String) {
        stopLink()
        currentId = id
        prefs.edit().putString("current", id).apply()
        adding = false
        linking = null
        resume()
    }

    fun startAdding(link: String? = null) {
        // The connection in use stays up: it only changes if another TV ends up selected.
        cancel()
        error = null
        adding = true
        linking = link
        host = ""
        resume()
    }

    fun stopAdding() {
        stopLink()
        adding = false
        linking = null
        resume()
    }

    /** A TV picked from the search: a saved one is just selected, another one is paired. */
    fun choose(tv: Found) {
        val saved = tvs.find {
            it.cert != null && it.kind == tv.kind && (tv.uid != null && it.uid == tv.uid || it.name == tv.name)
        }
        if (linking == null && saved != null) {
            update(saved.id) { it.copy(host = tv.host, infrared = false) }
            select(saved.id)
        } else {
            host = tv.host
            if (tv.kind == TvKind.WEBOS) pairWebOs(tv) else pairAndroid(tv.name)
        }
    }

    private fun stopLink() {
        cancel()
        voice?.cancel()
        androidTv.stop()
        webOs.stop()
        error = null
    }

    // Transmitting blocks for the length of the signal; one at a time and in order.
    private val irQueue = Dispatchers.IO.limitedParallelism(1)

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
    fun sendInfrared(command: Int) {
        irOpening?.cancel()
        emit(irCommand(current?.brand ?: return, command))
    }

    private var irOpening: Job? = null

    /** Turns an LG TV on and then presses an app button. Nothing comes back, so the boot is waited blind. */
    fun powerOnAndOpen(command: Int) {
        sendInfrared(LG_POWER_ON)
        irOpening = viewModelScope.launch {
            delay(IR_BOOT_MS)
            emit(irCommand(IrBrand.LG, command))
        }
    }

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

    init {
        // Whatever the TV says about its maker decides the infrared codes, unless already chosen.
        viewModelScope.launch {
            link.collect { state ->
                val connected = state as? LinkState.Connected
                val vendor = connected?.vendor.orEmpty()
                // The combined state can lag a switch of TV by one step.
                var tv = current?.takeIf { controller.state.value == state }
                val macs = connected?.macs.orEmpty()
                if (macs.isNotEmpty() && tv != null && tv.macs != macs) {
                    update(tv.id) { it.copy(macs = macs) }
                    tv = current
                }
                val apps = connected?.apps.orEmpty()
                if (apps.isNotEmpty() && tv != null) prefs.edit().putString("apps-${tv.id}", encodeApps(apps)).apply()
                if (vendor.isNotBlank() && tv != null && tv.vendor != vendor) {
                    update(tv.id) { it.copy(vendor = vendor, brand = it.brand ?: brandOf(vendor)) }
                }
            }
        }
    }

    /** Called when the app comes to the foreground. */
    fun resume() {
        val tv = current
        if (infrared && !adding) {
            stopDiscovery()
            return
        }
        discover()
        if (!adding && tv?.cert != null) controller.start()
    }

    /** Called when the app leaves the foreground. */
    fun pause() {
        voice?.cancel()
        androidTv.stop()
        webOs.stop()
        stopDiscovery()
    }

    private fun stopDiscovery() {
        discovery?.let { nsd.stopServiceDiscovery(it) }
        discovery = null
        ssdp?.cancel()
        ssdp = null
        seen.clear()
    }

    private var ssdp: Job? = null

    /** A saved TV that moved is followed; the selected one reconnects now. */
    private fun announced(tv: Found) {
        seen[tv.kind to tv.name] = tv
        val moved = tvs.filter {
            it.kind == tv.kind && it.host != tv.host &&
                (tv.uid != null && it.uid == tv.uid || it.name == tv.name)
        }
        if (moved.isEmpty()) return
        val reconnectNow = moved.any { it.id == current?.id } && link.value != LinkState.Stopped
        save(tvs.map { if (it in moved) it.copy(host = tv.host) else it })
        if (reconnectNow) reconnect()
    }

    private fun discover() {
        if (ssdp?.isActive != true) {
            ssdp = viewModelScope.launch(Dispatchers.IO) {
                // Without a network there is nothing to ask; the address can still be typed.
                runCatching { searchWebOs { withContext(Dispatchers.Main) { announced(it) } } }
                    .onFailure { if (it is CancellationException) throw it }
            }
        }
        if (discovery != null) return
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) = Unit
            override fun onDiscoveryStopped(type: String) = Unit
            override fun onStartDiscoveryFailed(type: String, code: Int) {
                discovery = null
            }
            override fun onStopDiscoveryFailed(type: String, code: Int) = Unit
            override fun onServiceLost(info: NsdServiceInfo) {
                seen.remove(TvKind.ANDROID_TV to info.serviceName)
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
                announced(Found(info.serviceName, ip, TvKind.ANDROID_TV))
            }
        },
    )

    fun reconnect() {
        controller.stop()
        controller.start()
    }

    fun disconnect() = controller.stop()

    fun send(key: RemoteKeyCode, direction: RemoteDirection) {
        val brand = current?.brand
        if (!infrared && key == RemoteKeyCode.KEYCODE_POWER && canWake) {
            wake()
        } else if (!infrared) {
            // On Google TV live channels change with the arrows; webOS has its own channel keys.
            controller.sendKey(if (current?.kind == TvKind.WEBOS) key else networkKey(key), direction)
        } else if (brand != null) {
            irPattern(brand, key, direction)?.let { emit(it) }
        }
    }

    /** An LG TV that is off does not listen: it has to be woken some other way. */
    val canWake get() = current?.kind == TvKind.WEBOS && link.value !is LinkState.Connected

    private var waking: Job? = null

    /** Sends everything that may turn the LG TV on; false, saying why, when there is nothing to send. */
    private fun wake(): Boolean {
        val tv = current ?: return false
        if (tv.macs.isEmpty() && !hasInfrared) {
            error = "Todavía no sé cómo encender este televisor. Enciéndelo una vez con su control, con Musubi abierto."
            return false
        }
        // By infrared too where the phone can: LG's "power on" leaves a TV that is already on as it is.
        if (hasInfrared) emit(irCommand(IrBrand.LG, LG_POWER_ON))
        error = if (hasInfrared) "Encendiendo… apunta el celular a la tele." else "Encendiendo…"
        waking?.cancel()
        waking = viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { wakeOnLan(tv.macs, tv.host.orEmpty()) } }
            note("encendido enviado: ${tv.macs.size} direcciones por red" + if (hasInfrared) " e infrarrojos" else "")
            if (current?.id != tv.id || infrared || adding) return@launch
            // Starts the retries over while the TV boots.
            reconnect()
            val on = withTimeoutOrNull(BOOT_WAIT_MS) { link.first { it is LinkState.Connected } }
            if (current?.id != tv.id) return@launch
            error = if (on != null) null else
                "El televisor no encendió. Revisa que tenga activado «Encender por Wi-Fi»."
            if (on == null) note("encendido: sin respuesta")
        }
        return true
    }

    fun launchApp(link: String) {
        error = null
        open(link)
    }

    private var opening: Job? = null

    /** Opens [app] on the TV, turning it on first when it is off. */
    private fun open(app: String) {
        opening?.cancel()
        val state = link.value
        val how = howToOpen(state, canWake)
        when (how) {
            Open.NOW -> return controller.launchApp(app)
            Open.AFTER_POWER -> controller.sendKey(RemoteKeyCode.KEYCODE_POWER)
            Open.AFTER_WAKE -> if (!wake()) return
        }
        val tv = current?.id
        opening = viewModelScope.launch {
            val on = withTimeoutOrNull(BOOT_WAIT_MS) { link.first { it is LinkState.Connected && it.isOn } }
            if (current?.id != tv) return@launch
            if (on == null) {
                // Waking already says why; only standby is left to explain.
                if (error == null) error = "El televisor no respondió a tiempo. Vuelve a tocar la app cuando haya encendido."
                return@launch
            }
            // Only an LG is woken, and it says what it shows, so the request can be checked.
            if (how == Open.AFTER_WAKE) {
                val shown = withTimeoutOrNull(BOOT_WAIT_MS) { openUntilShown(link, app, controller::launchApp) }
                note(if (shown == true) "app abierta tras encender" else "la app no quedó abierta tras encender")
            } else {
                delay(SETTLE_MS)
                controller.launchApp(app)
            }
        }
    }

    /** What an LG TV listed last time, to pick an app while it is off. */
    val rememberedApps: List<TvEntry>
        get() = decodeApps(prefs.getString("apps-${current?.id}", null).orEmpty())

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
            androidTv.sendKey(RemoteKeyCode.KEYCODE_SEARCH)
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
                    recordVoice({ isActive && !stopTalking && !heard() }, androidTv::sendVoice)
                }
                listening = false
                finishVoice(::heard, androidTv::sendVoice)
            } catch (e: Exception) {
                ensureActive()
                Log.w("Musubi", e.javaClass.simpleName)
                error = "No se pudo usar el micrófono."
            } finally {
                androidTv.endVoice()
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

    fun forgetTyped() = controller.forgetTyped()

    private val icons = mutableMapOf<String, ImageBitmap>()

    /** The picture the LG TV has for one of its apps, saved on the phone so it shows while the TV is off. */
    suspend fun appIcon(app: TvEntry): ImageBitmap? {
        val key = "${current?.id}/${app.id}"
        icons[key]?.let { return it }
        val file = File(getApplication<Application>().cacheDir, "icon-" + Uri.encode(key))
        val fresh = if (link.value is LinkState.Connected) webOs.icon(app) else null
        val bytes = withContext(Dispatchers.IO) {
            runCatching { fresh?.also(file::writeBytes) ?: file.takeIf { it.exists() }?.readBytes() }.getOrNull() ?: fresh
        } ?: return null
        return withContext(Dispatchers.Default) { decodeIcon(bytes) }?.also { icons[key] = it }
    }

    fun searchYouTube(query: String) =
        open("https://www.youtube.com/results?search_query=" + Uri.encode(query))

    /** Pairs with the typed address, finding out first which system answers there. */
    fun pair() {
        cancel()
        step = Step.CONNECTING
        error = null
        pairingJob = viewModelScope.launch {
            val address = host
            val android = withContext(Dispatchers.IO) { answers(address, PAIRING_PORT) }
            if (!android && withContext(Dispatchers.IO) { answers(address, WEBOS_PORT) }) {
                pairWebOs(Found("LG ($address)", address, TvKind.WEBOS))
            } else {
                pairAndroid(seen.values.firstOrNull { it.host == address }?.name)
            }
        }
    }

    private fun answers(address: String, port: Int) = runCatching {
        Socket().use { it.connect(InetSocketAddress(address, port), 3_000) }
    }.isSuccess

    /** webOS asks on screen instead of showing a code: a controller of its own waits for the answer. */
    private fun pairWebOs(tv: Found) {
        cancel()
        step = Step.CONNECTING
        error = null
        pairingJob = viewModelScope.launch {
            var granted: Pair<String, String>? = null
            val trial = WebOsController(
                this, { WebOsTarget(tv.host, null, null) },
                paired = { key, pin -> granted = key to pin }, retries = { false }, log = ::note,
            )
            trial.start()
            val result = trial.state.first {
                if (it == LinkState.Prompting) step = Step.WAITING_PROMPT
                it is LinkState.Connected || it is LinkState.Failed
            }
            trial.stop()
            // A TV that drops right after accepting has still given its key.
            val answer = granted
            if (answer == null) {
                step = Step.IDLE
                error = if ((result as? LinkState.Failed)?.failure == Failure.NOT_PAIRED) {
                    "No se aceptó el aviso en el televisor. Inténtalo de nuevo."
                } else {
                    "No se pudo conectar con el televisor LG."
                }
                return@launch
            }
            val (key, pin) = answer
            store(
                SavedTv(
                    UUID.randomUUID().toString(), name = tv.name, host = tv.host, cert = pin, brand = IrBrand.LG,
                    vendor = "LG", kind = TvKind.WEBOS, key = SecretBox.seal(key), uid = tv.uid,
                ),
            )
        }
    }

    private fun store(new: SavedTv) {
        val list = afterPairing(tvs, linking, new)
        val paired = list.find { it !in tvs } ?: list.first { it.cert == new.cert }
        save(list)
        select(paired.id)
    }

    private var pairingName: String? = null

    private fun pairAndroid(name: String?) {
        cancel()
        pairingName = name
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
                val cert = Base64.encodeToString(tvCert!!.encoded, Base64.NO_WRAP)
                store(SavedTv(UUID.randomUUID().toString(), name = pairingName, host = host, cert = cert))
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
        val tv = current ?: return
        stopLink()
        opening?.cancel()
        prefs.edit().remove("apps-${tv.id}").apply()
        // Also drops what 0.7 kept, so an older version does not bring a forgotten TV back.
        prefs.edit().remove("cert").remove("host").remove("name").remove("alias").apply()
        save(tvs - tv)
        resume()
    }

    private fun openLink(): Link {
        val tv = current
        val saved = tv?.cert ?: error("No hay televisor emparejado")
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(Base64.decode(saved, Base64.NO_WRAP).inputStream()) as X509Certificate
        val s = connectTls(tv.host.orEmpty(), REMOTE_PORT, identity.keyManagers, cert)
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

private const val ICON_PX = 256

/** Scaled down while decoding: the file is small, but what it unpacks to need not be. */
private fun decodeIcon(bytes: ByteArray): ImageBitmap? {
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
    val scale = BitmapFactory.Options().apply {
        inSampleSize = Integer.highestOneBit((maxOf(size.outWidth, size.outHeight) / ICON_PX).coerceAtLeast(1))
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, scale)?.asImageBitmap()
}
