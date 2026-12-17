package com.example.storage

import com.example.BuildConfig
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Cloudflare R2 object storage helper for the "Elijah" product media bucket.
 * Supports:
 * 1) Public R2 dev/custom domain base URL (R2_PUBLIC_BASE_URL),
 * 2) Authenticated AWS SigV4 presigned GET URLs using Read-Only R2 S3 credentials
 *    configured via AI Studio Secrets (R2_ACCESS_KEY_ID / R2_SECRET_ACCESS_KEY), or
 * 3) Direct https:// image URLs.
 */
object CloudflareR2Client {
    const val ACCOUNT_ID = "c5ff48ab1c7a60aa83c7e1ed3e9d12d8"
    const val S3_HOST = "$ACCOUNT_ID.r2.cloudflarestorage.com"
    const val S3_API_ENDPOINT = "https://$S3_HOST"
    const val BUCKET_NAME = "elijah"

    const val IPHONE_13_KEY = "IPHONE13.jpg"
    const val IPHONE_13_S3_URL = "$S3_API_ENDPOINT/$BUCKET_NAME/$IPHONE_13_KEY"
    const val IPHONE_12_KEY = "iphone12.webp"
    const val IPHONE_12_S3_URL = "$S3_API_ENDPOINT/$BUCKET_NAME/$IPHONE_12_KEY"

    private const val REGION = "auto"
    private const val SERVICE = "s3"
    private const val DEFAULT_EXPIRY_SECONDS = 3600L

    private fun readSecretSafe(provider: () -> String): String =
        runCatching {
            val raw = provider().trim()
            if (raw.startsWith("YOUR_", ignoreCase = true) ||
                raw.startsWith("MY_", ignoreCase = true) ||
                raw.startsWith("replace_with", ignoreCase = true)
            ) "" else raw
        }.getOrDefault("")

    fun configuredPublicBaseUrl(): String =
        readSecretSafe { BuildConfig.R2_PUBLIC_BASE_URL }

    fun configuredAccessKeyId(): String =
        readSecretSafe { BuildConfig.R2_ACCESS_KEY_ID }

    fun configuredSecretAccessKey(): String =
        readSecretSafe { BuildConfig.R2_SECRET_ACCESS_KEY }

    fun isPublicCdnBaseUrl(url: String): Boolean {
        val clean = url.trim().trimEnd('/')
        return clean.startsWith("https://", ignoreCase = true) &&
            !clean.contains(".r2.cloudflarestorage.com", ignoreCase = true)
    }

    fun isConfiguredForMedia(
        accessKeyId: String = configuredAccessKeyId(),
        secretAccessKey: String = configuredSecretAccessKey(),
        publicBaseUrl: String = configuredPublicBaseUrl()
    ): Boolean {
        val hasPublic = isPublicCdnBaseUrl(publicBaseUrl)
        val hasKeys = accessKeyId.isNotBlank() && secretAccessKey.isNotBlank()
        return hasPublic || hasKeys
    }

    /**
     * Extracts a bucket object key (e.g. "iphone13.jpg") when [raw] refers to the
     * Elijah R2 S3 endpoint, an r2://Elijah/... URI, or a bare object filename.
     */
    fun extractBucketObjectKey(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val s3Prefix = "$S3_API_ENDPOINT/$BUCKET_NAME/"
        val r2Prefix = "r2://$BUCKET_NAME/"
        val extracted = when {
            trimmed.startsWith(s3Prefix, ignoreCase = true) ->
                trimmed.substring(s3Prefix.length)
                    .substringBefore('?')
                    .substringBefore('#')
                    .trimStart('/')
                    .takeIf { it.isNotBlank() }
            trimmed.startsWith(r2Prefix, ignoreCase = true) ->
                trimmed.substring(r2Prefix.length)
                    .substringBefore('?')
                    .substringBefore('#')
                    .trimStart('/')
                    .takeIf { it.isNotBlank() }
            !trimmed.contains("://") &&
                trimmed.matches(Regex("^[a-zA-Z0-9_.\\-/]+$")) &&
                !trimmed.contains("..") ->
                trimmed.trimStart('/').takeIf { it.isNotBlank() }
            else -> null
        }

        return when {
            extracted == null -> null
            extracted.equals(IPHONE_13_KEY, ignoreCase = true) -> IPHONE_13_KEY
            extracted.equals(IPHONE_12_KEY, ignoreCase = true) -> IPHONE_12_KEY
            else -> extracted
        }
    }

    /**
     * Normalizes seller-provided R2 keys or URLs before saving to Firestore so only
     * clean https:// URLs (never temporary presigned tokens or secrets) are persisted.
     */
    fun normalizeListingImageUrl(raw: String): String {
        val trimmed = raw.trim().take(500)
        if (trimmed.isEmpty()) return ""
        val objectKey = extractBucketObjectKey(trimmed)
        if (objectKey != null) {
            return "$S3_API_ENDPOINT/$BUCKET_NAME/${encodeKeyPath(objectKey)}"
        }
        return if (trimmed.startsWith("https://", ignoreCase = true)) trimmed else ""
    }

    /**
     * Resolves a stored product image reference into a loadable HTTPS URL for Coil.
     */
    fun resolveProductImageUrl(
        raw: String,
        accessKeyId: String = configuredAccessKeyId(),
        secretAccessKey: String = configuredSecretAccessKey(),
        publicBaseUrl: String = configuredPublicBaseUrl(),
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val objectKey = extractBucketObjectKey(trimmed)
        if (objectKey != null) {
            val cleanPublic = publicBaseUrl.trim().trimEnd('/')
            if (isPublicCdnBaseUrl(cleanPublic)) {
                return "$cleanPublic/${encodeKeyPath(objectKey)}"
            }
            val cleanAk = accessKeyId.trim()
            val cleanSk = secretAccessKey.trim()
            if (cleanAk.isNotBlank() && cleanSk.isNotBlank()) {
                return presignGetUrl(
                    objectKey = objectKey,
                    accessKeyId = cleanAk,
                    secretAccessKey = cleanSk,
                    nowMillis = nowMillis
                )
            }
            return "$S3_API_ENDPOINT/$BUCKET_NAME/${encodeKeyPath(objectKey)}"
        }

        return if (trimmed.startsWith("https://", ignoreCase = true)) trimmed else ""
    }

    /**
     * Generates an AWS Signature Version 4 presigned GET URL for Cloudflare R2 S3 API.
     */
    fun presignGetUrl(
        objectKey: String,
        accessKeyId: String,
        secretAccessKey: String,
        nowMillis: Long = System.currentTimeMillis(),
        expiresSeconds: Long = DEFAULT_EXPIRY_SECONDS
    ): String {
        val cleanKey = objectKey.trimStart('/')
        val canonicalUri = "/$BUCKET_NAME/${encodeKeyPath(cleanKey)}"
        val nowDate = Date(nowMillis)

        val dateFormat = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val amzFormat = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val dateStamp = dateFormat.format(nowDate)
        val amzDate = amzFormat.format(nowDate)
        val credentialScope = "$dateStamp/$REGION/$SERVICE/aws4_request"

        val queryParams = listOf(
            "X-Amz-Algorithm" to "AWS4-HMAC-SHA256",
            "X-Amz-Credential" to "$accessKeyId/$credentialScope",
            "X-Amz-Date" to amzDate,
            "X-Amz-Expires" to expiresSeconds.coerceIn(60L, 604800L).toString(),
            "X-Amz-SignedHeaders" to "host"
        )
        val canonicalQuery = queryParams.joinToString("&") { (k, v) ->
            "${awsUrlEncode(k)}=${awsUrlEncode(v)}"
        }

        val canonicalHeaders = "host:$S3_HOST\n"
        val signedHeaders = "host"
        val canonicalRequest = buildString {
            append("GET\n")
            append(canonicalUri).append('\n')
            append(canonicalQuery).append('\n')
            append(canonicalHeaders).append('\n')
            append(signedHeaders).append('\n')
            append("UNSIGNED-PAYLOAD")
        }

        val stringToSign = buildString {
            append("AWS4-HMAC-SHA256\n")
            append(amzDate).append('\n')
            append(credentialScope).append('\n')
            append(sha256Hex(canonicalRequest.toByteArray(StandardCharsets.UTF_8)))
        }

        val kSecret = ("AWS4$secretAccessKey").toByteArray(StandardCharsets.UTF_8)
        val kDate = hmacSha256(kSecret, dateStamp)
        val kRegion = hmacSha256(kDate, REGION)
        val kService = hmacSha256(kRegion, SERVICE)
        val kSigning = hmacSha256(kService, "aws4_request")
        val signature = bytesToHex(hmacSha256(kSigning, stringToSign))

        return "$S3_API_ENDPOINT$canonicalUri?$canonicalQuery&X-Amz-Signature=$signature"
    }

    private fun encodeKeyPath(key: String): String =
        key.split('/').filter { it.isNotEmpty() }.joinToString("/") { awsUrlEncode(it) }

    private fun awsUrlEncode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
            .replace("*", "%2A")
            .replace("%7E", "~")

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return bytesToHex(digest)
    }

    private fun hmacSha256(key: ByteArray, data: String): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data.toByteArray(StandardCharsets.UTF_8))
    }

    private fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(Locale.US, it) }
}
