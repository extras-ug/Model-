package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.util.Base64
import android.view.Surface as AndroidSurface
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.model.CallAudioClip
import com.example.data.model.CallSession
import com.example.data.repository.AudioToneSynthesizer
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

@Composable
fun IncomingCallBanner(
    call: CallSession,
    currentUserId: String,
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    val callerName = remember(call, currentUserId) { call.otherName(currentUserId) }
    val isVideo = call.callType == "VIDEO"

    LaunchedEffect(call.id) {
        val ringBytes = AudioToneSynthesizer.synthesizeRingtone()
        while (true) {
            AudioToneSynthesizer.playPreview(ringBytes)
            delay(2800L)
        }
    }
    DisposableEffect(call.id) {
        onDispose { AudioToneSynthesizer.stopPreview() }
    }

    Surface(
        color = Color(0xFF101828),
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .border(1.5.dp, if (isVideo) NeonCyan else SuccessMint, RoundedCornerShape(20.dp))
            .testTag("incoming_call_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(SuccessMint, NeonCyan))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = callerName.firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = callerName,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isVideo) "Incoming video call…" else "Incoming audio call…",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isVideo) NeonCyan else SuccessMint
                )
            }
            Surface(
                shape = CircleShape,
                color = PulseCoral,
                modifier = Modifier.size(44.dp)
            ) {
                IconButton(
                    onClick = {
                        AudioToneSynthesizer.stopPreview()
                        onDecline()
                    },
                    modifier = Modifier.testTag("incoming_decline_button")
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = "Decline call", tint = Color.White)
                }
            }
            Surface(
                shape = CircleShape,
                color = SuccessMint,
                modifier = Modifier.size(44.dp)
            ) {
                IconButton(
                    onClick = {
                        AudioToneSynthesizer.stopPreview()
                        onAnswer()
                    },
                    modifier = Modifier.testTag("incoming_answer_button")
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                        contentDescription = "Answer call",
                        tint = Color.Black
                    )
                }
            }
        }
    }
}

@Composable
fun ActiveCallOverlay(
    call: CallSession,
    currentUserId: String,
    clips: List<CallAudioClip>,
    isGuestMode: Boolean,
    onToggleMute: (Boolean) -> Unit,
    onToggleVideo: (Boolean) -> Unit,
    onSendVoiceBurst: (File, Long) -> Unit,
    onSendChime: () -> Unit,
    onEndCall: (durationSec: Long) -> Unit
) {
    BackHandler { /* keep call active until End button pressed */ }

    val context = LocalContext.current
    val otherName = remember(call, currentUserId) { call.otherName(currentUserId) }
    val otherHandle = remember(call, currentUserId) { call.otherHandle(currentUserId) }
    val isCaller = call.callerUid == currentUserId
    val isVideoCall = call.callType == "VIDEO"
    val myMuted = if (isCaller) call.callerMuted else call.calleeMuted
    val myVideoOn = if (isCaller) call.callerVideoOn else call.calleeVideoOn
    val remoteMuted = if (isCaller) call.calleeMuted else call.callerMuted
    val remoteVideoOn = if (isCaller) call.calleeVideoOn else call.callerVideoOn

    var speakerOn by remember { mutableStateOf(isVideoCall) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var expandLocalPreview by remember { mutableStateOf(isVideoCall) }
    var elapsedSec by remember(call.id) { mutableLongStateOf(0L) }
    var activityLabel by remember { mutableStateOf("") }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            Toast.makeText(context, "Camera permission denied — continuing with audio only", Toast.LENGTH_SHORT).show()
        }
    }

    val voiceRecorder = remember { ChatVoiceRecorder() }
    var isTalking by remember { mutableStateOf(false) }
    var talkElapsedMs by remember { mutableLongStateOf(0L) }

    val startTalk = {
        voiceRecorder.start(context)
            .onSuccess {
                isTalking = true
                talkElapsedMs = 0L
            }
            .onFailure {
                Toast.makeText(context, "Could not access microphone", Toast.LENGTH_SHORT).show()
            }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startTalk()
        else Toast.makeText(context, "Microphone permission is needed to talk", Toast.LENGTH_SHORT).show()
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.cancel()
            AudioToneSynthesizer.stopPreview()
        }
    }

    LaunchedEffect(isVideoCall) {
        if (isVideoCall && !hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(call.id, call.status) {
        if (call.status == "ACTIVE") {
            while (true) {
                delay(1000L)
                elapsedSec += 1L
            }
        }
    }

    LaunchedEffect(isTalking) {
        while (isTalking) {
            talkElapsedMs = voiceRecorder.elapsedMs()
            delay(150L)
            if (talkElapsedMs >= 12_000L) {
                val rec = voiceRecorder.stopAndFinalize()
                isTalking = false
                talkElapsedMs = 0L
                if (rec != null) {
                    activityLabel = "Sent voice burst (${ChatMediaHelper.formatDuration(rec.second)})"
                    onSendVoiceBurst(rec.first, rec.second)
                }
            }
        }
    }

    // Play newly arriving live audio clips (voice bursts + chime pings)
    var seenClipIds by remember(call.id) { mutableStateOf<Set<String>>(emptySet()) }
    val exoPlayer = remember(call.id) { ExoPlayer.Builder(context).build() }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    LaunchedEffect(clips) {
        val newClips = clips.filter { !seenClipIds.contains(it.id) }
        if (newClips.isNotEmpty()) {
            val isFirstLoad = seenClipIds.isEmpty()
            seenClipIds = clips.map { it.id }.toSet()
            if (!isFirstLoad) {
                newClips.filter { it.senderId != currentUserId }.forEach { clip ->
                    activityLabel = if (clip.label.isNotBlank()) "Received: ${clip.label}" else "Received live audio"
                    runCatching {
                        val bytes = Base64.decode(clip.audioBase64, Base64.NO_WRAP)
                        if (clip.mimeType.contains("wav")) {
                            AudioToneSynthesizer.playPreview(bytes)
                        } else {
                            val dir = File(context.cacheDir, "call_clips").apply { mkdirs() }
                            val temp = File(dir, "${clip.id}.m4a")
                            temp.writeBytes(bytes)
                            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(temp)))
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        }
                    }
                }
            }
        }
    }

    val pulse = rememberInfiniteTransition(label = "call_pulse")
    val ringScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "ring_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1424), ObsidianBlack, Color(0xFF091A18))
                )
            )
            .testTag("active_call_overlay")
    ) {
        // Optional fullscreen local camera preview for video calls
        if (isVideoCall && myVideoOn && hasCameraPermission && expandLocalPreview) {
            CallCameraPreview(
                useFrontCamera = useFrontCamera,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { expandLocalPreview = false }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.65f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.8f)
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top call header
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier.border(0.8.dp, ObsidianOutline, RoundedCornerShape(999.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (call.status == "ACTIVE") SuccessMint else WarningAmber)
                        )
                        Text(
                            text = when {
                                isGuestMode -> if (isVideoCall) "Video Call • Local Preview" else "Audio Call • Local Preview"
                                call.status == "RINGING" -> "Ringing…"
                                isVideoCall -> "Video Call • Live"
                                else -> "Audio Call • Live"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = otherName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (call.status == "ACTIVE") {
                        "$otherHandle • ${ChatMediaHelper.formatDuration(elapsedSec * 1000L)}"
                    } else {
                        "$otherHandle • Calling…"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (call.status == "ACTIVE") NeonCyan else MistGray
                )
                if (remoteMuted || (isVideoCall && !remoteVideoOn)) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = buildString {
                            if (remoteMuted) append("Peer muted")
                            if (remoteMuted && isVideoCall && !remoteVideoOn) append(" • ")
                            if (isVideoCall && !remoteVideoOn) append("Peer camera off")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                }
            }

            // Center visual (pulsing avatar when camera isn't fullscreen)
            if (!(isVideoCall && myVideoOn && hasCameraPermission && expandLocalPreview)) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .scale(ringScale)
                            .clip(CircleShape)
                            .background((if (isVideoCall) NeonCyan else SuccessMint).copy(alpha = 0.14f))
                    )
                    Box(
                        modifier = Modifier
                            .size(134.dp)
                            .clip(CircleShape)
                            .background((if (isVideoCall) NeonCyan else SuccessMint).copy(alpha = 0.22f))
                    )
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(SuccessMint, NeonCyan)))
                            .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = otherName.firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.Black,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Bottom activity + controls
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (activityLabel.isNotBlank() || isTalking) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.border(0.8.dp, if (isTalking) PulseCoral else ElectricViolet, RoundedCornerShape(999.dp))
                    ) {
                        Text(
                            text = if (isTalking) "Recording live burst… ${ChatMediaHelper.formatDuration(talkElapsedMs)}" else activityLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isTalking) PulseCoral else Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }

                // Live audio burst & chime quick bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isTalking) PulseCoral else ObsidianElevated.copy(alpha = 0.9f),
                        modifier = Modifier
                            .border(1.dp, if (isTalking) PulseCoral else SuccessMint, RoundedCornerShape(999.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                if (isTalking) {
                                    val rec = voiceRecorder.stopAndFinalize()
                                    isTalking = false
                                    talkElapsedMs = 0L
                                    if (rec != null) {
                                        activityLabel = "Sent voice burst (${ChatMediaHelper.formatDuration(rec.second)})"
                                        onSendVoiceBurst(rec.first, rec.second)
                                    }
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startTalk()
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                            .testTag("call_talk_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Talk",
                                tint = if (isTalking) Color.White else SuccessMint,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isTalking) "Stop & Send" else "Push Voice Burst",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ObsidianElevated.copy(alpha = 0.9f),
                        modifier = Modifier
                            .border(1.dp, ElectricViolet, RoundedCornerShape(999.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                AudioToneSynthesizer.playPreview(
                                    AudioToneSynthesizer.synthesizePreset(AudioToneSynthesizer.presets.last())
                                )
                                activityLabel = "Sent chime ping"
                                onSendChime()
                            }
                            .testTag("call_chime_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Send chime",
                                tint = ElectricViolet,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Chime",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Classic call control buttons
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = ObsidianSurface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, ObsidianOutline, RoundedCornerShape(28.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CallControlButton(
                            icon = if (myMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            label = if (myMuted) "Muted" else "Mute",
                            active = myMuted,
                            activeColor = WarningAmber,
                            testTag = "call_mute_button",
                            onClick = { onToggleMute(!myMuted) }
                        )
                        CallControlButton(
                            icon = if (speakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            label = if (speakerOn) "Speaker" else "Earpiece",
                            active = speakerOn,
                            activeColor = NeonCyan,
                            testTag = "call_speaker_button",
                            onClick = { speakerOn = !speakerOn }
                        )
                        if (isVideoCall) {
                            CallControlButton(
                                icon = if (myVideoOn && hasCameraPermission) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                label = if (myVideoOn) "Cam On" else "Cam Off",
                                active = !myVideoOn,
                                activeColor = WarningAmber,
                                testTag = "call_camera_button",
                                onClick = {
                                    if (!hasCameraPermission) {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    } else {
                                        onToggleVideo(!myVideoOn)
                                    }
                                }
                            )
                            CallControlButton(
                                icon = Icons.Rounded.Cameraswitch,
                                label = "Flip",
                                active = false,
                                activeColor = NeonCyan,
                                testTag = "call_flip_camera_button",
                                onClick = { useFrontCamera = !useFrontCamera }
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = PulseCoral,
                                modifier = Modifier.size(54.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        voiceRecorder.cancel()
                                        AudioToneSynthesizer.stopPreview()
                                        onEndCall(elapsedSec)
                                    },
                                    modifier = Modifier.testTag("call_end_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CallEnd,
                                        contentDescription = "End call",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "End",
                                style = MaterialTheme.typography.labelSmall,
                                color = PulseCoral,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Small draggable-style PiP preview when video is active but minimized
        if (isVideoCall && myVideoOn && hasCameraPermission && !expandLocalPreview) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 84.dp, end = 16.dp)
                    .width(96.dp)
                    .height(136.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.5.dp, NeonCyan, RoundedCornerShape(16.dp))
                    .clickable { expandLocalPreview = true }
            ) {
                CallCameraPreview(useFrontCamera = useFrontCamera, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun CallControlButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = CircleShape,
            color = if (active) activeColor.copy(alpha = 0.22f) else ObsidianElevated,
            modifier = Modifier
                .size(50.dp)
                .border(1.dp, if (active) activeColor else ObsidianOutline, CircleShape)
        ) {
            IconButton(onClick = onClick, modifier = Modifier.testTag(testTag)) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) activeColor else Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeColor else MistGray,
            maxLines = 1
        )
    }
}

/**
 * Lightweight Camera2 TextureView preview with full lifecycle cleanup and graceful
 * fallback when running on devices/emulators without an accessible camera.
 */
@Composable
private fun CallCameraPreview(
    useFrontCamera: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var cameraAvailable by remember { mutableStateOf(true) }

    if (!cameraAvailable) {
        Box(
            modifier = modifier.background(Color(0xFF111827)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.VideocamOff, contentDescription = "Camera unavailable", tint = MistGray)
        }
        return
    }

    val controller = remember { Camera2PreviewController(context) { cameraAvailable = false } }
    DisposableEffect(Unit) {
        onDispose { controller.release() }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        controller.start(surface, useFrontCamera)
                    }
                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit
                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        controller.release()
                        return true
                    }
                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        },
        update = { view ->
            val st = view.surfaceTexture
            if (st != null) {
                controller.switchFacingIfNeeded(st, useFrontCamera)
            }
        },
        modifier = modifier
    )
}

private class Camera2PreviewController(
    private val context: Context,
    private val onError: () -> Unit
) {
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var bgThread: HandlerThread? = null
    private var bgHandler: Handler? = null
    private var currentFront: Boolean? = null

    fun switchFacingIfNeeded(surfaceTexture: SurfaceTexture, useFront: Boolean) {
        if (currentFront != useFront) {
            release()
            start(surfaceTexture, useFront)
        }
    }

    @SuppressLint("MissingPermission")
    fun start(surfaceTexture: SurfaceTexture, useFront: Boolean) {
        currentFront = useFront
        runCatching {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val desiredFacing = if (useFront) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == desiredFacing
            } ?: manager.cameraIdList.firstOrNull() ?: run {
                onError()
                return
            }
            if (bgThread == null) {
                bgThread = HandlerThread("VibeReelCallCam").also { it.start() }
                bgHandler = Handler(bgThread!!.looper)
            }
            manager.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        cameraDevice = camera
                        runCatching {
                            surfaceTexture.setDefaultBufferSize(640, 480)
                            val previewSurface = AndroidSurface(surfaceTexture)
                            val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                addTarget(previewSurface)
                            }
                            @Suppress("DEPRECATION")
                            camera.createCaptureSession(
                                listOf(previewSurface),
                                object : CameraCaptureSession.StateCallback() {
                                    override fun onConfigured(session: CameraCaptureSession) {
                                        captureSession = session
                                        runCatching { session.setRepeatingRequest(req.build(), null, bgHandler) }
                                    }
                                    override fun onConfigureFailed(session: CameraCaptureSession) {
                                        onError()
                                    }
                                },
                                bgHandler
                            )
                        }.onFailure { onError() }
                    }
                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                        cameraDevice = null
                    }
                    override fun onError(camera: CameraDevice, error: Int) {
                        camera.close()
                        cameraDevice = null
                        onError()
                    }
                },
                bgHandler
            )
        }.onFailure { onError() }
    }

    fun release() {
        runCatching { captureSession?.close() }
        captureSession = null
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { bgThread?.quitSafely() }
        bgThread = null
        bgHandler = null
        currentFront = null
    }
}
