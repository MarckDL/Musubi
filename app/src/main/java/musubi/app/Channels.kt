package musubi.app

import remote.Remotemessage.RemoteKeyCode

/**
 * The key to send over the network. The reference TV does nothing with the channel keys, while its
 * live TV changes channel with the arrows. It does not report which app is on screen, so this holds
 * everywhere: outside live TV the CH buttons move like the arrows.
 */
fun networkKey(key: RemoteKeyCode): RemoteKeyCode = when (key) {
    RemoteKeyCode.KEYCODE_CHANNEL_UP -> RemoteKeyCode.KEYCODE_DPAD_UP
    RemoteKeyCode.KEYCODE_CHANNEL_DOWN -> RemoteKeyCode.KEYCODE_DPAD_DOWN
    else -> key
}
