package musubi.protocol

import remote.Remotemessage.RemoteKeyCode
import java.text.Normalizer

private val symbols = mapOf(
    ' ' to RemoteKeyCode.KEYCODE_SPACE,
    ',' to RemoteKeyCode.KEYCODE_COMMA,
    '.' to RemoteKeyCode.KEYCODE_PERIOD,
    '-' to RemoteKeyCode.KEYCODE_MINUS,
    '\'' to RemoteKeyCode.KEYCODE_APOSTROPHE,
    '@' to RemoteKeyCode.KEYCODE_AT,
    '/' to RemoteKeyCode.KEYCODE_SLASH,
)

/**
 * The keys a hardware keyboard would press for [text], for apps that draw their own keyboard and
 * take no text. Keys carry no accents or case, and what has no key is left out.
 */
fun keysFor(text: String): List<RemoteKeyCode> =
    Normalizer.normalize(text, Normalizer.Form.NFD).lowercase().mapNotNull { char ->
        when (char) {
            in 'a'..'z' -> RemoteKeyCode.forNumber(RemoteKeyCode.KEYCODE_A_VALUE + (char - 'a'))
            in '0'..'9' -> RemoteKeyCode.forNumber(RemoteKeyCode.KEYCODE_0_VALUE + (char - '0'))
            else -> symbols[char]
        }
    }
