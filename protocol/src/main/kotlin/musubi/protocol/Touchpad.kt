package musubi.protocol

import remote.Remotemessage.RemoteKeyCode
import kotlin.math.abs

/** Turns finger movement into D-pad presses: the protocol has no pointer. */
class Touchpad(private val step: Float) {
    private var x = 0f
    private var y = 0f

    /** At most one key per movement, so a fast swipe cannot queue a flood of presses. */
    fun drag(dx: Float, dy: Float): RemoteKeyCode? {
        x += dx
        y += dy
        val key = when {
            maxOf(abs(x), abs(y)) < step -> return null
            abs(x) >= abs(y) -> if (x > 0) RemoteKeyCode.KEYCODE_DPAD_RIGHT else RemoteKeyCode.KEYCODE_DPAD_LEFT
            else -> if (y > 0) RemoteKeyCode.KEYCODE_DPAD_DOWN else RemoteKeyCode.KEYCODE_DPAD_UP
        }
        reset()
        return key
    }

    fun reset() {
        x = 0f
        y = 0f
    }
}
