@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package musubi.protocol

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VoiceEndTest {
    @Test fun `sends silence until the TV heard the end and then a little more`() = runTest {
        val sent = mutableListOf<ByteArray>()
        finishVoice(heard = { sent.size >= 2 }) { sent += it }
        assertEquals(6, sent.size)
        assertTrue(sent.all { piece -> piece.size == VOICE_CHUNK && piece.all { it == 0.toByte() } })
        // One piece lasts 640 ms and they go out in real time.
        assertEquals(6 * 640, testScheduler.currentTime)
    }

    @Test fun `gives up waiting for a TV that never answers`() = runTest {
        var sent = 0
        finishVoice(heard = { false }) { sent++ }
        assertEquals(14, sent)
    }
}
