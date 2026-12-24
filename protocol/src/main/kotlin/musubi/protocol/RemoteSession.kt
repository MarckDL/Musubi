package musubi.protocol

import remote.Remotemessage.RemoteAppLinkLaunchRequest
import remote.Remotemessage.RemoteConfigure
import remote.Remotemessage.RemoteDeviceInfo
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode
import remote.Remotemessage.RemoteKeyInject
import remote.Remotemessage.RemoteMessage
import remote.Remotemessage.RemotePingResponse
import remote.Remotemessage.RemoteSetActive
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

// PING | KEY | POWER | VOLUME | APP_LINK
private const val WANTED_FEATURES = 1 or 2 or 32 or 64 or 512

/** Control session (port 6466). */
class RemoteSession(private val input: InputStream, private val output: OutputStream) {
    /** Feature bits the TV declares; 0 until it sends its configuration. */
    var tvFeatures = 0
        private set
    var isOn = false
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
            message.hasRemoteError() -> throw ProtocolException("El TV devolvió un error")
        }
        return message
    }

    fun awaitStart() {
        while (!handleNext().hasRemoteStart()) Unit
    }

    fun sendKey(key: RemoteKeyCode, direction: RemoteDirection = RemoteDirection.SHORT) = send {
        setRemoteKeyInject(RemoteKeyInject.newBuilder().setKeyCode(key).setDirection(direction))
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
