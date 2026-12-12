package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SavedMoleculeRecord
import com.example.data.model.TechProjectRecord
import com.example.science.ChemElementSpec
import com.example.science.ElijahScienceUiState
import com.example.science.LogicGateType
import com.example.science.MoleculeEditorTool
import com.example.science.MoleculeGraph
import com.example.science.ScienceDomain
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

/**
 * Pure UI Screen for Elijah AI, Science & Chemistry Molecule Editing.
 * All chemistry, stoichiometry, and AI logic resides outside this file
 * (`server/elijahScienceAiLogic.js` and `com.example.science.ElijahScienceClient`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElijahScienceAiScreen(
    state: ElijahScienceUiState,
    onSelectDomain: (ScienceDomain) -> Unit,
    onSelectTool: (MoleculeEditorTool) -> Unit,
    onSelectElement: (String) -> Unit,
    onSelectBondOrder: (Int) -> Unit,
    onLoadPreset: (MoleculeGraph) -> Unit,
    onCanvasTapNormalized: (Float, Float) -> Unit,
    onAtomDragStartNormalized: (Float, Float) -> Unit,
    onAtomDragNormalized: (Float, Float) -> Unit,
    onReplaceSelectedAtom: (String) -> Unit,
    onRemoveSelectedAtom: () -> Unit,
    onSelectReplacePair: (String, String) -> Unit,
    onApplyBulkReplace: () -> Unit,
    onRemoveAllElement: (String) -> Unit,
    onApplyFunctionalGroup: (String) -> Unit,
    onApplyBiochemTransform: (String) -> Unit = {},
    onRenameMolecule: (String) -> Unit,
    onUndo: () -> Unit,
    onClearCanvas: () -> Unit,
    onExportMol: () -> Unit,
    onAiPromptChange: (String) -> Unit,
    onRunAi: (String) -> Unit,
    onSaveServerConfig: (Boolean, String) -> Unit,
    savedMolecules: List<SavedMoleculeRecord> = emptyList(),
    techProjects: List<TechProjectRecord> = emptyList(),
    onSaveMoleculeToCloud: () -> Unit = {},
    onLoadSavedMolecule: (SavedMoleculeRecord) -> Unit = {},
    onDeleteSavedMolecule: (String) -> Unit = {},
    onSelectTechToolTab: (Int) -> Unit = {},
    onSelectLogicGate1: (LogicGateType) -> Unit = {},
    onSelectLogicGate2: (LogicGateType) -> Unit = {},
    onToggleLogicInput: (Char) -> Unit = {},
    onUpdateIotConfig: (String, String, String, Int) -> Unit = { _, _, _, _ -> },
    onUpdateApiConfig: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onRunTechEval: () -> Unit = {},
    onSaveTechProject: (String) -> Unit = {},
    onDeleteTechProject: (String) -> Unit = {}
) {
    var showServerDialog by remember { mutableStateOf(false) }
    var showMolPreviewDialog by remember { mutableStateOf(false) }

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
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(NeonCyan, ElectricViolet))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = "Science & AI",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "AI & Chemistry",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.serverConnected) "Server Logic Active" else if (state.useServerLogic) "Local Bridge (Server Offline)" else "Local Bridge Mode",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.serverConnected) SuccessMint else NeonCyan,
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
                        if (state.serverConnected) SuccessMint else ObsidianOutline,
                        RoundedCornerShape(14.dp)
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showServerDialog = true }
                    .minimumInteractiveComponentSize()
                    .testTag("elijah_server_config_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (state.serverConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudQueue,
                        contentDescription = "Server Settings",
                        tint = if (state.serverConnected) SuccessMint else NeonCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (state.serverConnected) "Server" else "Node API",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }
        }

        // Domain Switcher Pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ScienceDomain.entries) { domain ->
                val isSelected = state.selectedDomain == domain
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) NeonCyan.copy(alpha = 0.2f) else ObsidianSurface,
                    modifier = Modifier
                        .border(1.dp, if (isSelected) NeonCyan else ObsidianOutline, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectDomain(domain) }
                        .minimumInteractiveComponentSize()
                        .testTag("science_domain_${domain.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = when (domain) {
                                ScienceDomain.CHEMISTRY -> Icons.Rounded.Biotech
                                ScienceDomain.TECH_DEV -> Icons.Rounded.Memory
                                ScienceDomain.AI_SCIENCE -> Icons.Rounded.AutoAwesome
                            },
                            contentDescription = domain.label,
                            tint = if (isSelected) NeonCyan else MistGray,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = domain.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) Color.White else MistGray,
                            fontWeight = FontWeight.SemiBold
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (state.selectedDomain) {
                ScienceDomain.CHEMISTRY -> {
                    item {
                        MoleculePresetsRow(
                            presets = state.presets,
                            activeName = state.molecule.name,
                            onSelectPreset = onLoadPreset
                        )
                    }

                    item {
                        MoleculeCanvasCard(
                            state = state,
                            onCanvasTapNormalized = onCanvasTapNormalized,
                            onAtomDragStartNormalized = onAtomDragStartNormalized,
                            onAtomDragNormalized = onAtomDragNormalized,
                            onUndo = onUndo,
                            onClearCanvas = onClearCanvas,
                            onOpenMolPreview = { showMolPreviewDialog = true },
                            onExportMol = onExportMol
                        )
                    }

                    item {
                        HandSelectedAtomCard(
                            state = state,
                            onReplaceSelectedAtom = onReplaceSelectedAtom,
                            onRemoveSelectedAtom = onRemoveSelectedAtom
                        )
                    }

                    item {
                        EditorToolsAndElementPalette(
                            state = state,
                            onSelectTool = onSelectTool,
                            onSelectElement = onSelectElement,
                            onSelectBondOrder = onSelectBondOrder
                        )
                    }

                    item {
                        EditableChemistryFunctionsCard(
                            state = state,
                            onRenameMolecule = onRenameMolecule,
                            onApplyFunctionalGroup = onApplyFunctionalGroup,
                            onSelectReplacePair = onSelectReplacePair,
                            onApplyBulkReplace = onApplyBulkReplace,
                            onRemoveAllElement = onRemoveAllElement
                        )
                    }

                    item {
                        BiochemistryLabCard(
                            state = state,
                            onLoadBiochemPreset = onLoadPreset,
                            onApplyBiochemTransform = onApplyBiochemTransform
                        )
                    }

                    item {
                        MolecularMetricsCard(state = state)
                    }

                    item {
                        SavedMoleculesCloudCard(
                            savedMolecules = savedMolecules,
                            onSaveCurrentMolecule = onSaveMoleculeToCloud,
                            onLoadMolecule = onLoadSavedMolecule,
                            onDeleteMolecule = onDeleteSavedMolecule
                        )
                    }

                    item {
                        AiSciencePromptCard(
                            state = state,
                            onPromptChange = onAiPromptChange,
                            onRunAi = onRunAi
                        )
                    }
                }

                ScienceDomain.TECH_DEV -> {
                    item {
                        TechDevWorkspaceSection(
                            techState = state.techDev,
                            savedProjects = techProjects,
                            isProcessing = state.isProcessing,
                            onSelectToolTab = onSelectTechToolTab,
                            onSelectGate1 = onSelectLogicGate1,
                            onSelectGate2 = onSelectLogicGate2,
                            onToggleLogicInput = onToggleLogicInput,
                            onUpdateIotConfig = onUpdateIotConfig,
                            onUpdateApiConfig = onUpdateApiConfig,
                            onRunEvaluation = onRunTechEval,
                            onSaveProject = onSaveTechProject,
                            onDeleteProject = onDeleteTechProject
                        )
                    }
                }

                ScienceDomain.AI_SCIENCE -> {
                    item {
                        AiSciencePromptCard(
                            state = state,
                            onPromptChange = onAiPromptChange,
                            onRunAi = onRunAi
                        )
                    }
                    item {
                        MolecularMetricsCard(state = state)
                    }
                    item {
                        AiScienceDomainsCard(onRunQuickPrompt = onRunAi)
                    }
                }
            }
        }
    }

    if (showServerDialog) {
        var draftUseServer by remember(state.useServerLogic) { mutableStateOf(state.useServerLogic) }
        var draftUrl by remember(state.serverUrl) { mutableStateOf(state.serverUrl) }
        AlertDialog(
            onDismissRequest = { showServerDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Science Server") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Logic runs on the configured backend server when connected, with automatic local fallback if unreachable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Prefer Server Logic", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = draftUseServer, onCheckedChange = { draftUseServer = it })
                    }
                    OutlinedTextField(
                        value = draftUrl,
                        onValueChange = { draftUrl = it },
                        label = { Text("Server Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveServerConfig(draftUseServer, draftUrl)
                        showServerDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Text("Connect", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showServerDialog = false }) {
                    Text("Cancel", color = MistGray)
                }
            }
        )
    }

    if (showMolPreviewDialog) {
        AlertDialog(
            onDismissRequest = { showMolPreviewDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("${state.molecule.name} • V2000 .MOL") },
            text = {
                Surface(color = ObsidianBlack, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = state.analysis.molV2000.ifBlank { "No atoms on canvas." },
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonCyan,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onExportMol()
                        showMolPreviewDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint)
                ) {
                    Text("Save .MOL File", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMolPreviewDialog = false }) {
                    Text("Close", color = MistGray)
                }
            }
        )
    }
}

@Composable
private fun MoleculePresetsRow(
    presets: List<MoleculeGraph>,
    activeName: String,
    onSelectPreset: (MoleculeGraph) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Interactive Molecular Scaffolds",
            style = MaterialTheme.typography.labelLarge,
            color = MistGray
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(presets, key = { it.id }) { preset ->
                FilterChip(
                    selected = activeName == preset.name,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(preset.name) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = ObsidianSurface,
                        labelColor = MistGray,
                        selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
    }
}

@Composable
private fun MoleculeCanvasCard(
    state: ElijahScienceUiState,
    onCanvasTapNormalized: (Float, Float) -> Unit,
    onAtomDragStartNormalized: (Float, Float) -> Unit,
    onAtomDragNormalized: (Float, Float) -> Unit,
    onUndo: () -> Unit,
    onClearCanvas: () -> Unit,
    onOpenMolPreview: () -> Unit,
    onExportMol: () -> Unit
) {
    val elementMap = remember(state.elements) { state.elements.associateBy { it.symbol } }
    val atomMap = remember(state.molecule.atoms) { state.molecule.atoms.associateBy { it.id } }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.molecule.name.ifBlank { "Custom Molecule" },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (state.molecule.iupac.isNotBlank()) state.molecule.iupac else "Tap canvas to edit atoms & bonds",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onUndo, enabled = state.undoStackSize > 0, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo",
                            tint = if (state.undoStackSize > 0) Color.White else MistGray.copy(alpha = 0.4f)
                        )
                    }
                    IconButton(onClick = onClearCanvas, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear", tint = PulseCoral)
                    }
                    IconButton(onClick = onOpenMolPreview, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.Download, contentDescription = "Export .MOL", tint = SuccessMint)
                    }
                }
            }

            // 2D Interactive Molecular Canvas
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(275.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF131D36), Color(0xFF080A12))
                        )
                    )
                    .border(1.dp, NeonCyan.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            ) {
                val labelPaint = remember {
                    Paint().apply {
                        textAlign = Paint.Align.CENTER
                        textSize = 32f
                        typeface = Typeface.DEFAULT_BOLD
                        isAntiAlias = true
                    }
                }
                val hBadgePaint = remember {
                    Paint().apply {
                        textAlign = Paint.Align.LEFT
                        textSize = 20f
                        color = Color(0xFF94A3B8).toArgb()
                        isAntiAlias = true
                    }
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("molecule_editor_canvas")
                        .pointerInput(state.activeTool, state.selectedElementSymbol, state.pendingBondAtomId) {
                            detectTapGestures { offset ->
                                val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                onCanvasTapNormalized(nx, ny)
                            }
                        }
                        .pointerInput(state.activeTool) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    onAtomDragStartNormalized(
                                        (offset.x / size.width).coerceIn(0f, 1f),
                                        (offset.y / size.height).coerceIn(0f, 1f)
                                    )
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    onAtomDragNormalized(
                                        (change.position.x / size.width).coerceIn(0f, 1f),
                                        (change.position.y / size.height).coerceIn(0f, 1f)
                                    )
                                }
                            )
                        }
                ) {
                    // Subtle scientific grid
                    val step = 36f
                    var gx = 0f
                    while (gx <= size.width) {
                        drawLine(Color(0xFF1A2542), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                        gx += step
                    }
                    var gy = 0f
                    while (gy <= size.height) {
                        drawLine(Color(0xFF1A2542), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                        gy += step
                    }

                    // Draw Bonds (Single / Double / Triple)
                    for (bond in state.molecule.bonds) {
                        val a1 = atomMap[bond.fromId] ?: continue
                        val a2 = atomMap[bond.toId] ?: continue
                        val p1 = Offset(a1.x * size.width, a1.y * size.height)
                        val p2 = Offset(a2.x * size.width, a2.y * size.height)
                        val dx = p2.x - p1.x
                        val dy = p2.y - p1.y
                        val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
                        val nx = -dy / len
                        val ny = dx / len

                        when (bond.order) {
                            2 -> {
                                val off = 5.5f
                                drawLine(NeonCyan.copy(alpha = 0.85f), Offset(p1.x + nx * off, p1.y + ny * off), Offset(p2.x + nx * off, p2.y + ny * off), strokeWidth = 4f)
                                drawLine(NeonCyan.copy(alpha = 0.85f), Offset(p1.x - nx * off, p1.y - ny * off), Offset(p2.x - nx * off, p2.y - ny * off), strokeWidth = 4f)
                            }
                            3 -> {
                                val off = 8f
                                drawLine(WarningAmber, p1, p2, strokeWidth = 4f)
                                drawLine(WarningAmber.copy(alpha = 0.8f), Offset(p1.x + nx * off, p1.y + ny * off), Offset(p2.x + nx * off, p2.y + ny * off), strokeWidth = 3.2f)
                                drawLine(WarningAmber.copy(alpha = 0.8f), Offset(p1.x - nx * off, p1.y - ny * off), Offset(p2.x - nx * off, p2.y - ny * off), strokeWidth = 3.2f)
                            }
                            else -> {
                                drawLine(Color(0xFFCBD5E1), p1, p2, strokeWidth = 4.5f)
                            }
                        }
                    }

                    // Draw Atoms
                    for (atom in state.molecule.atoms) {
                        val center = Offset(atom.x * size.width, atom.y * size.height)
                        val spec = elementMap[atom.element]
                        val atomColor = parseHexColor(spec?.colorHex ?: "#64748B")
                        val diag = state.analysis.atomDiagnostics[atom.id]
                        val isSelected = state.selectedAtomId == atom.id || state.pendingBondAtomId == atom.id
                        val isOverValence = diag?.overValence == true
                        val radius = if (atom.element == "H") 20f else 26f

                        if (isSelected || isOverValence) {
                            drawCircle(
                                color = if (isOverValence) PulseCoral.copy(alpha = 0.45f) else NeonCyan.copy(alpha = 0.4f),
                                radius = radius + 9f,
                                center = center
                            )
                        }

                        drawCircle(color = ObsidianBlack, radius = radius + 2f, center = center)
                        drawCircle(color = atomColor, radius = radius, center = center)

                        labelPaint.color = if (atom.element == "H" || atom.element == "S") Color.Black.toArgb() else Color.White.toArgb()
                        drawContext.canvas.nativeCanvas.drawText(
                            atom.element,
                            center.x,
                            center.y + 11f,
                            labelPaint
                        )

                        val impH = diag?.implicitHydrogens ?: 0
                        if (impH > 0) {
                            val hText = if (impH == 1) "H" else "H$impH"
                            drawContext.canvas.nativeCanvas.drawText(
                                hText,
                                center.x + radius + 3f,
                                center.y + 10f,
                                hBadgePaint
                            )
                        }
                    }
                }

                if (state.molecule.atoms.isEmpty()) {
                    Text(
                        text = "Tap anywhere to place ${state.selectedElementSymbol} atom or choose a preset above",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray,
                        modifier = Modifier.align(Alignment.Center).padding(20.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (state.activeTool) {
                        MoleculeEditorTool.ADD_ATOM -> "Tap canvas by hand to add ${state.selectedElementSymbol} (bonds to selected atom)"
                        MoleculeEditorTool.REPLACE_ATOM -> "Tap any atom by hand to replace it with ${state.selectedElementSymbol}"
                        MoleculeEditorTool.REMOVE_ATOM -> "Tap any atom or bond by hand to remove it"
                        MoleculeEditorTool.BOND -> if (state.pendingBondAtomId == null) "Tap first atom to bond" else "Tap second atom to create/upgrade bond"
                        MoleculeEditorTool.SELECT_MOVE -> "Tap an atom to select it or drag with your hand to reposition"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onExportMol) {
                    Text("Save .MOL", color = SuccessMint, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun EditorToolsAndElementPalette(
    state: ElijahScienceUiState,
    onSelectTool: (MoleculeEditorTool) -> Unit,
    onSelectElement: (String) -> Unit,
    onSelectBondOrder: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MoleculeEditorTool.entries.forEach { tool ->
                    val selected = state.activeTool == tool
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) PulseCoral else ObsidianElevated,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectTool(tool) }
                            .minimumInteractiveComponentSize()
                            .testTag("chem_tool_${tool.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = toolIcon(tool),
                                contentDescription = tool.label,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tool.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // Bond order selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Bond:", style = MaterialTheme.typography.labelMedium, color = MistGray)
                listOf(1 to "Single —", 2 to "Double =", 3 to "Triple ≡").forEach { (ord, lbl) ->
                    FilterChip(
                        selected = state.selectedBondOrder == ord,
                        onClick = { onSelectBondOrder(ord) },
                        label = { Text(lbl) }
                    )
                }
            }

            // Element palette
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.elements, key = { it.symbol }) { el ->
                    val isSelected = state.selectedElementSymbol == el.symbol
                    val elColor = parseHexColor(el.colorHex)
                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) elColor else ObsidianElevated,
                        modifier = Modifier
                            .size(44.dp)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) Color.White else elColor,
                                shape = CircleShape
                            )
                            .clip(CircleShape)
                            .clickable { onSelectElement(el.symbol) }
                            .testTag("element_chip_${el.symbol}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = el.symbol,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected && (el.symbol == "H" || el.symbol == "S")) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MolecularMetricsCard(state: ElijahScienceUiState) {
    val analysis = state.analysis
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (analysis.isValenceValid) NeonCyan.copy(alpha = 0.35f) else PulseCoral,
                RoundedCornerShape(18.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Formula: ${analysis.formula}",
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (analysis.isValenceValid) SuccessMint.copy(alpha = 0.2f) else PulseCoral.copy(alpha = 0.25f)
                ) {
                    Text(
                        text = if (analysis.isValenceValid) "Valid Octets" else "${analysis.warnings.size} Valence Alert",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (analysis.isValenceValid) SuccessMint else PulseCoral,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetricPill("Molar Mass", "${analysis.molarMass} g/mol")
                MetricPill("Total Atoms", "${analysis.totalAtomCount}")
                MetricPill("Bonds", "${analysis.explicitBondCount}")
                MetricPill("Unsaturation (DBE)", "${analysis.degreeOfUnsaturation}")
                MetricPill("Polar Surface", "${analysis.tpsaEstimate} Å²")
            }

            if (analysis.warnings.isNotEmpty()) {
                Text(
                    text = analysis.warnings.joinToString("\n"),
                    style = MaterialTheme.typography.bodySmall,
                    color = PulseCoral
                )
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, value: String) {
    Surface(shape = RoundedCornerShape(10.dp), color = ObsidianElevated) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MistGray)
            Text(value, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiSciencePromptCard(
    state: ElijahScienceUiState,
    onPromptChange: (String) -> Unit,
    onRunAi: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ElectricViolet.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(18.dp))
                Text(
                    text = "AI Chemistry & Science Assistant",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            val quickPrompts = listOf(
                "Add Hydroxyl (-OH)",
                "Add Amine (-NH2)",
                "Oxidize C=O",
                "Build Aspirin",
                "Lipinski Bio Check",
                "Quantum Energy Profile"
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickPrompts.forEach { cmd ->
                    OutlinedButton(
                        onClick = { onRunAi(cmd) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(cmd, style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.aiPrompt,
                    onValueChange = onPromptChange,
                    placeholder = { Text("Ask AI to edit molecule or analyze science...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("elijah_ai_prompt_input")
                )
                Button(
                    onClick = {
                        val query = state.aiPrompt.ifBlank { "Analyze ${state.molecule.name}" }
                        onRunAi(query)
                    },
                    enabled = !state.isProcessing,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    modifier = Modifier.height(52.dp).testTag("elijah_ai_send_button")
                ) {
                    if (state.isProcessing) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Run AI")
                    }
                }
            }

            Surface(shape = RoundedCornerShape(12.dp), color = ObsidianElevated) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.aiLastAction.isNotBlank()) {
                        Text(
                            text = state.aiLastAction,
                            style = MaterialTheme.typography.labelMedium,
                            color = SuccessMint,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = state.aiExplanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun AiScienceDomainsCard(onRunQuickPrompt: (String) -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Cross-Discipline Scientific Evaluations",
                style = MaterialTheme.typography.titleSmall,
                color = NeonCyan,
                fontWeight = FontWeight.Bold
            )
            listOf(
                "Chemistry Synthesis" to "Analyze polarity, hydrogen donors/acceptors, and functional group reactivity",
                "Medicinal Biochemistry" to "Run Lipinski bio-permeability & molecular weight screening",
                "Quantum & Photophysics" to "Estimate pi-conjugation delocalization and HOMO-LUMO gap trends"
            ).forEach { (title, desc) ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onRunQuickPrompt(title) }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MistGray)
                    }
                }
            }
        }
    }
}

@Composable
private fun HandSelectedAtomCard(
    state: ElijahScienceUiState,
    onReplaceSelectedAtom: (String) -> Unit,
    onRemoveSelectedAtom: () -> Unit
) {
    val selectedAtom = remember(state.molecule.atoms, state.selectedAtomId) {
        state.molecule.atoms.firstOrNull { it.id == state.selectedAtomId }
    }
    val diag = selectedAtom?.let { state.analysis.atomDiagnostics[it.id] }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (selectedAtom != null) NeonCyan.copy(alpha = 0.5f) else ObsidianOutline,
                RoundedCornerShape(18.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedAtom != null) {
                            "Selected Atom: ${selectedAtom.element} (${selectedAtom.id})"
                        } else {
                            "Hand Atom Inspector"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (selectedAtom != null && diag != null) {
                            "Bonds used: ${diag.usedValence}/${diag.maxValence} • Implicit H: ${diag.implicitHydrogens}"
                        } else {
                            "Tap any atom by hand to replace it or remove it here"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (diag?.overValence == true) PulseCoral else MistGray
                    )
                }

                if (selectedAtom != null) {
                    OutlinedButton(
                        onClick = onRemoveSelectedAtom,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PulseCoral),
                        modifier = Modifier.testTag("hand_remove_selected_atom_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Remove Atom", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (selectedAtom != null) {
                Text(
                    text = "Replace ${selectedAtom.element} by hand with:",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.elements, key = { "replace_hand_${it.symbol}" }) { el ->
                        val isCurrent = selectedAtom.element == el.symbol
                        val elColor = parseHexColor(el.colorHex)
                        Surface(
                            shape = CircleShape,
                            color = if (isCurrent) elColor else ObsidianElevated,
                            modifier = Modifier
                                .size(40.dp)
                                .border(
                                    width = if (isCurrent) 2.dp else 1.dp,
                                    color = if (isCurrent) Color.White else elColor,
                                    shape = CircleShape
                                )
                                .clip(CircleShape)
                                .clickable { onReplaceSelectedAtom(el.symbol) }
                                .testTag("hand_replace_atom_${el.symbol}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = el.symbol,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isCurrent && (el.symbol == "H" || el.symbol == "S")) Color.Black else Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditableChemistryFunctionsCard(
    state: ElijahScienceUiState,
    onRenameMolecule: (String) -> Unit,
    onApplyFunctionalGroup: (String) -> Unit,
    onSelectReplacePair: (String, String) -> Unit,
    onApplyBulkReplace: () -> Unit,
    onRemoveAllElement: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ElectricViolet.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Editable Chemistry Functions",
                style = MaterialTheme.typography.titleSmall,
                color = NeonCyan,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = state.molecule.name,
                onValueChange = onRenameMolecule,
                label = { Text("Editable Molecule Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editable_molecule_name_input")
            )

            Text(
                text = "Graft Functional Group onto Hand-Selected Atom",
                style = MaterialTheme.typography.labelSmall,
                color = MistGray
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "oh" to "+ OH",
                    "nh2" to "+ NH₂",
                    "co" to "+ C=O",
                    "ch3" to "+ CH₃",
                    "f" to "+ F",
                    "cl" to "+ Cl"
                ).forEach { (key, label) ->
                    OutlinedButton(
                        onClick = { onApplyFunctionalGroup(key) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("fn_graft_$key")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = SuccessMint, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text(
                text = "Editable Atom Swap & Removal Function",
                style = MaterialTheme.typography.labelSmall,
                color = MistGray
            )
            Text("Target Atom to Replace / Remove:", style = MaterialTheme.typography.labelSmall, color = Color.White)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.elements, key = { "fn_from_${it.symbol}" }) { el ->
                    FilterChip(
                        selected = state.replaceFromSymbol == el.symbol,
                        onClick = { onSelectReplacePair(el.symbol, state.replaceToSymbol) },
                        label = { Text(el.symbol) }
                    )
                }
            }
            Text("Replacement Atom:", style = MaterialTheme.typography.labelSmall, color = Color.White)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.elements, key = { "fn_to_${it.symbol}" }) { el ->
                    FilterChip(
                        selected = state.replaceToSymbol == el.symbol,
                        onClick = { onSelectReplacePair(state.replaceFromSymbol, el.symbol) },
                        label = { Text(el.symbol) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onApplyBulkReplace,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("fn_bulk_replace_button")
                ) {
                    Text(
                        text = "Replace ${state.replaceFromSymbol} → ${state.replaceToSymbol}",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = { onRemoveAllElement(state.replaceFromSymbol) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PulseCoral),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("fn_remove_all_element_button")
                ) {
                    Text("Remove All ${state.replaceFromSymbol}", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun toolIcon(tool: MoleculeEditorTool): ImageVector = when (tool) {
    MoleculeEditorTool.SELECT_MOVE -> Icons.Rounded.OpenWith
    MoleculeEditorTool.ADD_ATOM -> Icons.Rounded.AddCircleOutline
    MoleculeEditorTool.REPLACE_ATOM -> Icons.Rounded.FindReplace
    MoleculeEditorTool.REMOVE_ATOM -> Icons.Rounded.DeleteOutline
    MoleculeEditorTool.BOND -> Icons.Rounded.Hub
}
