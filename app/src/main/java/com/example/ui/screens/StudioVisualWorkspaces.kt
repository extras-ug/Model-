package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.studio.CreativeStudioCatalog
import com.example.studio.StudioEngine
import com.example.studio.VectorShapeType
import com.example.ui.components.parseHexColor
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.WarningAmber

@Composable
fun PdfWorkspaceCard(
    onExportPdf: (title: String, subtitle: String, body: String) -> Unit,
    onImportPdf: (Uri) -> Unit
) {
    var title by remember { mutableStateOf("Creator Press & Specs") }
    var subtitle by remember { mutableStateOf("Media Kit • Architecture Schedule • Rate Card") }
    var body by remember {
        mutableStateOf(
            "Creator Overview: Producing 60fps vertical reels, spatial audio stems, and CAD studio floor plans inside VibeReel.\n\nProduction Deliverables:\n1. Trimmed 9:16 cinema reels with color grading.\n2. Mastered 44.1kHz WAV voice & soundtrack mixes.\n3. Multi-page PDF proposals and BIM material takeoffs."
        )
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportPdf(uri)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ".PDF Document Studio",
                    style = MaterialTheme.typography.titleMedium,
                    color = PulseCoral,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.testTag("import_pdf_button")
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp), tint = NeonCyan)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open .PDF", color = Color.White)
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Document Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = subtitle,
                onValueChange = { subtitle = it },
                label = { Text("Subtitle / Header") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Document Body (auto-paginates)") },
                minLines = 4,
                maxLines = 7,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onExportPdf(title, subtitle, body) },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_pdf_button")
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generate & Preview .PDF")
            }
        }
    }
}

@Composable
fun PhotoshopWorkspaceCard(
    psPresets: List<String> = CreativeStudioCatalog.psPresets,
    onExportImage: (
        Bitmap,
        preset: String,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        rotationDegrees: Int,
        flipHorizontal: Boolean,
        format: String
    ) -> Unit
) {
    val activePresets = psPresets.ifEmpty { CreativeStudioCatalog.psPresets }
    val context = LocalContext.current
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedPreset by remember { mutableStateOf(activePresets.getOrElse(1) { activePresets.firstOrNull() ?: "Original" }) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1.05f) }
    var saturation by remember { mutableFloatStateOf(1.15f) }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var flipHorizontal by remember { mutableStateOf(false) }
    var exportFormat by remember { mutableStateOf("PNG") }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            rotationDegrees = 0
            flipHorizontal = false
        }
    }

    LaunchedEffect(pickedUri) {
        baseBitmap = StudioEngine.loadOrCreateStudioBitmap(context, pickedUri)
    }

    val colorFilter = remember(selectedPreset, brightness, contrast, saturation) {
        val cm = StudioEngine.buildPsColorMatrix(selectedPreset, brightness, contrast, saturation)
        ColorFilter.colorMatrix(ColorMatrix(cm.array))
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PS Raster Photo Lab",
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick Photo", color = Color.White)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianElevated),
                contentAlignment = Alignment.Center
            ) {
                val bmp = baseBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PS live raster preview",
                        contentScale = ContentScale.Fit,
                        colorFilter = colorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = rotationDegrees.toFloat()
                                scaleX = if (flipHorizontal) -1f else 1f
                            }
                    )
                } else {
                    CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(28.dp))
                }
            }

            // Transform & Export Format Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { rotationDegrees = (rotationDegrees + 90) % 360 },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp), tint = NeonCyan)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("${rotationDegrees}°", color = Color.White)
                }
                OutlinedButton(
                    onClick = { flipHorizontal = !flipHorizontal },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (flipHorizontal) PulseCoral else NeonCyan)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (flipHorizontal) "Flipped" else "Flip X", color = Color.White)
                }
                listOf("PNG", "JPEG").forEach { fmt ->
                    FilterChip(
                        selected = exportFormat == fmt,
                        onClick = { exportFormat = fmt },
                        label = { Text(fmt) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(activePresets) { preset ->
                    FilterChip(
                        selected = selectedPreset == preset,
                        onClick = { selectedPreset = preset },
                        label = { Text(preset) }
                    )
                }
            }

            SliderControl("Brightness", brightness, -0.5f..0.5f) { brightness = it }
            SliderControl("Contrast", contrast, 0.5f..1.8f) { contrast = it }
            SliderControl("Saturation", saturation, 0f..2f) { saturation = it }

            Button(
                onClick = {
                    baseBitmap?.let {
                        onExportImage(
                            it,
                            selectedPreset,
                            brightness,
                            contrast,
                            saturation,
                            rotationDegrees,
                            flipHorizontal,
                            exportFormat
                        )
                    }
                },
                enabled = baseBitmap != null,
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_ps_button")
            ) {
                Icon(Icons.Rounded.SaveAlt, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export Graded $exportFormat", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun IllustratorWorkspaceCard(
    onExportSvg: (shape: VectorShapeType, label: String, fillHex: String, strokeHex: String, strokeWidth: Int) -> Unit
) {
    var selectedShape by remember { mutableStateOf(VectorShapeType.HEXAGON) }
    var badgeText by remember { mutableStateOf("EL") }
    var fillHex by remember { mutableStateOf("#FF2D55") }
    var strokeHex by remember { mutableStateOf("#00F0FF") }
    var strokeWidth by remember { mutableIntStateOf(8) }

    val fillColor = parseHexColor(fillHex)
    val strokeColor = parseHexColor(strokeHex)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Illustrator Vector Studio",
                style = MaterialTheme.typography.titleMedium,
                color = WarningAmber,
                fontWeight = FontWeight.Bold
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(136.dp)) {
                    val w = size.width
                    val h = size.height
                    when (selectedShape) {
                        VectorShapeType.CIRCLE -> {
                            drawCircle(color = fillColor, radius = w * 0.4f)
                            drawCircle(
                                color = strokeColor,
                                radius = w * 0.4f,
                                style = Stroke(width = strokeWidth.toFloat() * 1.5f)
                            )
                        }
                        VectorShapeType.DIAMOND -> {
                            val path = Path().apply {
                                moveTo(w / 2f, h * 0.08f)
                                lineTo(w * 0.92f, h / 2f)
                                lineTo(w / 2f, h * 0.92f)
                                lineTo(w * 0.08f, h / 2f)
                                close()
                            }
                            drawPath(path, color = fillColor)
                            drawPath(path, color = strokeColor, style = Stroke(width = strokeWidth.toFloat() * 1.5f))
                        }
                        VectorShapeType.HEXAGON -> {
                            val path = Path().apply {
                                moveTo(w / 2f, h * 0.08f)
                                lineTo(w * 0.88f, h * 0.29f)
                                lineTo(w * 0.88f, h * 0.71f)
                                lineTo(w / 2f, h * 0.92f)
                                lineTo(w * 0.12f, h * 0.71f)
                                lineTo(w * 0.12f, h * 0.29f)
                                close()
                            }
                            drawPath(path, color = fillColor)
                            drawPath(path, color = strokeColor, style = Stroke(width = strokeWidth.toFloat() * 1.5f))
                        }
                    }
                }
                Text(
                    text = badgeText.ifBlank { "EL" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VectorShapeType.entries.forEach { shape ->
                    FilterChip(
                        selected = selectedShape == shape,
                        onClick = { selectedShape = shape },
                        label = { Text(shape.label) }
                    )
                }
            }

            OutlinedTextField(
                value = badgeText,
                onValueChange = { if (it.length <= 6) badgeText = it },
                label = { Text("Monogram / Logo Text") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Fill:", style = MaterialTheme.typography.labelMedium, color = MistGray)
                listOf("#FF2D55", "#00F0FF", "#8B5CF6", "#10B981", "#F59E0B").forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(hex))
                            .border(
                                width = if (fillHex == hex) 2.5.dp else 1.dp,
                                color = if (fillHex == hex) Color.White else ObsidianOutline,
                                shape = CircleShape
                            )
                            .clickable { fillHex = hex }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Stroke:", style = MaterialTheme.typography.labelMedium, color = MistGray)
                listOf("#00F0FF", "#FFFFFF", "#FF2D55", "#F59E0B", "#10B981").forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(hex))
                            .border(
                                width = if (strokeHex == hex) 2.5.dp else 1.dp,
                                color = if (strokeHex == hex) Color.White else ObsidianOutline,
                                shape = CircleShape
                            )
                            .clickable { strokeHex = hex }
                    )
                }
            }

            SliderControl("Stroke Width", strokeWidth.toFloat(), 2f..18f) { strokeWidth = it.toInt() }

            Button(
                onClick = { onExportSvg(selectedShape, badgeText, fillHex, strokeHex, strokeWidth) },
                colors = ButtonDefaults.buttonColors(containerColor = WarningAmber),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_illustrator_button")
            ) {
                Icon(Icons.Rounded.SaveAlt, contentDescription = null, tint = Color.Black)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export .SVG + 512px .PNG", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun SliderControl(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MistGray)
            Text("${"%.2f".format(value)}", style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}
