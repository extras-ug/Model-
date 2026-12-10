package com.example.studio

enum class StudioToolId(
    val id: String,
    val shortBadge: String,
    val title: String,
    val subtitle: String,
    val accentHex: String
) {
    PDF(
        id = "pdf",
        shortBadge = ".PDF",
        title = "PDF Document Studio",
        subtitle = "Create, open & inspect real multi-page .pdf files",
        accentHex = "#FF2D55"
    ),
    PHOTOSHOP(
        id = "ps",
        shortBadge = "PS",
        title = "PS Raster Photo Lab",
        subtitle = "Grade, rotate, adjust & export real PNG/JPG images",
        accentHex = "#00F0FF"
    ),
    ILLUSTRATOR(
        id = "illustrator",
        shortBadge = "AI",
        title = "Illustrator Vector Studio",
        subtitle = "Design badges, preview geometry & export .SVG + .PNG",
        accentHex = "#F59E0B"
    ),
    PREMIERE(
        id = "premiere",
        shortBadge = "PR",
        title = "Premiere Timeline Pro",
        subtitle = "Real MediaMuxer MP4 trim, aspect framing & reel export",
        accentHex = "#8B5CF6"
    ),
    AUDITION(
        id = "audition",
        shortBadge = "AU",
        title = "Audition Audio Mixer",
        subtitle = "Mic recording, track import, real PCM .WAV mix & play",
        accentHex = "#10B981"
    ),
    ARCHITECTURE(
        id = "architecture",
        shortBadge = "ARCH",
        title = "Architecture CAD & BIM",
        subtitle = "Persistent floor plans, cost takeoff, .SVG & CAD .PDF",
        accentHex = "#38BDF8"
    )
}

enum class VectorShapeType(val label: String, val key: String) {
    HEXAGON("Hexagon", "hexagon"),
    CIRCLE("Circle", "circle"),
    DIAMOND("Diamond", "diamond")
}

data class ArchitectureRoom(
    val id: String,
    val name: String,
    val widthMeters: Float,
    val lengthMeters: Float,
    val doors: Int = 1,
    val windows: Int = 1,
    val accentHex: String = "#00F0FF"
) {
    val areaSqMeters: Float get() = widthMeters * lengthMeters
    val areaSqFeet: Float get() = areaSqMeters * 10.7639f
    val perimeterMeters: Float get() = 2f * (widthMeters + lengthMeters)
}

data class ArchitectureEstimate(
    val totalAreaSqM: Float,
    val totalAreaSqFt: Float,
    val totalPerimeterM: Float,
    val wallAreaSqM: Float,
    val estimatedPaintLiters: Int,
    val estimatedFlooringBoxes: Int,
    val totalDoors: Int,
    val totalWindows: Int,
    val estimatedBuildCostUsd: Double
)

data class StudioExportRecord(
    val id: String,
    val toolId: StudioToolId,
    val fileName: String,
    val filePath: String,
    val summary: String,
    val executedOnServer: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

object CreativeStudioCatalog {
    val psPresets = listOf("Original", "Neon Cyber", "Obsidian Noir", "Warm Gold", "Vivid Pop")
    val premiereAspectRatios = listOf("9:16 Reel", "16:9 Cinema", "1:1 Square")
    val premiereLuts = listOf("Obsidian Contrast", "Teal & Coral", "Studio Clean", "Film 35mm")
    val auditionEqPresets = listOf("Podcast Crisp", "Studio Warm", "Bass Boost", "Vocal Air")

    val defaultArchitectureRooms = listOf(
        ArchitectureRoom("room_1", "Main Shoot Loft", 6.2f, 4.8f, doors = 2, windows = 3, accentHex = "#00F0FF"),
        ArchitectureRoom("room_2", "Edit & Color Bay", 3.6f, 3.2f, doors = 1, windows = 1, accentHex = "#FF2D55"),
        ArchitectureRoom("room_3", "Acoustic Vocal Booth", 2.5f, 2.2f, doors = 1, windows = 0, accentHex = "#10B981")
    )
}
