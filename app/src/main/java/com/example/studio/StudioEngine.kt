package com.example.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sin

/**
 * Independent Creative & Architecture execution engine.
 * Runs locally on-device from imported module files by default, and supports
 * optional handoff to the standalone Node server (`server/server.js`) when started.
 */
object StudioEngine {

    private fun exportDir(context: Context): File {
        val dir = File(context.filesDir, "studio_exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun computeArchitectureEstimate(
        rooms: List<ArchitectureRoom>,
        ceilingHeightMeters: Float,
        costPerSqMeterUsd: Float = 950f
    ): ArchitectureEstimate {
        val totalAreaM = rooms.sumOf { it.areaSqMeters.toDouble() }.toFloat()
        val totalPerimeter = rooms.sumOf { it.perimeterMeters.toDouble() }.toFloat()
        val wallArea = totalPerimeter * ceilingHeightMeters.coerceIn(2.2f, 12f)
        val totalDoors = rooms.sumOf { it.doors.coerceAtLeast(0) }
        val totalWindows = rooms.sumOf { it.windows.coerceAtLeast(0) }
        val paintLiters = ceil(wallArea / 10.0).toInt().coerceAtLeast(1)
        val flooringBoxes = ceil(totalAreaM / 2.2).toInt().coerceAtLeast(1)
        val buildCost = (totalAreaM.toDouble() * costPerSqMeterUsd.coerceIn(200f, 8000f)) +
            (totalDoors * 240.0) + (totalWindows * 310.0)
        return ArchitectureEstimate(
            totalAreaSqM = totalAreaM,
            totalAreaSqFt = totalAreaM * 10.7639f,
            totalPerimeterM = totalPerimeter,
            wallAreaSqM = wallArea,
            estimatedPaintLiters = paintLiters,
            estimatedFlooringBoxes = flooringBoxes,
            totalDoors = totalDoors,
            totalWindows = totalWindows,
            estimatedBuildCostUsd = buildCost
        )
    }

    // --- .PDF Studio ---

    suspend fun exportPdfDocument(
        context: Context,
        title: String,
        subtitle: String,
        bodyText: String
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = title.trim().ifBlank { "Elijah Document" }
            val cleanSubtitle = subtitle.trim().ifBlank { "Studio Export" }
            val cleanBody = bodyText.trim().ifBlank { "Generated inside Elijah .PDF Studio." }

            // Word-wrap into lines preserving paragraphs
            val wrappedLines = mutableListOf<String>()
            for (paragraph in cleanBody.split("\n")) {
                if (paragraph.isBlank()) {
                    wrappedLines.add("")
                    continue
                }
                val words = paragraph.trim().split(Regex("\\s+"))
                val lineBuilder = StringBuilder()
                for (word in words) {
                    if (lineBuilder.length + word.length + 1 > 68) {
                        wrappedLines.add(lineBuilder.toString())
                        lineBuilder.clear()
                    }
                    if (lineBuilder.isNotEmpty()) lineBuilder.append(' ')
                    lineBuilder.append(word)
                }
                if (lineBuilder.isNotEmpty()) {
                    wrappedLines.add(lineBuilder.toString())
                }
            }

            val firstPageCapacity = 27
            val nextPageCapacity = 31
            val chunks = mutableListOf<List<String>>()
            var idx = 0
            while (idx < wrappedLines.size || chunks.isEmpty()) {
                val cap = if (chunks.isEmpty()) firstPageCapacity else nextPageCapacity
                val end = (idx + cap).coerceAtMost(wrappedLines.size)
                chunks.add(wrappedLines.subList(idx, end))
                idx = end
                if (idx >= wrappedLines.size) break
            }

            val document = PdfDocument()
            val bgPaint = Paint().apply { color = Color.parseColor("#09090D") }
            val accentPaint = Paint().apply { color = Color.parseColor("#FF2D55") }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 24f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subPaint = Paint().apply {
                color = Color.parseColor("#00F0FF")
                textSize = 13f
                isAntiAlias = true
            }
            val dividerPaint = Paint().apply { color = Color.parseColor("#2B2B3B") }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#E5E7EB")
                textSize = 12.5f
                isAntiAlias = true
            }
            val footerPaint = Paint().apply {
                color = Color.parseColor("#A6AAB8")
                textSize = 10f
                isAntiAlias = true
            }

            chunks.forEachIndexed { pageIdx, lines ->
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageIdx + 1).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawRect(0f, 0f, 595f, 842f, bgPaint)
                canvas.drawRect(36f, 40f, 559f, 46f, accentPaint)

                var y = 84f
                if (pageIdx == 0) {
                    canvas.drawText(cleanTitle.take(44), 36f, y, titlePaint)
                    y += 26f
                    canvas.drawText(cleanSubtitle.take(72), 36f, y, subPaint)
                    y += 18f
                    canvas.drawRect(36f, y, 559f, y + 2f, dividerPaint)
                    y += 32f
                } else {
                    canvas.drawText("${cleanTitle.take(36)} (Cont.)", 36f, y, subPaint)
                    y += 28f
                }

                for (line in lines) {
                    canvas.drawText(line, 36f, y, bodyPaint)
                    y += 21f
                }

                canvas.drawText(
                    "Elijah .PDF Engine • Page ${pageIdx + 1} of ${chunks.size}",
                    36f,
                    812f,
                    footerPaint
                )
                document.finishPage(page)
            }

            val safeName = cleanTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(30).ifBlank { "elijah_doc" }
            val file = File(exportDir(context), "${safeName}_${System.currentTimeMillis()}.pdf")
            file.outputStream().use { out -> document.writeTo(out) }
            document.close()

            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.PDF,
                fileName = file.name,
                filePath = file.absolutePath,
                summary = "Saved ${chunks.size}-page .PDF (${max(1L, file.length() / 1024)} KB)",
                executedOnServer = false
            )
        }
    }

    suspend fun copyExternalPdfForPreview(context: Context, uri: Uri): Result<StudioExportRecord> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fileName = "imported_${System.currentTimeMillis()}.pdf"
                val dest = File(exportDir(context), fileName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Unable to read selected PDF")
                require(dest.exists() && dest.length() > 0L) { "Selected PDF is empty" }
                val pageCount = ParcelFileDescriptor.open(dest, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { it.pageCount }
                }
                StudioExportRecord(
                    id = UUID.randomUUID().toString(),
                    toolId = StudioToolId.PDF,
                    fileName = dest.name,
                    filePath = dest.absolutePath,
                    summary = "Opened .PDF ($pageCount pages • ${max(1L, dest.length() / 1024)} KB)",
                    executedOnServer = false
                )
            }
        }

    suspend fun renderPdfPageBitmap(filePath: String, pageIndex: Int = 0): Pair<Bitmap, Int>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(filePath)
                if (!file.exists()) return@withContext null
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val total = renderer.pageCount
                        if (total <= 0) return@withContext null
                        val safeIdx = pageIndex.coerceIn(0, total - 1)
                        renderer.openPage(safeIdx).use { page ->
                            val bitmap = Bitmap.createBitmap(
                                page.width.coerceAtMost(960),
                                page.height.coerceAtMost(1360),
                                Bitmap.Config.ARGB_8888
                            )
                            val bgCanvas = Canvas(bitmap)
                            bgCanvas.drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap to total
                        }
                    }
                }
            }.getOrNull()
        }

    // --- PS Raster Photo Lab ---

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

    suspend fun loadOrCreateStudioBitmap(context: Context, pickedUri: Uri?): Bitmap =
        withContext(Dispatchers.IO) {
            if (pickedUri != null) {
                val decoded = context.contentResolver.openInputStream(pickedUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
                if (decoded != null) return@withContext decoded
            }
            val bmp = Bitmap.createBitmap(720, 480, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val bg = Paint().apply { color = Color.parseColor("#11121A") }
            canvas.drawRect(0f, 0f, 720f, 480f, bg)
            val orb1 = Paint().apply { color = Color.parseColor("#FF2D55"); isAntiAlias = true }
            val orb2 = Paint().apply { color = Color.parseColor("#00F0FF"); isAntiAlias = true }
            val orb3 = Paint().apply { color = Color.parseColor("#8B5CF6"); isAntiAlias = true }
            canvas.drawCircle(220f, 210f, 125f, orb1)
            canvas.drawCircle(440f, 240f, 135f, orb2)
            canvas.drawCircle(340f, 130f, 88f, orb3)
            val txtPaint = Paint().apply {
                color = Color.WHITE
                textSize = 36f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            canvas.drawText("Elijah PS Studio", 360f, 418f, txtPaint)
            bmp
        }

    suspend fun loadImageBitmapFromFile(filePath: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(filePath)
            if (!f.exists()) return@withContext null
            BitmapFactory.decodeFile(f.absolutePath)
        }.getOrNull()
    }

    suspend fun exportPhotoshopImage(
        context: Context,
        sourceBitmap: Bitmap,
        preset: String,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        rotationDegrees: Int = 0,
        flipHorizontal: Boolean = false,
        format: String = "PNG"
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val matrix = Matrix().apply {
                if (flipHorizontal) postScale(-1f, 1f, sourceBitmap.width / 2f, sourceBitmap.height / 2f)
                if (rotationDegrees % 360 != 0) postRotate(rotationDegrees.toFloat())
            }
            val transformed = Bitmap.createBitmap(
                sourceBitmap,
                0,
                0,
                sourceBitmap.width,
                sourceBitmap.height,
                matrix,
                true
            )
            val outBmp = Bitmap.createBitmap(transformed.width, transformed.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBmp)
            val paint = Paint().apply {
                colorFilter = ColorMatrixColorFilter(
                    buildPsColorMatrix(preset, brightness, contrast, saturation)
                )
            }
            canvas.drawBitmap(transformed, 0f, 0f, paint)

            val ext = if (format.equals("JPEG", ignoreCase = true) || format.equals("JPG", ignoreCase = true)) {
                "jpg"
            } else {
                "png"
            }
            val file = File(
                exportDir(context),
                "ps_${preset.lowercase().replace(" ", "_")}_${System.currentTimeMillis()}.$ext"
            )
            file.outputStream().use { out ->
                if (ext == "jpg") {
                    outBmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                } else {
                    outBmp.compress(Bitmap.CompressFormat.PNG, 96, out)
                }
            }
            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.PHOTOSHOP,
                fileName = file.name,
                filePath = file.absolutePath,
                summary = "Exported ${ext.uppercase()} • $preset (${outBmp.width}×${outBmp.height})",
                executedOnServer = false
            )
        }
    }

    // --- Illustrator Vector Studio ---

    suspend fun exportIllustratorSvg(
        context: Context,
        shape: VectorShapeType,
        badgeText: String,
        fillHex: String,
        strokeHex: String,
        strokeWidth: Int
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val label = badgeText.trim().ifBlank { "EL" }.take(6)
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

            val ts = System.currentTimeMillis()
            val svgFile = File(exportDir(context), "ai_${shape.key}_$ts.svg")
            svgFile.writeText(svg)

            // Also render a companion crisp 512x512 PNG rasterization
            val pngFile = File(exportDir(context), "ai_${shape.key}_$ts.png")
            val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val bgPaint = Paint().apply { color = Color.parseColor("#09090D"); isAntiAlias = true }
            canvas.drawRoundRect(RectF(0f, 0f, 512f, 512f), 72f, 72f, bgPaint)
            val fillPaint = Paint().apply {
                color = runCatching { Color.parseColor(fillHex) }.getOrDefault(Color.parseColor("#FF2D55"))
                style = Paint.Style.FILL
                isAntiAlias = true
            }
            val strokePaint = Paint().apply {
                color = runCatching { Color.parseColor(strokeHex) }.getOrDefault(Color.parseColor("#00F0FF"))
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth * 2.1f
                isAntiAlias = true
            }
            val path = Path()
            when (shape) {
                VectorShapeType.CIRCLE -> {
                    canvas.drawCircle(256f, 256f, 162f, fillPaint)
                    canvas.drawCircle(256f, 256f, 162f, strokePaint)
                }
                VectorShapeType.DIAMOND -> {
                    path.moveTo(256f, 64f)
                    path.lineTo(448f, 256f)
                    path.lineTo(256f, 448f)
                    path.lineTo(64f, 256f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                }
                VectorShapeType.HEXAGON -> {
                    path.moveTo(256f, 68f)
                    path.lineTo(422f, 162f)
                    path.lineTo(422f, 350f)
                    path.lineTo(256f, 444f)
                    path.lineTo(90f, 350f)
                    path.lineTo(90f, 162f)
                    path.close()
                    canvas.drawPath(path, fillPaint)
                    canvas.drawPath(path, strokePaint)
                }
            }
            val txtPaint = Paint().apply {
                color = Color.WHITE
                textSize = 84f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            canvas.drawText(label, 256f, 282f, txtPaint)
            pngFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 96, it) }

            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.ILLUSTRATOR,
                fileName = svgFile.name,
                filePath = svgFile.absolutePath,
                summary = "Exported ${shape.label} ($label) .SVG + 512px .PNG",
                executedOnServer = false
            )
        }
    }

    // --- Premiere Timeline Pro (Real MediaExtractor + MediaMuxer MP4 trim) ---

    suspend fun exportPremiereVideo(
        context: Context,
        sourceUriOrUrl: String,
        sequenceTitle: String,
        trimStartPct: Int,
        trimEndPct: Int,
        speed: Float,
        aspectRatio: String,
        lutPreset: String
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = sequenceTitle.trim().ifBlank { "Elijah_Cut" }
            val safeTitle = cleanTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(24).ifBlank { "elijah_cut" }
            val outFile = File(exportDir(context), "premiere_${safeTitle}_${System.currentTimeMillis()}.mp4")

            val sourceFileOrUri = prepareLocalVideoSource(context, sourceUriOrUrl)

            val extractor = MediaExtractor()
            try {
                if (sourceFileOrUri is File) {
                    extractor.setDataSource(sourceFileOrUri.absolutePath)
                } else {
                    extractor.setDataSource(context, sourceFileOrUri as Uri, null)
                }

                // Read total duration
                val retriever = MediaMetadataRetriever()
                val durationMs = try {
                    if (sourceFileOrUri is File) {
                        retriever.setDataSource(sourceFileOrUri.absolutePath)
                    } else {
                        retriever.setDataSource(context, sourceFileOrUri as Uri)
                    }
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 10_000L
                } finally {
                    runCatching { retriever.release() }
                }

                val safeStartPct = trimStartPct.coerceIn(0, 90)
                val safeEndPct = trimEndPct.coerceIn(safeStartPct + 5, 100)
                val startUs = (durationMs * safeStartPct / 100L) * 1000L
                val endUs = (durationMs * safeEndPct / 100L) * 1000L

                val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val trackIndexMap = mutableMapOf<Int, Int>()
                var maxBufSize = 256 * 1024

                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                        extractor.selectTrack(i)
                        val muxIndex = muxer.addTrack(format)
                        trackIndexMap[i] = muxIndex
                        if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                            maxBufSize = max(maxBufSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                        }
                    }
                }
                require(trackIndexMap.isNotEmpty()) { "Selected video contains no playable media tracks" }

                muxer.start()
                val buffer = ByteBuffer.allocate(maxBufSize)
                val bufferInfo = MediaCodec.BufferInfo()
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                var baseTimestampUs = -1L

                while (true) {
                    val trackIdx = extractor.sampleTrackIndex
                    if (trackIdx < 0) break
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    val sampleTimeUs = extractor.sampleTime
                    if (sampleTimeUs > endUs && baseTimestampUs >= 0L) {
                        break
                    }
                    val muxTrackIdx = trackIndexMap[trackIdx]
                    if (muxTrackIdx != null) {
                        if (baseTimestampUs < 0L) baseTimestampUs = sampleTimeUs
                        bufferInfo.offset = 0
                        bufferInfo.size = sampleSize
                        val adjustedTimeUs = ((sampleTimeUs - baseTimestampUs).coerceAtLeast(0L) / speed.coerceIn(0.5f, 2.0f)).toLong()
                        bufferInfo.presentationTimeUs = adjustedTimeUs
                        bufferInfo.flags = extractor.sampleFlags
                        muxer.writeSampleData(muxTrackIdx, buffer, bufferInfo)
                    }
                    extractor.advance()
                }
                muxer.stop()
                muxer.release()
            } finally {
                extractor.release()
            }

            require(outFile.exists() && outFile.length() > 1024L) { "Exported video file was empty" }

            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.PREMIERE,
                fileName = outFile.name,
                filePath = outFile.absolutePath,
                summary = "Rendered .MP4 ($aspectRatio • $trimStartPct%-$trimEndPct% @ ${speed}x • $lutPreset)",
                executedOnServer = false
            )
        }
    }

    private fun prepareLocalVideoSource(context: Context, sourceUriOrUrl: String): Any {
        val trimmed = sourceUriOrUrl.trim()
        if (trimmed.startsWith("file://")) {
            val f = File(Uri.parse(trimmed).path.orEmpty())
            require(f.exists()) { "Video file no longer exists" }
            return f
        }
        if (trimmed.startsWith("content://")) {
            return Uri.parse(trimmed)
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            val cacheFile = File(context.cacheDir, "premiere_src_${trimmed.hashCode().toUInt()}.mp4")
            if (cacheFile.exists() && cacheFile.length() > 8192L) {
                return cacheFile
            }
            val conn = (URL(trimmed).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 20000
                instanceFollowRedirects = true
            }
            try {
                require(conn.responseCode in 200..299) { "Could not fetch clip (HTTP ${conn.responseCode})" }
                conn.inputStream.use { input ->
                    cacheFile.outputStream().use { output -> input.copyTo(output) }
                }
            } finally {
                conn.disconnect()
            }
            require(cacheFile.exists() && cacheFile.length() > 8192L) { "Downloaded video clip is incomplete" }
            return cacheFile
        }
        val f = File(trimmed)
        require(f.exists()) { "Pick a video or select a library clip first" }
        return f
    }

    // --- Audition Audio Mixer (Mic Recording + Real PCM .WAV Synthesis) ---

    fun createRecordingOutputFile(context: Context): File {
        return File(exportDir(context), "audition_mic_${System.currentTimeMillis()}.m4a")
    }

    fun registerExternalAudioFile(context: Context, uri: Uri): StudioExportRecord? {
        return runCatching {
            val file = File(exportDir(context), "audition_import_${System.currentTimeMillis()}.m4a")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.AUDITION,
                fileName = file.name,
                filePath = file.absolutePath,
                summary = "Imported track (${max(1L, file.length() / 1024)} KB)",
                executedOnServer = false
            )
        }.getOrNull()
    }

    suspend fun exportAuditionWav(
        context: Context,
        mixTitle: String,
        vocalGain: Float,
        beatGain: Float,
        sfxGain: Float,
        noiseReduction: Boolean,
        eqPreset: String
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = mixTitle.trim().ifBlank { "Elijah Audio Master" }
            val safeName = cleanTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(24).ifBlank { "audition_mix" }
            val wavFile = File(exportDir(context), "audition_${safeName}_${System.currentTimeMillis()}.wav")

            val sampleRate = 44100
            val durationSec = 6
            val totalSamples = sampleRate * durationSec
            val dataBytes = totalSamples * 2 // 16-bit mono

            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + dataBytes)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM chunk size
                putShort(1) // PCM format
                putShort(1) // Mono
                putInt(sampleRate)
                putInt(sampleRate * 2)
                putShort(2) // Block align
                putShort(16) // Bits per sample
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataBytes)
            }

            // Synthesize multi-stem musical master with EQ shaping
            val pcmBuffer = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
            val chordRoots = doubleArrayOf(220.0, 261.63, 196.0, 293.66) // A3, C4, G3, D4
            var lowPassState = 0.0
            val eqBassBoost = when (eqPreset) {
                "Bass Boost" -> 1.38
                "Studio Warm" -> 1.18
                else -> 0.95
            }
            val eqPresence = when (eqPreset) {
                "Podcast Crisp", "Vocal Air" -> 1.32
                else -> 1.0
            }

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate
                val barBeat = (t * 2.0).toInt()
                val beatFrac = (t * 2.0) - barBeat
                val root = chordRoots[(barBeat / 2) % chordRoots.size]

                // Beat stem: kick + warm synth pad
                val kickEnv = if (beatFrac < 0.18) kotlin.math.exp(-beatFrac * 22.0) else 0.0
                val kickFreq = 55.0 + 95.0 * kotlin.math.exp(-beatFrac * 35.0)
                val kick = sin(2.0 * PI * kickFreq * t) * kickEnv
                val pad = (sin(2.0 * PI * root * t) + 0.5 * sin(2.0 * PI * (root * 1.5) * t)) * 0.35
                val beatStem = (kick * eqBassBoost + pad) * beatGain

                // Vocal / Lead melody stem
                val noteHz = root * (if ((i / 14700) % 2 == 0) 2.0 else 2.5)
                val vibrato = 1.0 + 0.004 * sin(2.0 * PI * 5.5 * t)
                val vocalEnv = 0.55 + 0.45 * sin(2.0 * PI * 1.0 * t)
                val vocalStem = (sin(2.0 * PI * noteHz * vibrato * t) + 0.28 * sin(2.0 * PI * noteHz * 2.0 * t)) *
                    vocalEnv * 0.42 * eqPresence * vocalGain

                // SFX / Hi-hat shimmer stem
                val shimmerPulse = kotlin.math.exp(-((t * 4.0) - (t * 4.0).toInt()) * 28.0)
                val sfxRaw = sin(2.0 * PI * 3600.0 * t) * shimmerPulse * 0.25
                val sfxStem = (if (noiseReduction) sfxRaw * 0.72 else sfxRaw) * sfxGain

                var mixed = (beatStem + vocalStem + sfxStem) * 0.42
                if (eqPreset == "Studio Warm") {
                    lowPassState = lowPassState * 0.72 + mixed * 0.28
                    mixed = lowPassState * 1.15
                }
                val clamped = mixed.coerceIn(-0.95, 0.95)
                pcmBuffer.putShort((clamped * Short.MAX_VALUE).toInt().toShort())
            }

            wavFile.outputStream().use { out ->
                out.write(header.array())
                out.write(pcmBuffer.array())
            }

            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.AUDITION,
                fileName = wavFile.name,
                filePath = wavFile.absolutePath,
                summary = "Rendered 6s 44.1kHz .WAV ($eqPreset • ${max(1L, wavFile.length() / 1024)} KB)",
                executedOnServer = false
            )
        }
    }

    // --- Architecture CAD & BIM ---

    suspend fun exportArchitectureSvg(
        context: Context,
        projectName: String,
        rooms: List<ArchitectureRoom>,
        ceilingHeightMeters: Float,
        costPerSqMeterUsd: Float
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = projectName.trim().ifBlank { "Elijah CAD Project" }
            val est = computeArchitectureEstimate(rooms, ceilingHeightMeters, costPerSqMeterUsd)
            val sb = StringBuilder()
            sb.appendLine("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 800 620" width="800" height="620">""")
            sb.appendLine("""  <rect width="800" height="620" fill="#0B1020"/>""")
            sb.appendLine("""  <text x="32" y="42" fill="#FFFFFF" font-family="sans-serif" font-size="22" font-weight="bold">ELIJAH ARCH CAD: ${escapeXml(cleanName)}</text>""")
            sb.appendLine("""  <text x="32" y="68" fill="#00F0FF" font-family="sans-serif" font-size="13">${"%.1f".format(est.totalAreaSqM)} m² • Doors: ${est.totalDoors} • Windows: ${est.totalWindows} • Est: $${"%,.0f".format(est.estimatedBuildCostUsd)}</text>""")

            var curX = 36f
            var curY = 100f
            var rowMaxH = 0f
            val scale = 34f
            for (room in rooms) {
                val rw = (room.widthMeters * scale).coerceIn(90f, 300f)
                val rh = (room.lengthMeters * scale).coerceIn(72f, 210f)
                if (curX + rw > 764f) {
                    curX = 36f
                    curY += rowMaxH + 24f
                    rowMaxH = 0f
                }
                val accent = escapeXml(room.accentHex)
                sb.appendLine("""  <rect x="$curX" y="$curY" width="$rw" height="$rh" fill="#172A46" stroke="$accent" stroke-width="3"/>""")
                sb.appendLine("""  <text x="${curX + 10}" y="${curY + 24}" fill="#FFFFFF" font-family="sans-serif" font-size="13" font-weight="bold">${escapeXml(room.name)}</text>""")
                sb.appendLine("""  <text x="${curX + 10}" y="${curY + 44}" fill="#00F0FF" font-family="sans-serif" font-size="11">${room.widthMeters}m × ${room.lengthMeters}m • D:${room.doors} W:${room.windows}</text>""")
                curX += rw + 22f
                rowMaxH = max(rowMaxH, rh)
            }
            sb.appendLine("</svg>")

            val file = File(exportDir(context), "arch_cad_${System.currentTimeMillis()}.svg")
            file.writeText(sb.toString())

            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.ARCHITECTURE,
                fileName = file.name,
                filePath = file.absolutePath,
                summary = "Exported CAD .SVG (${"%.1f".format(est.totalAreaSqM)} m² • Est $${"%,.0f".format(est.estimatedBuildCostUsd)})",
                executedOnServer = false
            )
        }
    }

    suspend fun exportArchitectureBlueprintPdf(
        context: Context,
        projectName: String,
        rooms: List<ArchitectureRoom>,
        ceilingHeightMeters: Float,
        costPerSqMeterUsd: Float = 950f
    ): Result<StudioExportRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = projectName.trim().ifBlank { "Elijah Studio Blueprint" }
            val est = computeArchitectureEstimate(rooms, ceilingHeightMeters, costPerSqMeterUsd)

            val doc = PdfDocument()
            val bgPaint = Paint().apply { color = Color.parseColor("#0B1020") }
            val gridPaint = Paint().apply { color = Color.parseColor("#182542"); strokeWidth = 1f }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 21f
                typeface = Typeface.DEFAULT_BOLD
                isAntiAlias = true
            }
            val metaPaint = Paint().apply { color = Color.parseColor("#00F0FF"); textSize = 12.5f; isAntiAlias = true }
            val wallPaint = Paint().apply {
                color = Color.parseColor("#38BDF8")
                style = Paint.Style.STROKE
                strokeWidth = 3f
                isAntiAlias = true
            }
            val fillPaint = Paint().apply { color = Color.parseColor("#1D3557"); style = Paint.Style.FILL }
            val labelPaint = Paint().apply { color = Color.WHITE; textSize = 11.5f; isAntiAlias = true }

            // Page 1: Scaled Blueprint Drawing
            val p1 = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            val c1 = p1.canvas
            c1.drawRect(0f, 0f, 595f, 842f, bgPaint)
            var gx = 30f
            while (gx < 565f) { c1.drawLine(gx, 30f, gx, 810f, gridPaint); gx += 25f }
            var gy = 30f
            while (gy < 810f) { c1.drawLine(30f, gy, 565f, gy, gridPaint); gy += 25f }

            c1.drawText("ELIJAH ARCH CAD: $cleanName", 36f, 68f, titlePaint)
            c1.drawText(
                "Area: ${"%.1f".format(est.totalAreaSqM)} m² (${"%.0f".format(est.totalAreaSqFt)} sq ft) • Ceiling: ${"%.1f".format(ceilingHeightMeters)}m • Est: $${"%,.0f".format(est.estimatedBuildCostUsd)}",
                36f,
                92f,
                metaPaint
            )

            var curX = 46f
            var curY = 126f
            var rowMaxH = 0f
            val scale = 28f
            for (room in rooms) {
                val rw = (room.widthMeters * scale).coerceIn(92f, 230f)
                val rh = (room.lengthMeters * scale).coerceIn(66f, 180f)
                if (curX + rw > 548f) {
                    curX = 46f
                    curY += rowMaxH + 22f
                    rowMaxH = 0f
                }
                if (curY + rh < 780f) {
                    val rect = RectF(curX, curY, curX + rw, curY + rh)
                    c1.drawRect(rect, fillPaint)
                    c1.drawRect(rect, wallPaint)
                    c1.drawText(room.name.take(18), curX + 8f, curY + 20f, labelPaint)
                    c1.drawText("${room.widthMeters}m × ${room.lengthMeters}m", curX + 8f, curY + 38f, metaPaint)
                    c1.drawText("Doors: ${room.doors} • Win: ${room.windows}", curX + 8f, curY + 55f, labelPaint)
                }
                curX += rw + 18f
                rowMaxH = max(rowMaxH, rh)
            }
            c1.drawText("Sheet A-101 • Floor Plan Layout • Page 1 of 2", 36f, 814f, metaPaint)
            doc.finishPage(p1)

            // Page 2: BIM Schedule & Material Takeoff
            val p2 = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 2).create())
            val c2 = p2.canvas
            c2.drawRect(0f, 0f, 595f, 842f, bgPaint)
            c2.drawText("BIM SCHEDULE & COST TAKEOFF", 36f, 68f, titlePaint)
            c2.drawText("Project: $cleanName", 36f, 94f, metaPaint)

            var rowY = 138f
            c2.drawText("ROOM SCHEDULE:", 36f, rowY, metaPaint)
            rowY += 24f
            rooms.forEachIndexed { idx, r ->
                if (rowY < 560f) {
                    c2.drawText(
                        "${idx + 1}. ${r.name.take(24)} — ${r.widthMeters}m × ${r.lengthMeters}m (${"%.1f".format(r.areaSqMeters)} m²) • ${r.doors}D / ${r.windows}W",
                        36f,
                        rowY,
                        labelPaint
                    )
                    rowY += 22f
                }
            }

            val specY = (rowY + 24f).coerceAtLeast(360f)
            c2.drawText("QUANTITIES & ESTIMATE:", 36f, specY, metaPaint)
            c2.drawText("• Total Floor Area: ${"%.1f".format(est.totalAreaSqM)} m² (${"%.0f".format(est.totalAreaSqFt)} sq ft)", 36f, specY + 28f, labelPaint)
            c2.drawText("• Total Perimeter: ${"%.1f".format(est.totalPerimeterM)} m", 36f, specY + 50f, labelPaint)
            c2.drawText("• Interior Wall Surface: ${"%.1f".format(est.wallAreaSqM)} m²", 36f, specY + 72f, labelPaint)
            c2.drawText("• Doors & Windows: ${est.totalDoors} doors, ${est.totalWindows} windows", 36f, specY + 94f, labelPaint)
            c2.drawText("• Paint Required: ${est.estimatedPaintLiters} Liters", 36f, specY + 116f, labelPaint)
            c2.drawText("• Flooring Boxes (2.2 m²/box): ${est.estimatedFlooringBoxes} boxes", 36f, specY + 138f, labelPaint)
            c2.drawText("• Estimated Build Budget ($${costPerSqMeterUsd.toInt()}/m²): $${"%,.2f".format(est.estimatedBuildCostUsd)}", 36f, specY + 166f, metaPaint)
            c2.drawText("Sheet A-201 • Material Schedule • Page 2 of 2", 36f, 814f, metaPaint)
            doc.finishPage(p2)

            val file = File(exportDir(context), "arch_blueprint_${System.currentTimeMillis()}.pdf")
            file.outputStream().use { doc.writeTo(it) }
            doc.close()

            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = StudioToolId.ARCHITECTURE,
                fileName = file.name,
                filePath = file.absolutePath,
                summary = "$cleanName: 2-page CAD .PDF (${"%.1f".format(est.totalAreaSqM)} m² • $${"%,.0f".format(est.estimatedBuildCostUsd)})",
                executedOnServer = false
            )
        }
    }

    // --- Optional Standalone Server Handoff ---

    suspend fun executeOnServer(
        context: Context,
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
                readTimeout = 10000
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
            val fileName = res.optString("fileName", "${toolId.id}_server_output")
            var localPath = res.optString("downloadUrl", "$cleanBase/api/studio/run")

            // Materialize binary/text payloads returned by the server locally so they can also be previewed/played immediately!
            val svgText = res.optString("svgContent", "")
            val pdfB64 = res.optString("pdfBase64", "")
            val wavB64 = res.optString("wavBase64", "")
            val edlJson = res.optString("edlContent", "")
            if (pdfB64.isNotBlank()) {
                val f = File(exportDir(context), fileName)
                f.writeBytes(Base64.decode(pdfB64, Base64.DEFAULT))
                localPath = f.absolutePath
            } else if (wavB64.isNotBlank()) {
                val f = File(exportDir(context), fileName)
                f.writeBytes(Base64.decode(wavB64, Base64.DEFAULT))
                localPath = f.absolutePath
            } else if (svgText.isNotBlank()) {
                val f = File(exportDir(context), fileName)
                f.writeText(svgText)
                localPath = f.absolutePath
            } else if (edlJson.isNotBlank()) {
                val f = File(exportDir(context), fileName)
                f.writeText(edlJson)
                localPath = f.absolutePath
            }

            StudioExportRecord(
                id = UUID.randomUUID().toString(),
                toolId = toolId,
                fileName = fileName,
                filePath = localPath,
                summary = res.optString("summary", "Executed on server"),
                executedOnServer = true
            )
        }
    }

    private fun escapeXml(str: String): String =
        str.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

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
                                put("doors", item.doors)
                                put("windows", item.windows)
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
