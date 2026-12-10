package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.studio.StudioEngine
import com.example.studio.StudioExportRecord
import com.example.studio.StudioToolId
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

@Composable
fun CreativeStudioScreen(
    initialTool: StudioToolId = StudioToolId.PDF,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    onOpenCreateReel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTool by remember { mutableStateOf(initialTool) }
    var useServerMode by remember { mutableStateOf(false) }
    var serverUrl by remember { mutableStateOf("http://10.0.2.2:8787") }
    var showServerDialog by remember { mutableStateOf(false) }
    val exports = remember { mutableStateListOf<StudioExportRecord>() }
    var previewPdfPath by remember { mutableStateOf<String?>(null) }
    var previewPdfBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(previewPdfPath) {
        previewPdfBitmap = previewPdfPath?.let { StudioEngine.renderPdfPreviewBitmap(it) }
    }

    fun recordResult(result: Result<StudioExportRecord>) {
        result.onSuccess { rec ->
            exports.add(0, rec)
            onNotify(rec.summary)
            if (rec.fileName.endsWith(".pdf") && !rec.executedOnServer) {
                previewPdfPath = rec.filePath
            }
        }.onFailure { err ->
            onNotify(err.localizedMessage ?: "Studio operation failed")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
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
                Column {
                    Text(
                        text = "Creative & Arch Suite",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (useServerMode) "Server Mode: $serverUrl" else "Imported Module Mode (Local)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (useServerMode) NeonCyan else SuccessMint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
                        text = if (useServerMode) "Server" else "Files",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }
        }

        // Horizontal 6-tool Switcher (.PDF, PS, AI, PR, AU, ARCH)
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
                            fontWeight = FontWeight.Bold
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
                                        serverUrl,
                                        StudioToolId.PDF,
                                        mapOf("title" to title, "subtitle" to subtitle, "body" to body, "pageCount" to 1)
                                    )
                                } else {
                                    StudioEngine.exportPdfDocument(context, title, subtitle, body)
                                }
                                recordResult(res)
                            }
                        }
                    )

                    StudioToolId.PHOTOSHOP -> PhotoshopWorkspaceCard(
                        onExportImage = { bmp, preset, brightness, contrast, saturation ->
                            scope.launch {
                                val res = if (useServerMode) {
                                    StudioEngine.executeOnServer(
                                        serverUrl,
                                        StudioToolId.PHOTOSHOP,
                                        mapOf("preset" to preset, "brightness" to brightness, "contrast" to contrast, "saturation" to saturation)
                                    )
                                } else {
                                    StudioEngine.exportPhotoshopImage(context, bmp, preset, brightness, contrast, saturation)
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
                                        serverUrl,
                                        StudioToolId.ILLUSTRATOR,
                                        mapOf("shape" to shape.key, "label" to label, "fillHex" to fillHex, "strokeHex" to strokeHex, "strokeWidth" to strokeWidth)
                                    )
                                } else {
                                    StudioEngine.exportIllustratorSvg(context, shape, label, fillHex, strokeHex, strokeWidth)
                                }
                                recordResult(res)
                            }
                        }
                    )

                    StudioToolId.PREMIERE -> PremiereWorkspaceCard(
                        onExportSequence = { title, startPct, endPct, speed, ratio, lut ->
                            scope.launch {
                                val res = if (useServerMode) {
                                    StudioEngine.executeOnServer(
                                        serverUrl,
                                        StudioToolId.PREMIERE,
                                        mapOf("clipName" to title, "trimStart" to startPct, "trimEnd" to endPct, "speed" to speed, "aspectRatio" to ratio, "lut" to lut)
                                    )
                                } else {
                                    StudioEngine.exportPremiereSequence(context, title, startPct, endPct, speed, ratio, lut)
                                }
                                recordResult(res)
                            }
                        },
                        onSendToReelCreator = onOpenCreateReel
                    )

                    StudioToolId.AUDITION -> AuditionWorkspaceCard(
                        onExportMix = { title, vocal, beat, sfx, nr, eq ->
                            scope.launch {
                                val res = if (useServerMode) {
                                    StudioEngine.executeOnServer(
                                        serverUrl,
                                        StudioToolId.AUDITION,
                                        mapOf("mixTitle" to title, "vocalGain" to vocal, "beatGain" to beat, "sfxGain" to sfx, "noiseReduction" to nr, "eqPreset" to eq)
                                    )
                                } else {
                                    StudioEngine.exportAuditionMix(context, title, vocal, beat, sfx, nr, eq)
                                }
                                recordResult(res)
                            }
                        }
                    )

                    StudioToolId.ARCHITECTURE -> ArchitectureWorkspaceCard(
                        onExportBlueprint = { projectName, rooms, ceilingMeters ->
                            scope.launch {
                                val res = if (useServerMode) {
                                    StudioEngine.executeOnServer(
                                        serverUrl,
                                        StudioToolId.ARCHITECTURE,
                                        mapOf("projectName" to projectName, "rooms" to rooms, "ceilingHeightM" to ceilingMeters)
                                    )
                                } else {
                                    StudioEngine.exportArchitectureBlueprintPdf(context, projectName, rooms, ceilingMeters)
                                }
                                recordResult(res)
                            }
                        }
                    )
                }
            }

            if (exports.isNotEmpty()) {
                item {
                    Text(
                        text = "Studio Exports (${exports.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(exports, key = { it.id }) { rec ->
                    val accent = parseHexColor(rec.toolId.accentHex)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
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
                                    text = "${rec.summary} • ${if (rec.executedOnServer) "Server" else "Local File"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MistGray,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (rec.fileName.endsWith(".pdf") && !rec.executedOnServer) {
                                IconButton(
                                    onClick = { previewPdfPath = rec.filePath },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Preview, contentDescription = "Preview PDF", tint = NeonCyan)
                                }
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

    val pdfBmp = previewPdfBitmap
    if (previewPdfPath != null && pdfBmp != null) {
        AlertDialog(
            onDismissRequest = { previewPdfPath = null },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            title = { Text("Generated .PDF Preview") },
            text = {
                Image(
                    bitmap = pdfBmp.asImageBitmap(),
                    contentDescription = "PDF page preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianElevated)
                )
            },
            confirmButton = {
                TextButton(onClick = { previewPdfPath = null }) {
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
