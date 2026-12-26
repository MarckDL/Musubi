package musubi.protocol

import org.json.JSONObject
import remote.Remotemessage.RemoteKeyCode

const val WEBOS_PORT = 3001

/** The payload stays as text so the signed manifest is not reordered. */
fun registerMessage(clientKey: String?, signed: Boolean): String {
    val payload = if (signed) SIGNED_PAYLOAD else UNSIGNED_PAYLOAD
    val key = clientKey?.let { ""","client-key":${JSONObject.quote(it)}""" }.orEmpty()
    return """{"type":"register","id":"register_0","payload":${payload.dropLast(1)}$key}}"""
}

fun requestMessage(id: String, uri: String, payload: JSONObject? = null, type: String = "request"): String {
    val message = JSONObject().put("type", type).put("id", id).put("uri", "ssap://$uri")
    if (payload != null) message.put("payload", payload)
    return message.toString()
}

/** Name of the key on the webOS pointer socket; null when the TV has no such button. */
fun buttonFor(key: RemoteKeyCode): String? = when (key) {
    RemoteKeyCode.KEYCODE_DPAD_UP -> "UP"
    RemoteKeyCode.KEYCODE_DPAD_DOWN -> "DOWN"
    RemoteKeyCode.KEYCODE_DPAD_LEFT -> "LEFT"
    RemoteKeyCode.KEYCODE_DPAD_RIGHT -> "RIGHT"
    RemoteKeyCode.KEYCODE_DPAD_CENTER -> "ENTER"
    RemoteKeyCode.KEYCODE_BACK -> "BACK"
    RemoteKeyCode.KEYCODE_HOME -> "HOME"
    RemoteKeyCode.KEYCODE_MENU -> "MENU"
    RemoteKeyCode.KEYCODE_VOLUME_UP -> "VOLUMEUP"
    RemoteKeyCode.KEYCODE_VOLUME_DOWN -> "VOLUMEDOWN"
    RemoteKeyCode.KEYCODE_VOLUME_MUTE -> "MUTE"
    RemoteKeyCode.KEYCODE_CHANNEL_UP -> "CHANNELUP"
    RemoteKeyCode.KEYCODE_CHANNEL_DOWN -> "CHANNELDOWN"
    RemoteKeyCode.KEYCODE_MEDIA_FAST_FORWARD -> "FASTFORWARD"
    in RemoteKeyCode.KEYCODE_0..RemoteKeyCode.KEYCODE_9 -> (key.number - RemoteKeyCode.KEYCODE_0_VALUE).toString()
    else -> null
}
