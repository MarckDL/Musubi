package musubi.protocol

import kotlinx.coroutines.delay

/** How long one [VOICE_CHUNK] of 16-bit mono at 8 kHz lasts. */
private const val CHUNK_MS = 640L
private const val MAX_WAIT_CHUNKS = 10
private const val TAIL_CHUNKS = 4

/**
 * What follows the last spoken piece: silence until the TV reports it heard the end, and a couple
 * of seconds more. Ending the session earlier cancels what was asked.
 */
suspend fun finishVoice(heard: () -> Boolean, send: (ByteArray) -> Unit) {
    suspend fun silence() {
        send(ByteArray(VOICE_CHUNK))
        delay(CHUNK_MS)
    }
    var waited = 0
    while (!heard() && waited++ < MAX_WAIT_CHUNKS) silence()
    repeat(TAIL_CHUNKS) { silence() }
}
