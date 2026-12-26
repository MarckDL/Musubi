package musubi.app

import remote.Remotemessage.RemoteDirection
import remote.Remotemessage.RemoteKeyCode

const val IR_CARRIER_HZ = 38_000

/** NEC timing in microseconds: leader, the bytes least significant bit first, and a closing mark. */
fun necPattern(vararg bytes: Int): IntArray {
    val pattern = mutableListOf(9000, 4500)
    for (byte in bytes) for (bit in 0..7) {
        pattern += 562
        pattern += if (byte shr bit and 1 == 1) 1687 else 562
    }
    pattern += 562
    return pattern.toIntArray()
}

/** Infrared cannot ask the TV what it is, so the user says which remote to imitate. */
enum class IrBrand(val title: String, internal val address: Int, internal val address2: Int) {
    HISENSE("Hisense", 0x00, 0xBF),
    LG("LG", 0x04, 0xFB),
}

/**
 * LG's own "power on": it leaves a TV that is already on as it is, unlike the power key. Hisense has no
 * equivalent we know of.
 */
const val LG_POWER_ON = 0xC4

/** A command of that brand's remote: NEC with its two address bytes. */
fun irCommand(brand: IrBrand, command: Int): IntArray =
    necPattern(brand.address, brand.address2, command, command xor 0xFF)

// From the Hisense remotes of Flipper-IRDB (CC0), tried on the reference TV.
private val hisenseCommands = mapOf(
    RemoteKeyCode.KEYCODE_POWER to 0x0D,
    RemoteKeyCode.KEYCODE_TV_INPUT to 0x12,
    RemoteKeyCode.KEYCODE_MENU to 0x14,
    RemoteKeyCode.KEYCODE_DPAD_CENTER to 0x15,
    RemoteKeyCode.KEYCODE_DPAD_UP to 0x16,
    RemoteKeyCode.KEYCODE_DPAD_DOWN to 0x17,
    RemoteKeyCode.KEYCODE_DPAD_RIGHT to 0x18,
    RemoteKeyCode.KEYCODE_DPAD_LEFT to 0x19,
    RemoteKeyCode.KEYCODE_HOME to 0x20,
    RemoteKeyCode.KEYCODE_BACK to 0x48,
    RemoteKeyCode.KEYCODE_VOLUME_UP to 0x44,
    RemoteKeyCode.KEYCODE_VOLUME_DOWN to 0x43,
    RemoteKeyCode.KEYCODE_VOLUME_MUTE to 0x0E,
    RemoteKeyCode.KEYCODE_CHANNEL_UP to 0x4A,
    RemoteKeyCode.KEYCODE_CHANNEL_DOWN to 0x4B,
    RemoteKeyCode.KEYCODE_MEDIA_FAST_FORWARD to 0x59,
    // Digit n is command n.
) + digits(first = 0x00)

// From the LG remotes of Flipper-IRDB (CC0); not yet tried on a TV.
private val lgCommands = mapOf(
    RemoteKeyCode.KEYCODE_POWER to 0x08,
    RemoteKeyCode.KEYCODE_TV_INPUT to 0x0B,
    RemoteKeyCode.KEYCODE_MENU to 0x43,
    RemoteKeyCode.KEYCODE_DPAD_CENTER to 0x44,
    RemoteKeyCode.KEYCODE_DPAD_UP to 0x40,
    RemoteKeyCode.KEYCODE_DPAD_DOWN to 0x41,
    RemoteKeyCode.KEYCODE_DPAD_RIGHT to 0x06,
    RemoteKeyCode.KEYCODE_DPAD_LEFT to 0x07,
    RemoteKeyCode.KEYCODE_HOME to 0x7C,
    RemoteKeyCode.KEYCODE_BACK to 0x28,
    RemoteKeyCode.KEYCODE_VOLUME_UP to 0x02,
    RemoteKeyCode.KEYCODE_VOLUME_DOWN to 0x03,
    RemoteKeyCode.KEYCODE_VOLUME_MUTE to 0x09,
    RemoteKeyCode.KEYCODE_CHANNEL_UP to 0x00,
    RemoteKeyCode.KEYCODE_CHANNEL_DOWN to 0x01,
    RemoteKeyCode.KEYCODE_MEDIA_FAST_FORWARD to 0x8E,
) + digits(first = 0x10)

/** Both brands number the digit keys in a row. */
private fun digits(first: Int) =
    (0..9).associate { RemoteKeyCode.forNumber(RemoteKeyCode.KEYCODE_0_VALUE + it) to first + it }

private const val PERIOD_US = 108_000
private const val REPEATS = 7

/**
 * What to emit for a key event, or null when there is nothing to send. Holding is one burst, the
 * frame and NEC repeat codes for about a second: the emitter has no "until released".
 */
fun irPattern(brand: IrBrand, key: RemoteKeyCode, direction: RemoteDirection): IntArray? {
    val commands = when (brand) {
        IrBrand.HISENSE -> hisenseCommands
        IrBrand.LG -> lgCommands
    }
    val command = commands[key] ?: return null
    if (direction == RemoteDirection.END_LONG) return null
    val frame = irCommand(brand, command)
    if (direction != RemoteDirection.START_LONG) return frame
    val pattern = frame.toMutableList()
    var spent = frame.sum()
    repeat(REPEATS) {
        pattern += PERIOD_US - spent
        val code = listOf(9000, 2250, 562)
        pattern += code
        spent = code.sum()
    }
    return pattern.toIntArray()
}
