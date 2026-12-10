package com.example.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.ceil

/**
 * Independent Creative & Architecture execution engine.
 * Runs locally from imported module files by default, and supports optional
 * handoff to the standalone Node server (`server/server.js`) when started.
 */
object StudioEngine {

    private fun exportDir(context: Context): File {
        val dir = File(context.filesDir, "studio_exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun computeArchitectureEstimate(
        rooms: List<ArchitectureRoom>,
        ceilingHeightMeters: Float
    ): ArchitectureEstimate {
        val totalAreaM = rooms.sumOf { it.areaSqMeters.toDouble() }.toFloat()
        val totalPerimeter = rooms.sumOf { it.perimeterMeters.toDouble() }.toFloat()
        val wallArea = totalPerimeter * ceilingHeightMeters.coerceIn(2.2f, 12f)
        val paintLiters = ceil(wallArea / 10.0).toInt().coerceAtLeast(1)
        val flooringBoxes = ceil(totalAreaM / 2.2).toInt().coerceAtLeast(1)
        return ArchitectureEstimate(
            totalAreaSqM = totalAreaM,
            totalAreaSqFt = totalAreaM * 10.7639f,
            totalPerimeterM = totalPerimeter,
            wallAreaSqM = wallArea,
            estimatedPaintLiters = paintLiters,
            estimatedFlooringBoxes = flooringBoxes
        )
    }

    suspend fun exportPdfDocument(
        context: Context,
        title: String,
        subtitle: String,
        bodyText: String
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = title.trim().ifBlank { "VibeReel Document" }
            val cleanSubtitle = subtitle.trim().ifBlank { "Studio Export" }
            val cleanBody = bodyText.trim().ifBlank { "Generated inside VibeReel .PDF Studio." }

            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val bgPaint = Paint().apply { color = Color.parseColor("#09090D") }
            canvas.drawRect(0f, 0f, 595f, 842f, bgPaint)

            val accentPaint = Paint().apply { color = Color.parseColor("#FF2D55") }
            canvas.drawRect(36f, 44f, 559f, 52f, accentPaint)

            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 26f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            canvas.drawText(cleanTitle.take(42), 36f, 96f, titlePaint)

            val subPaint = Paint().apply {
                color = Color.parseColor("#00F0FF")
                textSize = 14f
                isAntiAlias = true
            }
            canvas.drawText(cleanSubtitle.take(70), 36f, 124f, subPaint)

            val dividerPaint = Paint().apply { color = Color.parseColor("#2B2B3B") }
            canvas.drawRect(36f, 142f, 559f, 144f, dividerPaint)

            val bodyPaint = Paint().apply {
                color = Color.parseColor("#E5E7EB")
                textSize = 13f
                isAntiAlias = true
            }

            var y = 180f
            val words = cleanBody.split(Regex("\\s+"))
            val lineBuilder = StringBuilder()
            for (word in words) {
                if (lineBuilder.length + word.length + 1 > 68) {
                    canvas.drawText(lineBuilder.toString(), 36f, y, bodyPaint)
                    lineBuilder.clear()
                    y += 22f
                    if (y > 780f) break
                }
                if (lineBuilder.isNotEmpty()) lineBuilder.append(' ')
                lineBuilder.append(word)
            }
            if (lineBuilder.isNotEmpty() && y <= 780f) {
                canvas.drawText(lineBuilder.toString(), 36f, y, bodyPaint)
            }

            val footerPaint = Paint().apply {
                color = Color.parseColor("#A6AAB8")
                textSize = 10f
                isAntiAlias = true
            }
            canvas.drawText("VibeReel .PDF Engine • Independent Studio Module", 36f, 812f, footerPaint)

            document.finishPage(page)
            val safeName = cleanTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(32)
            val file = File(exportDir(context), "${safeName}_${System.currentTimeMillis()}.pdf")
            file.outputStream().use { out -> document.writeTo(out) }
            document.close()

            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.PDF,
                fileName = file.name,
                filePath = file.absolutePath,
                summary = "Saved .PDF (${file.length() / 1024} KB)",
                executedOnServer = false
            )
        }
    }

    suspend fun renderPdfPreviewBitmap(filePath: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(filePath)
            if (!file.exists()) return@withContext null
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return@withContext null
                    renderer.openPage(0).use { page ->
                        val bitmap = Bitmap.createBitmap(
                            page.width.coerceAtMost(800),
                            page.height.coerceAtMost(1120),
                            Bitmap.Config.ARGB_8888
                        )
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }.getOrNull()
    }

    fun buildPsColorMatrix(
        preset: String,
        brightness: Float,
        contrast: Float,
        saturation: Float
    ): ColorMatrix {
        val matrix = ColorMatrix()
        matrix.setSaturation(saturation)

        val scale = contrast
        val translate = (-0.5f * scale + 0.5f) * 255f + brightness * 100f
        val bcMatrix = ColorMatrix(
            floatArrayOf(
                scale, 0f, 0f, 0f, translate,
                0f, scale, 0f, 0f, translate,
                0f, 0f, scale, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        matrix.postConcat(bcMatrix)

        when (preset) {
            "Neon Cyber" -> {
                matrix.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.15f, 0f, 0.1f, 0f, 8f,
                            0f, 1.05f, 0.15f, 0f, 0f,
                            0.1f, 0.1f, 1.25f, 0f, 16f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            "Obsidian Noir" -> {
                val bw = ColorMatrix().apply { setSaturation(0f) }
                matrix.postConcat(bw)
            }
            "Warm Gold" -> {
                matrix.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.2f, 0.05f, 0f, 0f, 12f,
                            0f, 1.08f, 0f, 0f, 6f,
                            0f, 0f, 0.85f, 0f, -8f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            "Vivid Pop" -> {
                val pop = ColorMatrix().apply { setSaturation(1.45f) }
                matrix.postConcat(pop)
            }
        }
        return matrix
    }

    suspend fun loadSampleOrPickedBitmap(context: Context, pickedUri: Uri?): Bitmap =
        withContext(Dispatchers.IO) {
            if (pickedUri != null) {
                val decoded = context.contentResolver.openInputStream(pickedUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
                if (decoded != null) return@withContext decoded
            }
            // Generate clean geometric studio sample bitmap when no photo is picked yet
            val bmp = Bitmap.createBitmap(640, 420, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val bg = Paint().apply { color = Color.parseColor("#12121A") }
            canvas.drawRect(0f, 0f, 640f, 420f, bg)
            val orb1 = Paint().apply { color = Color.parseColor("#FF2D55"); isAntiAlias = true }
            val orb2 = Paint().apply { color = Color.parseColor("#00F0FF"); isAntiAlias = true }
            val orb3 = Paint().apply { color = Color.parseColor("#8B5CF6"); isAntiAlias = true }
            canvas.drawCircle(200f, 190f, 110f, orb1)
            canvas.drawCircle(380f, 220f, 125f, orb2)
            canvas.drawCircle(300f, 120f, 78f, orb3)
            val txtPaint = Paint().apply {
                color = Color.WHITE
                textSize = 36f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            canvas.drawText("VibeReel PS Studio", 320f, 368f, txtPaint)
            bmp
        }

    suspend fun exportPhotoshopImage(
        context: Context,
        sourceBitmap: Bitmap,
        preset: String,
        brightness: Float,
        contrast: Float,
        saturation: Float
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val outBmp = Bitmap.createBitmap(sourceBitmap.width, sourceBitmap.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBmp)
            val paint = Paint().apply {
                colorFilter = ColorMatrixColorFilter(
                    buildPsColorMatrix(preset, brightness, contrast, saturation)
                )
            }
            canvas.drawBitmap(sourceBitmap, 0f, 0f, paint)

            val file = File(exportDir(context), "ps_${preset.lowercase().replace(" ", "_")}_${System.currentTimeMillis()}.png")
            file.outputStream().use { out ->
                outBmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.PHOTOSHOP,
                fileName = file.name,
                filePath = file.absolutePath,
                summary = "Exported PNG with $preset filter",
                executedOnServer = false
            )
        }
    }

    suspend fun exportIllustratorSvg(
        context: Context,
        shape: VectorShapeType,
        badgeText: String,
        fillHex: String,
        strokeHex: String,
        strokeWidth: Int
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val label = badgeText.trim().ifBlank { "VR" }.take(6)
            val shapeSvg = when (shape) {
                VectorShapeType.CIRCLE ->
                    """<circle cx="120" cy="120" r="76" fill="$fillHex" stroke="$strokeHex" stroke-width="$strokeWidth"/>"""
                VectorShapeType.DIAMOND ->
                    """<polygon points="120,30 210,120 120,210 30,120" fill="$fillHex" stroke="$strokeHex" stroke-width="$strokeWidth"/>"""
                VectorShapeType.HEXAGON ->
                    """<polygon points="120,32 198,76 198,164 120,208 42,164 42,76" fill="$fillHex" stroke="$strokeHex" stroke-width="$strokeWidth"/>"""
            }
            val svg = """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 240 240" width="240" height="240">
                  <rect width="240" height="240" rx="36" fill="#09090D"/>
                  $shapeSvg
                  <text x="120" y="132" text-anchor="middle" font-family="sans-serif" font-weight="bold" font-size="38" fill="#FFFFFF">$label</text>
                </svg>
            """.trimIndent()

            val file = File(exportDir(context), "ai_${shape.key}_${System.currentTimeMillis()}.svg")
            file.writeText(svg)
            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.ILLUSTRATOR,
                fileName = file.name,
                filePath = file.absolutePath,
                summary = "Saved ${shape.label} vector ($label) as .SVG",
                executedOnServer = false
            )
        }
    }

    suspend fun exportPremiereSequence(
        context: Context,
        sequenceTitle: String,
        trimStartPct: Int,
        trimEndPct: Int,
        speed: Float,
        aspectRatio: String,
        lutPreset: String
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = sequenceTitle.trim().ifBlank { "Reel Cut Sequence" }
            val json = JSONObject().apply {
                put("engine", "Premiere Timeline Pro")
                put("sequenceTitle", cleanTitle)
                put("trimStartPct", trimStartPct)
                put("trimEndPct", trimEndPct)
                put("playbackSpeed", speed)
                put("aspectRatio", aspectRatio)
                put("lutPreset", lutPreset)
                put("exportedAt", System.currentTimeMillis())
            }
            val file = File(exportDir(context), "premiere_edl_${System.currentTimeMillis()}.json")
            file.writeText(json.toString(2))
            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.PREMIERE,
                fileName = file.name,
                filePath = file.absolutePath,
                summary = "$aspectRatio • $trimStartPct%-$trimEndPct% @ ${speed}x ($lutPreset)",
                executedOnServer = false
            )
        }
    }

    suspend fun exportAuditionMix(
        context: Context,
        mixTitle: String,
        vocalGain: Float,
        beatGain: Float,
        sfxGain: Float,
        noiseReduction: Boolean,
        eqPreset: String
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = mixTitle.trim().ifBlank { "Studio Audio Master" }
            val json = JSONObject().apply {
                put("engine", "Audition Audio Mixer")
                put("mixTitle", cleanTitle)
                put("vocalGain", vocalGain)
                put("beatGain", beatGain)
                put("sfxGain", sfxGain)
                put("noiseReduction", noiseReduction)
                put("eqPreset", eqPreset)
                put("sampleRateHz", 48000)
                put("bitDepth", 24)
            }
            val file = File(exportDir(context), "audition_mix_${System.currentTimeMillis()}.json")
            file.writeText(json.toString(2))
            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.AUDITION,
                fileName = file.name,
                filePath = file.absolutePath,
                summary = "$eqPreset mix (NR: ${if (noiseReduction) "ON" else "OFF"})",
                executedOnServer = false
            )
        }
    }

    suspend fun exportArchitectureBlueprintPdf(
        context: Context,
        projectName: String,
        rooms: List<ArchitectureRoom>,
        ceilingHeightMeters: Float
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = projectName.trim().ifBlank { "Creator Loft Blueprint" }
            val est = computeArchitectureEstimate(rooms, ceilingHeightMeters)

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val bgPaint = Paint().apply { color = Color.parseColor("#0B1020") }
            canvas.drawRect(0f, 0f, 595f, 842f, bgPaint)

            val gridPaint = Paint().apply {
                color = Color.parseColor("#182542")
                strokeWidth = 1f
            }
            var gx = 30f
            while (gx < 565f) {
                canvas.drawLine(gx, 30f, gx, 810f, gridPaint)
                gx += 25f
            }
            var gy = 30f
            while (gy < 810f) {
                canvas.drawLine(30f, gy, 565f, gy, gridPaint)
                gy += 25f
            }

            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 22f
                typeface = Typeface.DEFAULT_BOLD
                isAntiAlias = true
            }
            canvas.drawText("ARCHITECTURE CAD: $cleanName", 36f, 70f, titlePaint)

            val metaPaint = Paint().apply {
                color = Color.parseColor("#00F0FF")
                textSize = 13f
                isAntiAlias = true
            }
            canvas.drawText(
                "Total Area: ${"%.1f".format(est.totalAreaSqM)} m² (${"%.0f".format(est.totalAreaSqFt)} sq ft) • Ceiling: ${"%.1f".format(ceilingHeightMeters)} m",
                36f,
                96f,
                metaPaint
            )

            // Draw scaled room rectangles
            val wallPaint = Paint().apply {
                color = Color.parseColor("#38BDF8")
                style = Paint.Style.STROKE
                strokeWidth = 3f
                isAntiAlias = true
            }
            val fillPaint = Paint().apply {
                color = Color.parseColor("#1D3557")
                style = Paint.Style.FILL
            }
            val labelPaint = Paint().apply {
                color = Color.WHITE
                textSize = 11f
                isAntiAlias = true
            }

            var curX = 48f
            var curY = 140f
            var rowMaxH = 0f
            val scale = 28f
            for (room in rooms) {
                val rw = (room.widthMeters * scale).coerceIn(70f, 220f)
                val rh = (room.lengthMeters * scale).coerceIn(60f, 180f)
                if (curX + rw > 545f) {
                    curX = 48f
                    curY += rowMaxH + 22f
                    rowMaxH = 0f
                }
                val rect = RectF(curX, curY, curX + rw, curY + rh)
                canvas.drawRect(rect, fillPaint)
                canvas.drawRect(rect, wallPaint)
                canvas.drawText(room.name.take(18), curX + 8f, curY + 22f, labelPaint)
                canvas.drawText(
                    "${room.widthMeters}m × ${room.lengthMeters}m",
                    curX + 8f,
                    curY + 40f,
                    metaPaint
                )
                curX += rw + 18f
                if (rh > rowMaxH) rowMaxH = rh
            }

            val specY = (curY + rowMaxH + 64f).coerceAtLeast(520f)
            canvas.drawText("MATERIAL & BIM SCHEDULE", 36f, specY, titlePaint)
            canvas.drawText("• Total Perimeter: ${"%.1f".format(est.totalPerimeterM)} m", 36f, specY + 28f, labelPaint)
            canvas.drawText("• Interior Wall Surface: ${"%.1f".format(est.wallAreaSqM)} m²", 36f, specY + 50f, labelPaint)
            canvas.drawText("• Estimated Paint Required: ${est.estimatedPaintLiters} Liters", 36f, specY + 72f, labelPaint)
            canvas.drawText("• Estimated Flooring Boxes (2.2 m²/box): ${est.estimatedFlooringBoxes} boxes", 36f, specY + 94f, labelPaint)

            doc.finishPage(page)
            val file = File(exportDir(context), "arch_blueprint_${System.currentTimeMillis()}.pdf")
            file.outputStream().use { doc.writeTo(it) }
            doc.close()

            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.ARCHITECTURE,
                fileName = file.name,
                filePath = file.absolutePath,
                summary = "$cleanName: ${"%.1f".format(est.totalAreaSqM)} m² blueprint .PDF",
                executedOnServer = false
            )
        }
    }

    /**
     * Optional remote execution bridge for `server/server.js`.
     * When the user starts the server (`node server/server.js`), tasks can run on the server.
     */
    suspend fun executeOnServer(
        serverBaseUrl: String,
        toolId: StudioToolId,
        payload: Map<String, Any>
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = serverBaseUrl.trim().trimEnd('/')
            require(cleanBase.startsWith("http://") || cleanBase.startsWith("https://")) {
                "Server URL must start with http:// or https://"
            }
            val url = URL("$cleanBase/api/studio/run")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 8000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            val bodyJson = JSONObject().apply {
                put("toolId", toolId.id)
                put("payload", toJsonObject(payload))
            }
            OutputStreamWriter(conn.outputStream).use { it.write(bodyJson.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream.bufferedReader().use { it.readText() }
            val respJson = JSONObject(responseText)
            if (!respJson.optBoolean("ok", false)) {
                throw IllegalStateException(respJson.optString("error", "Server returned error $code"))
            }
            val res = respJson.getJSONObject("result")
            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = toolId,
                fileName = res.optString("fileName", "${toolId.id}_server_output"),
                filePath = "$cleanBase/api/studio/run",
                summary = res.optString("summary", "Executed on server"),
                executedOnServer = true
            )
        }
    }

    private fun toJsonObject(map: Map<String, Any>): JSONObject {
        val obj = JSONObject()
        for ((k, v) in map) {
            when (v) {
                is List<*> -> {
                    val arr = JSONArray()
                    for (item in v) {
                        if (item is ArchitectureRoom) {
                            arr.put(JSONObject().apply {
                                put("name", item.name)
                                put("widthM", item.widthMeters.toDouble())
                                put("lengthM", item.lengthMeters.toDouble())
                            })
                        } else {
                            arr.put(item)
                        }
                    }
                    obj.put(k, arr)
                }
                else -> obj.put(k, v)
            }
        }
        return obj
    }
}
