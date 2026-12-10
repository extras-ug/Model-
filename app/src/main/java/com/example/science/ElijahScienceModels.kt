package com.example.science

data class ChemElementSpec(
    val symbol: String,
    val name: String,
    val atomicNumber: Int,
    val atomicMass: Double,
    val maxValence: Int,
    val electronegativity: Double,
    val colorHex: String,
    val category: String
)

data class MoleculeAtom(
    val id: String,
    val element: String,
    val x: Float, // normalized 0f..1f canvas coordinate
    val y: Float  // normalized 0f..1f canvas coordinate
)

data class MoleculeBond(
    val id: String,
    val fromId: String,
    val toId: String,
    val order: Int = 1 // 1 = single, 2 = double, 3 = triple
)

data class MoleculeGraph(
    val id: String,
    val name: String,
    val iupac: String = "",
    val description: String = "",
    val atoms: List<MoleculeAtom>,
    val bonds: List<MoleculeBond>
)

data class AtomValenceDiagnostic(
    val usedValence: Int,
    val maxValence: Int,
    val implicitHydrogens: Int,
    val overValence: Boolean
)

data class MoleculeAnalysis(
    val formula: String = "Empty",
    val molarMass: Double = 0.0,
    val heavyAtomCount: Int = 0,
    val totalAtomCount: Int = 0,
    val explicitBondCount: Int = 0,
    val degreeOfUnsaturation: Double = 0.0,
    val tpsaEstimate: Double = 0.0,
    val isValenceValid: Boolean = true,
    val warnings: List<String> = emptyList(),
    val atomDiagnostics: Map<String, AtomValenceDiagnostic> = emptyMap(),
    val molV2000: String = ""
)

enum class MoleculeEditorTool(val label: String) {
    SELECT_MOVE("Move"),
    ADD_ATOM("Add"),
    REPLACE_ATOM("Replace"),
    REMOVE_ATOM("Remove"),
    BOND("Bond")
}

enum class ScienceDomain(val label: String) {
    CHEMISTRY("Chemistry Lab"),
    TECH_DEV("Tech Dev Lab"),
    AI_SCIENCE("AI Science")
}

enum class LogicGateType(val symbol: String) {
    AND("AND"),
    OR("OR"),
    XOR("XOR"),
    NAND("NAND"),
    NOR("NOR")
}

data class LogicTruthRow(
    val a: Boolean,
    val b: Boolean,
    val c: Boolean,
    val stage1: Boolean,
    val output: Boolean
)

data class TechDevUiState(
    val activeToolTab: Int = 0, // 0 = Logic Circuit, 1 = IoT Firmware, 2 = API Schema
    val gate1: LogicGateType = LogicGateType.XOR,
    val gate2: LogicGateType = LogicGateType.AND,
    val inA: Boolean = true,
    val inB: Boolean = false,
    val inC: Boolean = true,
    val stage1Output: Boolean = true,
    val finalOutput: Boolean = true,
    val truthTable: List<LogicTruthRow> = emptyList(),
    val logicVerilogCode: String = "",
    val iotBoard: String = "ESP32-S3",
    val iotSensor: String = "BME280 Environmental",
    val iotPin: String = "GPIO_14",
    val iotIntervalMs: Int = 2000,
    val iotFirmwareCode: String = "",
    val apiResourceName: String = "MoleculeAnalysis",
    val apiMethod: String = "POST",
    val apiEndpointPath: String = "/api/v1/moleculeanalysis",
    val apiFieldsCsv: String = "id:string, formula:string, molarMass:number, verified:boolean",
    val apiSchemaJson: String = "",
    val lastTechSummary: String = ""
)

data class ElijahScienceUiState(
    val selectedDomain: ScienceDomain = ScienceDomain.CHEMISTRY,
    val activeTool: MoleculeEditorTool = MoleculeEditorTool.ADD_ATOM,
    val selectedElementSymbol: String = "C",
    val selectedBondOrder: Int = 1,
    val pendingBondAtomId: String? = null,
    val selectedAtomId: String? = null,
    val replaceFromSymbol: String = "C",
    val replaceToSymbol: String = "N",
    val elements: List<ChemElementSpec> = emptyList(),
    val presets: List<MoleculeGraph> = emptyList(),
    val molecule: MoleculeGraph = MoleculeGraph("empty", "Custom Molecule", "", "", emptyList(), emptyList()),
    val analysis: MoleculeAnalysis = MoleculeAnalysis(),
    val undoStackSize: Int = 0,
    val aiPrompt: String = "",
    val aiLastAction: String = "",
    val aiExplanation: String = "Select a preset molecule, use hand tools to add/move/replace/remove atoms, or switch to Tech Dev Lab.",
    val isProcessing: Boolean = false,
    val useServerLogic: Boolean = true,
    val serverUrl: String = "http://10.0.2.2:8787",
    val serverConnected: Boolean = false,
    val lastMolExportPath: String? = null,
    val techDev: TechDevUiState = TechDevUiState()
)
