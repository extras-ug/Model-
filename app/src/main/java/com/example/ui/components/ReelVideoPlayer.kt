package com.example.ui.components

import android.content.Context
import android.net.Uri
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import com.example.R
import com.example.data.model.VibeReelCatalog
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
internal fun buildSafeRenderersFactory(context: Context): DefaultRenderersFactory {
    val safeCodecSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
        val decoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
            mimeType,
            requiresSecureDecoder,
            requiresTunnelingDecoder
        )
        if (mimeType == MimeTypes.VIDEO_H264 && decoders.any { it.name.startsWith("c2.goldfish.", ignoreCase = true) }) {
            // The Android emulator's c2.goldfish.h264.decoder rejects odd dimensions (e.g. 853x480)
            // with BAD_VALUE (0xffffffea) during configure(). Prefer software AVC decoders first on
            // emulators while keeping hardware decoders prioritized on physical devices.
            val (goldfish, others) = decoders.partition {
                it.name.startsWith("c2.goldfish.", ignoreCase = true)
            }
            others + goldfish
        } else {
            decoders
        }
    }
    return DefaultRenderersFactory(context)
        .setEnableDecoderFallback(true)
        .setMediaCodecSelector(safeCodecSelector)
}

@OptIn(UnstableApi::class)
internal fun buildSafeExoPlayer(context: Context): ExoPlayer {
    return ExoPlayer.Builder(context, buildSafeRenderersFactory(context)).build()
}

internal fun extractLocalFilePath(rawUri: String): String? {
    val trimmed = rawUri.trim()
    return when {
        trimmed.startsWith("file:", ignoreCase = true) -> {
            runCatching { java.net.URI(trimmed).path }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: run {
                    val afterScheme = trimmed.substring(5).removePrefix("//")
                    afterScheme.substringBefore('?').substringBefore('#')
                }
        }
        trimmed.startsWith("/") -> trimmed.substringBefore('?').substringBefore('#')
        else -> null
    }
}

internal fun isMissingLocalFileUri(rawUri: String): Boolean {
    val path = extractLocalFilePath(rawUri) ?: return false
    if (path.isBlank()) return true
    val file = java.io.File(path)
    return !file.exists() || !file.isFile || file.length() <= 0L
}

@OptIn(UnstableApi::class)
@Composable
fun ReelVideoPlayer(
    videoUrl: String,
    isActive: Boolean,
    isPausedByUser: Boolean,
    isMuted: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onProgressChanged: (Float) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val localFallbackUri = remember(context) {
        "android.resource://${context.packageName}/${R.raw.elijah_fallback_clip}"
    }
    val resolvedPrimaryUrl = remember(videoUrl, localFallbackUri) {
        val candidate = VibeReelCatalog.resolvePlayableVideoUrl(videoUrl)
        if (isMissingLocalFileUri(candidate)) localFallbackUri else candidate
    }

    var retryToken by remember(resolvedPrimaryUrl) { mutableIntStateOf(0) }
    var useLocalFallback by remember(resolvedPrimaryUrl) {
        mutableStateOf(resolvedPrimaryUrl == localFallbackUri)
    }
    var isBuffering by remember(resolvedPrimaryUrl) { mutableStateOf(true) }
    var hasVideoError by remember(resolvedPrimaryUrl) { mutableStateOf(false) }

    val exoPlayer = remember(resolvedPrimaryUrl, retryToken) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("ElijahApp/1.0 (Android; Media3 ExoPlayer)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(8_000)
            .setReadTimeoutMs(12_000)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)

        ExoPlayer.Builder(context, buildSafeRenderersFactory(context))
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                setMediaItem(MediaItem.fromUri(Uri.parse(resolvedPrimaryUrl)))
                prepare()
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE
                if (playbackState == Player.STATE_READY) {
                    hasVideoError = false
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!useLocalFallback) {
                    useLocalFallback = true
                    hasVideoError = false
                    isBuffering = true
                    exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(localFallbackUri)))
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = isActive && !isPausedByUser
                } else {
                    hasVideoError = true
                    isBuffering = false
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> {
                    if (isActive && !isPausedByUser) exoPlayer.play()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isActive, isPausedByUser, exoPlayer) {
        exoPlayer.playWhenReady = isActive && !isPausedByUser
        if (isActive && !isPausedByUser) {
            exoPlayer.play()
        } else {
            exoPlayer.pause()
        }
    }

    LaunchedEffect(isMuted, exoPlayer) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(isActive, isPausedByUser, exoPlayer) {
        while (isActive) {
            val duration = exoPlayer.duration
            val pos = exoPlayer.currentPosition
            if (duration > 0L) {
                onProgressChanged((pos.toFloat() / duration.toFloat()).coerceIn(0f, 1f))
            }
            delay(120L)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        accentColor.copy(alpha = 0.28f),
                        ObsidianBlack,
                        accentColor.copy(alpha = 0.18f)
                    )
                )
            )
    ) {
        var aspectRatio by remember { mutableFloatStateOf(9f / 16f) }

        DisposableEffect(exoPlayer) {
            val sizeListener = object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.height > 0 && videoSize.width > 0) {
                        aspectRatio = videoSize.width.toFloat() / videoSize.height.toFloat()
                    }
                }
            }
            exoPlayer.addListener(sizeListener)
            onDispose { exoPlayer.removeListener(sizeListener) }
        }

        androidx.compose.runtime.key(exoPlayer) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    AspectRatioFrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        val textureView = TextureView(ctx).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        }
                        addView(textureView)
                        exoPlayer.setVideoTextureView(textureView)
                    }
                },
                update = { frame ->
                    frame.setAspectRatio(aspectRatio)
                }
            )
        }

        AnimatedVisibility(
            visible = isBuffering && isActive && !hasVideoError,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            CircularProgressIndicator(
                color = NeonCyan,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(36.dp)
            )
        }

        if (hasVideoError && isActive) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = PulseCoral,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "Unable to stream video right now",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                    Text(
                        text = "Check your connection or pick a local clip from Create.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
                    OutlinedButton(
                        onClick = {
                            useLocalFallback = false
                            hasVideoError = false
                            isBuffering = true
                            retryToken++
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry Playback")
                    }
                }
            }
        }
    }
}

@Composable
fun SpinningSoundDisc(
    isSpinning: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "disc_spin")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "disc_angle"
    )

    Box(
        modifier = modifier
            .size(46.dp)
            .rotate(if (isSpinning) angle else 0f)
            .clip(CircleShape)
            .background(
                Brush.sweepGradient(
                    listOf(
                        ObsidianElevated,
                        accentColor.copy(alpha = 0.7f),
                        ObsidianBlack,
                        PulseCoral.copy(alpha = 0.6f),
                        ObsidianElevated
                    )
                )
            )
            .border(2.dp, Color.White.copy(alpha = 0.3f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(ObsidianBlack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

fun parseHexColor(hex: String, fallback: Color = PulseCoral): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

fun formatCompactCount(count: Long): String {
    return when {
        count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000.0)
        count >= 1_000 -> String.format("%.1fK", count / 1_000.0)
        else -> count.toString()
    }
}
