package musubi.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode

class InfraredTest {
    @Test fun `builds a NEC frame with each byte least significant bit first`() {
        val pattern = necPattern(0x01, 0x80, 0x00, 0xFF)
        assertEquals(2 + 32 * 2 + 1, pattern.size)
        assertArrayEquals(intArrayOf(9000, 4500, 562, 1687, 562, 562), pattern.copyOfRange(0, 6))
        // Second byte 0x80: only its last bit is a one.
        assertArrayEquals(intArrayOf(562, 562, 562, 1687), pattern.copyOfRange(30, 34))
        assertEquals(562, pattern.last())
    }

    @Test fun `sends a key as its command and its inverse at the TV address`() {
        assertArrayEquals(
            necPattern(0x00, 0xBF, 0x44, 0xBB),
            irPattern(RemoteKeyCode.KEYCODE_VOLUME_UP, RemoteDirection.SHORT),
        )
        assertNull(irPattern(RemoteKeyCode.KEYCODE_A, RemoteDirection.SHORT))
        assertNull(irPattern(RemoteKeyCode.KEYCODE_DPAD_CENTER, RemoteDirection.END_LONG))
    }

    @Test fun `digits are the commands of the same number`() {
        assertArrayEquals(irCommand(0x00), irPattern(RemoteKeyCode.KEYCODE_0, RemoteDirection.SHORT))
        assertArrayEquals(irCommand(0x07), irPattern(RemoteKeyCode.KEYCODE_7, RemoteDirection.SHORT))
    }

    @Test fun `a long press follows the frame with repeat codes every 108 ms`() {
        val frame = necPattern(0x00, 0xBF, 0x15, 0xEA)
        val held = irPattern(RemoteKeyCode.KEYCODE_DPAD_CENTER, RemoteDirection.START_LONG)!!
        assertArrayEquals(frame, held.copyOfRange(0, frame.size))
        assertEquals(108_000, held.copyOfRange(0, frame.size + 1).sum())
        assertArrayEquals(intArrayOf(9000, 2250, 562), held.copyOfRange(frame.size + 1, frame.size + 4))
        assertEquals(562, held.last())
        // Long enough for the TV to see a long press, within what the emitter accepts.
        assertTrue(held.sum() in 700_000..2_000_000)
    }
}
