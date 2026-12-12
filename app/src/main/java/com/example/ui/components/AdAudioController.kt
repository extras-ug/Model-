package com.example.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

data class AdAudioState(
    val isVoiceSpeaking: Boolean,
    val isMusicPlaying: Boolean,
    val replayVoiceover: () -> Unit
)

/**
 * Guarantees real audible audio (looping synthesized commercial jingle + spoken TTS voiceover)
 * on every sponsored ad card, even when the underlying video clip has no embedded audio track.
 */
@Composable
fun rememberAdAudioController(
    slotId: String,
    narrationScript: String,
    isActive: Boolean,
    isPausedByUser: Boolean,
    isMuted: Boolean
): AdAudioState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var jingleFile by remember { mutableStateOf<File?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isMusicPlaying by remember { mutableStateOf(false) }

    var ttsReady by remember { mutableStateOf(false) }
    var isVoiceSpeaking by remember { mutableStateOf(false) }
    var replayToken by remember(slotId) { mutableStateOf(0) }
    var hasSpokenForSlot by remember(slotId) { mutableStateOf(false) }

    val shouldPlay = isActive && !isPausedByUser && !isMuted

    // Prepare cached looping commercial jingle WAV once
    LaunchedEffect(context) {
        jingleFile = withContext(Dispatchers.IO) {
            ensureAdJingleWav(context)
        }
    }

    // Initialize Android TextToSpeech once per ad instance
    val tts = remember(slotId) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                try {
                    val langResult = instance?.setLanguage(Locale.US)
                    if (langResult != TextToSpeech.LANG_MISSING_DATA &&
                        langResult != TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        instance?.setSpeechRate(0.98f)
                        instance?.setPitch(1.0f)
                        instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                isVoiceSpeaking = true
                            }

                            override fun onDone(utteranceId: String?) {
                                isVoiceSpeaking = false
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                isVoiceSpeaking = false
                            }
                        })
                        ttsReady = true
                    }
                } catch (_: Exception) {
                    ttsReady = false
                }
            }
        }
        instance
    }

    var playerHasStarted by remember(jingleFile, slotId) { mutableStateOf(false) }
    var playerHasError by remember(jingleFile, slotId) { mutableStateOf(false) }

    // Prepare looping MediaPlayer for the jingle audio bed
    DisposableEffect(jingleFile, slotId) {
        val file = jingleFile
        var player: MediaPlayer? = null
        playerHasStarted = false
        playerHasError = false
        if (file != null && file.exists()) {
            try {
                player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setOnErrorListener { _, _, _ ->
                        playerHasError = true
                        isMusicPlaying = false
                        true
                    }
                    setDataSource(file.absolutePath)
                    isLooping = true
                    setVolume(0.38f, 0.38f)
                    prepare()
                }
                mediaPlayer = player
            } catch (_: Exception) {
                runCatching { player?.release() }
                player = null
                mediaPlayer = null
                playerHasError = true
            }
        }
        onDispose {
            if (player != null) {
                if (playerHasStarted && !playerHasError) {
                    runCatching {
                        if (player.isPlaying) {
                            player.stop()
                        }
                    }
                }
                runCatching { player.release() }
            }
            if (mediaPlayer === player) {
                mediaPlayer = null
            }
            playerHasStarted = false
            isMusicPlaying = false
        }
    }

    // Sync MediaPlayer playback & duck volume while voiceover speaks
    LaunchedEffect(mediaPlayer, shouldPlay, isVoiceSpeaking, playerHasError) {
        val player = mediaPlayer ?: return@LaunchedEffect
        if (playerHasError) {
            isMusicPlaying = false
            return@LaunchedEffect
        }
        try {
            val targetVol = if (isVoiceSpeaking) 0.16f else 0.42f
            player.setVolume(targetVol, targetVol)
            if (shouldPlay) {
                if (!player.isPlaying) {
                    player.start()
                    playerHasStarted = true
                }
                isMusicPlaying = true
            } else {
                if (playerHasStarted && player.isPlaying) {
                    player.pause()
                }
                isMusicPlaying = false
            }
        } catch (_: Exception) {
            playerHasError = true
            isMusicPlaying = false
        }
    }

    // Speak ad copy via TextToSpeech when ad becomes active & unmuted
    LaunchedEffect(ttsReady, shouldPlay, narrationScript, replayToken) {
        if (!shouldPlay) {
            try {
                tts.stop()
            } catch (_: Exception) {
            }
            isVoiceSpeaking = false
            return@LaunchedEffect
        }
        if (ttsReady && (!hasSpokenForSlot || replayToken > 0)) {
            hasSpokenForSlot = true
            try {
                tts.speak(
                    narrationScript,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "vibereel_ad_$slotId"
                )
            } catch (_: Exception) {
                isVoiceSpeaking = false
            }
        }
    }

    // Lifecycle guard: pause audio cleanly when app goes to background
    DisposableEffect(lifecycleOwner, mediaPlayer, tts) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    val player = mediaPlayer
                    if (player != null && playerHasStarted && !playerHasError) {
                        runCatching {
                            if (player.isPlaying) {
                                player.pause()
                            }
                        }
                    }
                    isMusicPlaying = false
                    runCatching { tts.stop() }
                    isVoiceSpeaking = false
                }
                Lifecycle.Event.ON_RESUME -> {
                    val player = mediaPlayer
                    if (shouldPlay && player != null && !playerHasError) {
                        runCatching {
                            if (!player.isPlaying) {
                                player.start()
                                playerHasStarted = true
                            }
                            isMusicPlaying = true
                        }.onFailure {
                            playerHasError = true
                            isMusicPlaying = false
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(tts) {
        onDispose {
            try {
                tts.stop()
                tts.shutdown()
            } catch (_: Exception) {
            }
            isVoiceSpeaking = false
        }
    }

    return AdAudioState(
        isVoiceSpeaking = isVoiceSpeaking && shouldPlay,
        isMusicPlaying = isMusicPlaying && shouldPlay,
        replayVoiceover = {
            if (ttsReady && !isMuted && !isPausedByUser) {
                replayToken++
            }
        }
    )
}

@Composable
fun AdAudioEqualizerBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "ad_eq")
    val p1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val p2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val p3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(480, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq3"
    )
    val p4 by transition.animateFloat(
        initialValue = 0.75f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(390, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq4"
    )
    val bars = if (isPlaying) listOf(p1, p2, p3, p4) else listOf(0.25f, 0.25f, 0.25f, 0.25f)
    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        bars.forEach { level ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((14f * level).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

/**
 * Generates an upbeat, warm 6.4-second looping PCM WAV commercial audio bed in app cache.
 */
private fun ensureAdJingleWav(context: Context): File? {
    return try {
        val outFile = File(context.cacheDir, "vibereel_ad_jingle_v1.wav")
        if (outFile.exists() && outFile.length() > 44L) return outFile

        val sampleRate = 22_050
        val durationSec = 6.4
        val totalSamples = (sampleRate * durationSec).toInt()
        val dataBytes = totalSamples * 2 // 16-bit mono

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }.array()

        // Four modern uplifting chords (Fmaj7 -> G6 -> Em7 -> Am7), 1.6s each
        val chords = arrayOf(
            doubleArrayOf(174.61, 220.00, 261.63, 329.63),
            doubleArrayOf(196.00, 246.94, 293.66, 329.63),
            doubleArrayOf(164.81, 196.00, 246.94, 293.66),
            doubleArrayOf(220.00, 261.63, 329.63, 392.00)
        )
        val arp = doubleArrayOf(523.25, 659.25, 587.33, 659.25, 783.99, 659.25, 587.33, 523.25)

        val pcmBuffer = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        val samplesPerChord = (sampleRate * 1.6).toInt()
        val samplesPerStep = (sampleRate * 0.4).toInt()

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val chordIdx = (i / samplesPerChord).coerceIn(0, chords.lastIndex)
            val chordPos = (i % samplesPerChord).toDouble() / samplesPerChord
            val chord = chords[chordIdx]

            // Soft pad envelope
            val padEnv = sin(chordPos * PI).coerceIn(0.0, 1.0)
            var pad = 0.0
            for (f in chord) {
                pad += sin(2.0 * PI * f * t) * 0.08
            }
            pad *= (0.55 + 0.45 * padEnv)

            // Gentle plucked chime melody
            val stepIdx = (i / samplesPerStep) % arp.size
            val stepT = (i % samplesPerStep).toDouble() / sampleRate
            val chimeFreq = arp[stepIdx]
            val chimeEnv = exp(-stepT * 5.2)
            val chime = (sin(2.0 * PI * chimeFreq * t) + 0.3 * sin(4.0 * PI * chimeFreq * t)) * 0.10 * chimeEnv

            // Warm subtle pulse bass on downbeats
            val bassEnv = exp(-((i % (samplesPerStep * 2)).toDouble() / sampleRate) * 4.0)
            val bass = sin(2.0 * PI * (chord[0] * 0.5) * t) * 0.14 * bassEnv

            // Smooth crossfade at loop boundaries
            val fadeIn = (i.toDouble() / (sampleRate * 0.06)).coerceIn(0.0, 1.0)
            val fadeOut = ((totalSamples - 1 - i).toDouble() / (sampleRate * 0.06)).coerceIn(0.0, 1.0)
            val mixed = ((pad + chime + bass) * fadeIn * fadeOut).coerceIn(-0.92, 0.92)
            pcmBuffer.putShort((mixed * Short.MAX_VALUE).toInt().toShort())
        }

        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            fos.write(pcmBuffer.array())
        }
        outFile
    } catch (_: Exception) {
        null
    }
}
