package com.example.science

import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class BiochemProfile(
    val bioClass: String,
    val detectedGroups: List<String>,
    val hbdCount: Int,
    val hbaCount: Int,
    val estimatedLogP: Double,
    val lipinskiScore: Int,
    val lipinskiPassed: Boolean,
    val lipinskiNotes: List<String>,
    val carboxylCount: Int,
    val phosphateCount: Int,
    val amineCount: Int,
    val thiolCount: Int,
    val hydroxylCount: Int,
    val peptideBondCount: Int
)

/**
 * Pure biochemistry editing & analysis toolkit for the Lab workspace:
 * - Foundational biomolecule scaffolds (amino acids, carbohydrate, nucleotide core, metabolite)
 * - Functional group grafting (-COOH, -PO4, -SH, -CO-NH- peptide link, -CHO, -COOCH3)
 * - Structural transforms (Hydrogenate/Saturate, Oxidize C-O -> C=O, Disulfide -S-S-, Expand H, Strip H, Auto-Tidy Ring)
 * - Live Lipinski Rule-of-5 screening, biochemical class detection, and Henderson-Hasselbalch pH charge modeling
 */
object BiochemTools {

    val biochemPresets: List<MoleculeGraph> = listOf(
        MoleculeGraph(
            id = "glycine",
            name = "Glycine",
            iupac = "2-Aminoacetic acid (Gly)",
            description = "Simplest proteinogenic amino acid with amine and carboxyl groups.",
            atoms = listOf(
                MoleculeAtom("g1", "N", 0.20f, 0.56f),
                MoleculeAtom("g2", "C", 0.38f, 0.44f),
                MoleculeAtom("g3", "C", 0.58f, 0.54f),
                MoleculeAtom("g4", "O", 0.60f, 0.28f),
                MoleculeAtom("g5", "O", 0.76f, 0.64f),
                MoleculeAtom("g6", "H", 0.88f, 0.54f)
            ),
            bonds = listOf(
                MoleculeBond("gb1", "g1", "g2", 1),
                MoleculeBond("gb2", "g2", "g3", 1),
                MoleculeBond("gb3", "g3", "g4", 2),
                MoleculeBond("gb4", "g3", "g5", 1),
                MoleculeBond("gb5", "g5", "g6", 1)
            )
        ),
        MoleculeGraph(
            id = "alanine",
            name = "Alanine",
            iupac = "2-Aminopropanoic acid (Ala)",
            description = "Non-polar aliphatic amino acid featuring a chiral alpha-carbon methyl side chain.",
            atoms = listOf(
                MoleculeAtom("al1", "N", 0.16f, 0.56f),
                MoleculeAtom("al2", "C", 0.34f, 0.46f),
                MoleculeAtom("al3", "C", 0.34f, 0.74f),
                MoleculeAtom("al4", "C", 0.56f, 0.52f),
                MoleculeAtom("al5", "O", 0.58f, 0.26f),
                MoleculeAtom("al6", "O", 0.74f, 0.64f),
                MoleculeAtom("al7", "H", 0.88f, 0.54f)
            ),
            bonds = listOf(
                MoleculeBond("ab1", "al1", "al2", 1),
                MoleculeBond("ab2", "al2", "al3", 1),
                MoleculeBond("ab3", "al2", "al4", 1),
                MoleculeBond("ab4", "al4", "al5", 2),
                MoleculeBond("ab5", "al4", "al6", 1),
                MoleculeBond("ab6", "al6", "al7", 1)
            )
        ),
        MoleculeGraph(
            id = "pyruvate",
            name = "Pyruvate",
            iupac = "2-Oxopropanoic acid",
            description = "Key glycolysis end product linking sugar metabolism to the citric acid cycle.",
            atoms = listOf(
                MoleculeAtom("p1", "C", 0.18f, 0.58f),
                MoleculeAtom("p2", "C", 0.38f, 0.46f),
                MoleculeAtom("p3", "O", 0.38f, 0.20f),
                MoleculeAtom("p4", "C", 0.58f, 0.56f),
                MoleculeAtom("p5", "O", 0.60f, 0.30f),
                MoleculeAtom("p6", "O", 0.76f, 0.66f),
                MoleculeAtom("p7", "H", 0.89f, 0.56f)
            ),
            bonds = listOf(
                MoleculeBond("pb1", "p1", "p2", 1),
                MoleculeBond("pb2", "p2", "p3", 2),
                MoleculeBond("pb3", "p2", "p4", 1),
                MoleculeBond("pb4", "p4", "p5", 2),
                MoleculeBond("pb5", "p4", "p6", 1),
                MoleculeBond("pb6", "p6", "p7", 1)
            )
        ),
        MoleculeGraph(
            id = "glucose_linear",
            name = "Glucose",
            iupac = "D-Glucose (Open-chain aldose)",
            description = "Primary cellular energy hexose sugar with aldehyde and multiple hydroxyl groups.",
            atoms = listOf(
                MoleculeAtom("gl1", "O", 0.12f, 0.32f),
                MoleculeAtom("gl2", "C", 0.20f, 0.52f),
                MoleculeAtom("gl3", "C", 0.34f, 0.42f),
                MoleculeAtom("gl4", "O", 0.34f, 0.20f),
                MoleculeAtom("gl5", "C", 0.48f, 0.54f),
                MoleculeAtom("gl6", "O", 0.48f, 0.78f),
                MoleculeAtom("gl7", "C", 0.62f, 0.42f),
                MoleculeAtom("gl8", "O", 0.62f, 0.20f),
                MoleculeAtom("gl9", "C", 0.76f, 0.54f),
                MoleculeAtom("gl10", "O", 0.76f, 0.78f),
                MoleculeAtom("gl11", "C", 0.89f, 0.44f),
                MoleculeAtom("gl12", "O", 0.90f, 0.24f)
            ),
            bonds = listOf(
                MoleculeBond("glb1", "gl1", "gl2", 2),
                MoleculeBond("glb2", "gl2", "gl3", 1),
                MoleculeBond("glb3", "gl3", "gl4", 1),
                MoleculeBond("glb4", "gl3", "gl5", 1),
                MoleculeBond("glb5", "gl5", "gl6", 1),
                MoleculeBond("glb6", "gl5", "gl7", 1),
                MoleculeBond("glb7", "gl7", "gl8", 1),
                MoleculeBond("glb8", "gl7", "gl9", 1),
                MoleculeBond("glb9", "gl9", "gl10", 1),
                MoleculeBond("glb10", "gl9", "gl11", 1),
                MoleculeBond("glb11", "gl11", "gl12", 1)
            )
        ),
        MoleculeGraph(
            id = "cysteine",
            name = "Cysteine",
            iupac = "2-Amino-3-mercaptopropanoic acid (Cys)",
            description = "Sulfur-containing amino acid capable of forming disulfide cross-links (-S-S-).",
            atoms = listOf(
                MoleculeAtom("cy1", "N", 0.16f, 0.58f),
                MoleculeAtom("cy2", "C", 0.34f, 0.46f),
                MoleculeAtom("cy3", "C", 0.34f, 0.72f),
                MoleculeAtom("cy4", "S", 0.18f, 0.82f),
                MoleculeAtom("cy5", "C", 0.56f, 0.52f),
                MoleculeAtom("cy6", "O", 0.58f, 0.26f),
                MoleculeAtom("cy7", "O", 0.74f, 0.64f),
                MoleculeAtom("cy8", "H", 0.88f, 0.54f)
            ),
            bonds = listOf(
                MoleculeBond("cyb1", "cy1", "cy2", 1),
                MoleculeBond("cyb2", "cy2", "cy3", 1),
                MoleculeBond("cyb3", "cy3", "cy4", 1),
                MoleculeBond("cyb4", "cy2", "cy5", 1),
                MoleculeBond("cyb5", "cy5", "cy6", 2),
                MoleculeBond("cyb6", "cy5", "cy7", 1),
                MoleculeBond("cyb7", "cy7", "cy8", 1)
            )
        ),
        MoleculeGraph(
            id = "amp_core",
            name = "Phospho-Sugar",
            iupac = "Ribose-5-phosphate model",
            description = "Phosphorylated sugar backbone representing nucleic acid & ATP building blocks.",
            atoms = listOf(
                MoleculeAtom("ps1", "P", 0.18f, 0.50f),
                MoleculeAtom("ps2", "O", 0.10f, 0.28f),
                MoleculeAtom("ps3", "O", 0.10f, 0.72f),
                MoleculeAtom("ps4", "O", 0.34f, 0.50f),
                MoleculeAtom("ps5", "C", 0.48f, 0.42f),
                MoleculeAtom("ps6", "C", 0.62f, 0.34f),
                MoleculeAtom("ps7", "O", 0.76f, 0.42f),
                MoleculeAtom("ps8", "C", 0.74f, 0.62f),
                MoleculeAtom("ps9", "C", 0.58f, 0.64f),
                MoleculeAtom("ps10", "O", 0.56f, 0.84f),
                MoleculeAtom("ps11", "O", 0.86f, 0.72f)
            ),
            bonds = listOf(
                MoleculeBond("psb1", "ps1", "ps2", 2),
                MoleculeBond("psb2", "ps1", "ps3", 1),
                MoleculeBond("psb3", "ps1", "ps4", 1),
                MoleculeBond("psb4", "ps4", "ps5", 1),
                MoleculeBond("psb5", "ps5", "ps6", 1),
                MoleculeBond("psb6", "ps6", "ps7", 1),
                MoleculeBond("psb7", "ps7", "ps8", 1),
                MoleculeBond("psb8", "ps8", "ps9", 1),
                MoleculeBond("psb9", "ps9", "ps6", 1),
                MoleculeBond("psb10", "ps9", "ps10", 1),
                MoleculeBond("psb11", "ps8", "ps11", 1)
            )
        )
    )

    /**
     * Grafts a biochemistry functional group or executes a structural transform.
     */
    fun applyTransform(
        graph: MoleculeGraph,
        anchorAtomId: String?,
        key: String,
        analysis: MoleculeAnalysis
    ): Pair<MoleculeGraph, String> {
        val anchor = graph.atoms.firstOrNull { it.id == anchorAtomId } ?: graph.atoms.lastOrNull()
        return when (key.lowercase()) {
            "cooh" -> {
                if (anchor == null) return addBareCarboxyl(graph)
                val (g1, cId) = ElijahScienceClient.addAtomToGraph(graph, "C", anchor.x + 0.12f, anchor.y, anchor.id, 1)
                val (g2, _) = ElijahScienceClient.addAtomToGraph(g1, "O", anchor.x + 0.18f, anchor.y - 0.16f, cId, 2)
                val (g3, ohId) = ElijahScienceClient.addAtomToGraph(g2, "O", anchor.x + 0.24f, anchor.y + 0.10f, cId, 1)
                val (g4, _) = ElijahScienceClient.addAtomToGraph(g3, "H", anchor.x + 0.34f, anchor.y + 0.04f, ohId, 1)
                g4 to "Grafted Carboxyl (-COOH)"
            }
            "po4" -> {
                if (anchor == null) return ElijahScienceClient.addAtomToGraph(graph, "P", 0.5f, 0.5f, null, 1).first to "Placed Phosphorus"
                val (g1, oBridge) = ElijahScienceClient.addAtomToGraph(graph, "O", anchor.x + 0.10f, anchor.y, anchor.id, 1)
                val (g2, pId) = ElijahScienceClient.addAtomToGraph(g1, "P", anchor.x + 0.22f, anchor.y, oBridge, 1)
                val (g3, _) = ElijahScienceClient.addAtomToGraph(g2, "O", anchor.x + 0.22f, anchor.y - 0.16f, pId, 2)
                val (g4, _) = ElijahScienceClient.addAtomToGraph(g3, "O", anchor.x + 0.33f, anchor.y + 0.06f, pId, 1)
                val (g5, _) = ElijahScienceClient.addAtomToGraph(g4, "O", anchor.x + 0.20f, anchor.y + 0.16f, pId, 1)
                g5 to "Phosphorylated (-O-PO₃²⁻)"
            }
            "sh" -> {
                if (anchor == null) return ElijahScienceClient.addAtomToGraph(graph, "S", 0.5f, 0.5f, null, 1).first to "Placed Sulfur"
                val (g1, sId) = ElijahScienceClient.addAtomToGraph(graph, "S", anchor.x + 0.12f, anchor.y + 0.10f, anchor.id, 1)
                val (g2, _) = ElijahScienceClient.addAtomToGraph(g1, "H", anchor.x + 0.22f, anchor.y + 0.18f, sId, 1)
                g2 to "Grafted Thiol (-SH)"
            }
            "peptide" -> {
                if (anchor == null) return addBareCarboxyl(graph)
                val (g1, cId) = ElijahScienceClient.addAtomToGraph(graph, "C", anchor.x + 0.12f, anchor.y - 0.04f, anchor.id, 1)
                val (g2, _) = ElijahScienceClient.addAtomToGraph(g1, "O", anchor.x + 0.12f, anchor.y - 0.20f, cId, 2)
                val (g3, nId) = ElijahScienceClient.addAtomToGraph(g2, "N", anchor.x + 0.24f, anchor.y + 0.04f, cId, 1)
                val (g4, _) = ElijahScienceClient.addAtomToGraph(g3, "C", anchor.x + 0.36f, anchor.y - 0.04f, nId, 1)
                g4 to "Extended Peptide Bond (-CO-NH-C)"
            }
            "cho" -> {
                if (anchor == null) return ElijahScienceClient.addAtomToGraph(graph, "C", 0.5f, 0.5f, null, 1).first to "Placed Carbon"
                val (g1, cId) = ElijahScienceClient.addAtomToGraph(graph, "C", anchor.x + 0.12f, anchor.y, anchor.id, 1)
                val (g2, _) = ElijahScienceClient.addAtomToGraph(g1, "O", anchor.x + 0.18f, anchor.y - 0.15f, cId, 2)
                val (g3, _) = ElijahScienceClient.addAtomToGraph(g2, "H", anchor.x + 0.24f, anchor.y + 0.08f, cId, 1)
                g3 to "Grafted Aldehyde (-CHO)"
            }
            "ester" -> {
                if (anchor == null) return addBareCarboxyl(graph)
                val (g1, cId) = ElijahScienceClient.addAtomToGraph(graph, "C", anchor.x + 0.11f, anchor.y, anchor.id, 1)
                val (g2, _) = ElijahScienceClient.addAtomToGraph(g1, "O", anchor.x + 0.11f, anchor.y - 0.16f, cId, 2)
                val (g3, oId) = ElijahScienceClient.addAtomToGraph(g2, "O", anchor.x + 0.23f, anchor.y + 0.05f, cId, 1)
                val (g4, _) = ElijahScienceClient.addAtomToGraph(g3, "C", anchor.x + 0.35f, anchor.y - 0.02f, oId, 1)
                g4 to "Grafted Methyl Ester (-COOCH₃)"
            }
            "disulfide" -> {
                val sulfur = graph.atoms.firstOrNull { it.id == anchorAtomId && it.element == "S" }
                    ?: graph.atoms.firstOrNull { it.element == "S" }
                if (sulfur != null) {
                    val (g1, s2) = ElijahScienceClient.addAtomToGraph(graph, "S", sulfur.x + 0.14f, sulfur.y, sulfur.id, 1)
                    val (g2, _) = ElijahScienceClient.addAtomToGraph(g1, "C", sulfur.x + 0.27f, sulfur.y - 0.06f, s2, 1)
                    g2 to "Formed Disulfide Bridge (-S-S-)"
                } else {
                    val base = anchor ?: return graph to "Place an atom first"
                    val (g1, s1) = ElijahScienceClient.addAtomToGraph(graph, "S", base.x + 0.12f, base.y + 0.06f, base.id, 1)
                    val (g2, _) = ElijahScienceClient.addAtomToGraph(g1, "S", base.x + 0.25f, base.y + 0.06f, s1, 1)
                    g2 to "Added Disulfide Bridge (-S-S-)"
                }
            }
            "saturate" -> {
                val unsaturatedCount = graph.bonds.count { it.order > 1 }
                val nextBonds = graph.bonds.map { it.copy(order = 1) }
                graph.copy(bonds = nextBonds) to "Hydrogenated $unsaturatedCount multiple bond(s) to single"
            }
            "oxidize" -> {
                val targetBond = graph.bonds.firstOrNull { b ->
                    val from = graph.atoms.firstOrNull { it.id == b.fromId }
                    val to = graph.atoms.firstOrNull { it.id == b.toId }
                    val involvesSelected = anchor != null && (b.fromId == anchor.id || b.toId == anchor.id)
                    val isCO = (from?.element == "C" && to?.element == "O") || (from?.element == "O" && to?.element == "C")
                    b.order == 1 && isCO && (involvesSelected || anchor == null)
                } ?: graph.bonds.firstOrNull { b ->
                    val from = graph.atoms.firstOrNull { it.id == b.fromId }
                    val to = graph.atoms.firstOrNull { it.id == b.toId }
                    val isCO = (from?.element == "C" && to?.element == "O") || (from?.element == "O" && to?.element == "C")
                    b.order == 1 && isCO
                }
                if (targetBond != null) {
                    val updated = graph.bonds.map { if (it.id == targetBond.id) it.copy(order = 2) else it }
                    graph.copy(bonds = updated) to "Oxidized C-O to Carbonyl (C=O)"
                } else {
                    if (anchor == null) return graph to "Select a Carbon atom to oxidize"
                    val (g1, _) = ElijahScienceClient.addAtomToGraph(graph, "O", anchor.x, anchor.y - 0.16f, anchor.id, 2)
                    g1 to "Added Carbonyl (C=O)"
                }
            }
            "expand_h" -> {
                var current = graph
                var added = 0
                for (atom in graph.atoms) {
                    if (atom.element == "H") continue
                    val impH = analysis.atomDiagnostics[atom.id]?.implicitHydrogens ?: 0
                    for (k in 0 until impH.coerceAtMost(4)) {
                        val angle = (k * (2.0 * PI / impH.coerceAtLeast(1))) + 0.5
                        val hx = (atom.x + 0.10f * cos(angle).toFloat()).coerceIn(0.06f, 0.94f)
                        val hy = (atom.y + 0.11f * sin(angle).toFloat()).coerceIn(0.08f, 0.92f)
                        val hId = "h_${UUID.randomUUID().toString().take(7)}"
                        current = current.copy(
                            atoms = current.atoms + MoleculeAtom(hId, "H", hx, hy),
                            bonds = current.bonds + MoleculeBond("b_${UUID.randomUUID().toString().take(7)}", atom.id, hId, 1)
                        )
                        added++
                    }
                }
                current to if (added > 0) "Expanded $added explicit Hydrogen atom(s)" else "All hydrogens already explicit"
            }
            "strip_h" -> {
                val (next, count) = ElijahScienceClient.removeAllElementInGraph(graph, "H")
                next to if (count > 0) "Hid $count Hydrogen atom(s) (skeletal view)" else "No explicit H atoms to hide"
            }
            "tidy_ring" -> {
                if (graph.atoms.size < 2) return graph to "Add more atoms to auto-layout"
                val cx = 0.50f
                val cy = 0.50f
                val rx = if (graph.atoms.size <= 6) 0.24f else 0.34f
                val ry = if (graph.atoms.size <= 6) 0.26f else 0.32f
                val laidOut = graph.atoms.mapIndexed { idx, atom ->
                    val angle = (2.0 * PI * idx / graph.atoms.size) - PI / 2.0
                    atom.copy(
                        x = (cx + rx * cos(angle).toFloat()).coerceIn(0.08f, 0.92f),
                        y = (cy + ry * sin(angle).toFloat()).coerceIn(0.10f, 0.90f)
                    )
                }
                graph.copy(atoms = laidOut) to "Arranged ${laidOut.size} atoms into symmetric ring layout"
            }
            else -> ElijahScienceClient.graftFunctionalGroupInGraph(graph, anchorAtomId, key)
        }
    }

    private fun addBareCarboxyl(graph: MoleculeGraph): Pair<MoleculeGraph, String> {
        val (g1, cId) = ElijahScienceClient.addAtomToGraph(graph, "C", 0.50f, 0.50f, null, 1)
        val (g2, _) = ElijahScienceClient.addAtomToGraph(g1, "O", 0.50f, 0.28f, cId, 2)
        val (g3, _) = ElijahScienceClient.addAtomToGraph(g2, "O", 0.68f, 0.62f, cId, 1)
        return g3 to "Created Carboxyl (-COOH) seed"
    }

    /**
     * Computes live biochemistry screening metrics, detected functional groups,
     * Lipinski Rule-of-5 checks, and biochemical classification.
     */
    fun analyzeBiochemistry(graph: MoleculeGraph, analysis: MoleculeAnalysis): BiochemProfile {
        val atomMap = graph.atoms.associateBy { it.id }
        val adjacency = mutableMapOf<String, MutableList<Pair<MoleculeAtom, Int>>>()
        graph.atoms.forEach { adjacency[it.id] = mutableListOf() }
        for (bond in graph.bonds) {
            val a = atomMap[bond.fromId] ?: continue
            val b = atomMap[bond.toId] ?: continue
            adjacency[a.id]?.add(b to bond.order)
            adjacency[b.id]?.add(a to bond.order)
        }

        var carboxyl = 0
        var carbonyl = 0
        var peptide = 0
        var hydroxyl = 0
        var amine = 0
        var phosphate = 0
        var thiol = 0
        var halogen = 0
        var hbd = 0
        var hba = 0
        var cCount = 0

        for (atom in graph.atoms) {
            val neighbors = adjacency[atom.id].orEmpty()
            val diag = analysis.atomDiagnostics[atom.id]
            when (atom.element) {
                "C" -> {
                    cCount++
                    val hasDoubleO = neighbors.any { (n, o) -> n.element == "O" && o >= 2 }
                    val hasSingleO = neighbors.any { (n, o) -> n.element == "O" && o == 1 }
                    val hasSingleN = neighbors.any { (n, o) -> n.element == "N" && o == 1 }
                    if (hasDoubleO) carbonyl++
                    if (hasDoubleO && hasSingleO) carboxyl++
                    if (hasDoubleO && hasSingleN) peptide++
                }
                "O" -> {
                    hba++
                    val bondedHeavy = neighbors.count { (n, _) -> n.element != "H" }
                    val hasDouble = neighbors.any { (_, o) -> o >= 2 }
                    if (!hasDouble && bondedHeavy <= 1) {
                        hydroxyl++
                        hbd++
                    }
                }
                "N" -> {
                    hba++
                    val hasAmideCarbon = neighbors.any { (n, _) ->
                        n.element == "C" && adjacency[n.id].orEmpty().any { (nn, oo) -> nn.element == "O" && oo >= 2 }
                    }
                    if (!hasAmideCarbon && neighbors.none { (_, o) -> o >= 3 }) {
                        amine++
                    }
                    if ((diag?.implicitHydrogens ?: 0) > 0 || neighbors.any { (n, _) -> n.element == "H" }) {
                        hbd++
                    }
                }
                "P" -> {
                    if (neighbors.count { (n, _) -> n.element == "O" } >= 2) phosphate++
                }
                "S" -> {
                    if (neighbors.count { (n, _) -> n.element != "H" } <= 1) thiol++
                }
                "F", "Cl", "Br" -> halogen++
            }
        }

        val logP = ((cCount * 0.45) + (halogen * 0.60) + (thiol * 0.15) - (hydroxyl * 0.65) - (amine * 0.55) - (carboxyl * 0.85) - (phosphate * 1.40))
        val roundedLogP = (logP * 100.0).roundToInt() / 100.0

        val groups = buildList {
            if (carboxyl > 0) add("Carboxyl (-COOH) ×$carboxyl")
            if (peptide > 0) add("Peptide (-CONH-) ×$peptide")
            if (amine > 0) add("Amine (-NH₂) ×$amine")
            if (phosphate > 0) add("Phosphate (-PO₄) ×$phosphate")
            if (hydroxyl > 0) add("Hydroxyl (-OH) ×$hydroxyl")
            if (thiol > 0) add("Thiol (-SH) ×$thiol")
            if (carbonyl > carboxyl + peptide) add("Carbonyl (C=O)")
            if (halogen > 0) add("Halogen ×$halogen")
        }

        val notes = mutableListOf<String>()
        var score = 0
        if (analysis.molarMass <= 500.0) score++ else notes.add("MW > 500 Da")
        if (hbd <= 5) score++ else notes.add("HBD > 5")
        if (hba <= 10) score++ else notes.add("HBA > 10")
        if (roundedLogP <= 5.0) score++ else notes.add("LogP > 5.0")

        val bioClass = when {
            graph.atoms.isEmpty() -> "Empty Canvas"
            peptide > 0 -> "Peptide / Amide"
            carboxyl > 0 && amine > 0 -> "Amino Acid"
            phosphate > 0 -> "Nucleotide / Phospho-Sugar"
            hydroxyl >= 3 && carbonyl >= 1 -> "Carbohydrate (Sugar)"
            thiol > 0 -> "Thiol / Sulfur Bio-compound"
            carboxyl > 0 -> "Carboxylic Acid / Metabolite"
            analysis.degreeOfUnsaturation >= 4.0 -> "Aromatic / Heterocycle"
            roundedLogP >= 2.0 -> "Lipid-like / Hydrophobic"
            else -> "Small Organic Molecule"
        }

        return BiochemProfile(
            bioClass = bioClass,
            detectedGroups = groups,
            hbdCount = hbd,
            hbaCount = hba,
            estimatedLogP = roundedLogP,
            lipinskiScore = score,
            lipinskiPassed = score >= 3 && notes.size <= 1,
            lipinskiNotes = notes,
            carboxylCount = carboxyl,
            phosphateCount = phosphate,
            amineCount = amine,
            thiolCount = thiol,
            hydroxylCount = hydroxyl,
            peptideBondCount = peptide
        )
    }

    /**
     * Estimates net molecular charge at the given pH using simplified Henderson-Hasselbalch pKa values.
     */
    fun estimateNetChargeAtPh(profile: BiochemProfile, ph: Float): Double {
        val safePh = ph.coerceIn(1f, 14f).toDouble()
        fun acidFraction(pka: Double) = 1.0 / (1.0 + 10.0.pow(pka - safePh))
        fun baseFraction(pka: Double) = 1.0 / (1.0 + 10.0.pow(safePh - pka))

        val negativeCharge =
            profile.carboxylCount * acidFraction(2.3) +
                profile.phosphateCount * (acidFraction(2.1) + acidFraction(6.8)) +
                profile.thiolCount * acidFraction(8.3)
        val positiveCharge = profile.amineCount * baseFraction(9.6)
        return ((positiveCharge - negativeCharge) * 100.0).roundToInt() / 100.0
    }
}
