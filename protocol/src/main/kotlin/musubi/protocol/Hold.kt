package musubi.protocol

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import remote.Remotemessage.RemoteDirection

private const val HOLD_AFTER_MS = 400L
// About 8 presses per second: fast enough to scroll, slow enough not to flood the TV.
private const val REPEAT_EVERY_MS = 120L

/**
 * Runs while a button is down and is cancelled on release. A tap shorter than the hold delay
 * sends nothing here; [onHeld] tells the caller to skip its own tap action.
 */
suspend fun holdKey(longPress: Boolean, onHeld: () -> Unit, send: (RemoteDirection) -> Unit) {
    delay(HOLD_AFTER_MS)
    onHeld()
    if (longPress) {
        send(RemoteDirection.START_LONG)
        try {
            awaitCancellation()
        } finally {
            send(RemoteDirection.END_LONG)
        }
    }
    while (true) {
        send(RemoteDirection.SHORT)
        delay(REPEAT_EVERY_MS)
    }
}
