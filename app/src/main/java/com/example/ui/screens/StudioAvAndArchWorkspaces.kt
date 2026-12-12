package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.LibraryVideoClip
import com.example.data.model.VibeReelCatalog
import com.example.studio.ArchitectureRoom
import com.example.studio.CreativeStudioCatalog
import com.example.studio.StudioEngine
import com.example.studio.StudioExportRecord
import com.example.studio.StudioToolId
import com.example.ui.components.ReelVideoPlayer
import com.example.ui.components.parseHexColor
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
import java.util.UUID
import kotlin.math.sin

@Composable
fun PremiereWorkspaceCard(
    isExporting: Boolean,
    latestMp4Path: String?,
    libraryClips: List<LibraryVideoClip> = VibeReelCatalog.libraryVideoClips,
    aspectRatios: List<String> = CreativeStudioCatalog.premiereAspectRatios,
    luts: List<String> = CreativeStudioCatalog.premiereLuts,
    onExportSequence: (sourceUriOrUrl: String, title: String, startPct: Int, endPct: Int, speed: Float, ratio: String, lut: String) -> Unit,
    onPostExportedToReels: (Uri) -> Unit
) {
    val activeClips = libraryClips.ifEmpty { VibeReelCatalog.libraryVideoClips }
    val activeRatios = aspectRatios.ifEmpty { CreativeStudioCatalog.premiereAspectRatios }
    val activeLuts = luts.ifEmpty { CreativeStudioCatalog.premiereLuts }

    var sequenceTitle by remember { mutableStateOf("Neon Cut") }
    var selectedSourceUrl by remember { mutableStateOf(activeClips.firstOrNull()?.videoUrl ?: VibeReelCatalog.DEFAULT_FALLBACK_VIDEO_URL) }
    var selectedClipLabel by remember { mutableStateOf(activeClips.firstOrNull()?.label ?: "Default Clip") }
    var trimStart by remember { mutableIntStateOf(5) }
    var trimEnd by remember { mutableIntStateOf(80) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var selectedRatio by remember { mutableStateOf(activeRatios.firstOrNull() ?: "9:16 Reel") }
    var selectedLut by remember { mutableStateOf(activeLuts.firstOrNull() ?: "Obsidian Contrast") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedSourceUrl = uri.toString()
            selectedClipLabel = "Device Video"
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Premiere Timeline",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricViolet,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    }
                ) {
                    Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp), tint = NeonCyan)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick", color = Color.White, maxLines = 1, softWrap = false)
                }
            }

            // Library clip quick selector
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(activeClips) { clip ->
                    FilterChip(
                        selected = selectedSourceUrl == clip.videoUrl,
                        onClick = {
                            selectedSourceUrl = clip.videoUrl
                            selectedClipLabel = clip.label
                        },
                        label = { Text(clip.label) }
                    )
                }
            }

            // Live Video Monitor
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBlack)
                    .border(1.dp, ObsidianOutline, RoundedCornerShape(14.dp))
            ) {
                ReelVideoPlayer(
                    videoUrl = selectedSourceUrl,
                    isActive = true,
                    isPausedByUser = false,
                    isMuted = true,
                    accentColor = ElectricViolet
                )
            }

            Text(
                text = "Source: $selectedClipLabel",
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan
            )

            OutlinedTextField(
                value = sequenceTitle,
                onValueChange = { sequenceTitle = it },
                label = { Text("Sequence Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Multi-track Timeline Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBlack)
                    .padding(10.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
                    val w = size.width
                    val startX = w * (trimStart / 100f)
                    val endX = w * (trimEnd / 100f).coerceAtLeast((trimStart + 5) / 100f)
                    drawRoundRect(
                        color = ElectricViolet.copy(alpha = 0.72f),
                        topLeft = Offset(startX, 4f),
                        size = Size((endX - startX).coerceAtLeast(16f), 22f)
                    )
                    drawRoundRect(
                        color = NeonCyan.copy(alpha = 0.6f),
                        topLeft = Offset(startX, 30f),
                        size = Size((endX - startX).coerceAtLeast(16f), 18f)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Trim In: $trimStart%", style = MaterialTheme.typography.labelSmall, color = MistGray)
                    Slider(
                        value = trimStart.toFloat(),
                        onValueChange = { trimStart = it.toInt().coerceAtMost(trimEnd - 5) },
                        valueRange = 0f..85f
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Trim Out: $trimEnd%", style = MaterialTheme.typography.labelSmall, color = MistGray)
                    Slider(
                        value = trimEnd.toFloat(),
                        onValueChange = { trimEnd = it.toInt().coerceAtLeast(trimStart + 5) },
                        valueRange = 15f..100f
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(activeRatios) { ratio ->
                    FilterChip(
                        selected = selectedRatio == ratio,
                        onClick = { selectedRatio = ratio },
                        label = { Text(ratio) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(activeLuts) { lut ->
                    FilterChip(
                        selected = selectedLut == lut,
                        onClick = { selectedLut = lut },
                        label = { Text(lut) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.5f, 1.0f, 1.5f, 2.0f).forEach { spd ->
                    FilterChip(
                        selected = speed == spd,
                        onClick = { speed = spd },
                        label = { Text("${spd}x") }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onExportSequence(
                            selectedSourceUrl,
                            sequenceTitle,
                            trimStart,
                            trimEnd,
                            speed,
                            selectedRatio,
                            selectedLut
                        )
                    },
                    enabled = !isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_premiere_button")
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Saving…", maxLines = 1, softWrap = false)
                    } else {
                        Icon(Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export", maxLines = 1, softWrap = false)
                    }
                }
                OutlinedButton(
                    onClick = {
                        val targetUri = if (!latestMp4Path.isNullOrBlank() && File(latestMp4Path).exists()) {
                            Uri.fromFile(File(latestMp4Path))
                        } else {
                            Uri.parse(selectedSourceUrl)
                        }
                        onPostExportedToReels(targetUri)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.VideoCall, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Post", color = Color.White, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
fun AuditionWorkspaceCard(
    latestAudioPath: String?,
    eqPresets: List<String> = CreativeStudioCatalog.auditionEqPresets,
    onExportMix: (title: String, vocal: Float, beat: Float, sfx: Float, nr: Boolean, eq: String) -> Unit,
    onRecordingSaved: (StudioExportRecord) -> Unit,
    onImportAudio: (Uri) -> Unit,
    onNotify: (String) -> Unit
) {
    val activeEqs = eqPresets.ifEmpty { CreativeStudioCatalog.auditionEqPresets }
    val context = LocalContext.current
    var mixTitle by remember { mutableStateOf("Podcast & Synth Mix") }
    var vocalGain by remember { mutableFloatStateOf(0.85f) }
    var beatGain by remember { mutableFloatStateOf(0.62f) }
    var sfxGain by remember { mutableFloatStateOf(0.42f) }
    var noiseReduction by remember { mutableStateOf(true) }
    var selectedEq by remember { mutableStateOf(activeEqs.firstOrNull() ?: "Podcast Crisp") }

    var isRecording by remember { mutableStateOf(false) }
    var activeRecordingFile by remember { mutableStateOf<File?>(null) }
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPlayback() {
        val player = mediaPlayer
        mediaPlayer = null
        isPlaying = false
        if (player != null) {
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.release() }
        }
    }

    fun startRecordingInternal() {
        val outFile = StudioEngine.createRecordingOutputFile(context)
        runCatching {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(128000)
            recorder.setAudioSamplingRate(44100)
            recorder.setOutputFile(outFile.absolutePath)
            recorder.prepare()
            recorder.start()
            mediaRecorder = recorder
            activeRecordingFile = outFile
            isRecording = true
            onNotify("Recording microphone audio...")
        }.onFailure { err ->
            onNotify(err.localizedMessage ?: "Mic unavailable on this device")
        }
    }

    fun stopRecordingInternal() {
        val rec = mediaRecorder
        val file = activeRecordingFile
        runCatching {
            rec?.stop()
            rec?.release()
        }
        mediaRecorder = null
        isRecording = false
        if (file != null && file.exists() && file.length() > 0L) {
            onRecordingSaved(
                StudioExportRecord(
                    id = UUID.randomUUID().toString(),
                    toolId = StudioToolId.AUDITION,
                    fileName = file.name,
                    filePath = file.absolutePath,
                    summary = "Recorded voice track (${(file.length() / 1024).coerceAtLeast(1)} KB)",
                    executedOnServer = false
                )
            )
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startRecordingInternal()
        } else {
            onNotify("Microphone permission denied")
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportAudio(uri)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                mediaRecorder?.release()
                mediaPlayer?.release()
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Audition Audio Mixer",
                style = MaterialTheme.typography.titleMedium,
                color = SuccessMint,
                fontWeight = FontWeight.Bold
            )

            // Mic Record + Import + Play controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (isRecording) {
                            stopRecordingInternal()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) startRecordingInternal()
                            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("audition_record_button")
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = if (isRecording) PulseCoral else SuccessMint,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isRecording) "Stop Mic" else "Record", color = Color.White)
                }

                OutlinedButton(
                    onClick = { audioPicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Import", color = Color.White)
                }

                if (!latestAudioPath.isNullOrBlank() && File(latestAudioPath).exists()) {
                    OutlinedButton(
                        onClick = {
                            if (isPlaying) {
                                stopPlayback()
                            } else {
                                runCatching {
                                    stopPlayback()
                                    val player = MediaPlayer().apply {
                                        setOnErrorListener { _, _, _ ->
                                            stopPlayback()
                                            true
                                        }
                                        setDataSource(latestAudioPath)
                                        setOnCompletionListener {
                                            isPlaying = false
                                        }
                                        prepare()
                                        start()
                                    }
                                    mediaPlayer = player
                                    isPlaying = true
                                }.onFailure {
                                    onNotify("Could not play audio file")
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isPlaying) "Stop" else "Play", color = Color.White)
                    }
                }
            }

            OutlinedTextField(
                value = mixTitle,
                onValueChange = { mixTitle = it },
                label = { Text("Mix Session Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Waveform Visualizer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBlack)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(62.dp)) {
                    val bars = 36
                    val barW = size.width / (bars * 1.4f)
                    val step = size.width / bars
                    val ampScale = ((vocalGain + beatGain + sfxGain) / 3f).coerceIn(0.2f, 1.2f)
                    for (i in 0 until bars) {
                        val wave = (0.3f + 0.7f * kotlin.math.abs(sin(i * 0.45f))) * ampScale
                        val h = (size.height * wave).coerceIn(6f, size.height)
                        val color = when {
                            i % 3 == 0 -> SuccessMint
                            i % 3 == 1 -> NeonCyan
                            else -> PulseCoral
                        }
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(i * step, (size.height - h) / 2f),
                            size = Size(barW, h)
                        )
                    }
                }
            }

            SliderControl("Track 1 • Vocals", vocalGain, 0f..1.2f) { vocalGain = it }
            SliderControl("Track 2 • Beat / Synth", beatGain, 0f..1.2f) { beatGain = it }
            SliderControl("Track 3 • SFX / Ambience", sfxGain, 0f..1.2f) { sfxGain = it }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Adaptive Noise Reduction", style = MaterialTheme.typography.titleSmall, color = Color.White)
                Switch(checked = noiseReduction, onCheckedChange = { noiseReduction = it })
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(activeEqs) { eq ->
                    FilterChip(
                        selected = selectedEq == eq,
                        onClick = { selectedEq = eq },
                        label = { Text(eq) }
                    )
                }
            }

            Button(
                onClick = { onExportMix(mixTitle, vocalGain, beatGain, sfxGain, noiseReduction, selectedEq) },
                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_audition_button")
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Render .WAV Master", color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
fun ArchitectureWorkspaceCard(
    savedProject: Triple<String, Float, Pair<Float, List<ArchitectureRoom>>>?,
    defaultRooms: List<ArchitectureRoom> = CreativeStudioCatalog.defaultArchitectureRooms,
    onProjectChanged: (projectName: String, ceilingMeters: Float, costPerSqMeterUsd: Float, rooms: List<ArchitectureRoom>) -> Unit,
    onExportBlueprintPdf: (projectName: String, rooms: List<ArchitectureRoom>, ceilingMeters: Float, costPerSqM: Float) -> Unit,
    onExportCadSvg: (projectName: String, rooms: List<ArchitectureRoom>, ceilingMeters: Float, costPerSqM: Float) -> Unit
) {
    val initialRooms = defaultRooms.ifEmpty { CreativeStudioCatalog.defaultArchitectureRooms }
    var initializedFromDb by remember { mutableStateOf(false) }
    var projectName by remember { mutableStateOf("Studio Loft") }
    var ceilingHeight by remember { mutableFloatStateOf(3.2f) }
    var costPerSqM by remember { mutableFloatStateOf(950f) }
    val rooms = remember {
        mutableStateListOf<ArchitectureRoom>().apply {
            addAll(initialRooms)
        }
    }

    LaunchedEffect(savedProject) {
        if (!initializedFromDb && savedProject != null) {
            projectName = savedProject.first
            ceilingHeight = savedProject.second
            costPerSqM = savedProject.third.first
            if (savedProject.third.second.isNotEmpty()) {
                rooms.clear()
                rooms.addAll(savedProject.third.second)
            }
            initializedFromDb = true
        }
    }

    fun persistDraft() {
        onProjectChanged(projectName, ceilingHeight, costPerSqM, rooms.toList())
    }

    var editingRoom by remember { mutableStateOf<ArchitectureRoom?>(null) }
    var showAddRoomDialog by remember { mutableStateOf(false) }

    val estimate = remember(rooms.toList(), ceilingHeight, costPerSqM) {
        StudioEngine.computeArchitectureEstimate(rooms, ceilingHeight, costPerSqM)
    }

    val textMeasurer = rememberTextMeasurer()

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CAD & Floor Plan",
                        style = MaterialTheme.typography.titleMedium,
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${rooms.size} spaces • ${"%.1f".format(estimate.totalAreaSqM)} m²",
                        style = MaterialTheme.typography.labelSmall,
                        color = MistGray,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { showAddRoomDialog = true },
                    modifier = Modifier.testTag("arch_add_room_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = NeonCyan)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Room", color = Color.White, maxLines = 1, softWrap = false)
                }
            }

            OutlinedTextField(
                value = projectName,
                onValueChange = {
                    projectName = it
                    persistDraft()
                },
                label = { Text("Project Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Responsive Auto-Scaled 2D Blueprint CAD Canvas with Room Labels
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF07101E),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF1E3A5F), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "2D BLUEPRINT (AUTO-FIT)",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BlueprintLegendDot(WarningAmber, "Door")
                            BlueprintLegendDot(NeonCyan, "Window")
                        }
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    ) {
                        // Subtle blueprint grid
                        val gridStep = 28f
                        var gx = 0f
                        while (gx <= size.width) {
                            drawLine(Color(0xFF12233E), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                            gx += gridStep
                        }
                        var gy = 0f
                        while (gy <= size.height) {
                            drawLine(Color(0xFF12233E), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                            gy += gridStep
                        }

                        if (rooms.isEmpty()) return@Canvas

                        // Pack rooms in balanced 2-column grid for narrow phone readability
                        val cols = if (rooms.size == 1) 1 else 2
                        val rows = (rooms.size + cols - 1) / cols
                        val pad = 10f
                        val cellW = (size.width - pad * (cols + 1)) / cols
                        val cellH = (size.height - pad * (rows + 1)) / rows
                        val maxRoomW = rooms.maxOf { it.widthMeters }.coerceAtLeast(1f)
                        val maxRoomL = rooms.maxOf { it.lengthMeters }.coerceAtLeast(1f)

                        rooms.forEachIndexed { idx, room ->
                            val col = idx % cols
                            val row = idx / cols
                            val boxLeft = pad + col * (cellW + pad)
                            val boxTop = pad + row * (cellH + pad)

                            val rw = (cellW * (0.68f + 0.30f * (room.widthMeters / maxRoomW))).coerceIn(cellW * 0.62f, cellW)
                            val rh = (cellH * (0.68f + 0.30f * (room.lengthMeters / maxRoomL))).coerceIn(cellH * 0.62f, cellH)
                            val left = boxLeft + (cellW - rw) / 2f
                            val top = boxTop + (cellH - rh) / 2f
                            val accent = parseHexColor(room.accentHex)

                            drawRect(
                                color = accent.copy(alpha = 0.20f),
                                topLeft = Offset(left, top),
                                size = Size(rw, rh)
                            )
                            drawRect(
                                color = accent,
                                topLeft = Offset(left, top),
                                size = Size(rw, rh),
                                style = Stroke(width = 2.5f)
                            )

                            // Door markers along bottom wall
                            val doorCount = room.doors.coerceAtMost(3)
                            for (d in 0 until doorCount) {
                                val dx = left + 10f + d * 18f
                                if (dx + 12f < left + rw) {
                                    drawLine(WarningAmber, Offset(dx, top + rh), Offset(dx + 12f, top + rh), strokeWidth = 5f)
                                }
                            }
                            // Window markers along top wall
                            val winCount = room.windows.coerceAtMost(4)
                            for (wi in 0 until winCount) {
                                val wx = left + 10f + wi * 16f
                                if (wx + 10f < left + rw) {
                                    drawLine(NeonCyan, Offset(wx, top), Offset(wx + 10f, top), strokeWidth = 5f)
                                }
                            }

                            // Room title & dimensions inside blueprint rectangle
                            val nameLayout = textMeasurer.measure(
                                text = room.name.take(12),
                                style = TextStyle(
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            val dimLayout = textMeasurer.measure(
                                text = "${room.widthMeters}×${room.lengthMeters}m",
                                style = TextStyle(
                                    color = accent,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            val textX = (left + (rw - nameLayout.size.width) / 2f).coerceAtLeast(left + 4f)
                            val textY = (top + (rh - (nameLayout.size.height + dimLayout.size.height)) / 2f).coerceAtLeast(top + 4f)
                            if (rw > 48f && rh > 30f) {
                                drawText(nameLayout, topLeft = Offset(textX, textY))
                                drawText(
                                    dimLayout,
                                    topLeft = Offset(
                                        (left + (rw - dimLayout.size.width) / 2f).coerceAtLeast(left + 4f),
                                        textY + nameLayout.size.height + 1f
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Room List with 48dp Edit & Remove touch targets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rooms.forEach { room ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, parseHexColor(room.accentHex).copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(parseHexColor(room.accentHex))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = room.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${room.widthMeters}m × ${room.lengthMeters}m • ${"%.1f".format(room.areaSqMeters)} m² • ${room.doors}D/${room.windows}W",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { editingRoom = room },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit room", tint = NeonCyan, modifier = Modifier.size(18.dp))
                            }
                            if (rooms.size > 1) {
                                IconButton(
                                    onClick = {
                                        rooms.remove(room)
                                        persistDraft()
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove room", tint = MistGray, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            SliderControl("Ceiling Height (m)", ceilingHeight, 2.4f..6.0f) {
                ceilingHeight = it
                persistDraft()
            }
            SliderControl("Build Rate ($/m²)", costPerSqM, 450f..3500f) {
                costPerSqM = it
                persistDraft()
            }

            // Responsive 2x2 BIM Takeoff Grid
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "BIM Material & Cost Takeoff",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        BimMetricTile(
                            label = "Floor Area",
                            value = "${"%.1f".format(estimate.totalAreaSqM)} m²",
                            sub = "${"%.0f".format(estimate.totalAreaSqFt)} sq ft",
                            accent = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        BimMetricTile(
                            label = "Est. Cost",
                            value = "$${"%,.0f".format(estimate.estimatedBuildCostUsd)}",
                            sub = "${"%.1f".format(ceilingHeight)}m ceiling",
                            accent = SuccessMint,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        BimMetricTile(
                            label = "Wall & Paint",
                            value = "${"%.0f".format(estimate.wallAreaSqM)} m²",
                            sub = "${estimate.estimatedPaintLiters}L paint",
                            accent = NeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                        BimMetricTile(
                            label = "Openings",
                            value = "${estimate.totalDoors}D / ${estimate.totalWindows}W",
                            sub = "${estimate.estimatedFlooringBoxes} floor boxes",
                            accent = WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onExportCadSvg(projectName, rooms.toList(), ceilingHeight, costPerSqM) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("CAD .SVG", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = { onExportBlueprintPdf(projectName, rooms.toList(), ceilingHeight, costPerSqM) },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("export_architecture_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CAD .PDF", color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }

    if (showAddRoomDialog || editingRoom != null) {
        val target = editingRoom
        var nameInput by remember(target) { mutableStateOf(target?.name ?: "Sound Control Room") }
        var widthInput by remember(target) { mutableStateOf(target?.widthMeters?.toString() ?: "4.0") }
        var lengthInput by remember(target) { mutableStateOf(target?.lengthMeters?.toString() ?: "3.5") }
        var doorsInput by remember(target) { mutableStateOf((target?.doors ?: 1).toString()) }
        var windowsInput by remember(target) { mutableStateOf((target?.windows ?: 1).toString()) }

        AlertDialog(
            onDismissRequest = {
                showAddRoomDialog = false
                editingRoom = null
            },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text(if (target == null) "Add Architectural Space" else "Edit Room Specs") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Room Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = widthInput,
                            onValueChange = { widthInput = it },
                            label = { Text("Width (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lengthInput,
                            onValueChange = { lengthInput = it },
                            label = { Text("Length (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = doorsInput,
                            onValueChange = { doorsInput = it },
                            label = { Text("Doors") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = windowsInput,
                            onValueChange = { windowsInput = it },
                            label = { Text("Windows") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                val w = widthInput.toFloatOrNull() ?: 0f
                val l = lengthInput.toFloatOrNull() ?: 0f
                val d = doorsInput.toIntOrNull()?.coerceIn(0, 12) ?: 1
                val win = windowsInput.toIntOrNull()?.coerceIn(0, 16) ?: 1
                val palette = listOf("#00F0FF", "#FF2D55", "#10B981", "#F59E0B", "#8B5CF6")
                Button(
                    onClick = {
                        if (target == null) {
                            rooms.add(
                                ArchitectureRoom(
                                    id = UUID.randomUUID().toString(),
                                    name = nameInput.trim(),
                                    widthMeters = w.coerceIn(1f, 30f),
                                    lengthMeters = l.coerceIn(1f, 30f),
                                    doors = d,
                                    windows = win,
                                    accentHex = palette[rooms.size % palette.size]
                                )
                            )
                        } else {
                            val idx = rooms.indexOfFirst { it.id == target.id }
                            if (idx >= 0) {
                                rooms[idx] = target.copy(
                                    name = nameInput.trim(),
                                    widthMeters = w.coerceIn(1f, 30f),
                                    lengthMeters = l.coerceIn(1f, 30f),
                                    doors = d,
                                    windows = win
                                )
                            }
                        }
                        persistDraft()
                        showAddRoomDialog = false
                        editingRoom = null
                    },
                    enabled = nameInput.isNotBlank() && w >= 1f && l >= 1f,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Text(if (target == null) "Add Room" else "Save Room", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddRoomDialog = false
                        editingRoom = null
                    }
                ) {
                    Text("Cancel", color = MistGray)
                }
            }
        )
    }
}

@Composable
private fun BlueprintLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(width = 10.dp, height = 4.dp)
                .background(color, RoundedCornerShape(2.dp))
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MistGray)
    }
}

@Composable
private fun BimMetricTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBlack,
        modifier = modifier.border(0.5.dp, ObsidianOutline, RoundedCornerShape(10.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MistGray, maxLines = 1)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(text = sub, style = MaterialTheme.typography.labelSmall, color = MistGray, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
