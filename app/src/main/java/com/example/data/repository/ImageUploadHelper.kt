package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Compresses user-picked photos (from the zero-permission Android Photo Picker) into
 * Firestore-safe JPEG base64 strings or data URLs without requiring storage permissions.
 */
object ImageUploadHelper {
    const val AVATAR_MAX_SIDE = 320
    const val AVATAR_MAX_BASE64_CHARS = 80_000

    const val POST_IMAGE_MAX_SIDE = 960
    const val POST_IMAGE_MAX_BASE64_CHARS = 320_000

    const val DATA_URL_PREFIX_JPEG = "data:image/jpeg;base64,"

    fun isDataImageUrl(raw: String?): Boolean =
        !raw.isNullOrBlank() && raw.trim().startsWith("data:image/", ignoreCase = true)

    fun isRemoteHttpsUrl(raw: String?): Boolean =
        !raw.isNullOrBlank() && raw.trim().startsWith("https://", ignoreCase = true)

    fun stripDataUrlPrefix(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        val commaIndex = trimmed.indexOf(',')
        return if (trimmed.startsWith("data:image/", ignoreCase = true) && commaIndex in 1 until trimmed.length - 1) {
            trimmed.substring(commaIndex + 1)
        } else {
            trimmed
        }
    }

    /**
     * Returns a safe avatar value to embed on reels/comments: full https URLs (<= 500 chars)
     * or compact base64 data URLs (<= 85 KB), never a broken truncated data URI.
     */
    fun sanitizeEmbeddedAvatar(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return when {
            isRemoteHttpsUrl(trimmed) -> trimmed.take(500)
            isDataImageUrl(trimmed) && trimmed.length <= AVATAR_MAX_BASE64_CHARS + 64 -> trimmed
            else -> null
        }
    }

    suspend fun encodeCompressedBase64(
        context: Context,
        uri: Uri,
        maxSide: Int = POST_IMAGE_MAX_SIDE,
        maxBase64Chars: Int = POST_IMAGE_MAX_BASE64_CHARS
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            } ?: return@withContext Result.failure(IllegalStateException("Could not read selected image."))

            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxSide * 2 || (bounds.outHeight / sampleSize) > maxSide * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext Result.failure(IllegalStateException("Unsupported image format."))

            val largestSide = maxOf(decoded.width, decoded.height).coerceAtLeast(1)
            val ratio = minOf(1f, maxSide.toFloat() / largestSide.toFloat())
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else decoded

            var quality = 82
            var encoded: String
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                quality -= 10
            } while (encoded.length > maxBase64Chars && quality >= 22)

            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()

            if (encoded.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Failed to compress selected image."))
            }
            Result.success(encoded)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun encodeCompressedDataUrl(
        context: Context,
        uri: Uri,
        maxSide: Int = AVATAR_MAX_SIDE,
        maxBase64Chars: Int = AVATAR_MAX_BASE64_CHARS
    ): Result<String> = encodeCompressedBase64(context, uri, maxSide, maxBase64Chars)
        .map { base64 -> "$DATA_URL_PREFIX_JPEG$base64" }

    fun decodeBitmapOrNull(rawUrlOrBase64: String?): Bitmap? {
        val base64 = stripDataUrlPrefix(rawUrlOrBase64)
        if (base64.isBlank() || isRemoteHttpsUrl(base64)) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
}
