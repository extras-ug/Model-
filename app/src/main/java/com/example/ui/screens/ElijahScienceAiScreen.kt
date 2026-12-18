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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BankAccount
import com.example.data.model.CountryCurrencyHelper
import com.example.data.model.LabServiceTier
import com.example.data.model.PersonAccount
import com.example.data.model.SavedMoleculeRecord
import com.example.data.model.TechProjectRecord
import com.example.data.model.UserProfile
import com.example.payments.ObPayClient
import com.example.payments.ObPayUiState
import com.example.science.ElijahScienceUiState
import com.example.science.LogicGateType
import com.example.science.MoleculeEditorTool
import com.example.science.MoleculeGraph
import com.example.science.ScienceDomain
import com.example.ui.components.formatWalletAmount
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Paid Lab Service Screen for AI, Chemistry Molecule Editing & Tech Development.
 * Features are unlocked with an active Lab Pass (Day Pass, Monthly Pro, or Lifetime Lab)
 * purchased via Elijah Wallet or ELIJAH Mobile Money.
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
    onDeleteTechProject: (String) -> Unit = {},
    userProfile: UserProfile? = null,
    bankAccount: BankAccount? = null,
    people: List<PersonAccount> = emptyList(),
    defaultPhone: String = "",
    defaultCustomerName: String = "",
    defaultCustomerEmail: String = "",
    obPayState: ObPayUiState = ObPayUiState(),
    onPurchaseLabWithWallet: (tier: LabServiceTier, walletDocId: String, onDone: () -> Unit) -> Unit = { _, _, _ -> },
    onPurchaseLabWithElijah: (tier: LabServiceTier, phone: String, name: String, email: String) -> Unit = { _, _, _, _ -> },
    onClearObPayResult: () -> Unit = {}
) {
    var showMolPreviewDialog by remember { mutableStateOf(false) }
    var showUnlockLabDialog by remember { mutableStateOf(false) }
    val hasActiveLabAccess = remember(userProfile?.labAccessTier, userProfile?.labAccessExpiresAt) {
        userProfile?.hasActiveLabAccess() == true
    }
    val displayCurrency = bankAccount?.currency?.takeIf { it.isNotBlank() } ?: "UGX"

    fun guarded(action: () -> Unit): () -> Unit = {
        if (hasActiveLabAccess) action() else showUnlockLabDialog = true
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
                        text = "Paid Science & Tech Lab",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (hasActiveLabAccess) {
                            "${userProfile?.activeLabTierLabel() ?: "Lab Pass"} • Active"
                        } else {
                            "Paid Lab Service • Unlock from UGX 5,000"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasActiveLabAccess) SuccessMint else WarningAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (hasActiveLabAccess) ObsidianSurface else WarningAmber.copy(alpha = 0.16f),
                modifier = Modifier
                    .border(
                        1.dp,
                        if (hasActiveLabAccess) SuccessMint.copy(alpha = 0.55f) else WarningAmber,
                        RoundedCornerShape(14.dp)
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .minimumInteractiveComponentSize()
                    .clickable { showUnlockLabDialog = true }
                    .testTag(if (hasActiveLabAccess) "lab_access_status_badge" else "unlock_lab_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (hasActiveLabAccess) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        contentDescription = if (hasActiveLabAccess) "Lab Pass Active" else "Unlock Paid Lab",
                        tint = if (hasActiveLabAccess) SuccessMint else WarningAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (hasActiveLabAccess) {
                            userProfile?.activeLabTierLabel() ?: "Unlocked"
                        } else {
                            "Unlock Lab"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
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
            item {
                LabServiceBannerCard(
                    userProfile = userProfile,
                    hasActiveLabAccess = hasActiveLabAccess,
                    displayCurrency = displayCurrency,
                    onOpenUnlockDialog = { showUnlockLabDialog = true }
                )
            }

            when (state.selectedDomain) {
                ScienceDomain.CHEMISTRY -> {
                    item {
                        MoleculePresetsRow(
                            presets = state.presets,
                            activeName = state.molecule.name,
                            onSelectPreset = { preset ->
                                if (hasActiveLabAccess) onLoadPreset(preset) else showUnlockLabDialog = true
                            }
                        )
                    }

                    item {
                        MoleculeCanvasCard(
                            state = state,
                            onCanvasTapNormalized = { x, y ->
                                if (hasActiveLabAccess) onCanvasTapNormalized(x, y) else showUnlockLabDialog = true
                            },
                            onAtomDragStartNormalized = { x, y ->
                                if (hasActiveLabAccess) onAtomDragStartNormalized(x, y) else showUnlockLabDialog = true
                            },
                            onAtomDragNormalized = { x, y ->
                                if (hasActiveLabAccess) onAtomDragNormalized(x, y) else showUnlockLabDialog = true
                            },
                            onUndo = guarded(onUndo),
                            onClearCanvas = guarded(onClearCanvas),
                            onOpenMolPreview = guarded { showMolPreviewDialog = true },
                            onExportMol = guarded(onExportMol)
                        )
                    }

                    item {
                        HandSelectedAtomCard(
                            state = state,
                            onReplaceSelectedAtom = { sym ->
                                if (hasActiveLabAccess) onReplaceSelectedAtom(sym) else showUnlockLabDialog = true
                            },
                            onRemoveSelectedAtom = guarded(onRemoveSelectedAtom)
                        )
                    }

                    item {
                        EditorToolsAndElementPalette(
                            state = state,
                            onSelectTool = { tool ->
                                if (hasActiveLabAccess) onSelectTool(tool) else showUnlockLabDialog = true
                            },
                            onSelectElement = { sym ->
                                if (hasActiveLabAccess) onSelectElement(sym) else showUnlockLabDialog = true
                            },
                            onSelectBondOrder = { ord ->
                                if (hasActiveLabAccess) onSelectBondOrder(ord) else showUnlockLabDialog = true
                            }
                        )
                    }

                    item {
                        EditableChemistryFunctionsCard(
                            state = state,
                            onRenameMolecule = { name ->
                                if (hasActiveLabAccess) onRenameMolecule(name) else showUnlockLabDialog = true
                            },
                            onApplyFunctionalGroup = { grp ->
                                if (hasActiveLabAccess) onApplyFunctionalGroup(grp) else showUnlockLabDialog = true
                            },
                            onSelectReplacePair = { fromSym, toSym ->
                                if (hasActiveLabAccess) onSelectReplacePair(fromSym, toSym) else showUnlockLabDialog = true
                            },
                            onApplyBulkReplace = guarded(onApplyBulkReplace),
                            onRemoveAllElement = { sym ->
                                if (hasActiveLabAccess) onRemoveAllElement(sym) else showUnlockLabDialog = true
                            }
                        )
                    }

                    item {
                        BiochemistryLabCard(
                            state = state,
                            onLoadBiochemPreset = { preset ->
                                if (hasActiveLabAccess) onLoadPreset(preset) else showUnlockLabDialog = true
                            },
                            onApplyBiochemTransform = { tr ->
                                if (hasActiveLabAccess) onApplyBiochemTransform(tr) else showUnlockLabDialog = true
                            }
                        )
                    }

                    item {
                        MolecularMetricsCard(state = state)
                    }

                    item {
                        SavedMoleculesCloudCard(
                            savedMolecules = savedMolecules,
                            onSaveCurrentMolecule = guarded(onSaveMoleculeToCloud),
                            onLoadMolecule = { rec ->
                                if (hasActiveLabAccess) onLoadSavedMolecule(rec) else showUnlockLabDialog = true
                            },
                            onDeleteMolecule = { id ->
                                if (hasActiveLabAccess) onDeleteSavedMolecule(id) else showUnlockLabDialog = true
                            }
                        )
                    }

                    item {
                        AiSciencePromptCard(
                            state = state,
                            onPromptChange = onAiPromptChange,
                            onRunAi = { prompt ->
                                if (hasActiveLabAccess) onRunAi(prompt) else showUnlockLabDialog = true
                            }
                        )
                    }
                }

                ScienceDomain.TECH_DEV -> {
                    item {
                        TechDevWorkspaceSection(
                            techState = state.techDev,
                            savedProjects = techProjects,
                            isProcessing = state.isProcessing,
                            onSelectToolTab = { idx ->
                                if (hasActiveLabAccess) onSelectTechToolTab(idx) else showUnlockLabDialog = true
                            },
                            onSelectGate1 = { g ->
                                if (hasActiveLabAccess) onSelectLogicGate1(g) else showUnlockLabDialog = true
                            },
                            onSelectGate2 = { g ->
                                if (hasActiveLabAccess) onSelectLogicGate2(g) else showUnlockLabDialog = true
                            },
                            onToggleLogicInput = { ch ->
                                if (hasActiveLabAccess) onToggleLogicInput(ch) else showUnlockLabDialog = true
                            },
                            onUpdateIotConfig = { a, b, c, d ->
                                if (hasActiveLabAccess) onUpdateIotConfig(a, b, c, d) else showUnlockLabDialog = true
                            },
                            onUpdateApiConfig = { a, b, c, d ->
                                if (hasActiveLabAccess) onUpdateApiConfig(a, b, c, d) else showUnlockLabDialog = true
                            },
                            onRunEvaluation = guarded(onRunTechEval),
                            onSaveProject = { name ->
                                if (hasActiveLabAccess) onSaveTechProject(name) else showUnlockLabDialog = true
                            },
                            onDeleteProject = { id ->
                                if (hasActiveLabAccess) onDeleteTechProject(id) else showUnlockLabDialog = true
                            }
                        )
                    }
                }

                ScienceDomain.AI_SCIENCE -> {
                    item {
                        AiSciencePromptCard(
                            state = state,
                            onPromptChange = onAiPromptChange,
                            onRunAi = { prompt ->
                                if (hasActiveLabAccess) onRunAi(prompt) else showUnlockLabDialog = true
                            }
                        )
                    }
                    item {
                        MolecularMetricsCard(state = state)
                    }
                    item {
                        AiScienceDomainsCard(
                            onRunQuickPrompt = { prompt ->
                                if (hasActiveLabAccess) onRunAi(prompt) else showUnlockLabDialog = true
                            }
                        )
                    }
                }
            }
        }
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

    if (showUnlockLabDialog) {
        UnlockLabServiceDialog(
            userProfile = userProfile,
            hasActiveLabAccess = hasActiveLabAccess,
            bankAccount = bankAccount,
            people = people,
            displayCurrency = displayCurrency,
            defaultPhone = defaultPhone,
            defaultCustomerName = defaultCustomerName,
            defaultCustomerEmail = defaultCustomerEmail,
            obPayState = obPayState,
            onPurchaseWithWallet = onPurchaseLabWithWallet,
            onPurchaseWithElijah = onPurchaseLabWithElijah,
            onClearObPayResult = onClearObPayResult,
            onDismiss = {
                onClearObPayResult()
                showUnlockLabDialog = false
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
                    IconButton(onClick = onUndo, enabled = state.undoStackSize > 0, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo",
                            tint = if (state.undoStackSize > 0) Color.White else MistGray.copy(alpha = 0.4f)
                        )
                    }
                    IconButton(onClick = onClearCanvas, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear", tint = PulseCoral)
                    }
                    IconButton(onClick = onOpenMolPreview, modifier = Modifier.size(48.dp)) {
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
                            .minimumInteractiveComponentSize()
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
                                .minimumInteractiveComponentSize()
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

@Composable
private fun LabServiceBannerCard(
    userProfile: UserProfile?,
    hasActiveLabAccess: Boolean,
    displayCurrency: String,
    onOpenUnlockDialog: () -> Unit
) {
    val startDisplayPrice = CountryCurrencyHelper.convertAmount(
        LabServiceTier.DAY_PASS.priceUgx,
        "UGX",
        displayCurrency
    )
    val startFormatted = formatWalletAmount(startDisplayPrice, displayCurrency, compact = true)
    val expiryText = remember(userProfile?.labAccessTier, userProfile?.labAccessExpiresAt) {
        val tier = userProfile?.labAccessTier?.trim()?.uppercase().orEmpty()
        val exp = userProfile?.labAccessExpiresAt ?: 0L
        when {
            tier == LabServiceTier.UNLIMITED.name -> "Lifetime access • Never expires"
            exp > 0L -> {
                val fmt = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.US)
                "Active until ${fmt.format(Date(exp))}"
            }
            else -> "All Chemistry, Biotech, Tech & AI tools unlocked"
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (hasActiveLabAccess) SuccessMint.copy(alpha = 0.5f) else WarningAmber.copy(alpha = 0.65f),
                RoundedCornerShape(18.dp)
            )
            .testTag("lab_service_banner_card")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        if (hasActiveLabAccess) {
                            listOf(SuccessMint.copy(alpha = 0.12f), NeonCyan.copy(alpha = 0.08f))
                        } else {
                            listOf(WarningAmber.copy(alpha = 0.16f), ElectricViolet.copy(alpha = 0.16f))
                        }
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (hasActiveLabAccess) Icons.Rounded.WorkspacePremium else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (hasActiveLabAccess) SuccessMint else WarningAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = if (hasActiveLabAccess) {
                                "Lab Service Active • ${userProfile?.activeLabTierLabel().orEmpty()}"
                            } else {
                                "Paid Science & Tech Lab Service"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (hasActiveLabAccess) {
                                expiryText
                            } else {
                                "Pay from $startFormatted to edit molecules, run AI solvers, simulate circuits & export .MOL"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasActiveLabAccess) SuccessMint else MistGray
                        )
                    }
                }
            }

            if (!hasActiveLabAccess) {
                Button(
                    onClick = onOpenUnlockDialog,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarningAmber,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("lab_banner_unlock_button")
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Unlock Lab Service ($startFormatted)", fontWeight = FontWeight.Bold)
                }
            } else if (userProfile?.labAccessTier != LabServiceTier.UNLIMITED.name) {
                OutlinedButton(
                    onClick = onOpenUnlockDialog,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("lab_banner_manage_button")
                ) {
                    Text("Upgrade or Extend Lab Pass", color = NeonCyan, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnlockLabServiceDialog(
    userProfile: UserProfile?,
    hasActiveLabAccess: Boolean,
    bankAccount: BankAccount?,
    people: List<PersonAccount>,
    displayCurrency: String,
    defaultPhone: String,
    defaultCustomerName: String,
    defaultCustomerEmail: String,
    obPayState: ObPayUiState,
    onPurchaseWithWallet: (tier: LabServiceTier, walletDocId: String, onDone: () -> Unit) -> Unit,
    onPurchaseWithElijah: (tier: LabServiceTier, phone: String, name: String, email: String) -> Unit,
    onClearObPayResult: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTier by remember { mutableStateOf(LabServiceTier.DAY_PASS) }
    var paymentMethod by remember { mutableStateOf("WALLET") }
    val ownerWallets = remember(people, bankAccount) {
        val owned = people.filter { it.isOwner && !it.isTreasury }
        if (owned.isNotEmpty()) {
            owned.sortedByDescending { CountryCurrencyHelper.convertAmount(it.balance, it.currency, "UGX") }
        } else if (bankAccount != null && bankAccount.accountId.isNotBlank()) {
            listOf(
                PersonAccount(
                    id = bankAccount.accountId,
                    ownerUid = bankAccount.accountId,
                    name = bankAccount.accountHolder.ifBlank { "My Wallet" },
                    handle = "@wallet",
                    accountNumber = bankAccount.accountNumber,
                    balance = bankAccount.balance,
                    currency = bankAccount.currency.ifBlank { "USD" },
                    isOwner = true,
                    cardFrozen = bankAccount.cardFrozen
                )
            )
        } else {
            emptyList()
        }
    }
    var selectedWalletId by remember(ownerWallets) {
        mutableStateOf(ownerWallets.firstOrNull()?.id.orEmpty())
    }
    val selectedWallet = ownerWallets.firstOrNull { it.id == selectedWalletId } ?: ownerWallets.firstOrNull()

    val registeredPhone = defaultPhone.trim()
    val phoneInput = registeredPhone
    val displayRegisteredPhone = remember(registeredPhone) {
        if (registeredPhone.isNotBlank()) ObPayClient.formatPhoneForDisplay(registeredPhone) else ""
    }
    var customerName by remember(defaultCustomerName) { mutableStateOf(defaultCustomerName.ifBlank { "Elijah Researcher" }) }
    var customerEmail by remember(defaultCustomerEmail) { mutableStateOf(defaultCustomerEmail.ifBlank { "lab@elijah.app" }) }
    var isWalletSubmitting by remember { mutableStateOf(false) }

    val wasAlreadyActiveOnOpen = remember { hasActiveLabAccess }
    LaunchedEffect(hasActiveLabAccess, obPayState.lastResult?.isConfirmedSettled) {
        if (!wasAlreadyActiveOnOpen && hasActiveLabAccess) {
            onClearObPayResult()
            onDismiss()
        }
    }

    val walletCurrency = selectedWallet?.currency?.ifBlank { displayCurrency } ?: displayCurrency
    val walletNeeded = CountryCurrencyHelper.convertAmount(selectedTier.priceUgx, "UGX", walletCurrency)
    val hasEnoughWalletBalance = selectedWallet != null && !selectedWallet.cardFrozen && selectedWallet.balance >= walletNeeded

    val cleanPhone = ObPayClient.sanitizePhoneInput(phoneInput)
    val formattedPhone = ObPayClient.toInternationalPhone(cleanPhone)
    val phoneValid = cleanPhone.count { it.isDigit() } in 9..15

    AlertDialog(
        onDismissRequest = { if (!isWalletSubmitting && !obPayState.isProcessing) onDismiss() },
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = WarningAmber)
                Text("Paid Lab Service Passes", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Choose a pass to unlock 3D Molecule Editing, Biochemistry Lipinski/pH Analysis, Logic/IoT/API Tech Dev, AI Solver, .MOL Export & Cloud Saves.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray
                )

                LabServiceTier.entries.forEach { tier ->
                    val isSelected = selectedTier == tier
                    val tierDisplayPrice = CountryCurrencyHelper.convertAmount(tier.priceUgx, "UGX", displayCurrency)
                    val tierUgxFormatted = formatWalletAmount(tier.priceUgx, "UGX", compact = true)
                    val tierDisplayFormatted = formatWalletAmount(tierDisplayPrice, displayCurrency, compact = false)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) WarningAmber.copy(alpha = 0.14f) else ObsidianElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.5.dp,
                                if (isSelected) WarningAmber else ObsidianOutline,
                                RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedTier = tier }
                            .testTag("lab_tier_${tier.name}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = tier.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = NeonCyan.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = tier.durationLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonCyan,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = tier.summary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = tierUgxFormatted,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WarningAmber,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!displayCurrency.equals("UGX", ignoreCase = true)) {
                                    Text(
                                        text = tierDisplayFormatted,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MistGray
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = ObsidianOutline)

                Text("Payment Method", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = paymentMethod == "WALLET",
                        onClick = { paymentMethod = "WALLET" },
                        leadingIcon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Elijah Wallet") },
                        modifier = Modifier.weight(1f).testTag("lab_pay_method_wallet")
                    )
                    FilterChip(
                        selected = paymentMethod == "ELIJAH",
                        onClick = { paymentMethod = "ELIJAH" },
                        leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("ELIJAH") },
                        modifier = Modifier.weight(1f).testTag("lab_pay_method_elijah")
                    )
                }

                if (paymentMethod == "WALLET") {
                    if (ownerWallets.isEmpty()) {
                        Text(
                            text = "No Elijah Wallet loaded yet. Top up or pay via ELIJAH Mobile Money.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PulseCoral
                        )
                    } else {
                        Text("Select Wallet to Debit", style = MaterialTheme.typography.labelSmall, color = MistGray)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ownerWallets.forEach { wallet ->
                                val balStr = formatWalletAmount(wallet.balance, wallet.currency, compact = true)
                                FilterChip(
                                    selected = selectedWallet?.id == wallet.id,
                                    onClick = { selectedWalletId = wallet.id },
                                    label = { Text("${wallet.accountNumber.ifBlank { wallet.name }} ($balStr)") }
                                )
                            }
                        }
                        if (selectedWallet != null) {
                            Text(
                                text = "Charge: ${formatWalletAmount(walletNeeded, walletCurrency)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasEnoughWalletBalance) SuccessMint else PulseCoral,
                                fontWeight = FontWeight.Bold
                            )
                            if (selectedWallet.cardFrozen) {
                                Text("This wallet card is frozen.", style = MaterialTheme.typography.labelSmall, color = PulseCoral)
                            } else if (!hasEnoughWalletBalance) {
                                Text(
                                    text = "Insufficient wallet balance. Deposit via ELIJAH Mobile Money or switch wallet.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PulseCoral
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = displayRegisteredPhone,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Registered Phone Number") },
                        placeholder = { Text("No registered phone number") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Locked to registered phone",
                                tint = if (phoneValid) SuccessMint else WarningAmber
                            )
                        },
                        supportingText = {
                            Text(
                                text = if (phoneValid) {
                                    "Funds move only on the phone number you registered."
                                } else {
                                    "Open Profile and verify your phone number first."
                                },
                                color = if (phoneValid) MistGray else WarningAmber
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("lab_elijah_phone_input")
                    )
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { if (it.length <= 80) customerName = it },
                        label = { Text("Customer Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("lab_elijah_name_input")
                    )
                    OutlinedTextField(
                        value = customerEmail,
                        onValueChange = { if (it.length <= 100) customerEmail = it },
                        label = { Text("Receipt Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("lab_elijah_email_input")
                    )
                    if (phoneValid) {
                        Text(
                            text = "ELIJAH Charge: ${formatWalletAmount(selectedTier.priceUgx, "UGX", compact = true)} -> $formattedPhone",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                    obPayState.lastResult?.let { res ->
                        val accent = when {
                            res.isConfirmedSettled -> SuccessMint
                            res.isHttpSuccess -> WarningAmber
                            else -> PulseCoral
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = res.userTitle.ifBlank { "ELIJAH Status" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = res.userMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (paymentMethod == "WALLET") {
                Button(
                    onClick = {
                        val wallet = selectedWallet ?: return@Button
                        isWalletSubmitting = true
                        onPurchaseWithWallet(selectedTier, wallet.id) {
                            isWalletSubmitting = false
                            onDismiss()
                        }
                    },
                    enabled = !isWalletSubmitting && hasEnoughWalletBalance,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint, contentColor = Color.Black),
                    modifier = Modifier.testTag("confirm_lab_wallet_pay_button")
                ) {
                    if (isWalletSubmitting) {
                        CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("Pay & Unlock", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        onPurchaseWithElijah(selectedTier, phoneInput, customerName, customerEmail)
                    },
                    enabled = !obPayState.isProcessing && phoneValid,
                    colors = ButtonDefaults.buttonColors(containerColor = WarningAmber, contentColor = Color.Black),
                    modifier = Modifier.testTag("confirm_lab_elijah_pay_button")
                ) {
                    if (obPayState.isProcessing) {
                        CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("Pay with ELIJAH", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isWalletSubmitting && !obPayState.isProcessing
            ) {
                Text(if (hasActiveLabAccess) "Done" else "Cancel", color = MistGray)
            }
        }
    )
}

