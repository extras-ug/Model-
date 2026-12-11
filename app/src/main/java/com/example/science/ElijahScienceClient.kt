package com.example.science

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

/**
 * Logic & Server Connector for the Elijah AI & Chemistry Lab.
 * Keeps `ElijahScienceAiScreen.kt` 100% pure UI.
 * Calls `server/elijahScienceAiLogic.js` over HTTP when Server Mode is reachable,
 * and falls back cleanly to local solver execution so every editing & AI action works immediately.
 */
object ElijahScienceClient {

    val defaultElements: List<ChemElementSpec> = listOf(
        ChemElementSpec("C", "Carbon", 6, 12.011, 4, 2.55, "#64748B", "Nonmetal"),
        ChemElementSpec("H", "Hydrogen", 1, 1.008, 1, 2.20, "#E2E8F0", "Nonmetal"),
        ChemElementSpec("O", "Oxygen", 8, 15.999, 2, 3.44, "#FF2D55", "Nonmetal"),
        ChemElementSpec("N", "Nitrogen", 7, 14.007, 3, 3.04, "#38BDF8", "Nonmetal"),
        ChemElementSpec("S", "Sulfur", 16, 32.06, 2, 2.58, "#FACC15", "Nonmetal"),
        ChemElementSpec("P", "Phosphorus", 15, 30.974, 3, 2.19, "#F59E0B", "Nonmetal"),
        ChemElementSpec("F", "Fluorine", 9, 18.998, 1, 3.98, "#10B981", "Halogen"),
        ChemElementSpec("Cl", "Chlorine", 17, 35.45, 1, 3.16, "#22C55E", "Halogen"),
        ChemElementSpec("Br", "Bromine", 35, 79.904, 1, 2.96, "#B91C1C", "Halogen")
    )

    private val elementMap = defaultElements.associateBy { it.symbol }

    val defaultPresets: List<MoleculeGraph> = listOf(
        MoleculeGraph(
            id = "caffeine",
            name = "Caffeine",
            iupac = "1,3,7-Trimethylpurine-2,6-dione",
            description = "Central nervous system stimulant alkaloid of the methylxanthine class.",
            atoms = listOf(
                MoleculeAtom("a1", "N", 0.30f, 0.38f),
                MoleculeAtom("a2", "C", 0.30f, 0.56f),
                MoleculeAtom("a3", "N", 0.44f, 0.66f),
                MoleculeAtom("a4", "C", 0.58f, 0.56f),
                MoleculeAtom("a5", "C", 0.58f, 0.38f),
                MoleculeAtom("a6", "C", 0.44f, 0.28f),
                MoleculeAtom("a7", "N", 0.74f, 0.34f),
                MoleculeAtom("a8", "C", 0.82f, 0.47f),
                MoleculeAtom("a9", "N", 0.74f, 0.60f),
                MoleculeAtom("a10", "O", 0.16f, 0.64f),
                MoleculeAtom("a11", "O", 0.44f, 0.13f),
                MoleculeAtom("a12", "C", 0.16f, 0.30f),
                MoleculeAtom("a13", "C", 0.44f, 0.82f),
                MoleculeAtom("a14", "C", 0.78f, 0.18f)
            ),
            bonds = listOf(
                MoleculeBond("b1", "a1", "a2", 1),
                MoleculeBond("b2", "a2", "a3", 1),
                MoleculeBond("b3", "a3", "a4", 1),
                MoleculeBond("b4", "a4", "a5", 2),
                MoleculeBond("b5", "a5", "a6", 1),
                MoleculeBond("b6", "a6", "a1", 1),
                MoleculeBond("b7", "a5", "a7", 1),
                MoleculeBond("b8", "a7", "a8", 1),
                MoleculeBond("b9", "a8", "a9", 2),
                MoleculeBond("b10", "a9", "a4", 1),
                MoleculeBond("b11", "a2", "a10", 2),
                MoleculeBond("b12", "a6", "a11", 2),
                MoleculeBond("b13", "a1", "a12", 1),
                MoleculeBond("b14", "a3", "a13", 1),
                MoleculeBond("b15", "a7", "a14", 1)
            )
        ),
        MoleculeGraph(
            id = "aspirin",
            name = "Aspirin",
            iupac = "2-Acetoxybenzoic Acid",
            description = "Salicylate NSAID featuring an aromatic ring, carboxylic acid & ester group.",
            atoms = listOf(
                MoleculeAtom("a1", "C", 0.42f, 0.34f),
                MoleculeAtom("a2", "C", 0.56f, 0.42f),
                MoleculeAtom("a3", "C", 0.56f, 0.60f),
                MoleculeAtom("a4", "C", 0.42f, 0.68f),
                MoleculeAtom("a5", "C", 0.28f, 0.60f),
                MoleculeAtom("a6", "C", 0.28f, 0.42f),
                MoleculeAtom("a7", "C", 0.42f, 0.18f),
                MoleculeAtom("a8", "O", 0.28f, 0.10f),
                MoleculeAtom("a9", "O", 0.56f, 0.10f),
                MoleculeAtom("a10", "O", 0.72f, 0.34f),
                MoleculeAtom("a11", "C", 0.84f, 0.46f),
                MoleculeAtom("a12", "O", 0.84f, 0.62f),
                MoleculeAtom("a13", "C", 0.93f, 0.34f)
            ),
            bonds = listOf(
                MoleculeBond("b1", "a1", "a2", 2),
                MoleculeBond("b2", "a2", "a3", 1),
                MoleculeBond("b3", "a3", "a4", 2),
                MoleculeBond("b4", "a4", "a5", 1),
                MoleculeBond("b5", "a5", "a6", 2),
                MoleculeBond("b6", "a6", "a1", 1),
                MoleculeBond("b7", "a1", "a7", 1),
                MoleculeBond("b8", "a7", "a8", 2),
                MoleculeBond("b9", "a7", "a9", 1),
                MoleculeBond("b10", "a2", "a10", 1),
                MoleculeBond("b11", "a10", "a11", 1),
                MoleculeBond("b12", "a11", "a12", 2),
                MoleculeBond("b13", "a11", "a13", 1)
            )
        ),
        MoleculeGraph(
            id = "benzene",
            name = "Benzene",
            iupac = "Cyclohexa-1,3,5-triene",
            description = "6-carbon conjugated aromatic hydrocarbon ring.",
            atoms = listOf(
                MoleculeAtom("a1", "C", 0.50f, 0.24f),
                MoleculeAtom("a2", "C", 0.68f, 0.36f),
                MoleculeAtom("a3", "C", 0.68f, 0.60f),
                MoleculeAtom("a4", "C", 0.50f, 0.72f),
                MoleculeAtom("a5", "C", 0.32f, 0.60f),
                MoleculeAtom("a6", "C", 0.32f, 0.36f)
            ),
            bonds = listOf(
                MoleculeBond("b1", "a1", "a2", 2),
                MoleculeBond("b2", "a2", "a3", 1),
                MoleculeBond("b3", "a3", "a4", 2),
                MoleculeBond("b4", "a4", "a5", 1),
                MoleculeBond("b5", "a5", "a6", 2),
                MoleculeBond("b6", "a6", "a1", 1)
            )
        ),
        MoleculeGraph(
            id = "ethanol",
            name = "Ethanol",
            iupac = "Ethanol (Ethyl Alcohol)",
            description = "Polar protic solvent & alcohol with hydroxyl hydrogen bonding.",
            atoms = listOf(
                MoleculeAtom("a1", "C", 0.26f, 0.54f),
                MoleculeAtom("a2", "C", 0.45f, 0.43f),
                MoleculeAtom("a3", "O", 0.64f, 0.54f),
                MoleculeAtom("a4", "H", 0.79f, 0.44f)
            ),
            bonds = listOf(
                MoleculeBond("b1", "a1", "a2", 1),
                MoleculeBond("b2", "a2", "a3", 1),
                MoleculeBond("b3", "a3", "a4", 1)
            )
        ),
        MoleculeGraph(
            id = "dopamine",
            name = "Dopamine",
            iupac = "4-(2-Aminoethyl)benzene-1,2-diol",
            description = "Catecholamine neurotransmitter with catechol ring & ethylamine chain.",
            atoms = listOf(
                MoleculeAtom("a1", "C", 0.34f, 0.32f),
                MoleculeAtom("a2", "C", 0.48f, 0.40f),
                MoleculeAtom("a3", "C", 0.48f, 0.58f),
                MoleculeAtom("a4", "C", 0.34f, 0.66f),
                MoleculeAtom("a5", "C", 0.20f, 0.58f),
                MoleculeAtom("a6", "C", 0.20f, 0.40f),
                MoleculeAtom("a7", "O", 0.10f, 0.30f),
                MoleculeAtom("a8", "O", 0.10f, 0.68f),
                MoleculeAtom("a9", "C", 0.63f, 0.50f),
                MoleculeAtom("a10", "C", 0.76f, 0.40f),
                MoleculeAtom("a11", "N", 0.89f, 0.50f)
            ),
            bonds = listOf(
                MoleculeBond("b1", "a1", "a2", 2),
                MoleculeBond("b2", "a2", "a3", 1),
                MoleculeBond("b3", "a3", "a4", 2),
                MoleculeBond("b4", "a4", "a5", 1),
                MoleculeBond("b5", "a5", "a6", 2),
                MoleculeBond("b6", "a6", "a1", 1),
                MoleculeBond("b7", "a6", "a7", 1),
                MoleculeBond("b8", "a5", "a8", 1),
                MoleculeBond("b9", "a3", "a9", 1),
                MoleculeBond("b10", "a9", "a10", 1),
                MoleculeBond("b11", "a10", "a11", 1)
            )
        ),
        MoleculeGraph(
            id = "water",
            name = "Water",
            iupac = "Oxidane (H2O)",
            description = "Bent 104.5 degree sp3 polar molecule.",
            atoms = listOf(
                MoleculeAtom("a1", "O", 0.50f, 0.42f),
                MoleculeAtom("a2", "H", 0.34f, 0.58f),
                MoleculeAtom("a3", "H", 0.66f, 0.58f)
            ),
            bonds = listOf(
                MoleculeBond("b1", "a1", "a2", 1),
                MoleculeBond("b2", "a1", "a3", 1)
            )
        )
    )

    // --- Graph Editing Operations ---

    fun addAtomToGraph(
        graph: MoleculeGraph,
        elementSymbol: String,
        x: Float,
        y: Float,
        bondToAtomId: String?,
        bondOrder: Int
    ): Pair<MoleculeGraph, String> {
        val newId = "a_${UUID.randomUUID().toString().take(8)}"
        val atom = MoleculeAtom(
            id = newId,
            element = elementSymbol,
            x = x.coerceIn(0.06f, 0.94f),
            y = y.coerceIn(0.08f, 0.92f)
        )
        val newBonds = graph.bonds.toMutableList()
        if (!bondToAtomId.isNullOrBlank() && graph.atoms.any { it.id == bondToAtomId }) {
            newBonds.add(
                MoleculeBond(
                    id = "b_${UUID.randomUUID().toString().take(8)}",
                    fromId = bondToAtomId,
                    toId = newId,
                    order = bondOrder.coerceIn(1, 3)
                )
            )
        }
        val updated = graph.copy(
            name = if (graph.atoms.isEmpty()) "Custom Molecule" else graph.name,
            atoms = graph.atoms + atom,
            bonds = newBonds
        )
        return updated to newId
    }

    fun moveAtomInGraph(graph: MoleculeGraph, atomId: String, x: Float, y: Float): MoleculeGraph {
        return graph.copy(
            atoms = graph.atoms.map {
                if (it.id == atomId) it.copy(x = x.coerceIn(0.06f, 0.94f), y = y.coerceIn(0.08f, 0.92f))
                else it
            }
        )
    }

    fun toggleOrCycleBond(graph: MoleculeGraph, firstId: String, secondId: String, requestedOrder: Int): MoleculeGraph {
        if (firstId == secondId) return graph
        val existingIdx = graph.bonds.indexOfFirst {
            (it.fromId == firstId && it.toId == secondId) || (it.fromId == secondId && it.toId == firstId)
        }
        val mutable = graph.bonds.toMutableList()
        if (existingIdx >= 0) {
            val cur = mutable[existingIdx]
            val nextOrder = cur.order + 1
            if (nextOrder > 3) {
                mutable.removeAt(existingIdx)
            } else {
                mutable[existingIdx] = cur.copy(order = nextOrder)
            }
        } else {
            mutable.add(
                MoleculeBond(
                    id = "b_${UUID.randomUUID().toString().take(8)}",
                    fromId = firstId,
                    toId = secondId,
                    order = requestedOrder.coerceIn(1, 3)
                )
            )
        }
        return graph.copy(bonds = mutable)
    }

    fun removeAtomFromGraph(graph: MoleculeGraph, atomId: String): MoleculeGraph {
        return graph.copy(
            atoms = graph.atoms.filterNot { it.id == atomId },
            bonds = graph.bonds.filterNot { it.fromId == atomId || it.toId == atomId }
        )
    }

    fun removeBondFromGraph(graph: MoleculeGraph, bondId: String): MoleculeGraph {
        return graph.copy(bonds = graph.bonds.filterNot { it.id == bondId })
    }

    fun replaceAtomElementInGraph(
        graph: MoleculeGraph,
        atomId: String,
        newElementSymbol: String,
        elements: List<ChemElementSpec> = defaultElements
    ): MoleculeGraph {
        val lookup = elements.ifEmpty { defaultElements }.associateBy { it.symbol }
        val valid = lookup[newElementSymbol]?.symbol ?: "C"
        return graph.copy(
            atoms = graph.atoms.map { atom ->
                if (atom.id == atomId) atom.copy(element = valid) else atom
            }
        )
    }

    fun bulkReplaceElementInGraph(
        graph: MoleculeGraph,
        fromElementSymbol: String,
        toElementSymbol: String,
        elements: List<ChemElementSpec> = defaultElements
    ): Pair<MoleculeGraph, Int> {
        val lookup = elements.ifEmpty { defaultElements }.associateBy { it.symbol }
        val validFrom = lookup[fromElementSymbol]?.symbol ?: fromElementSymbol
        val validTo = lookup[toElementSymbol]?.symbol ?: "N"
        var replacedCount = 0
        val nextAtoms = graph.atoms.map { atom ->
            if (atom.element.equals(validFrom, ignoreCase = true)) {
                replacedCount++
                atom.copy(element = validTo)
            } else {
                atom
            }
        }
        return graph.copy(atoms = nextAtoms) to replacedCount
    }

    fun removeAllElementInGraph(
        graph: MoleculeGraph,
        elementSymbol: String
    ): Pair<MoleculeGraph, Int> {
        val removeIds = graph.atoms
            .filter { it.element.equals(elementSymbol, ignoreCase = true) }
            .map { it.id }
            .toSet()
        if (removeIds.isEmpty()) return graph to 0
        val next = graph.copy(
            atoms = graph.atoms.filterNot { removeIds.contains(it.id) },
            bonds = graph.bonds.filterNot { removeIds.contains(it.fromId) || removeIds.contains(it.toId) }
        )
        return next to removeIds.size
    }

    fun graftFunctionalGroupInGraph(
        graph: MoleculeGraph,
        anchorAtomId: String?,
        groupKey: String
    ): Pair<MoleculeGraph, String> {
        val anchor = graph.atoms.firstOrNull { it.id == anchorAtomId }
            ?: graph.atoms.lastOrNull()
            ?: return when (groupKey.lowercase()) {
                "oh" -> addAtomToGraph(graph, "O", 0.5f, 0.5f, null, 1).first to "Placed O atom"
                "nh2" -> addAtomToGraph(graph, "N", 0.5f, 0.5f, null, 1).first to "Placed N atom"
                else -> addAtomToGraph(graph, "C", 0.5f, 0.5f, null, 1).first to "Placed C atom"
            }

        return when (groupKey.lowercase()) {
            "oh" -> {
                val (withO, oId) = addAtomToGraph(graph, "O", anchor.x + 0.12f, anchor.y - 0.10f, anchor.id, 1)
                val (withOH, _) = addAtomToGraph(withO, "H", anchor.x + 0.21f, anchor.y - 0.04f, oId, 1)
                withOH to "Grafted Hydroxyl (-OH)"
            }
            "nh2" -> {
                val (withN, _) = addAtomToGraph(graph, "N", anchor.x + 0.12f, anchor.y + 0.10f, anchor.id, 1)
                withN to "Grafted Amine (-NH₂)"
            }
            "co" -> {
                val (withCO, _) = addAtomToGraph(graph, "O", anchor.x, anchor.y - 0.15f, anchor.id, 2)
                withCO to "Added Carbonyl (=O)"
            }
            "ch3" -> {
                val (withC, _) = addAtomToGraph(graph, "C", anchor.x + 0.12f, anchor.y - 0.08f, anchor.id, 1)
                withC to "Added Methyl (-CH₃)"
            }
            "f" -> {
                val (withF, _) = addAtomToGraph(graph, "F", anchor.x + 0.11f, anchor.y + 0.11f, anchor.id, 1)
                withF to "Added Fluoro (-F)"
            }
            "cl" -> {
                val (withCl, _) = addAtomToGraph(graph, "Cl", anchor.x + 0.11f, anchor.y + 0.11f, anchor.id, 1)
                withCl to "Added Chloro (-Cl)"
            }
            else -> graph to "No group matched"
        }
    }

    // --- Analysis & Server Calls ---

    suspend fun fetchServerPresets(serverBaseUrl: String): Pair<Boolean, List<MoleculeGraph>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("${serverBaseUrl.trim().trimEnd('/')}/api/elijah/science/presets")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 2500
                    readTimeout = 3500
                }
                val code = conn.responseCode
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                require(code in 200..299)
                val json = JSONObject(body)
                val arr = json.optJSONArray("presets") ?: JSONArray()
                val parsed = buildList {
                    for (i in 0 until arr.length()) {
                        add(parseMoleculeJson(arr.getJSONObject(i)))
                    }
                }
                true to parsed.ifEmpty { defaultPresets }
            }.getOrDefault(false to defaultPresets)
        }

    suspend fun analyzeMolecule(
        molecule: MoleculeGraph,
        useServer: Boolean,
        serverBaseUrl: String,
        elements: List<ChemElementSpec> = defaultElements
    ): Pair<Boolean, MoleculeAnalysis> = withContext(Dispatchers.IO) {
        if (useServer) {
            val remote = runCatching {
                val url = URL("${serverBaseUrl.trim().trimEnd('/')}/api/elijah/science/analyze")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 2500
                    readTimeout = 4000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                OutputStreamWriter(conn.outputStream).use {
                    it.write(JSONObject().put("molecule", moleculeToJson(molecule)).toString())
                }
                val code = conn.responseCode
                val text = (if (code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
                conn.disconnect()
                val json = JSONObject(text)
                require(json.optBoolean("ok", false))
                parseAnalysisJson(json.getJSONObject("analysis"), json.optString("molV2000", ""))
            }.getOrNull()
            if (remote != null) return@withContext true to remote
        }
        false to analyzeLocally(molecule, elements)
    }

    suspend fun runAiScienceQuery(
        prompt: String,
        molecule: MoleculeGraph,
        domain: ScienceDomain,
        useServer: Boolean,
        serverBaseUrl: String,
        elements: List<ChemElementSpec> = defaultElements,
        presets: List<MoleculeGraph> = defaultPresets
    ): Triple<Boolean, MoleculeGraph, Pair<MoleculeAnalysis, Pair<String, String>>> =
        withContext(Dispatchers.IO) {
            if (useServer) {
                val remote = runCatching {
                    val url = URL("${serverBaseUrl.trim().trimEnd('/')}/api/elijah/science/ai")
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 3000
                        readTimeout = 6000
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                    val payload = JSONObject().apply {
                        put("prompt", prompt)
                        put("molecule", moleculeToJson(molecule))
                        put("domain", domain.label)
                    }
                    OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
                    val code = conn.responseCode
                    val text = (if (code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
                    conn.disconnect()
                    val json = JSONObject(text)
                    require(json.optBoolean("ok", false))
                    val res = json.getJSONObject("result")
                    val nextMol = parseMoleculeJson(res.getJSONObject("molecule"))
                    val analysis = parseAnalysisJson(res.getJSONObject("analysis"), res.optString("molV2000", ""))
                    val action = res.optString("actionSummary", "Evaluated")
                    val explanation = res.optString("explanation", "")
                    Triple(true, nextMol, analysis to (action to explanation))
                }.getOrNull()
                if (remote != null) return@withContext remote
            }

            val activeElements = elements.ifEmpty { defaultElements }
            val activePresets = presets.ifEmpty { defaultPresets }

            // Local deterministic mirror of `elijahScienceAiLogic.js` when server is offline
            val lower = prompt.trim().lowercase()
            var nextMol = molecule
            var actionSummary = ""
            when {
                lower.contains("aspirin") -> {
                    nextMol = activePresets.firstOrNull { it.id == "aspirin" } ?: molecule
                    actionSummary = "Loaded Aspirin (2-acetoxybenzoic acid)."
                }
                lower.contains("caffeine") -> {
                    nextMol = activePresets.firstOrNull { it.id == "caffeine" } ?: molecule
                    actionSummary = "Loaded Caffeine methylxanthine scaffold."
                }
                lower.contains("benzene") -> {
                    nextMol = activePresets.firstOrNull { it.id == "benzene" } ?: molecule
                    actionSummary = "Loaded Benzene aromatic ring."
                }
                lower.contains("dopamine") -> {
                    nextMol = activePresets.firstOrNull { it.id == "dopamine" } ?: molecule
                    actionSummary = "Loaded Dopamine catecholamine structure."
                }
                lower.contains("ethanol") -> {
                    nextMol = activePresets.firstOrNull { it.id == "ethanol" } ?: molecule
                    actionSummary = "Loaded Ethanol molecule."
                }
                lower.contains("water") || lower.contains("h2o") -> {
                    nextMol = activePresets.firstOrNull { it.id == "water" } ?: molecule
                    actionSummary = "Loaded Water (H2O) molecule."
                }
                lower.contains("hydroxyl") || lower.contains("add oh") || lower.contains("-oh") || Regex("\\badd\\b.*\\boh\\b").containsMatchIn(lower) -> {
                    val anchor = nextMol.atoms.lastOrNull()
                    if (anchor != null) {
                        val (withO, oId) = addAtomToGraph(nextMol, "O", anchor.x + 0.12f, anchor.y - 0.10f, anchor.id, 1)
                        val (withOH, _) = addAtomToGraph(withO, "H", anchor.x + 0.21f, anchor.y - 0.04f, oId, 1)
                        nextMol = withOH
                        actionSummary = "Appended hydroxyl (-OH) functional group."
                    }
                }
                lower.contains("amine") || lower.contains("nh2") || lower.contains("nitrogen") -> {
                    val anchor = nextMol.atoms.lastOrNull()
                    if (anchor != null) {
                        val (withN, _) = addAtomToGraph(nextMol, "N", anchor.x + 0.12f, anchor.y + 0.10f, anchor.id, 1)
                        nextMol = withN
                        actionSummary = "Attached primary amine (-NH2) substituent."
                    }
                }
                lower.contains("carbonyl") || lower.contains("oxidize") || lower.contains("c=o") -> {
                    val anchor = nextMol.atoms.firstOrNull()
                    if (anchor != null) {
                        val (withCO, _) = addAtomToGraph(nextMol, "O", anchor.x, anchor.y - 0.15f, anchor.id, 2)
                        nextMol = withCO
                        actionSummary = "Formed C=O carbonyl double bond."
                    }
                }
                lower.contains("methyl") || lower.contains("ch3") -> {
                    val anchor = nextMol.atoms.lastOrNull()
                    if (anchor != null) {
                        val (withC, _) = addAtomToGraph(nextMol, "C", anchor.x + 0.12f, anchor.y - 0.08f, anchor.id, 1)
                        nextMol = withC
                        actionSummary = "Attached methyl (-CH3) carbon group."
                    }
                }
                else -> {
                    val match = Regex("replace\\s+([a-z]{1,2})\\s+(?:with|->|to)\\s+([a-z]{1,2})", RegexOption.IGNORE_CASE).find(lower)
                    if (match != null) {
                        val fromSym = activeElements.firstOrNull { it.symbol.equals(match.groupValues[1], true) }?.symbol
                        val toSym = activeElements.firstOrNull { it.symbol.equals(match.groupValues[2], true) }?.symbol
                        if (fromSym != null && toSym != null) {
                            val (replaced, count) = bulkReplaceElementInGraph(nextMol, fromSym, toSym, activeElements)
                            nextMol = replaced
                            actionSummary = "Replaced $count $fromSym atom(s) with $toSym."
                        }
                    }
                }
            }

            val analysis = analyzeLocally(nextMol, activeElements)
            val explanation = when {
                lower.contains("bio") || lower.contains("lipinski") || lower.contains("drug") -> {
                    val pass = analysis.molarMass <= 500.0 && analysis.tpsaEstimate <= 140.0
                    "Lipinski & Bioavailability for ${nextMol.name} (${analysis.formula}): ${analysis.molarMass} g/mol, TPSA ${analysis.tpsaEstimate} Å², Membrane Rule: ${if (pass) "PASS" else "HIGH MW/PSA"}."
                }
                domain == ScienceDomain.AI_SCIENCE && (lower.contains("physics") || lower.contains("quantum")) -> {
                    "${nextMol.name} (${analysis.formula}): DBE = ${analysis.degreeOfUnsaturation} (pi conjugation index), ${analysis.heavyAtomCount} heavy atoms. Start `node server/server.js` for live server offloading."
                }
                else -> {
                    val valTxt = if (analysis.isValenceValid) "All Octets Satisfied" else analysis.warnings.joinToString("; ")
                    "${if (actionSummary.isNotBlank()) "$actionSummary " else ""}${nextMol.name} (${analysis.formula}): Molar Mass = ${analysis.molarMass} g/mol, DBE = ${analysis.degreeOfUnsaturation}, TPSA = ${analysis.tpsaEstimate} Å², Valence = $valTxt."
                }
            }
            Triple(false, nextMol, analysis to (actionSummary.ifBlank { "Evaluated ${analysis.formula}" } to explanation))
        }

    suspend fun mutateViaServerIfAvailable(
        molecule: MoleculeGraph,
        params: JSONObject,
        useServer: Boolean,
        serverBaseUrl: String
    ): Pair<Boolean, Pair<MoleculeGraph, Pair<MoleculeAnalysis, String>>>? =
        withContext(Dispatchers.IO) {
            if (!useServer) return@withContext null
            runCatching {
                val url = URL("${serverBaseUrl.trim().trimEnd('/')}/api/elijah/science/mutate")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 2000
                    readTimeout = 3500
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                val payload = JSONObject().apply {
                    put("molecule", moleculeToJson(molecule))
                    put("params", params)
                }
                OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
                val code = conn.responseCode
                val text = (if (code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
                conn.disconnect()
                val json = JSONObject(text)
                require(json.optBoolean("ok", false))
                val res = json.getJSONObject("result")
                val nextMol = parseMoleculeJson(res.getJSONObject("molecule"))
                val analysis = parseAnalysisJson(res.getJSONObject("analysis"), res.optString("molV2000", ""))
                val summary = res.optString("actionSummary", "Updated")
                true to (nextMol to (analysis to summary))
            }.getOrNull()
        }

    suspend fun exportMolV2000File(context: Context, molecule: MoleculeGraph): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "studio_exports").apply { if (!exists()) mkdirs() }
                val safe = molecule.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "molecule" }
                val file = File(dir, "${safe}_${System.currentTimeMillis()}.mol")
                file.writeText(buildMolV2000Local(molecule))
                file
            }
        }

    fun analyzeLocally(
        molecule: MoleculeGraph,
        elements: List<ChemElementSpec> = defaultElements
    ): MoleculeAnalysis {
        val lookup = elements.ifEmpty { defaultElements }.associateBy { it.symbol }
        val fallbackCarbon = lookup["C"] ?: lookup.values.firstOrNull() ?: defaultElements.first()
        val atomIds = molecule.atoms.map { it.id }.toSet()
        val bondSum = mutableMapOf<String, Int>()
        molecule.atoms.forEach { bondSum[it.id] = 0 }

        var validBonds = 0
        for (b in molecule.bonds) {
            if (atomIds.contains(b.fromId) && atomIds.contains(b.toId) && b.fromId != b.toId) {
                val ord = b.order.coerceIn(1, 3)
                bondSum[b.fromId] = (bondSum[b.fromId] ?: 0) + ord
                bondSum[b.toId] = (bondSum[b.toId] ?: 0) + ord
                validBonds++
            }
        }

        val counts = mutableMapOf<String, Int>()
        val warnings = mutableListOf<String>()
        val diagnostics = mutableMapOf<String, AtomValenceDiagnostic>()
        var implicitHTotal = 0
        var tpsa = 0.0

        for (a in molecule.atoms) {
            val spec = lookup[a.element] ?: fallbackCarbon
            counts[spec.symbol] = (counts[spec.symbol] ?: 0) + 1
            val used = bondSum[a.id] ?: 0
            val over = used > spec.maxValence
            val impH = if (!over && spec.symbol != "H") (spec.maxValence - used).coerceAtLeast(0) else 0
            if (over) {
                warnings.add("${spec.symbol} exceeds max valence ($used/${spec.maxValence})")
            } else {
                implicitHTotal += impH
            }
            when (spec.symbol) {
                "O" -> tpsa += if (used <= 1) 20.23 else 9.23
                "N" -> tpsa += if (used <= 1) 26.02 else if (used == 2) 12.03 else 3.24
                "S" -> tpsa += 25.3
            }
            diagnostics[a.id] = AtomValenceDiagnostic(used, spec.maxValence, impH, over)
        }
        if (implicitHTotal > 0) {
            counts["H"] = (counts["H"] ?: 0) + implicitHTotal
        }

        val formula = buildString {
            val cCount = counts["C"] ?: 0
            val hCount = counts["H"] ?: 0
            if (cCount > 0) {
                append("C")
                if (cCount > 1) append(cCount)
                if (hCount > 0) {
                    append("H")
                    if (hCount > 1) append(hCount)
                }
            }
            val rest = counts.keys.filter { if (cCount == 0) true else (it != "C" && it != "H") }.sorted()
            for (k in rest) {
                val n = counts[k] ?: 0
                append(k)
                if (n > 1) append(n)
            }
        }.ifBlank { "Empty" }

        var mass = 0.0
        for ((el, cnt) in counts) {
            mass += (lookup[el]?.atomicMass ?: elementMap[el]?.atomicMass ?: 12.011) * cnt
        }

        val c = counts["C"] ?: 0
        val h = counts["H"] ?: 0
        val n = counts["N"] ?: 0
        val hal = (counts["F"] ?: 0) + (counts["Cl"] ?: 0) + (counts["Br"] ?: 0)
        val dbe = if (molecule.atoms.isEmpty()) 0.0 else max(0.0, c + 1.0 - (h + hal - n) / 2.0)

        return MoleculeAnalysis(
            formula = formula,
            molarMass = Math.round(mass * 1000.0) / 1000.0,
            heavyAtomCount = molecule.atoms.count { it.element != "H" },
            totalAtomCount = molecule.atoms.size + implicitHTotal,
            explicitBondCount = validBonds,
            degreeOfUnsaturation = Math.round(dbe * 10.0) / 10.0,
            tpsaEstimate = Math.round(tpsa * 100.0) / 100.0,
            isValenceValid = warnings.isEmpty() && molecule.atoms.isNotEmpty(),
            warnings = warnings,
            atomDiagnostics = diagnostics,
            molV2000 = buildMolV2000Local(molecule)
        )
    }

    private fun buildMolV2000Local(molecule: MoleculeGraph): String {
        val indexMap = molecule.atoms.mapIndexed { idx, a -> a.id to (idx + 1) }.toMap()
        return buildString {
            appendLine(molecule.name.ifBlank { "Elijah_Molecule" })
            appendLine("  ElijahChemistry2D")
            appendLine("  V2000 Connection Table")
            appendLine("${molecule.atoms.size.toString().padStart(3)}${molecule.bonds.size.toString().padStart(3)}  0  0  0  0  0  0  0  0999 V2000")
            for (a in molecule.atoms) {
                val xStr = "%.4f".format((a.x - 0.5) * 10.0).padStart(10)
                val yStr = "%.4f".format((0.5 - a.y) * 10.0).padStart(10)
                val zStr = "    0.0000"
                val elStr = a.element.padEnd(3)
                appendLine("$xStr$yStr$zStr $elStr 0  0  0  0  0  0  0  0  0  0  0  0")
            }
            for (b in molecule.bonds) {
                val i1 = indexMap[b.fromId]
                val i2 = indexMap[b.toId]
                if (i1 != null && i2 != null) {
                    appendLine("${i1.toString().padStart(3)}${i2.toString().padStart(3)}${b.order.coerceIn(1, 3).toString().padStart(3)}  0  0  0  0")
                }
            }
            append("M  END")
        }
    }

    private fun moleculeToJson(molecule: MoleculeGraph): JSONObject {
        return JSONObject().apply {
            put("id", molecule.id)
            put("name", molecule.name)
            put("atoms", JSONArray().apply {
                molecule.atoms.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("element", a.element)
                        put("x", a.x.toDouble())
                        put("y", a.y.toDouble())
                    })
                }
            })
            put("bonds", JSONArray().apply {
                molecule.bonds.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("fromId", b.fromId)
                        put("toId", b.toId)
                        put("order", b.order)
                    })
                }
            })
        }
    }

    private fun parseMoleculeJson(obj: JSONObject): MoleculeGraph {
        val atomsArr = obj.optJSONArray("atoms") ?: JSONArray()
        val bondsArr = obj.optJSONArray("bonds") ?: JSONArray()
        val atoms = buildList {
            for (i in 0 until atomsArr.length()) {
                val a = atomsArr.getJSONObject(i)
                add(
                    MoleculeAtom(
                        id = a.optString("id", "a_$i"),
                        element = a.optString("element", "C"),
                        x = a.optDouble("x", 0.5).toFloat(),
                        y = a.optDouble("y", 0.5).toFloat()
                    )
                )
            }
        }
        val bonds = buildList {
            for (i in 0 until bondsArr.length()) {
                val b = bondsArr.getJSONObject(i)
                add(
                    MoleculeBond(
                        id = b.optString("id", "b_$i"),
                        fromId = b.optString("fromId"),
                        toId = b.optString("toId"),
                        order = b.optInt("order", 1)
                    )
                )
            }
        }
        return MoleculeGraph(
            id = obj.optString("id", "custom"),
            name = obj.optString("name", "Custom Molecule"),
            iupac = obj.optString("iupac", ""),
            description = obj.optString("description", ""),
            atoms = atoms,
            bonds = bonds
        )
    }

    private fun parseAnalysisJson(obj: JSONObject, molV2000: String): MoleculeAnalysis {
        val warnArr = obj.optJSONArray("warnings") ?: JSONArray()
        val warnings = buildList {
            for (i in 0 until warnArr.length()) add(warnArr.getString(i))
        }
        val diagObj = obj.optJSONObject("atomDiagnostics")
        val diagnostics = mutableMapOf<String, AtomValenceDiagnostic>()
        if (diagObj != null) {
            val keys = diagObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val d = diagObj.getJSONObject(k)
                diagnostics[k] = AtomValenceDiagnostic(
                    usedValence = d.optInt("usedValence", 0),
                    maxValence = d.optInt("maxValence", 4),
                    implicitHydrogens = d.optInt("implicitHydrogens", 0),
                    overValence = d.optBoolean("overValence", false)
                )
            }
        }
        return MoleculeAnalysis(
            formula = obj.optString("formula", "Empty"),
            molarMass = obj.optDouble("molarMass", 0.0),
            heavyAtomCount = obj.optInt("heavyAtomCount", 0),
            totalAtomCount = obj.optInt("totalAtomCount", 0),
            explicitBondCount = obj.optInt("explicitBondCount", 0),
            degreeOfUnsaturation = obj.optDouble("degreeOfUnsaturation", 0.0),
            tpsaEstimate = obj.optDouble("tpsaEstimate", 0.0),
            isValenceValid = obj.optBoolean("isValenceValid", true),
            warnings = warnings,
            atomDiagnostics = diagnostics,
            molV2000 = molV2000
        )
    }

    // --- Technology Development Tools Logic (mirrors `server/elijahScienceAiLogic.js`) ---

    fun evaluateLogicGate(gate: LogicGateType, a: Boolean, b: Boolean): Boolean = when (gate) {
        LogicGateType.AND -> a && b
        LogicGateType.OR -> a || b
        LogicGateType.XOR -> a != b
        LogicGateType.NAND -> !(a && b)
        LogicGateType.NOR -> !(a || b)
    }

    fun evaluateTechDevLocally(state: TechDevUiState): TechDevUiState {
        val stage1 = evaluateLogicGate(state.gate1, state.inA, state.inB)
        val outY = evaluateLogicGate(state.gate2, stage1, state.inC)
        val table = buildList {
            for (a in listOf(false, true)) {
                for (b in listOf(false, true)) {
                    for (c in listOf(false, true)) {
                        val s1 = evaluateLogicGate(state.gate1, a, b)
                        val y = evaluateLogicGate(state.gate2, s1, c)
                        add(LogicTruthRow(a, b, c, s1, y))
                    }
                }
            }
        }
        fun verilogOp(g: LogicGateType, x: String, y: String): String = when (g) {
            LogicGateType.AND -> "($x & $y)"
            LogicGateType.OR -> "($x | $y)"
            LogicGateType.XOR -> "($x ^ $y)"
            LogicGateType.NAND -> "~($x & $y)"
            LogicGateType.NOR -> "~($x | $y)"
        }
        val rtl = buildString {
            appendLine("// Synthesizable Elijah Logic Pipeline")
            appendLine("module elijah_logic_core(input logic a, input logic b, input logic c, output logic y);")
            appendLine("  logic stage1;")
            appendLine("  assign stage1 = ${verilogOp(state.gate1, "a", "b")}; // ${state.gate1.symbol}")
            appendLine("  assign y      = ${verilogOp(state.gate2, "stage1", "c")}; // ${state.gate2.symbol}")
            append("endmodule")
        }

        val cleanPin = state.iotPin.replace(Regex("[^A-Za-z0-9_]"), "_").ifBlank { "GPIO_14" }
        val safeInterval = state.iotIntervalMs.coerceIn(100, 60000)
        val fw = buildString {
            appendLine("// Elijah IoT Target: ${state.iotBoard} | Sensor: ${state.iotSensor}")
            appendLine("#include <Arduino.h>")
            appendLine("#define SENSOR_PIN $cleanPin")
            appendLine("const unsigned long TELEMETRY_MS = $safeInterval;")
            appendLine()
            appendLine("void setup() {")
            appendLine("  Serial.begin(115200);")
            appendLine("  pinMode(SENSOR_PIN, INPUT);")
            appendLine("  Serial.println(\"Elijah ${state.iotBoard} initialized (${state.iotSensor})\");")
            appendLine("}")
            appendLine()
            appendLine("void loop() {")
            appendLine("  int raw = analogRead(SENSOR_PIN);")
            appendLine("  Serial.printf(\"{\\\"board\\\":\\\"${state.iotBoard}\\\",\\\"raw\\\":%d}\\n\", raw);")
            appendLine("  delay(TELEMETRY_MS);")
            append("}")
        }

        val cleanResource = state.apiResourceName.replace(Regex("[^A-Za-z0-9_]"), "").ifBlank { "Resource" }
        val cleanEndpoint = state.apiEndpointPath.trim().ifBlank { "/api/v1/${cleanResource.lowercase()}" }
        val cleanMethod = state.apiMethod.trim().uppercase().ifBlank { "POST" }
        val validTypes = setOf("string", "number", "integer", "boolean", "array", "object")
        val propsObj = JSONObject()
        val reqArr = JSONArray()
        state.apiFieldsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { entry ->
            val parts = entry.split(":")
            val fieldName = parts.getOrNull(0)?.trim().orEmpty()
            val fieldType = parts.getOrNull(1)?.trim()?.lowercase()?.takeIf { validTypes.contains(it) } ?: "string"
            if (fieldName.isNotEmpty()) {
                propsObj.put(fieldName, JSONObject().put("type", fieldType))
                reqArr.put(fieldName)
            }
        }
        val apiJson = JSONObject().apply {
            put("openapi", "3.1.0")
            put("endpoint", cleanEndpoint)
            put("method", cleanMethod)
            put(
                "schema",
                JSONObject().apply {
                    put("title", cleanResource)
                    put("type", "object")
                    put("required", reqArr)
                    put("properties", propsObj)
                }
            )
        }.toString(2)

        val summary = when (state.activeToolTab) {
            0 -> "(${state.gate1.symbol}(A,B) -> ${state.gate2.symbol}(S1,C)) = ${if (outY) "HIGH (1)" else "LOW (0)"}"
            1 -> "${state.iotBoard} firmware on $cleanPin @ ${safeInterval}ms for ${state.iotSensor}"
            else -> "$cleanMethod $cleanEndpoint (${reqArr.length()} typed fields)"
        }

        return state.copy(
            stage1Output = stage1,
            finalOutput = outY,
            truthTable = table,
            logicVerilogCode = rtl,
            iotFirmwareCode = fw,
            apiSchemaJson = apiJson,
            lastTechSummary = summary
        )
    }

    suspend fun evaluateTechDevWithServer(
        state: TechDevUiState,
        useServer: Boolean,
        serverBaseUrl: String
    ): Pair<Boolean, TechDevUiState> = withContext(Dispatchers.IO) {
        val localEvaluated = evaluateTechDevLocally(state)
        if (!useServer) return@withContext false to localEvaluated
        val toolType = when (state.activeToolTab) {
            1 -> "IOT_FIRMWARE"
            2 -> "API_SCHEMA"
            else -> "LOGIC_CIRCUIT"
        }
        val remote = runCatching {
            val url = URL("${serverBaseUrl.trim().trimEnd('/')}/api/elijah/tech/evaluate")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2000
                readTimeout = 3500
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            val paramsObj = JSONObject().apply {
                put("gate1", state.gate1.symbol)
                put("gate2", state.gate2.symbol)
                put("inA", state.inA)
                put("inB", state.inB)
                put("inC", state.inC)
                put("board", state.iotBoard)
                put("sensor", state.iotSensor)
                put("pin", state.iotPin)
                put("intervalMs", state.iotIntervalMs)
                put("resourceName", state.apiResourceName)
                put("endpointPath", state.apiEndpointPath)
                put("httpMethod", state.apiMethod)
                put("fieldsCsv", state.apiFieldsCsv)
            }
            val payload = JSONObject().put("toolType", toolType).put("params", paramsObj)
            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
            conn.disconnect()
            val json = JSONObject(text)
            require(json.optBoolean("ok", false))
            val res = json.getJSONObject("result")
            val artifact = res.optString("generatedArtifact", "")
            val summary = res.optString("summary", localEvaluated.lastTechSummary)
            when (toolType) {
                "IOT_FIRMWARE" -> localEvaluated.copy(iotFirmwareCode = artifact.ifBlank { localEvaluated.iotFirmwareCode }, lastTechSummary = summary)
                "API_SCHEMA" -> localEvaluated.copy(apiSchemaJson = artifact.ifBlank { localEvaluated.apiSchemaJson }, lastTechSummary = summary)
                else -> localEvaluated.copy(
                    stage1Output = res.optBoolean("stage1Output", localEvaluated.stage1Output),
                    finalOutput = res.optBoolean("finalOutput", localEvaluated.finalOutput),
                    logicVerilogCode = artifact.ifBlank { localEvaluated.logicVerilogCode },
                    lastTechSummary = summary
                )
            }
        }.getOrNull()
        if (remote != null) true to remote else false to localEvaluated
    }
}
