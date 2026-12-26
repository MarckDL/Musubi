package musubi.protocol

import kotlinx.coroutines.flow.StateFlow
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode

/** What the screens can ask of a TV reached over the network. */
interface TvRemote {
    val state: StateFlow<LinkState>
    fun start()
    fun stop()
    fun sendKey(key: RemoteKeyCode, direction: RemoteDirection = RemoteDirection.SHORT)
    fun launchApp(link: String)
    /** Makes what is being typed on the TV read [text]; safe to call on every keystroke. */
    fun editText(text: String)
    /** A new round of typing: what was typed before is no longer this app's to delete. */
    fun forgetTyped()
}
