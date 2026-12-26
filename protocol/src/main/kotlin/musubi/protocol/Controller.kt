package musubi.protocol

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode
import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException

class Link(val input: InputStream, val output: OutputStream, private val socket: Closeable) : Closeable {
    override fun close() = socket.close()
}
data class TvEntry(val id: String, val title: String)
data class Volume(val level: Int, val max: Int, val muted: Boolean)
enum class Failure { UNREACHABLE, CONNECTION_LOST, NOT_PAIRED, WRONG_TV, PROTOCOL }
sealed interface LinkState {
    data object Stopped : LinkState
    data object Connecting : LinkState
    data class Connected(
        val isOn: Boolean, val volume: Volume?, val currentApp: String = "", val fieldText: String? = null,
        val voiceBegins: Int = 0,
        val voiceHeard: Int = 0,
        val vendor: String = "",
        /** What the TV itself lists; only webOS does. */
        val apps: List<TvEntry> = emptyList(),
        val inputs: List<TvEntry> = emptyList(),
        /** Network card addresses, to wake the TV later; only webOS says them. */
        val macs: List<String> = emptyList(),
    ) : LinkState
    /** The TV is showing a prompt that has to be accepted with its own remote. */
    data object Prompting : LinkState
    data class Waiting(val failure: Failure) : LinkState
    data class Failed(val failure: Failure) : LinkState
}
fun classify(error: Throwable): Failure {
    // Protobuf wraps socket errors, so certificate problems are looked for along the causes.
    val causes = generateSequence(error) { it.cause }.toList()
    if (causes.any { it is CertificateException }) return Failure.WRONG_TV
    // The TV rejects a client certificate it does not remember with a certificate alert.
    if (causes.any { it is SSLException && it.message.orEmpty().contains("certificate", ignoreCase = true) }) {
        return Failure.NOT_PAIRED
    }
    // Only unwrapped: a timeout while reading means a lost connection, not an unreachable TV.
    return when {
        error is ConnectException || error is SocketTimeoutException || error is NoRouteToHostException ->
            Failure.UNREACHABLE
        error is ProtocolException -> Failure.PROTOCOL
        else -> Failure.CONNECTION_LOST
    }
}

/** How long a press may wait to be sent before it no longer means anything. */
const val STALE_KEY_MS = 400L
private const val FIRST_RETRY_MS = 1_000L
private const val MAX_RETRY_MS = 30_000L
private const val DELETE_EVERY_MS = 20L
private const val ECHO_WAIT_MS = 1_000L

/**
 * Keeps a control session alive: connects, publishes what the TV reports and retries with
 * backoff. [open] is called for every attempt, so it can use a newly discovered address.
 */
class RemoteController(
    private val scope: CoroutineScope,
    private val open: () -> Link,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val retries: () -> Boolean = { true },
    /** Milliseconds from any fixed point. */
    private val now: () -> Long = { System.nanoTime() / 1_000_000 },
) : TvRemote {
    private val _state = MutableStateFlow<LinkState>(LinkState.Stopped)
    override val state: StateFlow<LinkState> = _state.asStateFlow()

    // One writer at a time keeps key presses in order.
    private val writes = io.limitedParallelism(1)
    private var job: Job? = null
    @Volatile private var link: Link? = null
    @Volatile private var session: RemoteSession? = null

    @Synchronized
    override fun start() {
        if (job?.isActive == true) return
        job = scope.launch(io) { run() }
    }

    @Synchronized
    override fun stop() {
        job?.cancel()
        job = null
        // Unblocks the pending read. Off the caller's thread: Android forbids network on the main one.
        val old = link
        scope.launch(io + NonCancellable) { runCatching { old?.close() } }
        link = null
        session = null
        _state.value = LinkState.Stopped
    }

    override fun sendKey(key: RemoteKeyCode, direction: RemoteDirection) {
        val pressed = now()
        write {
            // Better lost than played late: queued presses would go on after the finger left.
            // A long press and its release always go, or the TV would keep the key down.
            if (direction != RemoteDirection.SHORT || now() - pressed <= STALE_KEY_MS) it.sendKey(key, direction)
        }
    }

    override fun launchApp(link: String) = write { it.launchApp(link) }

    fun sendText(text: String) = write { it.sendText(text) }

    fun sendVoice(samples: ByteArray) = write { it.sendVoice(samples) }

    fun endVoice() = write { it.endVoice() }

    /** Makes the TV field read [text]; without a known field it just types it. */
    override fun editText(text: String) {
        val current = session ?: return
        val currentLink = link ?: return
        scope.launch(writes) {
            runCatching {
                val edit = textEdit(current.fieldText.orEmpty(), text)
                repeat(edit.deletes) {
                    current.sendKey(RemoteKeyCode.KEYCODE_DEL)
                    delay(DELETE_EVERY_MS)
                }
                // The insert must carry the counter the TV reports after the deletes.
                if (edit.deletes > 0) withTimeoutOrNull(ECHO_WAIT_MS) {
                    while (current.fieldText != edit.kept) delay(DELETE_EVERY_MS)
                }
                current.sendText(edit.insert)
            }.onFailure {
                if (it is CancellationException) throw it
                runCatching { currentLink.close() }
            }
        }
    }

    private fun write(action: (RemoteSession) -> Unit) {
        val current = session ?: return
        val currentLink = link ?: return
        scope.launch(writes) {
            // A broken pipe: closing makes the read loop fail and reconnect.
            runCatching { action(current) }.onFailure { runCatching { currentLink.close() } }
        }
    }

    private suspend fun run() {
        var retry = FIRST_RETRY_MS
        while (true) {
            publish(LinkState.Connecting)
            val failure = try {
                serve { retry = FIRST_RETRY_MS }
            } catch (e: Exception) {
                classify(e)
            }
            currentCoroutineContext().ensureActive()
            if (failure == Failure.NOT_PAIRED || failure == Failure.WRONG_TV || !retries()) {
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
        val opened = open()
        try {
            link = opened
            currentCoroutineContext().ensureActive()
            val remote = RemoteSession(opened.input, opened.output)
            remote.awaitStart()
            session = remote
            onConnected()
            while (true) {
                publish(
                    LinkState.Connected(
                        remote.isOn, remote.volume, remote.currentApp, remote.fieldText,
                        remote.voiceBegins, remote.voiceHeard, remote.tvVendor,
                    ),
                )
                remote.handleNext()
            }
        } finally {
            session = null
            runCatching { opened.close() }
        }
    }

    // A cancelled loop must not overwrite the state set by stop().
    private suspend fun publish(state: LinkState) {
        val context = currentCoroutineContext()
        synchronized(this) { if (context.isActive) _state.value = state }
    }
}
