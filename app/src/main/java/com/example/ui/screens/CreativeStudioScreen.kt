package com.example.ui.screens

import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.LibraryVideoClip
import com.example.data.model.StudioCatalogConfig
import com.example.data.model.VibeReelCatalog
import com.example.studio.ArchitectureRoom
import com.example.studio.StudioEngine
import com.example.studio.StudioExportRecord
import com.example.studio.StudioToolId
import com.example.ui.components.ReelVideoPlayer
import com.example.ui.components.parseHexColor
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun CreativeStudioScreen(
    initialTool: StudioToolId = StudioToolId.PDF,
    exports: List<StudioExportRecord>,
    savedArchitectureProject: Triple<String, Float, Pair<Float, List<ArchitectureRoom>>>?,
    libraryClips: List<LibraryVideoClip> = VibeReelCatalog.libraryVideoClips,
    studioCatalog: StudioCatalogConfig = StudioCatalogConfig(),
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    onSaveExport: (StudioExportRecord) -> Unit,
    onDeleteExport: (StudioExportRecord) -> Unit,
    onSaveArchitectureProject: (String, Float, Float, List<ArchitectureRoom>) -> Unit,
    onPublishVideoToReels: (Uri) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTool by remember { mutableStateOf(initialTool) }
    var useServerMode by remember { mutableStateOf(false) }
    var serverUrl by remember { mutableStateOf("http://10.0.2.2:8787") }
    var showServerDialog by remember { mutableStateOf(false) }
    var isExportingPremiere by remember { mutableStateOf(false) }

    // Previews for every file type
    var previewRecord by remember { mutableStateOf<StudioExportRecord?>(null) }
    var previewPdfPage by remember { mutableIntStateOf(0) }
    var previewPdfResult by remember { mutableStateOf<Pair<Bitmap, Int>?>(null) }
    var previewImageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewTextContent by remember { mutableStateOf<String?>(null) }

    var playingAudioId by remember { mutableStateOf<String?>(null) }
    var activeAudioPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopAudioPreview() {
        val player = activeAudioPlayer
        activeAudioPlayer = null
        playingAudioId = null
        if (player != null) {
            runCatching {
                if (player.isPlaying) player.stop()
            }
            runCatching { player.release() }
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopAudioPreview() }
    }

    LaunchedEffect(previewRecord, previewPdfPage) {
        val rec = previewRecord
        if (rec == null) {
            previewPdfResult = null
            previewImageBitmap = null
            previewTextContent = null
            return@LaunchedEffect
        }
        val path = rec.filePath
        val file = File(path)
        when {
            rec.fileName.endsWith(".pdf", ignoreCase = true) && file.exists() -> {
                previewImageBitmap = null
                previewTextContent = null
                previewPdfResult = StudioEngine.renderPdfPageBitmap(path, previewPdfPage)
            }
            (rec.fileName.endsWith(".png", ignoreCase = true) ||
                rec.fileName.endsWith(".jpg", ignoreCase = true) ||
                rec.fileName.endsWith(".jpeg", ignoreCase = true)) && file.exists() -> {
                previewPdfResult = null
                previewTextContent = null
                previewImageBitmap = StudioEngine.loadImageBitmapFromFile(path)
            }
            rec.fileName.endsWith(".svg", ignoreCase = true) && file.exists() -> {
                previewPdfResult = null
                val companionPng = File(path.replace(Regex("\\.svg$", RegexOption.IGNORE_CASE), ".png"))
                previewImageBitmap = if (companionPng.exists()) {
                    StudioEngine.loadImageBitmapFromFile(companionPng.absolutePath)
                } else null
                previewTextContent = runCatching { file.readText().take(1500) }.getOrNull()
            }
            rec.fileName.endsWith(".json", ignoreCase = true) && file.exists() -> {
                previewPdfResult = null
                previewImageBitmap = null
                previewTextContent = runCatching { file.readText().take(2000) }.getOrNull()
            }
        }
    }

    fun recordResult(result: Result<StudioExportRecord>) {
        result.onSuccess { rec ->
            onSaveExport(rec)
            onNotify(rec.summary)
            val f = File(rec.filePath)
            if (f.exists() && (
                    rec.fileName.endsWith(".pdf", ignoreCase = true) ||
                        rec.fileName.endsWith(".mp4", ignoreCase = true) ||
                        rec.fileName.endsWith(".png", ignoreCase = true) ||
                        rec.fileName.endsWith(".jpg", ignoreCase = true) ||
                        rec.fileName.endsWith(".svg", ignoreCase = true)
                    )
            ) {
                previewPdfPage = 0
                previewRecord = rec
            }
        }.onFailure { err ->
            onNotify(err.localizedMessage ?: "Studio operation failed")
        }
    }

    val latestPremierePath = remember(exports) {
        exports.firstOrNull { it.toolId == StudioToolId.PREMIERE && it.fileName.endsWith(".mp4") && File(it.filePath).exists() }?.filePath
    }
    val latestAuditionPath = remember(exports) {
        exports.firstOrNull {
            it.toolId == StudioToolId.AUDITION &&
                (it.fileName.endsWith(".wav") || it.fileName.endsWith(".m4a") || it.fileName.endsWith(".mp3")) &&
                File(it.filePath).exists()
        }?.filePath
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
    ) {
        // Header Bar (compact-phone friendly for Redmi 15c)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("studio_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Studio & CAD",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (useServerMode) "Server mode" else "Local files",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (useServerMode) NeonCyan else SuccessMint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurface,
                modifier = Modifier
                    .border(
                        1.dp,
                        if (useServerMode) NeonCyan else ObsidianOutline,
                        RoundedCornerShape(14.dp)
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showServerDialog = true }
                    .minimumInteractiveComponentSize()
                    .testTag("studio_engine_mode_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (useServerMode) Icons.Rounded.CloudQueue else Icons.Rounded.FolderCopy,
                        contentDescription = "Execution Mode",
                        tint = if (useServerMode) NeonCyan else SuccessMint,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (useServerMode) "Server" else "Local",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Horizontal 6-tool Switcher
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(StudioToolId.entries) { tool ->
                val isSelected = selectedTool == tool
                val accent = parseHexColor(tool.accentHex)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) accent.copy(alpha = 0.22f) else ObsidianSurface,
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (isSelected) accent else ObsidianOutline,
                            RoundedCornerShape(16.dp)
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { selectedTool = tool }
                        .minimumInteractiveComponentSize()
                        .testTag("studio_tool_${tool.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = toolIcon(tool),
                            contentDescription = tool.title,
                            tint = if (isSelected) accent else MistGray,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tool.shortBadge,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) Color.White else MistGray,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                when (selectedTool) {
                    StudioToolId.PDF -> PdfWorkspaceCard(
                        onExportPdf = { title, subtitle, body ->
                            scope.launch {
                                val res = if (useServerMode) {
                                    StudioEngine.executeOnServer(
                                        context,
                                        serverUrl,
                                        StudioToolId.PDF,
                                        mapOf("title" to title, "subtitle" to subtitle, "body" to body, "pageCount" to 1)
                                    )
                                } else {
                                    StudioEngine.exportPdfDocument(context, title, subtitle, body)
                                }
                                recordResult(res)
                            }
                        },
                        onImportPdf = { uri ->
                            scope.launch {
                                recordResult(StudioEngine.copyExternalPdfForPreview(context, uri))
                            }
                        }
                    )

                    StudioToolId.PHOTOSHOP -> PhotoshopWorkspaceCard(
                        psPresets = studioCatalog.psPresets,
                        onExportImage = { bmp, preset, brightness, contrast, saturation, rotation, flipX, format ->
                            scope.launch {
                                val res = if (useServerMode) {
                                    StudioEngine.executeOnServer(
                                        context,
                                        serverUrl,
                                        StudioToolId.PHOTOSHOP,
                                        mapOf(
                                            "preset" to preset,
                                            "brightness" to brightness,
                                            "contrast" to contrast,
                                            "saturation" to saturation,
                                            "rotationDegrees" to rotation,
                                            "flipHorizontal" to flipX,
                                            "format" to format
                                        )
                                    )
                                } else {
                                    StudioEngine.exportPhotoshopImage(
                                        context,
                                        bmp,
                                        preset,
                                        brightness,
                                        contrast,
                                        saturation,
                                        rotation,
                                        flipX,
                                        format
                                    )
                                }
                                recordResult(res)
                            }
                        }
                    )

                    StudioToolId.ILLUSTRATOR -> IllustratorWorkspaceCard(
                        onExportSvg = { shape, label, fillHex, strokeHex, strokeWidth ->
                            scope.launch {
                                val res = if (useServerMode) {
                                    StudioEngine.executeOnServer(
                                        context,
                                        serverUrl,
                                        StudioToolId.ILLUSTRATOR,
                                        mapOf(
                                            "shape" to shape.key,
                                            "label" to label,
                                            "fillHex" to fillHex,
                                            "strokeHex" to strokeHex,
                                            "strokeWidth" to strokeWidth
                                        )
                                    )
                                } else {
                                    StudioEngine.exportIllustratorSvg(context, shape, label, fillHex, strokeHex, strokeWidth)
                                }
                                recordResult(res)
                            }
                        }
                    )

                    StudioToolId.PREMIERE -> PremiereWorkspaceCard(
                        isExporting = isExportingPremiere,
                        latestMp4Path = latestPremierePath,
                        libraryClips = libraryClips,
                        aspectRatios = studioCatalog.premiereAspectRatios,
                        luts = studioCatalog.premiereLuts,
                        onExportSequence = { source, title, startPct, endPct, speed, ratio, lut ->
                            scope.launch {
                                isExportingPremiere = true
                                try {
                                    val res = if (useServerMode) {
                                        StudioEngine.executeOnServer(
                                            context,
                                            serverUrl,
                                            StudioToolId.PREMIERE,
                                            mapOf(
                                                "clipName" to title,
                                                "trimStart" to startPct,
                                                "trimEnd" to endPct,
                                                "speed" to speed,
                                                "aspectRatio" to ratio,
                                                "lut" to lut
                                            )
                                        )
                                    } else {
                                        StudioEngine.exportPremiereVideo(
                                            context,
                                            source,
                                            title,
                                            startPct,
                                            endPct,
                                            speed,
                                            ratio,
                                            lut
                                        )
                                    }
                                    recordResult(res)
                                } finally {
                                    isExportingPremiere = false
                                }
                            }
                        },
                        onPostExportedToReels = { uri -> onPublishVideoToReels(uri) }
                    )

                    StudioToolId.AUDITION -> AuditionWorkspaceCard(
                        latestAudioPath = latestAuditionPath,
                        eqPresets = studioCatalog.auditionEqPresets,
                        onExportMix = { title, vocal, beat, sfx, nr, eq ->
                            scope.launch {
                                val res = if (useServerMode) {
                                    StudioEngine.executeOnServer(
                                        context,
                                        serverUrl,
                                        StudioToolId.AUDITION,
                                        mapOf(
                                            "mixTitle" to title,
                                            "vocalGain" to vocal,
                                            "beatGain" to beat,
                                            "sfxGain" to sfx,
                                            "noiseReduction" to nr,
                                            "eqPreset" to eq
                                        )
                                    )
                                } else {
                                    StudioEngine.exportAuditionWav(context, title, vocal, beat, sfx, nr, eq)
                                }
                                recordResult(res)
                            }
                        },
                        onRecordingSaved = { rec ->
                            onSaveExport(rec)
                            onNotify("Saved recording ${rec.fileName}")
                        },
                        onImportAudio = { uri ->
                            val rec = StudioEngine.registerExternalAudioFile(context, uri)
                            if (rec != null) {
                                onSaveExport(rec)
                                onNotify(rec.summary)
                            } else {
                                onNotify("Failed to import audio")
                            }
                        },
                        onNotify = onNotify
                    )

                    StudioToolId.ARCHITECTURE -> ArchitectureWorkspaceCard(
                        savedProject = savedArchitectureProject,
                        defaultRooms = studioCatalog.defaultArchitectureRooms,
                        onProjectChanged = onSaveArchitectureProject,
                        onExportBlueprintPdf = { projectName, rooms, ceilingMeters, costPerSqM ->
                            scope.launch {
                                val res = if (useServerMode) {
                                    StudioEngine.executeOnServer(
                                        context,
                                        serverUrl,
                                        StudioToolId.ARCHITECTURE,
                                        mapOf(
                                            "projectName" to projectName,
                                            "rooms" to rooms,
                                            "ceilingHeightM" to ceilingMeters,
                                            "costPerSqM" to costPerSqM
                                        )
                                    )
                                } else {
                                    StudioEngine.exportArchitectureBlueprintPdf(context, projectName, rooms, ceilingMeters, costPerSqM)
                                }
                                recordResult(res)
                            }
                        },
                        onExportCadSvg = { projectName, rooms, ceilingMeters, costPerSqM ->
                            scope.launch {
                                val res = StudioEngine.exportArchitectureSvg(context, projectName, rooms, ceilingMeters, costPerSqM)
                                recordResult(res)
                            }
                        }
                    )
                }
            }

            if (exports.isNotEmpty()) {
                item {
                    Text(
                        text = "Saved Studio Files (${exports.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(exports, key = { it.id }) { rec ->
                    val accent = parseHexColor(rec.toolId.accentHex)
                    val isAudio = rec.fileName.endsWith(".wav", ignoreCase = true) ||
                        rec.fileName.endsWith(".m4a", ignoreCase = true) ||
                        rec.fileName.endsWith(".mp3", ignoreCase = true)
                    val isThisAudioPlaying = playingAudioId == rec.id
                    val localExists = File(rec.filePath).exists()

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(toolIcon(rec.toolId), contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.fileName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${rec.summary} • ${if (rec.executedOnServer) "Server" else "Saved File"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MistGray,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isAudio && localExists) {
                                IconButton(
                                    onClick = {
                                        if (isThisAudioPlaying) {
                                            stopAudioPreview()
                                        } else {
                                            runCatching {
                                                stopAudioPreview()
                                                val player = MediaPlayer().apply {
                                                    setOnErrorListener { _, _, _ ->
                                                        stopAudioPreview()
                                                        true
                                                    }
                                                    setDataSource(rec.filePath)
                                                    setOnCompletionListener { playingAudioId = null }
                                                    prepare()
                                                    start()
                                                }
                                                activeAudioPlayer = player
                                                playingAudioId = rec.id
                                            }.onFailure {
                                                onNotify("Unable to play audio file")
                                            }
                                        }
                                    },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isThisAudioPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = "Play Audio",
                                        tint = SuccessMint
                                    )
                                }
                            } else if (localExists) {
                                IconButton(
                                    onClick = {
                                        previewPdfPage = 0
                                        previewRecord = rec
                                    },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Rounded.Preview, contentDescription = "Open File", tint = NeonCyan)
                                }
                            }

                            IconButton(
                                onClick = { onDeleteExport(rec) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete File", tint = MistGray)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showServerDialog) {
        AlertDialog(
            onDismissRequest = { showServerDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Studio Execution Architecture") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Currently importing standalone module files locally. Toggle Server Mode once you start `node server/server.js`.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Run tasks on Node Server", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = useServerMode, onCheckedChange = { useServerMode = it })
                    }
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text("Server Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showServerDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = PulseCoral)
                ) {
                    Text("Done")
                }
            }
        )
    }

    // Unified Multi-Type File Viewer Dialog
    val activePreview = previewRecord
    if (activePreview != null) {
        AlertDialog(
            onDismissRequest = { previewRecord = null },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = {
                Text(
                    text = activePreview.fileName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val pdfPair = previewPdfResult
                    val imgBmp = previewImageBitmap
                    val txt = previewTextContent
                    when {
                        activePreview.fileName.endsWith(".mp4", ignoreCase = true) -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(280.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ObsidianBlack)
                            ) {
                                ReelVideoPlayer(
                                    videoUrl = Uri.fromFile(File(activePreview.filePath)).toString(),
                                    isActive = true,
                                    isPausedByUser = false,
                                    isMuted = false,
                                    accentColor = parseHexColor(activePreview.toolId.accentHex)
                                )
                            }
                            Button(
                                onClick = {
                                    val uri = Uri.fromFile(File(activePreview.filePath))
                                    previewRecord = null
                                    onPublishVideoToReels(uri)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Publish Cut to VibeReel Reels")
                            }
                        }

                        pdfPair != null -> {
                            Image(
                                bitmap = pdfPair.first.asImageBitmap(),
                                contentDescription = "PDF page preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(360.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ObsidianElevated)
                            )
                            if (pdfPair.second > 1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { if (previewPdfPage > 0) previewPdfPage-- },
                                        enabled = previewPdfPage > 0
                                    ) { Text("Prev", color = Color.White) }
                                    Text(
                                        "Page ${previewPdfPage + 1} / ${pdfPair.second}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeonCyan
                                    )
                                    OutlinedButton(
                                        onClick = { if (previewPdfPage + 1 < pdfPair.second) previewPdfPage++ },
                                        enabled = previewPdfPage + 1 < pdfPair.second
                                    ) { Text("Next", color = Color.White) }
                                }
                            }
                        }

                        imgBmp != null -> {
                            Image(
                                bitmap = imgBmp.asImageBitmap(),
                                contentDescription = "Exported image preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(320.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ObsidianElevated)
                            )
                            if (txt != null) {
                                Text(
                                    text = txt.take(360),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MistGray
                                )
                            }
                        }

                        txt != null -> {
                            Surface(
                                color = ObsidianBlack,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = txt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NeonCyan,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        else -> {
                            Text(activePreview.summary, color = MistGray)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { previewRecord = null }) {
                    Text("Close", color = NeonCyan)
                }
            }
        )
    }
}

private fun toolIcon(tool: StudioToolId): ImageVector = when (tool) {
    StudioToolId.PDF -> Icons.Rounded.PictureAsPdf
    StudioToolId.PHOTOSHOP -> Icons.Rounded.PhotoFilter
    StudioToolId.ILLUSTRATOR -> Icons.Rounded.Brush
    StudioToolId.PREMIERE -> Icons.Rounded.Movie
    StudioToolId.AUDITION -> Icons.Rounded.GraphicEq
    StudioToolId.ARCHITECTURE -> Icons.Rounded.Architecture
}
