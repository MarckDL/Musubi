@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package musubi.protocol

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI

class WebOsTarget(val host: String, val clientKey: String?, val pin: String?)

private const val REPLY_MS = 10_000L
private const val PROMPT_MS = 60_000L
private const val FIRST_RETRY_MS = 1_000L
private const val MAX_RETRY_MS = 30_000L

/** The user did not accept the prompt, or the TV refused this phone. Retrying would only prompt again. */
private class Rejected : Exception()

/**
 * The same job as [RemoteController] for an LG TV (webOS): one socket for requests and answers and a
 * second one the TV hands out for the buttons. [log] gets only kinds of messages and errors, never
 * addresses, keys or typed text.
 */
class WebOsController(
    private val scope: CoroutineScope,
    private val target: () -> WebOsTarget,
    private val transport: WsTransport = OkHttpTransport(),
    private val paired: (clientKey: String, pin: String) -> Unit = { _, _ -> },
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val retries: () -> Boolean = { true },
    private val log: (String) -> Unit = {},
    /** Milliseconds from any fixed point. */
    private val now: () -> Long = { System.nanoTime() / 1_000_000 },
) : TvRemote {
    private val _state = MutableStateFlow<LinkState>(LinkState.Stopped)
    override val state: StateFlow<LinkState> = _state.asStateFlow()

    private val writes = io.limitedParallelism(1)
    private var job: Job? = null
    /** Both sockets while the session is usable. */
    @Volatile private var sockets: Pair<WsSocket, WsSocket>? = null

    @Synchronized
    override fun start() {
        if (job?.isActive == true) return
        job = scope.launch(io) { run() }
    }

    @Synchronized
    override fun stop() {
        job?.cancel()
        job = null
        sockets = null
        _state.value = LinkState.Stopped
    }

    override fun sendKey(key: RemoteKeyCode, direction: RemoteDirection) {
        // The pointer socket has no press and release: a long press is one press.
        if (direction == RemoteDirection.END_LONG) return
        val pressed = now()
        write { main, pointer ->
            if (direction == RemoteDirection.SHORT && now() - pressed > STALE_KEY_MS) return@write
            when (key) {
                RemoteKeyCode.KEYCODE_POWER -> main.request("system/turnOff")
                RemoteKeyCode.KEYCODE_ENTER -> main.request("com.webos.service.ime/sendEnterKey")
                RemoteKeyCode.KEYCODE_DEL ->
                    main.request("com.webos.service.ime/deleteCharacters", JSONObject().put("count", 1))
                else -> buttonFor(key)?.let { pointer.send("type:button\nname:$it\n\n") }
            }
        }
    }

    /** [link] is an app id of the TV, or "input:" and the id of one of its inputs. */
    override fun launchApp(link: String) = write { main, _ ->
        if (link.startsWith("input:")) {
            main.request("tv/switchInput", JSONObject().put("inputId", link.removePrefix("input:")))
        } else {
            main.request("system.launcher/launch", JSONObject().put("id", link))
        }
    }

    /** webOS does not say what the field holds, so only what this app typed is changed. */
    private var typed = ""

    override fun editText(text: String) = write { main, _ ->
        val edit = textEdit(typed, text)
        if (edit.deletes > 0) {
            main.request("com.webos.service.ime/deleteCharacters", JSONObject().put("count", edit.deletes))
        }
        if (edit.insert.isNotEmpty()) {
            main.request("com.webos.service.ime/insertText", JSONObject().put("text", edit.insert).put("replace", 0))
        }
        typed = text
    }

    override fun forgetTyped() {
        scope.launch(writes) { typed = "" }
    }

    /**
     * The picture of one of the TV's apps. The TV names it by a host of its own, so only the path is
     * taken and asked to the paired TV, encrypted and with its certificate.
     */
    suspend fun icon(app: TvEntry): ByteArray? = withContext(io) {
        val tv = target()
        val pin = tv.pin
        if (pin == null || app.icon.isEmpty()) return@withContext null
        runCatching {
            val address = URI(app.icon)
            val query = address.rawQuery?.let { "?$it" }.orEmpty()
            transport.download("https://${tv.host}:$WEBOS_PORT${address.rawPath}$query", pin)
                .also { if (it == null) log("icono no disponible (${address.scheme}:${address.port})") }
        }.getOrElse {
            log("icono: ${it.javaClass.simpleName}")
            null
        }
    }

    private fun WsSocket.request(uri: String, payload: JSONObject? = null) =
        send(requestMessage("command", uri, payload))

    private fun write(action: (main: WsSocket, pointer: WsSocket) -> Unit) {
        val (main, pointer) = sockets ?: return
        scope.launch(writes) {
            // A closed socket ends the read loop, which reconnects.
            runCatching { action(main, pointer) }.onFailure { main.close() }
        }
    }

    private suspend fun run() {
        var retry = FIRST_RETRY_MS
        while (true) {
            publish(LinkState.Connecting)
            val failure = try {
                serve { retry = FIRST_RETRY_MS }
            } catch (e: Rejected) {
                Failure.NOT_PAIRED
            } catch (e: JSONException) {
                Failure.PROTOCOL
            } catch (e: Exception) {
                log("error " + e.javaClass.simpleName)
                classify(e)
            }
            currentCoroutineContext().ensureActive()
            if (failure == Failure.NOT_PAIRED || failure == Failure.WRONG_TV || !retries()) {
                log("fin " + failure)
                publish(LinkState.Failed(failure))
                return
            }
            publish(LinkState.Waiting(failure))
            delay(retry)
            retry = (retry * 2).coerceAtMost(MAX_RETRY_MS)
        }
    }

    /** Runs one connection until it breaks. */
    private suspend fun serve(onConnected: () -> Unit): Nothing {
        val events = Channel<WsEvent>(Channel.UNLIMITED)
        val saved = target()
        var pointer: WsSocket? = null
        log("conectando")
        val main = transport.open("wss://${saved.host}:$WEBOS_PORT", saved.pin) { events.trySend(it) }
        try {
            val pin = events.next(REPLY_MS).let { it as? WsEvent.Open ?: throw lost(it) }.fingerprint
            paired(register(main, events, saved.clientKey), pin)
            log("registrado")

            val address = events.reply(main, "com.webos.service.networkinput/getPointerInputSocket")
                .getString("socketPath")
            // Buttons must not travel without TLS, whatever the TV answers.
            if (URI(address).scheme != "wss") throw ProtocolException("socket sin cifrar")
            val opened = CompletableDeferred<Unit>()
            val second = transport.open(address, pin) {
                if (it is WsEvent.Open) opened.complete(Unit)
                if (it is WsEvent.Closed) events.trySend(it)
            }
            pointer = second
            withTimeoutOrNull(REPLY_MS) { opened.await() } ?: throw SocketTimeoutException()
            log("teclas listas")

            main.send(requestMessage("volume", "audio/getVolume", type = "subscribe"))
            main.send(requestMessage("app", "com.webos.applicationManager/getForegroundAppInfo", type = "subscribe"))
            main.send(requestMessage("apps", "com.webos.applicationManager/listLaunchPoints"))
            main.send(requestMessage("inputs", "tv/getExternalInputList"))
            main.send(requestMessage("network", "com.webos.service.connectionmanager/getinfo"))
            // A second source for the address that wakes it: some TVs do not answer the first.
            main.send(requestMessage("software", "com.webos.service.update/getCurrentSWInformation"))

            sockets = main to second
            onConnected()
            var connected = LinkState.Connected(isOn = true, volume = null, vendor = "LG")
            while (true) {
                publish(connected)
                val event = events.receive()
                if (event !is WsEvent.Text) throw lost(event)
                connected = update(connected, JSONObject(event.text))
            }
        } finally {
            sockets = null
            main.close()
            pointer?.close()
        }
    }

    private fun update(state: LinkState.Connected, message: JSONObject): LinkState.Connected {
        val id = message.optString("id")
        // Some requests need permissions an unsigned registration does not get: the rest still works.
        if (message.optString("type") == "error") {
            log("error $id: ${message.optString("error")}")
            return state
        }
        val payload = message.optJSONObject("payload") ?: return state
        return when (id) {
            "volume" -> {
                val volume = payload.optJSONObject("volumeStatus") ?: payload
                if (!volume.has("volume")) return state
                val muted = volume.optBoolean("muted", volume.optBoolean("muteStatus"))
                state.copy(volume = Volume(volume.getInt("volume"), volume.optInt("maxVolume", 100), muted))
            }
            "app" -> state.copy(currentApp = payload.optString("appId"))
            "apps" -> state.copy(apps = entries(payload.optJSONArray("launchPoints"), "title"))
            "inputs" -> state.copy(inputs = entries(payload.optJSONArray("devices"), "label"))
            "network" -> state.withMacs(
                listOf("wiredInfo", "wifiInfo").mapNotNull { payload.optJSONObject(it)?.optString("macAddress") },
            )
            // Despite its name, webOS puts a network card address here.
            "software" -> state.withMacs(listOf(payload.optString("device_id")))
            else -> state
        }
    }

    private fun LinkState.Connected.withMacs(found: List<String>): LinkState.Connected {
        val all = (macs + found.filter { magicPacket(it) != null }).distinctBy { it.lowercase() }
        log("direcciones para encender: ${all.size}")
        return copy(macs = all)
    }

    private fun entries(array: JSONArray?, title: String) = (0 until (array?.length() ?: 0)).mapNotNull {
        val item = array!!.getJSONObject(it)
        val id = item.optString("id")
        if (id.isEmpty()) {
            null
        } else {
            TvEntry(id, item.optString(title).ifEmpty { id }, item.optString("icon"), item.optString("iconColor"))
        }
    }

    private suspend fun register(main: WsSocket, events: Channel<WsEvent>, clientKey: String?): String {
        log("registro con firma")
        main.send(registerMessage(clientKey, signed = true))
        var message = events.message(REPLY_MS)
        if (message.optString("type") == "error") {
            // Newer firmware rejects the signed manifest.
            log("registro sin firma: ${message.optString("error")}")
            main.send(registerMessage(clientKey, signed = false))
            message = events.message(REPLY_MS)
        }
        // A paired TV refuses while it is still booting; that passes.
        if (message.optString("type") == "error" && clientKey != null) throw IOException("registro rechazado")
        if (message.optString("type") == "response" && message.optJSONObject("payload")?.optString("pairingType") == "PROMPT") {
            log("aviso en el televisor")
            publish(LinkState.Prompting)
            message = try {
                events.message(PROMPT_MS)
            } catch (e: IOException) {
                // Reconnecting would put a new prompt on the screen again and again.
                throw Rejected()
            }
        }
        if (message.optString("type") != "registered") {
            log("registro: ${message.optString("error")}")
            throw Rejected()
        }
        return message.optJSONObject("payload")?.optString("client-key").orEmpty().ifEmpty { clientKey.orEmpty() }
            .ifEmpty { throw Rejected() }
    }

    /** Asks and waits for the answer to that request. */
    private suspend fun Channel<WsEvent>.reply(socket: WsSocket, uri: String): JSONObject {
        socket.send(requestMessage("reply", uri))
        while (true) {
            val message = message(REPLY_MS)
            if (message.optString("id") != "reply") continue
            if (message.optString("type") == "error") throw ProtocolException(message.optString("error"))
            return message.getJSONObject("payload")
        }
    }

    private suspend fun Channel<WsEvent>.next(wait: Long) =
        withTimeoutOrNull(wait) { receive() } ?: throw SocketTimeoutException()

    private suspend fun Channel<WsEvent>.message(wait: Long): JSONObject {
        val event = next(wait)
        return if (event is WsEvent.Text) JSONObject(event.text) else throw lost(event)
    }

    private fun lost(event: WsEvent): Throwable = (event as? WsEvent.Closed)?.error ?: IOException("conexión cerrada")

    // A cancelled loop must not overwrite the state set by stop().
    private suspend fun publish(state: LinkState) {
        val context = currentCoroutineContext()
        synchronized(this) { if (context.isActive) _state.value = state }
    }
}
