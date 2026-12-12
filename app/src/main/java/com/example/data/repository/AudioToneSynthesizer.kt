package com.example.data.repository

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

enum class ToneWaveform {
    SINE,
    TRIANGLE,
    SQUARE,
    CHIME
}

data class ToneNote(
    val freqHz: Double,
    val durationMs: Int,
    val gapMs: Int = 25,
    val waveform: ToneWaveform = ToneWaveform.CHIME,
    val secondaryFreqHz: Double = 0.0
)

data class TonePreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val notes: List<ToneNote>,
    val durationMs: Long = AudioToneSynthesizer.totalDurationMs(notes)
)

data class PianoKey(
    val label: String,
    val freqHz: Double,
    val isSharp: Boolean = false
)

/**
 * Pure Kotlin PCM/WAV audio tone synthesizer supporting preset chimes,
 * dual-tone DTMF dial pad keys, and custom piano melodies.
 * Output is compact 16-bit mono WAV at 22,050 Hz (~44 KB/sec) for fast real-time chat sync.
 */
object AudioToneSynthesizer {
    const val SAMPLE_RATE = 22050
    const val WAV_MIME_TYPE = "audio/wav"

    val pianoKeys: List<PianoKey> = listOf(
        PianoKey("C4", 261.63),
        PianoKey("D4", 293.66),
        PianoKey("E4", 329.63),
        PianoKey("F4", 349.23),
        PianoKey("G4", 392.00),
        PianoKey("A4", 440.00),
        PianoKey("B4", 493.88),
        PianoKey("C5", 523.25)
    )

    val dtmfDigits: List<String> = listOf(
        "1", "2", "3",
        "4", "5", "6",
        "7", "8", "9",
        "*", "0", "#"
    )

    private val dtmfFrequencies: Map<String, Pair<Double, Double>> = mapOf(
        "1" to (697.0 to 1209.0),
        "2" to (697.0 to 1336.0),
        "3" to (697.0 to 1477.0),
        "4" to (770.0 to 1209.0),
        "5" to (770.0 to 1336.0),
        "6" to (770.0 to 1477.0),
        "7" to (852.0 to 1209.0),
        "8" to (852.0 to 1336.0),
        "9" to (852.0 to 1477.0),
        "*" to (941.0 to 1209.0),
        "0" to (941.0 to 1336.0),
        "#" to (941.0 to 1477.0)
    )

    val presets: List<TonePreset> = listOf(
        TonePreset(
            id = "classic_chime",
            label = "Classic Chime",
            subtitle = "Crisp greeting bell",
            notes = listOf(
                ToneNote(523.25, 190, 20, ToneWaveform.CHIME),
                ToneNote(659.25, 220, 20, ToneWaveform.CHIME),
                ToneNote(783.99, 340, 0, ToneWaveform.CHIME)
            )
        ),
        TonePreset(
            id = "cheerful_ding",
            label = "Cheerful Ding",
            subtitle = "Bright two-note ping",
            notes = listOf(
                ToneNote(659.25, 140, 30, ToneWaveform.SINE),
                ToneNote(987.77, 360, 0, ToneWaveform.CHIME)
            )
        ),
        TonePreset(
            id = "alert_pulse",
            label = "Alert Pulse",
            subtitle = "Urgent triple tap",
            notes = listOf(
                ToneNote(880.0, 120, 60, ToneWaveform.TRIANGLE),
                ToneNote(880.0, 120, 60, ToneWaveform.TRIANGLE),
                ToneNote(1046.5, 260, 0, ToneWaveform.TRIANGLE)
            )
        ),
        TonePreset(
            id = "scifi_beep",
            label = "Sci-Fi Beep",
            subtitle = "Futuristic synth blip",
            notes = listOf(
                ToneNote(440.0, 90, 15, ToneWaveform.SQUARE),
                ToneNote(659.25, 90, 15, ToneWaveform.SQUARE),
                ToneNote(1318.5, 220, 0, ToneWaveform.SINE)
            )
        ),
        TonePreset(
            id = "warm_melody",
            label = "Warm Melody",
            subtitle = "Gentle chord arpeggio",
            notes = listOf(
                ToneNote(261.63, 210, 20, ToneWaveform.TRIANGLE),
                ToneNote(329.63, 210, 20, ToneWaveform.TRIANGLE),
                ToneNote(392.00, 210, 20, ToneWaveform.TRIANGLE),
                ToneNote(523.25, 420, 0, ToneWaveform.CHIME)
            )
        ),
        TonePreset(
            id = "radar_ping",
            label = "Radar Ping",
            subtitle = "Deep harmonic pulse",
            notes = listOf(
                ToneNote(587.33, 460, 120, ToneWaveform.SINE),
                ToneNote(587.33, 300, 0, ToneWaveform.SINE)
            )
        ),
        TonePreset(
            id = "victory_fanfare",
            label = "Fanfare",
            subtitle = "Celebration sting",
            notes = listOf(
                ToneNote(523.25, 130, 25, ToneWaveform.CHIME),
                ToneNote(523.25, 130, 25, ToneWaveform.CHIME),
                ToneNote(659.25, 150, 25, ToneWaveform.CHIME),
                ToneNote(783.99, 440, 0, ToneWaveform.CHIME)
            )
        ),
        TonePreset(
            id = "soft_knock",
            label = "Call Ping",
            subtitle = "Soft attention chime",
            notes = listOf(
                ToneNote(440.0, 160, 70, ToneWaveform.SINE, secondaryFreqHz = 554.37),
                ToneNote(440.0, 240, 0, ToneWaveform.SINE, secondaryFreqHz = 659.25)
            )
        )
    )

    fun totalDurationMs(notes: List<ToneNote>): Long =
        notes.sumOf { (it.durationMs + it.gapMs).toLong() }.coerceAtLeast(0L)

    fun synthesizePreset(preset: TonePreset): ByteArray =
        synthesizeSequence(preset.notes)

    fun synthesizeSingleNote(
        freqHz: Double,
        durationMs: Int = 260,
        waveform: ToneWaveform = ToneWaveform.CHIME
    ): ByteArray = synthesizeSequence(
        listOf(ToneNote(freqHz = freqHz, durationMs = durationMs, gapMs = 0, waveform = waveform))
    )

    fun synthesizeDtmf(digit: String, durationMs: Int = 240): ByteArray {
        val pair = dtmfFrequencies[digit] ?: (697.0 to 1209.0)
        return synthesizeSequence(
            listOf(
                ToneNote(
                    freqHz = pair.first,
                    durationMs = durationMs,
                    gapMs = 20,
                    waveform = ToneWaveform.SINE,
                    secondaryFreqHz = pair.second
                )
            ),
            volume = 0.55
        )
    }

    fun synthesizeDtmfSequence(digits: String, noteMs: Int = 150, gapMs: Int = 45): ByteArray {
        val notes = digits.mapNotNull { ch ->
            val pair = dtmfFrequencies[ch.toString()] ?: return@mapNotNull null
            ToneNote(
                freqHz = pair.first,
                durationMs = noteMs,
                gapMs = gapMs,
                waveform = ToneWaveform.SINE,
                secondaryFreqHz = pair.second
            )
        }
        if (notes.isEmpty()) return synthesizePreset(presets.first())
        return synthesizeSequence(notes, volume = 0.55)
    }

    fun synthesizeRingtone(): ByteArray = synthesizeSequence(
        listOf(
            ToneNote(523.25, 220, 40, ToneWaveform.CHIME, secondaryFreqHz = 659.25),
            ToneNote(659.25, 220, 40, ToneWaveform.CHIME, secondaryFreqHz = 783.99),
            ToneNote(523.25, 320, 0, ToneWaveform.CHIME, secondaryFreqHz = 659.25)
        ),
        volume = 0.55
    )

    fun synthesizeSequence(
        notes: List<ToneNote>,
        sampleRate: Int = SAMPLE_RATE,
        volume: Double = 0.65
    ): ByteArray {
        val pcmStream = ByteArrayOutputStream()
        val safeVol = volume.coerceIn(0.05, 0.95)
        val attackSamples = (sampleRate * 0.010).toInt().coerceAtLeast(1)
        val releaseSamples = (sampleRate * 0.035).toInt().coerceAtLeast(1)

        notes.forEach { note ->
            val count = ((sampleRate.toLong() * note.durationMs.coerceAtLeast(20)) / 1000L).toInt()
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate.toDouble()
                val primary = sampleWaveform(note.waveform, note.freqHz, t)
                val raw = if (note.secondaryFreqHz > 0.0) {
                    (primary + sampleWaveform(ToneWaveform.SINE, note.secondaryFreqHz, t)) * 0.5
                } else {
                    primary
                }
                val env = when {
                    i < attackSamples -> i.toDouble() / attackSamples.toDouble()
                    i > count - releaseSamples -> ((count - i).toDouble() / releaseSamples.toDouble()).coerceAtLeast(0.0)
                    else -> {
                        if (note.waveform == ToneWaveform.CHIME) {
                            // Gentle bell decay
                            val progress = i.toDouble() / count.toDouble()
                            1.0 - (progress * 0.55)
                        } else {
                            1.0
                        }
                    }
                }
                val sampleInt = (raw * env * safeVol * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                pcmStream.write(sampleInt and 0xFF)
                pcmStream.write((sampleInt shr 8) and 0xFF)
            }
            val gapCount = ((sampleRate.toLong() * note.gapMs.coerceAtLeast(0)) / 1000L).toInt()
            repeat(gapCount * 2) { pcmStream.write(0) }
        }

        val pcmData = pcmStream.toByteArray()
        return wrapWithWavHeader(pcmData, sampleRate, channels = 1, bitsPerSample = 16)
    }

    private fun sampleWaveform(waveform: ToneWaveform, freqHz: Double, t: Double): Double {
        val phase = 2.0 * PI * freqHz * t
        return when (waveform) {
            ToneWaveform.SINE -> sin(phase)
            ToneWaveform.TRIANGLE -> {
                val cycle = (freqHz * t) % 1.0
                if (cycle < 0.25) cycle * 4.0
                else if (cycle < 0.75) 2.0 - cycle * 4.0
                else cycle * 4.0 - 4.0
            }
            ToneWaveform.SQUARE -> {
                // Softened square wave for pleasant playback
                0.7 * (if (sin(phase) >= 0.0) 1.0 else -1.0) + 0.3 * sin(phase)
            }
            ToneWaveform.CHIME -> {
                // Fundamental + subtle 2nd & 3rd bell harmonics
                0.70 * sin(phase) + 0.20 * sin(phase * 2.0) + 0.10 * sin(phase * 3.0)
            }
        }
    }

    fun wrapWithWavHeader(
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmData.size
        val totalSize = 36 + dataSize

        val out = ByteArrayOutputStream(44 + dataSize)
        fun writeAscii(s: String) {
            s.forEach { out.write(it.code) }
        }
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        writeAscii("RIFF")
        writeIntLE(totalSize)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16) // PCM chunk size
        writeShortLE(1)  // PCM format
        writeShortLE(channels)
        writeIntLE(sampleRate)
        writeIntLE(byteRate)
        writeShortLE(blockAlign)
        writeShortLE(bitsPerSample)
        writeAscii("data")
        writeIntLE(dataSize)
        out.write(pcmData)
        return out.toByteArray()
    }

    /**
     * Plays synthesized WAV bytes instantaneously via static AudioTrack
     * (avoids MediaPlayer state -38 errors on rapid preview taps).
     */
    @Volatile
    private var activeTrack: AudioTrack? = null

    fun playPreview(wavBytes: ByteArray, sampleRate: Int = SAMPLE_RATE) {
        stopPreview()
        if (wavBytes.size <= 44) return
        val pcmLen = wavBytes.size - 44
        runCatching {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)
            val bufferSize = min(pcmLen.coerceAtLeast(minBuf), 512 * 1024)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(wavBytes, 44, pcmLen)
            track.play()
            activeTrack = track
        }
    }

    fun stopPreview() {
        val old = activeTrack
        activeTrack = null
        if (old != null) {
            runCatching {
                if (old.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    old.stop()
                }
                old.release()
            }
        }
    }
}
