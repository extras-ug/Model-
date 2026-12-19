package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.model.ChatMessage
import com.example.data.model.ChatUploadState
import com.example.data.repository.ChatMediaHelper
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import java.io.File
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatAttachmentSheet(
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit,
    onPickAudio: () -> Unit,
    onPickFile: () -> Unit,
    onPasteVideoLink: () -> Unit,
    onComposeTone: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Share attachment",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Synced in real time (up to 12 MB per file, or share a video link).",
                style = MaterialTheme.typography.bodySmall,
                color = MistGray
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AttachmentOptionTile(
                    icon = Icons.Rounded.Image,
                    label = "Photo",
                    tint = ElectricViolet,
                    testTag = "attach_photo_option",
                    onClick = { onDismiss(); onPickImage() }
                )
                AttachmentOptionTile(
                    icon = Icons.Rounded.Videocam,
                    label = "Video",
                    tint = PulseCoral,
                    testTag = "attach_video_option",
                    onClick = { onDismiss(); onPickVideo() }
                )
                AttachmentOptionTile(
                    icon = Icons.Rounded.AudioFile,
                    label = "Audio",
                    tint = WarningAmber,
                    testTag = "attach_audio_option",
                    onClick = { onDismiss(); onPickAudio() }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AttachmentOptionTile(
                    icon = Icons.AutoMirrored.Rounded.InsertDriveFile,
                    label = "File",
                    tint = NeonCyan,
                    testTag = "attach_file_option",
                    onClick = { onDismiss(); onPickFile() }
                )
                AttachmentOptionTile(
                    icon = Icons.Rounded.Link,
                    label = "Video Link",
                    tint = SuccessMint,
                    testTag = "attach_video_link_option",
                    onClick = { onDismiss(); onPasteVideoLink() }
                )
                AttachmentOptionTile(
                    icon = Icons.Rounded.GraphicEq,
                    label = "Tone",
                    tint = ElectricViolet,
                    testTag = "attach_tone_option",
                    onClick = { onDismiss(); onComposeTone() }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AttachmentOptionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(80.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.18f))
                .border(1.dp, tint.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun ChatUploadProgressBanner(uploadState: ChatUploadState) {
    if (!uploadState.isUploading) return
    Surface(
        color = ObsidianElevated,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .border(1.dp, SuccessMint.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = uploadState.statusLabel.ifBlank { "Uploading ${uploadState.fileName}…" },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${(uploadState.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = SuccessMint,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { uploadState.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = SuccessMint,
                trackColor = ObsidianOutline
            )
        }
    }
}

@Composable
fun ChatVoiceRecordingBar(
    elapsedMs: Long,
    onCancel: () -> Unit,
    onSend: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "rec_pulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "rec_alpha"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSurface)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("voice_recording_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = onCancel,
            modifier = Modifier
                .size(48.dp)
                .testTag("cancel_voice_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Cancel recording",
                tint = PulseCoral
            )
        }
        Surface(
            color = ObsidianElevated,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .weight(1f)
                .border(1.dp, PulseCoral.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .alpha(pulseAlpha)
                        .clip(CircleShape)
                        .background(PulseCoral)
                )
                Text(
                    text = ChatMediaHelper.formatDuration(elapsedMs),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Recording voice note…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Surface(
            shape = CircleShape,
            color = SuccessMint,
            modifier = Modifier.size(48.dp)
        ) {
            IconButton(
                onClick = onSend,
                modifier = Modifier.testTag("send_voice_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send voice note",
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ImageMessageContent(
    message: ChatMessage,
    resolvedPath: String?,
    isLoading: Boolean,
    onRequestLoad: () -> Unit,
    onOpenFullscreen: (String) -> Unit
) {
    val model = resolvedPath?.takeIf { File(it).exists() }
        ?: message.mediaUrl.takeIf { it.startsWith("http") || it.startsWith("file://") }

    LaunchedEffect(message.id, resolvedPath) {
        if (model == null && message.mediaChunkCount > 0 && !isLoading) {
            onRequestLoad()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 140.dp, max = 240.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable {
                    if (model != null) onOpenFullscreen(model) else onRequestLoad()
                },
            contentAlignment = Alignment.Center
        ) {
            if (model != null) {
                AsyncImage(
                    model = if (model.startsWith("/")) File(model) else model,
                    contentDescription = message.mediaName.ifBlank { "Shared photo" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                )
            } else if (isLoading) {
                CircularProgressIndicator(color = SuccessMint, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                    Icon(Icons.Rounded.Download, contentDescription = "Load photo", tint = NeonCyan)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Tap to load photo", style = MaterialTheme.typography.labelSmall, color = MistGray)
                }
            }
        }
        val showCaption = message.text.isNotBlank() && !message.text.startsWith("Photo •") && message.text != "Photo"
        if (showCaption) {
            Text(text = message.text, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        }
    }
}

@Composable
fun VideoMessageContent(
    message: ChatMessage,
    resolvedPath: String?,
    isLoading: Boolean,
    onRequestPlay: () -> Unit
) {
    val durationLabel = if (message.mediaDurationMs > 0L) ChatMediaHelper.formatDuration(message.mediaDurationMs) else ""
    val sizeLabel = if (message.mediaSizeBytes > 0L) ChatMediaHelper.formatFileSize(message.mediaSizeBytes) else "Stream"

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF172554), Color(0xFF0F172A), Color(0xFF1E1B4B))
                    )
                )
                .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .clickable(onClick = onRequestPlay),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = NeonCyan, strokeWidth = 2.dp, modifier = Modifier.size(30.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Loading video…", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = PulseCoral, modifier = Modifier.size(14.dp))
                    Text(
                        text = message.mediaName.ifBlank { "Video" },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = listOf(durationLabel, sizeLabel).filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        val showCaption = message.text.isNotBlank() && !message.text.startsWith("Video")
        if (showCaption) {
            Text(text = message.text, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        }
    }
}

@Composable
fun AudioMessageContent(
    message: ChatMessage,
    resolvedPath: String?,
    isLoading: Boolean,
    onRequestLoad: () -> Unit
) {
    val context = LocalContext.current
    val readyUri = remember(resolvedPath, message.mediaUrl) {
        when {
            !resolvedPath.isNullOrBlank() && File(resolvedPath).exists() -> Uri.fromFile(File(resolvedPath))
            message.mediaUrl.startsWith("file://") || message.mediaUrl.startsWith("http") -> Uri.parse(message.mediaUrl)
            else -> null
        }
    }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember(message.mediaDurationMs) { mutableLongStateOf(message.mediaDurationMs) }
    val exoPlayer = remember(message.id) { buildSafeExoPlayer(context) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY && exoPlayer.duration > 0L) {
                    totalDurationMs = exoPlayer.duration
                } else if (state == Player.STATE_ENDED) {
                    isPlaying = false
                    positionMs = 0L
                    exoPlayer.seekTo(0L)
                    exoPlayer.pause()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(readyUri) {
        if (readyUri != null) {
            exoPlayer.setMediaItem(MediaItem.fromUri(readyUri))
            exoPlayer.prepare()
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0L) totalDurationMs = exoPlayer.duration
            delay(150L)
        }
    }

    val safeTotal = totalDurationMs.coerceAtLeast(1L)
    val sliderValue = (positionMs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = SuccessMint.copy(alpha = 0.22f),
                modifier = Modifier
                    .size(44.dp)
                    .border(1.dp, SuccessMint.copy(alpha = 0.5f), CircleShape)
            ) {
                IconButton(
                    onClick = {
                        if (readyUri == null) {
                            onRequestLoad()
                        } else if (isPlaying) {
                            exoPlayer.pause()
                        } else {
                            exoPlayer.play()
                        }
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    when {
                        isLoading -> CircularProgressIndicator(
                            color = SuccessMint,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        isPlaying -> Icon(Icons.Rounded.Pause, contentDescription = "Pause audio", tint = SuccessMint)
                        readyUri == null -> Icon(Icons.Rounded.Download, contentDescription = "Download audio", tint = SuccessMint)
                        else -> Icon(Icons.Rounded.PlayArrow, contentDescription = "Play audio", tint = SuccessMint)
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Slider(
                    value = sliderValue,
                    onValueChange = { frac ->
                        if (readyUri != null && totalDurationMs > 0L) {
                            val target = (frac * totalDurationMs).toLong()
                            positionMs = target
                            exoPlayer.seekTo(target)
                        }
                    },
                    enabled = readyUri != null,
                    colors = SliderDefaults.colors(
                        thumbColor = SuccessMint,
                        activeTrackColor = SuccessMint,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isPlaying || positionMs > 0L) ChatMediaHelper.formatDuration(positionMs) else message.mediaName.ifBlank { "Voice note" },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = ChatMediaHelper.formatDuration(totalDurationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        val showCaption = message.text.isNotBlank() && !message.text.startsWith("Voice note")
        if (showCaption) {
            Text(text = message.text, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        }
    }
}

@Composable
fun FileMessageContent(
    message: ChatMessage,
    isLoading: Boolean,
    isCached: Boolean,
    onTapFile: () -> Unit
) {
    val ext = message.mediaName.substringAfterLast('.', "FILE").uppercase().take(4)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            color = Color.Black.copy(alpha = 0.28f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ObsidianOutline, RoundedCornerShape(12.dp))
                .clickable(onClick = onTapFile)
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(NeonCyan.copy(alpha = 0.18f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = ext,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message.mediaName.ifBlank { "Document" },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (message.mediaSizeBytes > 0L) append(ChatMediaHelper.formatFileSize(message.mediaSizeBytes))
                            if (isNotEmpty()) append(" • ")
                            append(if (isCached) "Tap to open" else "Tap to download")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MistGray,
                        maxLines = 1
                    )
                }
                if (isLoading) {
                    CircularProgressIndicator(color = NeonCyan, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Icon(
                        imageVector = if (isCached) Icons.AutoMirrored.Rounded.OpenInNew else Icons.Rounded.Download,
                        contentDescription = if (isCached) "Open file" else "Download file",
                        tint = NeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        val showCaption = message.text.isNotBlank() && !message.text.startsWith("File •") && message.text != "File"
        if (showCaption) {
            Text(text = message.text, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        }
    }
}

@Composable
fun ToneMessageContent(
    message: ChatMessage,
    resolvedPath: String?,
    isLoading: Boolean,
    onRequestLoad: () -> Unit
) {
    val context = LocalContext.current
    val readyUri = remember(resolvedPath, message.mediaUrl) {
        when {
            !resolvedPath.isNullOrBlank() && File(resolvedPath).exists() -> Uri.fromFile(File(resolvedPath))
            message.mediaUrl.startsWith("file://") || message.mediaUrl.startsWith("http") -> Uri.parse(message.mediaUrl)
            else -> null
        }
    }
    var isPlaying by remember { mutableStateOf(false) }
    val exoPlayer = remember(message.id) { buildSafeExoPlayer(context) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    isPlaying = false
                    exoPlayer.seekTo(0L)
                    exoPlayer.pause()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(readyUri) {
        if (readyUri != null) {
            exoPlayer.setMediaItem(MediaItem.fromUri(readyUri))
            exoPlayer.prepare()
        }
    }

    Surface(
        color = Color.Black.copy(alpha = 0.28f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ElectricViolet.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = ElectricViolet.copy(alpha = 0.24f),
                modifier = Modifier
                    .size(42.dp)
                    .border(1.dp, ElectricViolet.copy(alpha = 0.7f), CircleShape)
            ) {
                IconButton(
                    onClick = {
                        when {
                            readyUri == null -> onRequestLoad()
                            isPlaying -> exoPlayer.pause()
                            else -> exoPlayer.play()
                        }
                    },
                    modifier = Modifier.size(42.dp)
                ) {
                    when {
                        isLoading -> CircularProgressIndicator(
                            color = ElectricViolet,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        isPlaying -> Icon(Icons.Rounded.Pause, contentDescription = "Pause tone", tint = Color.White)
                        readyUri == null -> Icon(Icons.Rounded.Download, contentDescription = "Load tone", tint = ElectricViolet)
                        else -> Icon(Icons.Rounded.PlayArrow, contentDescription = "Play tone", tint = Color.White)
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(14.dp))
                    Text(
                        text = message.text.ifBlank { message.mediaName.ifBlank { "Audio Tone" } },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Tone message • ${ChatMediaHelper.formatDuration(message.mediaDurationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
            }
        }
    }
}

@Composable
fun CallMessageContent(
    message: ChatMessage,
    onCallBack: () -> Unit
) {
    val isVideo = message.mediaMimeType.contains("video") || message.text.contains("Video", ignoreCase = true)
    val isMissedOrDeclined = message.text.contains("Missed", ignoreCase = true) ||
        message.text.contains("Declined", ignoreCase = true)
    val tint = when {
        isMissedOrDeclined -> PulseCoral
        isVideo -> NeonCyan
        else -> SuccessMint
    }
    Surface(
        color = Color.Black.copy(alpha = 0.28f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(onClick = onCallBack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                    contentDescription = if (isVideo) "Video call" else "Audio call",
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = message.text.ifBlank { if (isVideo) "Video call" else "Audio call" },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Tap to call back",
                    style = MaterialTheme.typography.labelSmall,
                    color = tint
                )
            }
        }
    }
}

@Composable
fun FullscreenImageDialog(
    source: String,
    title: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack)
        ) {
            AsyncImage(
                model = if (source.startsWith("/")) File(source) else source,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(48.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}

@Composable
fun FullscreenVideoDialog(
    source: String,
    title: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val mediaUri = remember(source, context) {
        if (isMissingLocalFileUri(source)) {
            Uri.parse("android.resource://${context.packageName}/${com.example.R.raw.elijah_fallback_clip}")
        } else if (source.startsWith("/")) {
            Uri.fromFile(File(source))
        } else {
            Uri.parse(source)
        }
    }
    val exoPlayer = remember(mediaUri) {
        buildSafeExoPlayer(context).apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack)
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title.ifBlank { "Video" },
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close video", tint = Color.White)
                }
            }
        }
    }
}

@Composable
fun VideoLinkDialog(
    onDismiss: () -> Unit,
    onSend: (url: String, caption: String) -> Unit
) {
    var urlInput by remember { mutableStateOf("") }
    var captionInput by remember { mutableStateOf("") }
    val valid = urlInput.trim().startsWith("https://") || urlInput.trim().startsWith("http://")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        title = { Text("Send Video Link") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Share any direct http/https video link (MP4, WebM, etc.) for instant streaming playback.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Video URL") },
                    placeholder = { Text("https://example.com/clip.mp4") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_link_url_input")
                )
                OutlinedTextField(
                    value = captionInput,
                    onValueChange = { if (it.length <= 200) captionInput = it },
                    label = { Text("Caption (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(urlInput.trim(), captionInput.trim()) },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                modifier = Modifier.testTag("confirm_video_link_button")
            ) {
                Text("Send", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MistGray)
            }
        }
    )
}
