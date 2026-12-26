package musubi.app

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import musubi.protocol.VOICE_CHUNK

private const val RATE = 8_000
private const val READ = 1024
private const val MAX_CHUNKS = 24 // about 15 seconds

/**
 * Records 16-bit mono PCM while [keepGoing] says so and hands it over in the pieces the TV accepts;
 * the last one is completed with silence. Nothing is stored.
 */
@SuppressLint("MissingPermission")
fun recordVoice(keepGoing: () -> Boolean, chunk: (ByteArray) -> Unit) {
    val format = AudioFormat.ENCODING_PCM_16BIT
    val smallest = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, format)
    val recorder = AudioRecord(
        MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, format,
        maxOf(smallest, 2 * VOICE_CHUNK),
    )
    try {
        recorder.startRecording()
        var sent = 0
        while (keepGoing() && sent < MAX_CHUNKS) {
            val data = ByteArray(VOICE_CHUNK)
            var filled = 0
            // Small reads, so that stopping is felt at once.
            while (filled < VOICE_CHUNK && keepGoing()) {
                val read = recorder.read(data, filled, minOf(READ, VOICE_CHUNK - filled))
                check(read > 0) { "El micrófono no entrega audio" }
                filled += read
            }
            if (filled > 0) chunk(data)
            sent++
        }
    } finally {
        recorder.release()
    }
}
