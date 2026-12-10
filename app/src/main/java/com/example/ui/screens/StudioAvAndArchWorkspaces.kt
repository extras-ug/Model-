package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.studio.ArchitectureRoom
import com.example.studio.CreativeStudioCatalog
import com.example.studio.StudioEngine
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
import java.util.UUID
import kotlin.math.sin

@Composable
fun PremiereWorkspaceCard(
    onExportSequence: (title: String, startPct: Int, endPct: Int, speed: Float, ratio: String, lut: String) -> Unit,
    onSendToReelCreator: () -> Unit
) {
    var sequenceTitle by remember { mutableStateOf("Midnight Neon Edit") }
    var trimStart by remember { mutableIntStateOf(10) }
    var trimEnd by remember { mutableIntStateOf(92) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var selectedRatio by remember { mutableStateOf(CreativeStudioCatalog.premiereAspectRatios[0]) }
    var selectedLut by remember { mutableStateOf(CreativeStudioCatalog.premiereLuts[0]) }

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
                text = "Premiere Timeline Pro",
                style = MaterialTheme.typography.titleMedium,
                color = ElectricViolet,
                fontWeight = FontWeight.Bold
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
                    .height(82.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBlack)
                    .padding(10.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(62.dp)) {
                    val w = size.width
                    val startX = w * (trimStart / 100f)
                    val endX = w * (trimEnd / 100f).coerceAtLeast((trimStart + 5) / 100f)
                    // Video track V1
                    drawRoundRect(
                        color = ElectricViolet.copy(alpha = 0.65f),
                        topLeft = Offset(startX, 4f),
                        size = Size((endX - startX).coerceAtLeast(16f), 24f)
                    )
                    // Audio track A1
                    drawRoundRect(
                        color = NeonCyan.copy(alpha = 0.55f),
                        topLeft = Offset(startX, 34f),
                        size = Size((endX - startX).coerceAtLeast(16f), 20f)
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
                items(CreativeStudioCatalog.premiereAspectRatios) { ratio ->
                    FilterChip(
                        selected = selectedRatio == ratio,
                        onClick = { selectedRatio = ratio },
                        label = { Text(ratio) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CreativeStudioCatalog.premiereLuts) { lut ->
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
                        onExportSequence(sequenceTitle, trimStart, trimEnd, speed, selectedRatio, selectedLut)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_premiere_button")
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export Cut")
                }
                OutlinedButton(
                    onClick = onSendToReelCreator,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.VideoCall, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Post Reel", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun AuditionWorkspaceCard(
    onExportMix: (title: String, vocal: Float, beat: Float, sfx: Float, nr: Boolean, eq: String) -> Unit
) {
    var mixTitle by remember { mutableStateOf("Late Night Podcast & Beat") }
    var vocalGain by remember { mutableFloatStateOf(0.85f) }
    var beatGain by remember { mutableFloatStateOf(0.62f) }
    var sfxGain by remember { mutableFloatStateOf(0.42f) }
    var noiseReduction by remember { mutableStateOf(true) }
    var selectedEq by remember { mutableStateOf(CreativeStudioCatalog.auditionEqPresets[0]) }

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
                    .height(86.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBlack)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(66.dp)) {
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
                items(CreativeStudioCatalog.auditionEqPresets) { eq ->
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
                Text("Export Master Mix", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ArchitectureWorkspaceCard(
    onExportBlueprint: (projectName: String, rooms: List<ArchitectureRoom>, ceilingMeters: Float) -> Unit
) {
    var projectName by remember { mutableStateOf("Creator Loft Studio") }
    var ceilingHeight by remember { mutableFloatStateOf(3.2f) }
    val rooms = remember {
        mutableStateListOf<ArchitectureRoom>().apply {
            addAll(CreativeStudioCatalog.defaultArchitectureRooms)
        }
    }
    var showAddRoomDialog by remember { mutableStateOf(false) }

    val estimate = remember(rooms.toList(), ceilingHeight) {
        StudioEngine.computeArchitectureEstimate(rooms, ceilingHeight)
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Architecture CAD & BIM",
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = { showAddRoomDialog = true },
                    modifier = Modifier.testTag("arch_add_room_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Room", color = Color.White)
                }
            }

            OutlinedTextField(
                value = projectName,
                onValueChange = { projectName = it },
                label = { Text("Blueprint Project Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Live 2D Blueprint CAD Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0B1020))
                    .border(1.dp, Color(0xFF1E3A5F), RoundedCornerShape(14.dp))
                    .padding(10.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                    // Blueprint Grid
                    val step = 24f
                    var x = 0f
                    while (x <= size.width) {
                        drawLine(Color(0xFF172542), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        x += step
                    }
                    var y = 0f
                    while (y <= size.height) {
                        drawLine(Color(0xFF172542), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += step
                    }

                    // Proportional room floor blocks
                    var curX = 8f
                    var curY = 8f
                    var rowH = 0f
                    val pxPerMeter = 18f
                    for (room in rooms) {
                        val rw = (room.widthMeters * pxPerMeter).coerceIn(48f, size.width * 0.48f)
                        val rh = (room.lengthMeters * pxPerMeter).coerceIn(42f, 92f)
                        if (curX + rw > size.width - 8f) {
                            curX = 8f
                            curY += rowH + 10f
                            rowH = 0f
                        }
                        if (curY + rh <= size.height) {
                            val accent = parseHexColor(room.accentHex)
                            drawRect(
                                color = accent.copy(alpha = 0.22f),
                                topLeft = Offset(curX, curY),
                                size = Size(rw, rh)
                            )
                            drawRect(
                                color = accent,
                                topLeft = Offset(curX, curY),
                                size = Size(rw, rh),
                                style = Stroke(width = 2.5f)
                            )
                        }
                        curX += rw + 10f
                        if (rh > rowH) rowH = rh
                    }
                }
            }

            // Room List with dimensions
            rooms.forEach { room ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(room.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(
                                text = "${room.widthMeters}m × ${room.lengthMeters}m • ${"%.1f".format(room.areaSqMeters)} m² (${"%.0f".format(room.areaSqFeet)} sq ft)",
                                style = MaterialTheme.typography.labelSmall,
                                color = parseHexColor(room.accentHex)
                            )
                        }
                        if (rooms.size > 1) {
                            IconButton(
                                onClick = { rooms.remove(room) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove room", tint = MistGray)
                            }
                        }
                    }
                }
            }

            SliderControl("Ceiling Height (m)", ceilingHeight, 2.4f..6.0f) { ceilingHeight = it }

            // BIM Material & Takeoff Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "BIM Area & Material Takeoff",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Total Floor: ${"%.1f".format(estimate.totalAreaSqM)} m² (${"%.0f".format(estimate.totalAreaSqFt)} sq ft)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                    Text(
                        text = "Wall Surface: ${"%.1f".format(estimate.wallAreaSqM)} m² • Paint: ${estimate.estimatedPaintLiters}L • Flooring: ${estimate.estimatedFlooringBoxes} boxes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
                }
            }

            Button(
                onClick = { onExportBlueprint(projectName, rooms.toList(), ceilingHeight) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_architecture_button")
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export CAD Blueprint .PDF", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showAddRoomDialog) {
        var nameInput by remember { mutableStateOf("Sound Control Room") }
        var widthInput by remember { mutableStateOf("4.0") }
        var lengthInput by remember { mutableStateOf("3.5") }
        AlertDialog(
            onDismissRequest = { showAddRoomDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Add Architectural Space") },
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
                }
            },
            confirmButton = {
                val w = widthInput.toFloatOrNull() ?: 0f
                val l = lengthInput.toFloatOrNull() ?: 0f
                val palette = listOf("#00F0FF", "#FF2D55", "#10B981", "#F59E0B", "#8B5CF6")
                Button(
                    onClick = {
                        rooms.add(
                            ArchitectureRoom(
                                id = UUID.randomUUID().toString(),
                                name = nameInput.trim(),
                                widthMeters = w.coerceIn(1f, 30f),
                                lengthMeters = l.coerceIn(1f, 30f),
                                accentHex = palette[rooms.size % palette.size]
                            )
                        )
                        showAddRoomDialog = false
                    },
                    enabled = nameInput.isNotBlank() && w >= 1f && l >= 1f,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Text("Add Room", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddRoomDialog = false }) {
                    Text("Cancel", color = MistGray)
                }
            }
        )
    }
}
