@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package musubi.protocol

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import remote.Remotemessage.RemoteDirection
import kotlin.test.Test
import kotlin.test.assertEquals

class HoldTest {
    private val sent = mutableListOf<RemoteDirection>()
    private var held = false

    @Test fun `a short tap sends nothing and is left to the click`() = runTest {
        val press = launch { holdKey(longPress = false, onHeld = { held = true }, send = sent::add) }
        advanceTimeBy(399)
        press.cancel()
        runCurrent()
        assertEquals(emptyList(), sent)
        assertEquals(false, held)
    }

    @Test fun `repeats the key at a steady rate until released`() = runTest {
        val press = launch { holdKey(longPress = false, onHeld = { held = true }, send = sent::add) }
        advanceTimeBy(400 + 2 * 120 + 1)
        press.cancel()
        advanceTimeBy(1_000)
        assertEquals(List(3) { RemoteDirection.SHORT }, sent)
        assertEquals(true, held)
    }

    @Test fun `stops repeating after ten seconds even if no release ever comes`() = runTest {
        val press = launch { holdKey(longPress = false, onHeld = { held = true }, send = sent::add) }
        advanceTimeBy(60_000)
        assertEquals(80, sent.size)
        assertEquals(true, press.isCompleted)
    }

    @Test fun `long press starts once and ends on release`() = runTest {
        val press = launch { holdKey(longPress = true, onHeld = { held = true }, send = sent::add) }
        advanceTimeBy(2_000)
        assertEquals(listOf(RemoteDirection.START_LONG), sent)
        press.cancel()
        runCurrent()
        assertEquals(listOf(RemoteDirection.START_LONG, RemoteDirection.END_LONG), sent)
    }
}
