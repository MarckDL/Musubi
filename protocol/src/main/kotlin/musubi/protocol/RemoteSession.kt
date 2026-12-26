package musubi.protocol

import com.google.protobuf.ByteString
import remote.Remotemessage.RemoteAppLinkLaunchRequest
import remote.Remotemessage.RemoteConfigure
import remote.Remotemessage.RemoteDeviceInfo
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteEditInfo
import remote.Remotemessage.RemoteImeBatchEdit
import remote.Remotemessage.RemoteImeObject
import remote.Remotemessage.RemoteKeyCode
import remote.Remotemessage.RemoteKeyInject
import remote.Remotemessage.RemoteMessage
import remote.Remotemessage.RemotePingResponse
import remote.Remotemessage.RemoteSetActive
import remote.Remotemessage.RemoteVoiceBegin
import remote.Remotemessage.RemoteVoiceEnd
import remote.Remotemessage.RemoteVoicePayload
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

// PING | KEY | IME | VOICE | POWER | VOLUME | APP_LINK. IME is what allows typing and reports the app on screen.
private const val WANTED_FEATURES = 1 or 2 or 4 or 8 or 32 or 64 or 512

// The protocol allows 8 to 20 KB, but MediaTek TVs recognize nothing from pieces under 20 KB.
const val VOICE_CHUNK = 20 * 1024

/** Control session (port 6466). */
class RemoteSession(private val input: InputStream, private val output: OutputStream) {
    /** Feature bits the TV declares; 0 until it sends its configuration. */
    var tvFeatures = 0
        private set
    var isOn = false
        private set
    /** Maker the TV reports; blank until it sends its configuration. */
    var tvVendor = ""
        private set
    var volume: Volume? = null
        private set
    private var activeFeatures = WANTED_FEATURES

    /** Reads and answers one message. */
    fun handleNext(): RemoteMessage {
        val message = RemoteMessage.parseDelimitedFrom(input) ?: throw EOFException("El TV cerró la conexión")
        when {
            message.hasRemoteConfigure() -> {
                tvFeatures = message.remoteConfigure.code1
                tvVendor = message.remoteConfigure.deviceInfo.vendor
                activeFeatures = WANTED_FEATURES and tvFeatures
                send {
                    setRemoteConfigure(
                        RemoteConfigure.newBuilder().setCode1(activeFeatures).setDeviceInfo(
                            RemoteDeviceInfo.newBuilder().setUnknown1(1).setUnknown2("1")
                                .setPackageName("atvremote").setAppVersion("1.0.0"),
                        ),
                    )
                }
            }
            message.hasRemoteSetActive() ->
                send { setRemoteSetActive(RemoteSetActive.newBuilder().setActive(activeFeatures)) }
            message.hasRemotePingRequest() ->
                send { setRemotePingResponse(RemotePingResponse.newBuilder().setVal1(message.remotePingRequest.val1)) }
            message.hasRemoteStart() -> isOn = message.remoteStart.started
            message.hasRemoteSetVolumeLevel() -> message.remoteSetVolumeLevel.let {
                volume = Volume(it.volumeLevel, it.volumeMax, it.volumeMuted)
            }
            message.hasRemoteImeKeyInject() -> message.remoteImeKeyInject.let {
                currentApp = it.appInfo.appPackage
                imeCounter = it.appInfo.counter
                fieldCounter = it.textFieldStatus.counterField
                hasImeCounter = imeCounter != 0
                hasFieldCounter = fieldCounter != 0
                fieldText = if (hasFieldCounter) it.textFieldStatus.value else null
            }
            message.hasRemoteImeShowRequest() && message.remoteImeShowRequest.hasRemoteTextFieldStatus() -> {
                fieldCounter = message.remoteImeShowRequest.remoteTextFieldStatus.counterField
                fieldText = message.remoteImeShowRequest.remoteTextFieldStatus.value
                hasFieldCounter = true
            }
            message.hasRemoteImeBatchEdit() -> message.remoteImeBatchEdit.let {
                if (!hasImeCounter) imeCounter = it.imeCounter
                if (!hasFieldCounter) fieldCounter = it.fieldCounter
            }
            // The TV's answer to KEYCODE_SEARCH; it listens once the same id comes back.
            message.hasRemoteVoicePayload() -> voiceHeard++
            message.hasRemoteVoiceBegin() -> {
                val id = message.remoteVoiceBegin.sessionId
                send { setRemoteVoiceBegin(RemoteVoiceBegin.newBuilder().setSessionId(id)) }
                voiceSession = id
                voiceBegins++
            }
            // remote_error falls through: the TV refused one request (a link it cannot open), not the session.
        }
        return message
    }

    /** How many times the TV has opened its microphone on this connection. */
    var voiceBegins = 0
        private set
    /** How many times the TV has said it heard the end of what was spoken. */
    @Volatile var voiceHeard = 0
        private set
    @Volatile private var voiceSession: Int? = null

    /** 16-bit mono PCM at 8 kHz, in pieces of 20 KB (see [VOICE_CHUNK]); dropped unless the TV is listening. */
    fun sendVoice(samples: ByteArray) {
        val id = voiceSession ?: return
        send {
            setRemoteVoicePayload(
                RemoteVoicePayload.newBuilder().setSessionId(id).setSamples(ByteString.copyFrom(samples)),
            )
        }
    }

    fun endVoice() {
        val id = voiceSession ?: return
        voiceSession = null
        send { setRemoteVoiceEnd(RemoteVoiceEnd.newBuilder().setSessionId(id)) }
    }

    fun awaitStart() {
        while (!handleNext().hasRemoteStart()) Unit
    }

    /** Content of the field focused on the TV; null when the TV has not announced one. */
    @Volatile var fieldText: String? = null
        private set
    var currentApp = ""
        private set
    // The TV expects these back with any text, to know which field it goes into.
    @Volatile private var imeCounter = 0
    @Volatile private var fieldCounter = 0
    private var hasImeCounter = false
    private var hasFieldCounter = false
    fun sendKey(key: RemoteKeyCode, direction: RemoteDirection = RemoteDirection.SHORT) = send {
        setRemoteKeyInject(RemoteKeyInject.newBuilder().setKeyCode(key).setDirection(direction))
    }

    /** Inserts [text] into the field focused on the TV; the TV ignores it if there is none. */
    fun sendText(text: String) {
        if (text.isEmpty()) return
        val field = RemoteImeObject.newBuilder().setStart(text.length).setEnd(text.length).setValue(text)
        send {
            setRemoteImeBatchEdit(
                RemoteImeBatchEdit.newBuilder().setImeCounter(imeCounter).setFieldCounter(fieldCounter)
                    .addEditInfo(RemoteEditInfo.newBuilder().setInsert(1).setTextFieldStatus(field)),
            )
        }
    }

    fun launchApp(link: String) = send {
        setRemoteAppLinkLaunchRequest(RemoteAppLinkLaunchRequest.newBuilder().setAppLink(link))
    }

    @Synchronized
    private fun send(fill: RemoteMessage.Builder.() -> Unit) {
        RemoteMessage.newBuilder().apply(fill).build().writeDelimitedTo(output)
        output.flush()
    }
}
