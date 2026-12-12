package com.example.data.repository

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlin.math.min

data class PickedChatMedia(
    val fileName: String,
    val mimeType: String,
    val messageType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val bytes: ByteArray
)

object ChatMediaHelper {
    const val MAX_MEDIA_BYTES: Long = 12L * 1024L * 1024L
    const val CHUNK_BINARY_BYTES: Int = 350 * 1024

    fun inferMessageType(mimeType: String, fileName: String = ""): String {
        val m = mimeType.trim().lowercase(Locale.US)
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return when {
            m.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp") -> "IMAGE"
            m.startsWith("video/") || ext in setOf("mp4", "mov", "webm", "mkv", "3gp", "avi") -> "VIDEO"
            m.startsWith("audio/") || ext in setOf("m4a", "mp3", "wav", "ogg", "aac", "opus", "flac") -> "AUDIO"
            else -> "FILE"
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
            else -> String.format(Locale.US, "%.1f MB", bytes.toDouble() / (1024.0 * 1024.0))
        }
    }

    fun formatDuration(millis: Long): String {
        if (millis <= 0L) return "0:00"
        val totalSeconds = millis / 1000L
        val mins = totalSeconds / 60L
        val secs = totalSeconds % 60L
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    fun sanitizeFileName(raw: String, fallback: String = "attachment"): String {
        val cleaned = raw
            .replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(64)
        return cleaned.ifBlank { fallback }
    }

    fun previewLabelFor(
        messageType: String,
        mediaName: String,
        durationMs: Long,
        caption: String
    ): String {
        val cleanCaption = caption.trim()
        if (cleanCaption.isNotEmpty()) return cleanCaption.take(1000)
        return when (messageType) {
            "IMAGE" -> "Photo" + if (mediaName.isNotBlank()) " • $mediaName" else ""
            "VIDEO" -> "Video" + when {
                durationMs > 0L -> " (${formatDuration(durationMs)})"
                mediaName.isNotBlank() -> " • $mediaName"
                else -> ""
            }
            "AUDIO" -> "Voice note" + if (durationMs > 0L) " (${formatDuration(durationMs)})" else ""
            "TONE" -> "Tone" + if (mediaName.isNotBlank()) " • $mediaName" else ""
            "CALL" -> mediaName.ifBlank { "Call" }
            "FILE" -> "File" + if (mediaName.isNotBlank()) " • $mediaName" else ""
            else -> "Message"
        }.take(1000)
    }

    fun sliceBytes(bytes: ByteArray, chunkSize: Int = CHUNK_BINARY_BYTES): List<ByteArray> {
        if (bytes.isEmpty()) return emptyList()
        val safeChunk = chunkSize.coerceAtLeast(1)
        val out = ArrayList<ByteArray>((bytes.size + safeChunk - 1) / safeChunk)
        var offset = 0
        while (offset < bytes.size) {
            val end = min(offset + safeChunk, bytes.size)
            out.add(bytes.copyOfRange(offset, end))
            offset = end
        }
        return out
    }

    fun encodeChunksToBase64(bytes: ByteArray, chunkSize: Int = CHUNK_BINARY_BYTES): List<String> =
        sliceBytes(bytes, chunkSize).map { slice ->
            Base64.encodeToString(slice, Base64.NO_WRAP)
        }

    fun decodeBase64Chunks(chunks: List<String>): ByteArray {
        val out = ByteArrayOutputStream()
        for (chunk in chunks) {
            if (chunk.isNotEmpty()) {
                val decoded = Base64.decode(chunk, Base64.NO_WRAP)
                out.write(decoded)
            }
        }
        return out.toByteArray()
    }

    fun readUriForChat(context: Context, uri: Uri): Result<PickedChatMedia> = runCatching {
        val cr = context.contentResolver
        var displayName = ""
        var reportedSize = -1L
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) displayName = cursor.getString(nameIdx)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) reportedSize = cursor.getLong(sizeIdx)
            }
        }
        if (reportedSize > MAX_MEDIA_BYTES) {
            throw IllegalArgumentException(
                "File is ${formatFileSize(reportedSize)}. Max realtime attachment size is ${formatFileSize(MAX_MEDIA_BYTES)}."
            )
        }
        val detectedMime = cr.getType(uri)
            ?: displayName.substringAfterLast('.', "").takeIf { it.isNotBlank() }?.let { ext ->
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase(Locale.US))
            }
            ?: "application/octet-stream"

        val bytes = readBoundedBytes(cr.openInputStream(uri) ?: throw IllegalStateException("Cannot open selected file"))
        if (bytes.isEmpty()) throw IllegalArgumentException("Selected file is empty")

        val safeName = sanitizeFileName(
            displayName.ifBlank {
                val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(detectedMime) ?: "bin"
                "attachment.$ext"
            }
        )
        val msgType = inferMessageType(detectedMime, safeName)
        val durationMs = if (msgType == "AUDIO" || msgType == "VIDEO") {
            extractDurationMs(context, uri)
        } else {
            0L
        }
        PickedChatMedia(
            fileName = safeName,
            mimeType = detectedMime,
            messageType = msgType,
            sizeBytes = bytes.size.toLong(),
            durationMs = durationMs,
            bytes = bytes
        )
    }

    fun readFileForChat(
        file: File,
        mimeType: String,
        messageType: String,
        durationMs: Long
    ): Result<PickedChatMedia> = runCatching {
        if (!file.exists() || file.length() <= 0L) {
            throw IllegalArgumentException("Recording file is empty")
        }
        if (file.length() > MAX_MEDIA_BYTES) {
            throw IllegalArgumentException(
                "Attachment is ${formatFileSize(file.length())}. Max size is ${formatFileSize(MAX_MEDIA_BYTES)}."
            )
        }
        val bytes = file.readBytes()
        PickedChatMedia(
            fileName = sanitizeFileName(file.name, "voice_note.m4a"),
            mimeType = mimeType,
            messageType = messageType,
            sizeBytes = bytes.size.toLong(),
            durationMs = durationMs,
            bytes = bytes
        )
    }

    private fun readBoundedBytes(input: java.io.InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        input.use { stream ->
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                total += read
                if (total > MAX_MEDIA_BYTES) {
                    throw IllegalArgumentException(
                        "File exceeds ${formatFileSize(MAX_MEDIA_BYTES)} realtime limit."
                    )
                }
                out.write(buf, 0, read)
            }
        }
        return out.toByteArray()
    }

    private fun extractDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun mediaCacheDir(context: Context): File =
        File(context.cacheDir, "chat_media").apply { mkdirs() }

    fun getCachedMediaFile(context: Context, messageId: String, fileName: String): File? {
        val safeName = sanitizeFileName(fileName, "attachment")
        val target = File(mediaCacheDir(context), "${sanitizeFileName(messageId, "msg")}_$safeName")
        return if (target.exists() && target.length() > 0L) target else null
    }

    fun cacheMediaBytes(context: Context, messageId: String, fileName: String, bytes: ByteArray): File {
        val safeName = sanitizeFileName(fileName, "attachment")
        val target = File(mediaCacheDir(context), "${sanitizeFileName(messageId, "msg")}_$safeName")
        target.writeBytes(bytes)
        return target
    }

    fun openFileExternally(context: Context, file: File, mimeType: String): Result<Unit> = runCatching {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val safeMime = mimeType.ifBlank { "*/*" }
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, safeMime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(viewIntent)
        } catch (_: ActivityNotFoundException) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = safeMime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Open or share ${file.name}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
