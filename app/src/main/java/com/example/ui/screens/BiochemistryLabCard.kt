package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.science.BiochemTools
import com.example.science.ElijahScienceUiState
import com.example.science.MoleculeGraph
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BiochemistryLabCard(
    state: ElijahScienceUiState,
    onLoadBiochemPreset: (MoleculeGraph) -> Unit,
    onApplyBiochemTransform: (String) -> Unit
) {
    val profile = remember(state.molecule, state.analysis) {
        BiochemTools.analyzeBiochemistry(state.molecule, state.analysis)
    }
    var selectedPh by remember { mutableFloatStateOf(7.4f) }
    val netCharge = remember(profile, selectedPh) {
        BiochemTools.estimateNetChargeAtPh(profile, selectedPh)
    }
    val chargeLabel = when {
        netCharge > 0.25 -> "Cationic (+${"%.2f".format(netCharge)})"
        netCharge < -0.25 -> "Anionic (${"%.2f".format(netCharge)})"
        else -> "Zwitterion / Neutral (${"%.2f".format(netCharge)})"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SuccessMint.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .testTag("biochemistry_lab_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Biotech,
                        contentDescription = null,
                        tint = SuccessMint,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Biochemistry Lab Suite",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SuccessMint.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = profile.bioClass,
                        style = MaterialTheme.typography.labelSmall,
                        color = SuccessMint,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Biomolecule scaffolds
            Text("Biomolecule Scaffolds", style = MaterialTheme.typography.labelSmall, color = MistGray)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BiochemTools.biochemPresets, key = { "bio_${it.id}" }) { preset ->
                    FilterChip(
                        selected = state.molecule.name == preset.name,
                        onClick = { onLoadBiochemPreset(preset) },
                        label = { Text(preset.name, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ObsidianElevated,
                            labelColor = MistGray,
                            selectedContainerColor = SuccessMint.copy(alpha = 0.24f),
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            // Biochemistry functional groups
            Text("Biochem Functional Groups (onto selected atom)", style = MaterialTheme.typography.labelSmall, color = MistGray)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "cooh" to "+ COOH",
                    "po4" to "+ PO₄",
                    "sh" to "+ SH",
                    "peptide" to "+ Peptide",
                    "cho" to "+ CHO",
                    "ester" to "+ Ester",
                    "disulfide" to "-S-S- Link"
                ).forEach { (key, label) ->
                    OutlinedButton(
                        onClick = { onApplyBiochemTransform(key) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("bio_group_$key")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = NeonCyan, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            // Structural transforms
            Text("Structural & Reaction Transforms", style = MaterialTheme.typography.labelSmall, color = MistGray)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "oxidize" to "Oxidize C=O",
                    "saturate" to "Hydrogenate",
                    "expand_h" to "Show Explicit H",
                    "strip_h" to "Hide H",
                    "tidy_ring" to "Tidy Ring"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = false,
                        onClick = { onApplyBiochemTransform(key) },
                        label = { Text(label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ObsidianElevated,
                            labelColor = WarningAmber
                        ),
                        modifier = Modifier.testTag("bio_transform_$key")
                    )
                }
            }

            // Live Lipinski & Biochemical metrics
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ObsidianOutline, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lipinski Rule-of-5",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${profile.lipinskiScore}/4 • ${if (profile.lipinskiPassed) "Drug-like" else "Alert"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (profile.lipinskiPassed) SuccessMint else PulseCoral,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("HBD: ${profile.hbdCount}", style = MaterialTheme.typography.labelSmall, color = MistGray)
                        Text("HBA: ${profile.hbaCount}", style = MaterialTheme.typography.labelSmall, color = MistGray)
                        Text("LogP: ${profile.estimatedLogP}", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                        Text("TPSA: ${state.analysis.tpsaEstimate} Å²", style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                    }
                    if (profile.detectedGroups.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            profile.detectedGroups.forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = ElectricViolet.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (profile.lipinskiNotes.isNotEmpty()) {
                        Text(
                            text = "Flags: ${profile.lipinskiNotes.joinToString(" • ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = PulseCoral
                        )
                    }
                }
            }

            // Interactive pH & Ionization Estimator
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "pH ${"%.1f".format(selectedPh)} Ionization",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = chargeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                netCharge > 0.25 -> NeonCyan
                                netCharge < -0.25 -> PulseCoral
                                else -> SuccessMint
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = selectedPh,
                        onValueChange = { selectedPh = it },
                        valueRange = 1f..14f,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = NeonCyan
                        ),
                        modifier = Modifier.testTag("bio_ph_slider")
                    )
                }
            }
        }
    }
}
