package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.AudioToneSynthesizer
import com.example.data.repository.ChatMediaHelper
import com.example.data.repository.ToneNote
import com.example.data.repository.TonePreset
import com.example.data.repository.ToneWaveform
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioToneComposerSheet(
    onDismiss: () -> Unit,
    onSendTone: (wavBytes: ByteArray, fileName: String, durationMs: Long, label: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedPreset by remember { mutableStateOf<TonePreset>(AudioToneSynthesizer.presets.first()) }
    var dtmfSequence by remember { mutableStateOf("") }
    var melodyNotes by remember { mutableStateOf<List<Pair<String, ToneNote>>>(emptyList()) }
    var melodyWaveform by remember { mutableStateOf(ToneWaveform.CHIME) }
    var customLabel by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose { AudioToneSynthesizer.stopPreview() }
    }

    val currentSummary: Pair<String, Long> = remember(selectedTab, selectedPreset, dtmfSequence, melodyNotes) {
        when (selectedTab) {
            0 -> selectedPreset.label to selectedPreset.durationMs
            1 -> {
                val label = if (dtmfSequence.isBlank()) "Select dial tones" else "Dial tone $dtmfSequence"
                label to (dtmfSequence.length * 195L)
            }
            else -> {
                val label = if (melodyNotes.isEmpty()) "Tap keys to compose" else melodyNotes.joinToString("-") { it.first }
                label to AudioToneSynthesizer.totalDurationMs(melodyNotes.map { it.second })
            }
        }
    }

    val canSend = when (selectedTab) {
        0 -> true
        1 -> dtmfSequence.isNotEmpty()
        else -> melodyNotes.isNotEmpty()
    }

    fun buildWav(): Triple<ByteArray, String, Long> = when (selectedTab) {
        0 -> Triple(
            AudioToneSynthesizer.synthesizePreset(selectedPreset),
            "tone_${selectedPreset.id}.wav",
            selectedPreset.durationMs
        )
        1 -> {
            val safe = dtmfSequence.ifBlank { "1" }
            Triple(
                AudioToneSynthesizer.synthesizeDtmfSequence(safe),
                "tone_dtmf_${System.currentTimeMillis()}.wav",
                safe.length * 195L
            )
        }
        else -> {
            val notes = melodyNotes.map { it.second }
            Triple(
                AudioToneSynthesizer.synthesizeSequence(notes),
                "tone_melody_${System.currentTimeMillis()}.wav",
                AudioToneSynthesizer.totalDurationMs(notes)
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            AudioToneSynthesizer.stopPreview()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ElectricViolet.copy(alpha = 0.2f))
                            .border(1.dp, ElectricViolet.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Audio Tone Composer",
                            tint = ElectricViolet
                        )
                    }
                    Column {
                        Text(
                            text = "Audio Tone Message",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Synthesize a chime, dial tone, or melody",
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGray
                        )
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ObsidianElevated,
                contentColor = Color.White,
                indicator = { positions ->
                    if (selectedTab < positions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(positions[selectedTab]),
                            color = NeonCyan
                        )
                    }
                },
                modifier = Modifier.clip(RoundedCornerShape(12.dp))
            ) {
                listOf("Presets", "Dial Pad", "Melody").forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = title,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedTab == idx) NeonCyan else MistGray
                            )
                        }
                    )
                }
            }

            when (selectedTab) {
                0 -> PresetToneGrid(
                    presets = AudioToneSynthesizer.presets,
                    selected = selectedPreset,
                    onSelectAndPreview = { preset ->
                        selectedPreset = preset
                        AudioToneSynthesizer.playPreview(AudioToneSynthesizer.synthesizePreset(preset))
                    }
                )

                1 -> DtmfDialPadSection(
                    sequence = dtmfSequence,
                    onTapDigit = { digit ->
                        if (dtmfSequence.length < 16) {
                            dtmfSequence += digit
                        }
                        AudioToneSynthesizer.playPreview(AudioToneSynthesizer.synthesizeDtmf(digit))
                    },
                    onBackspace = {
                        if (dtmfSequence.isNotEmpty()) dtmfSequence = dtmfSequence.dropLast(1)
                    },
                    onClear = { dtmfSequence = "" }
                )

                else -> MelodyComposerSection(
                    notes = melodyNotes,
                    waveform = melodyWaveform,
                    onWaveformChange = { melodyWaveform = it },
                    onTapKey = { label, freq ->
                        if (melodyNotes.size < 16) {
                            val note = ToneNote(freqHz = freq, durationMs = 240, gapMs = 25, waveform = melodyWaveform)
                            melodyNotes = melodyNotes + (label to note)
                        }
                        AudioToneSynthesizer.playPreview(
                            AudioToneSynthesizer.synthesizeSingleNote(freq, durationMs = 240, waveform = melodyWaveform)
                        )
                    },
                    onBackspace = {
                        if (melodyNotes.isNotEmpty()) melodyNotes = melodyNotes.dropLast(1)
                    },
                    onClear = { melodyNotes = emptyList() }
                )
            }

            OutlinedTextField(
                value = customLabel,
                onValueChange = { if (it.length <= 48) customLabel = it },
                label = { Text("Tone label (optional)") },
                placeholder = { Text(currentSummary.first, color = MistGray) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ObsidianElevated,
                    unfocusedContainerColor = ObsidianElevated,
                    focusedBorderColor = ElectricViolet,
                    unfocusedBorderColor = ObsidianOutline,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tone_label_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val (bytes, _, _) = buildWav()
                        AudioToneSynthesizer.playPreview(bytes)
                    },
                    enabled = canSend,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("tone_preview_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Preview tone",
                        tint = if (canSend) NeonCyan else MistGray
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = ChatMediaHelper.formatDuration(currentSummary.second),
                        color = if (canSend) NeonCyan else MistGray
                    )
                }

                Button(
                    onClick = {
                        val (bytes, fileName, durationMs) = buildWav()
                        val defaultTitle = when (selectedTab) {
                            0 -> selectedPreset.label
                            1 -> "Dial Tone ($dtmfSequence)"
                            else -> "Melody (${melodyNotes.joinToString("-") { it.first }})"
                        }
                        val finalLabel = customLabel.trim().ifBlank { defaultTitle }
                        AudioToneSynthesizer.stopPreview()
                        onSendTone(bytes, fileName, durationMs, finalLabel)
                        onDismiss()
                    },
                    enabled = canSend,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("send_tone_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send tone",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Tone", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PresetToneGrid(
    presets: List<TonePreset>,
    selected: TonePreset,
    onSelectAndPreview: (TonePreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { preset ->
                    val isSelected = preset.id == selected.id
                    val accent = if (isSelected) NeonCyan else ObsidianOutline
                    Surface(
                        color = if (isSelected) NeonCyan.copy(alpha = 0.14f) else ObsidianElevated,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, accent, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectAndPreview(preset) }
                            .testTag("tone_preset_${preset.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = if (isSelected) NeonCyan else ElectricViolet,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${preset.subtitle} • ${ChatMediaHelper.formatDuration(preset.durationMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DtmfDialPadSection(
    sequence: String,
    onTapDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            color = ObsidianElevated,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ObsidianOutline, RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sequence.ifBlank { "Tap keys to compose dial tone" },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (sequence.isBlank()) MistGray else WarningAmber,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onBackspace, enabled = sequence.isNotEmpty()) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", tint = MistGray)
                }
                IconButton(onClick = onClear, enabled = sequence.isNotEmpty()) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear", tint = PulseCoral)
                }
            }
        }

        AudioToneSynthesizer.dtmfDigits.chunked(3).forEach { rowDigits ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowDigits.forEach { digit ->
                    Surface(
                        color = ObsidianElevated,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .border(1.dp, ObsidianOutline, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onTapDigit(digit) }
                            .testTag("dtmf_key_$digit")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = digit,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MelodyComposerSection(
    notes: List<Pair<String, ToneNote>>,
    waveform: ToneWaveform,
    onWaveformChange: (ToneWaveform) -> Unit,
    onTapKey: (label: String, freqHz: Double) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ToneWaveform.entries.forEach { wf ->
                val selected = wf == waveform
                FilterChip(
                    selected = selected,
                    onClick = { onWaveformChange(wf) },
                    label = {
                        Text(
                            wf.name.lowercase().replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricViolet.copy(alpha = 0.28f),
                        selectedLabelColor = Color.White,
                        containerColor = ObsidianElevated,
                        labelColor = MistGray
                    )
                )
            }
        }

        Surface(
            color = ObsidianElevated,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ObsidianOutline, RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (notes.isEmpty()) "Tap piano notes below (up to 16)" else notes.joinToString(" • ") { it.first },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (notes.isEmpty()) MistGray else NeonCyan,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onBackspace, enabled = notes.isNotEmpty()) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Undo note", tint = MistGray)
                }
                IconButton(onClick = onClear, enabled = notes.isNotEmpty()) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear melody", tint = PulseCoral)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            AudioToneSynthesizer.pianoKeys.forEach { key ->
                Surface(
                    color = Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp, topStart = 4.dp, topEnd = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(100.dp)
                        .clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp, topStart = 4.dp, topEnd = 4.dp))
                        .clickable { onTapKey(key.label, key.freqHz) }
                        .testTag("piano_key_${key.label}")
                ) {
                    Box(
                        modifier = Modifier.padding(bottom = 8.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Text(
                            text = key.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
