package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.SavedMoleculeRecord
import com.example.data.model.TechProjectRecord
import com.example.science.LogicGateType
import com.example.science.TechDevUiState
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
 * Pure UI components for Technology Development Tools (Logic Circuits, IoT Firmware, API Schema)
 * and Cloud-Saved Chemistry Molecules & Tech Prototypes.
 */
@Composable
fun SavedMoleculesCloudCard(
    savedMolecules: List<SavedMoleculeRecord>,
    onSaveCurrentMolecule: () -> Unit,
    onLoadMolecule: (SavedMoleculeRecord) -> Unit,
    onDeleteMolecule: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SuccessMint.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(18.dp))
                    Text("Cloud Molecule Library", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onSaveCurrentMolecule,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("save_molecule_cloud_button")
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save to Cloud", color = Color.Black, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }

            if (savedMolecules.isEmpty()) {
                Text(
                    text = "Save edited molecules to sync them across your devices in Cloud Firestore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(savedMolecules, key = { it.id }) { mol ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianElevated,
                            modifier = Modifier
                                .border(1.dp, ObsidianOutline, RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onLoadMolecule(mol) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column {
                                    Text(mol.name, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text("${mol.formula} • ${mol.molarMass} g/mol", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                                }
                                IconButton(onClick = { onDeleteMolecule(mol.id) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = PulseCoral, modifier = Modifier.size(16.dp))
                                }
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
fun TechDevWorkspaceSection(
    techState: TechDevUiState,
    savedProjects: List<TechProjectRecord>,
    isProcessing: Boolean,
    onSelectToolTab: (Int) -> Unit,
    onSelectGate1: (LogicGateType) -> Unit,
    onSelectGate2: (LogicGateType) -> Unit,
    onToggleLogicInput: (Char) -> Unit,
    onUpdateIotConfig: (String, String, String, Int) -> Unit,
    onUpdateApiConfig: (String, String, String, String) -> Unit,
    onRunEvaluation: () -> Unit,
    onSaveProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit
) {
    var projectTitleInput by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Tech Dev Sub-Tool Selector
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(0, "Logic Gates", Icons.Rounded.Memory),
                Triple(1, "IoT Firmware", Icons.Rounded.DeveloperBoard),
                Triple(2, "API Schema", Icons.Rounded.Api)
            ).forEach { (idx, label, icon) ->
                val selected = techState.activeToolTab == idx
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) ElectricViolet.copy(alpha = 0.28f) else ObsidianSurface,
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, if (selected) ElectricViolet else ObsidianOutline, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectToolTab(idx) }
                        .minimumInteractiveComponentSize()
                        .testTag("tech_tool_tab_$idx")
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(icon, contentDescription = label, tint = if (selected) NeonCyan else MistGray, modifier = Modifier.size(18.dp))
                        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        when (techState.activeToolTab) {
            0 -> LogicCircuitCard(
                techState = techState,
                onSelectGate1 = onSelectGate1,
                onSelectGate2 = onSelectGate2,
                onToggleInput = onToggleLogicInput
            )
            1 -> IotFirmwareCard(
                techState = techState,
                onUpdateIotConfig = onUpdateIotConfig
            )
            else -> ApiSchemaBuilderCard(
                techState = techState,
                onUpdateApiConfig = onUpdateApiConfig
            )
        }

        // Sync / Evaluate & Save Prototype Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ObsidianSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = techState.lastTechSummary.ifBlank { "Configure & synthesize your prototype" },
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = projectTitleInput,
                        onValueChange = { if (it.length <= 60) projectTitleInput = it },
                        placeholder = { Text("Prototype name (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tech_project_name_input")
                    )
                    Button(
                        onClick = onRunEvaluation,
                        enabled = !isProcessing,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier.height(50.dp).testTag("tech_evaluate_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Evaluate")
                    }
                }
                Button(
                    onClick = {
                        onSaveProject(projectTitleInput)
                        projectTitleInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                    modifier = Modifier.fillMaxWidth().testTag("save_tech_project_button")
                ) {
                    Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Tech Prototype to Cloud Firestore", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (savedProjects.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Saved Tech Prototypes", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                    savedProjects.forEach { proj ->
                        Surface(shape = RoundedCornerShape(12.dp), color = ObsidianElevated) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.name, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text("${proj.toolType.label} • ${proj.summary}", style = MaterialTheme.typography.bodySmall, color = NeonCyan, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onDeleteProject(proj.id) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = PulseCoral)
                                }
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
private fun LogicCircuitCard(
    techState: TechDevUiState,
    onSelectGate1: (LogicGateType) -> Unit,
    onSelectGate2: (LogicGateType) -> Unit,
    onToggleInput: (Char) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("2-Stage Combinational Logic & Verilog RTL", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf('A' to techState.inA, 'B' to techState.inB, 'C' to techState.inC).forEach { (pin, high) ->
                    Button(
                        onClick = { onToggleInput(pin) },
                        colors = ButtonDefaults.buttonColors(containerColor = if (high) SuccessMint else ObsidianElevated),
                        modifier = Modifier.weight(1f).testTag("logic_input_$pin")
                    ) {
                        Text(
                            text = "$pin: ${if (high) "1" else "0"}",
                            color = if (high) Color.Black else Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().background(ObsidianElevated, RoundedCornerShape(12.dp)).padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Stage 1 (${techState.gate1.symbol}): ${if (techState.stage1Output) "1" else "0"}", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                Text(
                    text = "OUT Y = ${if (techState.finalOutput) "HIGH (1)" else "LOW (0)"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (techState.finalOutput) SuccessMint else PulseCoral,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Text("Stage 1 Gate (A, B):", style = MaterialTheme.typography.labelSmall, color = MistGray)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LogicGateType.entries.forEach { g ->
                    FilterChip(selected = techState.gate1 == g, onClick = { onSelectGate1(g) }, label = { Text(g.symbol) })
                }
            }

            Text("Stage 2 Gate (Stage1, C):", style = MaterialTheme.typography.labelSmall, color = MistGray)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LogicGateType.entries.forEach { g ->
                    FilterChip(selected = techState.gate2 == g, onClick = { onSelectGate2(g) }, label = { Text(g.symbol) })
                }
            }

            Surface(shape = RoundedCornerShape(12.dp), color = ObsidianBlack) {
                Text(
                    text = techState.logicVerilogCode,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = NeonCyan,
                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                )
            }

            Text("Full 3-Input Truth Table", style = MaterialTheme.typography.labelSmall, color = MistGray)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                techState.truthTable.forEach { row ->
                    val isActive = row.a == techState.inA && row.b == techState.inB && row.c == techState.inC
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isActive) NeonCyan.copy(alpha = 0.16f) else Color.Transparent, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "A=${if (row.a) 1 else 0}  B=${if (row.b) 1 else 0}  C=${if (row.c) 1 else 0}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = Color.White
                        )
                        Text(
                            text = "S1=${if (row.stage1) 1 else 0} -> Y=${if (row.output) 1 else 0}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = if (row.output) SuccessMint else WarningAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IotFirmwareCard(
    techState: TechDevUiState,
    onUpdateIotConfig: (String, String, String, Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Embedded Microcontroller & Sensor Firmware", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ESP32-S3", "RP2040", "STM32F4", "Arduino Nano").forEach { board ->
                    FilterChip(
                        selected = techState.iotBoard == board,
                        onClick = { onUpdateIotConfig(board, techState.iotSensor, techState.iotPin, techState.iotIntervalMs) },
                        label = { Text(board) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("BME280 Environmental", "MQ-2 Gas Sensor", "HC-SR04 Ultrasonic", "Voltage ADC").forEach { sensor ->
                    FilterChip(
                        selected = techState.iotSensor == sensor,
                        onClick = { onUpdateIotConfig(techState.iotBoard, sensor, techState.iotPin, techState.iotIntervalMs) },
                        label = { Text(sensor) }
                    )
                }
            }
            OutlinedTextField(
                value = techState.iotPin,
                onValueChange = { onUpdateIotConfig(techState.iotBoard, techState.iotSensor, it, techState.iotIntervalMs) },
                label = { Text("Hardware Pin") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Surface(shape = RoundedCornerShape(12.dp), color = ObsidianBlack) {
                Text(
                    text = techState.iotFirmwareCode,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = SuccessMint,
                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApiSchemaBuilderCard(
    techState: TechDevUiState,
    onUpdateApiConfig: (String, String, String, String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("OpenAPI 3.1 & Typed JSON Schema Generator", style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("GET", "POST", "PUT", "PATCH").forEach { m ->
                    FilterChip(
                        selected = techState.apiMethod == m,
                        onClick = { onUpdateApiConfig(techState.apiResourceName, m, techState.apiEndpointPath, techState.apiFieldsCsv) },
                        label = { Text(m) }
                    )
                }
            }
            OutlinedTextField(
                value = techState.apiResourceName,
                onValueChange = { onUpdateApiConfig(it, techState.apiMethod, techState.apiEndpointPath, techState.apiFieldsCsv) },
                label = { Text("Schema Resource Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = techState.apiEndpointPath,
                onValueChange = { onUpdateApiConfig(techState.apiResourceName, techState.apiMethod, it, techState.apiFieldsCsv) },
                label = { Text("Endpoint Path") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = techState.apiFieldsCsv,
                onValueChange = { onUpdateApiConfig(techState.apiResourceName, techState.apiMethod, techState.apiEndpointPath, it) },
                label = { Text("Typed Fields (name:type, ...)") },
                modifier = Modifier.fillMaxWidth()
            )
            Surface(shape = RoundedCornerShape(12.dp), color = ObsidianBlack) {
                Text(
                    text = techState.apiSchemaJson,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = WarningAmber,
                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                )
            }
        }
    }
}
