package com.example.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class CloudflareUser(
    val uid: String,
    val phone: String = "",
    val email: String = "",
    val phoneVerified: Boolean = false,
    val displayName: String = "",
    val handle: String = "",
    val accountNumber: String = "",
    val countryIso: String = "UG",
    val currencyCode: String = "UGX"
)

data class CloudflareOtpChallenge(
    val maskedPhone: String,
    val expiresInSeconds: Int,
    val challengeToken: String,
    val deliveryChannel: String
)

data class CloudflarePhoneCheckResult(
    val maskedPhone: String,
    val exists: Boolean,
    val firebaseConfigured: Boolean,
    val source: String
)

class PhoneAlreadyRegisteredException(message: String) : IllegalStateException(message)

data class CloudflareSession(
    val user: CloudflareUser,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long,
    val firebaseCustomToken: String = "",
    val firebaseSynced: Boolean = false,
    val accountAction: String = ""
) {
    val isExpired: Boolean
        get() = expiresAtMillis > 0L && System.currentTimeMillis() >= expiresAtMillis
}

/**
 * Encrypts Cloudflare JWT access/refresh tokens at rest using Android Keystore AES-256-GCM.
 */
object CloudflareSessionStore {
    private const val PREFS_NAME = "elijah_cf_auth_prefs"
    private const val KEY_ALIAS = "elijah_cf_auth_aes_key"
    private const val KEY_ENCRYPTED_SESSION = "encrypted_session_v1"
    private const val KEY_PENDING_OPTIONAL_GOOGLE = "pending_optional_google_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val GCM_TAG_BITS = 128

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ct.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ct, 0, combined, 1 + iv.size, ct.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val ct = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(ct), StandardCharsets.UTF_8)
    }.getOrNull()

    fun save(context: Context, session: CloudflareSession) {
        val json = JSONObject().apply {
            put("uid", session.user.uid)
            put("phone", session.user.phone)
            put("email", session.user.email)
            put("phoneVerified", session.user.phoneVerified)
            put("displayName", session.user.displayName)
            put("handle", session.user.handle)
            put("accountNumber", session.user.accountNumber)
            put("countryIso", session.user.countryIso)
            put("currencyCode", session.user.currencyCode)
            put("accessToken", session.accessToken)
            put("refreshToken", session.refreshToken)
            put("expiresAtMillis", session.expiresAtMillis)
        }.toString()

        val encrypted = runCatching { encrypt(json) }.getOrNull() ?: return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENCRYPTED_SESSION, encrypted)
            .apply()
    }

    fun load(context: Context): CloudflareSession? {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ENCRYPTED_SESSION, null)
            ?.takeIf { it.isNotBlank() }
            ?: return null
        val jsonText = decrypt(raw) ?: return null
        return runCatching {
            val obj = JSONObject(jsonText)
            CloudflareSession(
                user = CloudflareUser(
                    uid = obj.optString("uid"),
                    phone = obj.optString("phone"),
                    email = obj.optString("email"),
                    phoneVerified = obj.optBoolean("phoneVerified", false),
                    displayName = obj.optString("displayName"),
                    handle = obj.optString("handle"),
                    accountNumber = obj.optString("accountNumber"),
                    countryIso = obj.optString("countryIso", "UG"),
                    currencyCode = obj.optString("currencyCode", "UGX")
                ),
                accessToken = obj.optString("accessToken"),
                refreshToken = obj.optString("refreshToken"),
                expiresAtMillis = obj.optLong("expiresAtMillis", 0L)
            ).takeIf { it.user.uid.isNotBlank() && it.accessToken.isNotBlank() }
        }.getOrNull()
    }

    fun clear(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ENCRYPTED_SESSION)
            .remove(KEY_PENDING_OPTIONAL_GOOGLE)
            .apply()
    }

    fun setPendingOptionalGoogle(context: Context, pending: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PENDING_OPTIONAL_GOOGLE, pending)
            .apply()
    }

    fun isPendingOptionalGoogle(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_PENDING_OPTIONAL_GOOGLE, false)
}

/**
 * Client for Elijah's NEW dedicated Cloudflare Auth Worker (separate from the OBPay Worker
 * at floral-smoke-e09a.elijahnabimanya80.workers.dev).
 * Set CLOUDFLARE_AUTH_WORKER_URL in AI Studio Secrets after deploying `elijah-auth-worker`.
 */
object CloudflareAuthClient {
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 30_000

    private const val DEFAULT_AUTH_WORKER_URL = "https://model.elijahnabimanya80.workers.dev"

    val DEFAULT_BASE_URL: String
        get() = configuredBaseUrl()

    fun configuredBaseUrl(): String = runCatching {
        val raw = BuildConfig.CLOUDFLARE_AUTH_WORKER_URL.trim().trimEnd('/')
        if (
            raw.isBlank() ||
            raw.startsWith("YOUR_", ignoreCase = true) ||
            raw.startsWith("MY_", ignoreCase = true) ||
            raw.startsWith("replace_with", ignoreCase = true)
        ) {
            DEFAULT_AUTH_WORKER_URL
        } else {
            raw
        }
    }.getOrDefault(DEFAULT_AUTH_WORKER_URL)

    fun isConfigured(): Boolean = configuredBaseUrl().startsWith("https://", ignoreCase = true)

    private val _sessionFlow = MutableStateFlow<CloudflareSession?>(null)
    val sessionFlow: StateFlow<CloudflareSession?> = _sessionFlow.asStateFlow()

    private val _pendingOptionalGoogleStepFlow = MutableStateFlow(false)
    val pendingOptionalGoogleStepFlow: StateFlow<Boolean> = _pendingOptionalGoogleStepFlow.asStateFlow()

    @Volatile
    private var hydrated = false

    fun hydrateSession(context: Context): CloudflareSession? {
        if (!hydrated) {
            synchronized(this) {
                if (!hydrated) {
                    _pendingOptionalGoogleStepFlow.value = CloudflareSessionStore.isPendingOptionalGoogle(context)
                    _sessionFlow.value = CloudflareSessionStore.load(context)
                    hydrated = true
                }
            }
        }
        return _sessionFlow.value
    }

    fun isOptionalGoogleStepPending(context: Context): Boolean {
        if (!hydrated) {
            hydrateSession(context)
        }
        return _pendingOptionalGoogleStepFlow.value
    }

    fun setPendingOptionalGoogleStep(context: Context, pending: Boolean) {
        CloudflareSessionStore.setPendingOptionalGoogle(context, pending)
        _pendingOptionalGoogleStepFlow.value = pending
    }

    fun currentSession(context: Context? = null): CloudflareSession? {
        if (context != null && !hydrated) {
            return hydrateSession(context)
        }
        return _sessionFlow.value
    }

    private fun saveSession(context: Context, session: CloudflareSession) {
        CloudflareSessionStore.save(context, session)
        if (session.user.phoneVerified && session.user.phone.isNotBlank()) {
            PhoneLoginHelper.saveVerifiedPhone(context, session.user.phone)
        }
        _sessionFlow.value = session
        hydrated = true
    }

    fun clearSession(context: Context) {
        CloudflareSessionStore.clear(context)
        _pendingOptionalGoogleStepFlow.value = false
        _sessionFlow.value = null
        hydrated = true
    }

    internal fun parseUser(obj: JSONObject): CloudflareUser = CloudflareUser(
        uid = obj.optString("uid"),
        phone = obj.optString("phone"),
        email = obj.optString("email"),
        phoneVerified = obj.optBoolean("phoneVerified", false),
        displayName = obj.optString("displayName"),
        handle = obj.optString("handle"),
        accountNumber = obj.optString("accountNumber"),
        countryIso = obj.optString("countryIso", "UG").ifBlank { "UG" },
        currencyCode = obj.optString("currencyCode", "UGX").ifBlank { "UGX" }
    )

    internal fun parseSessionResponse(obj: JSONObject): CloudflareSession {
        val userObj = obj.optJSONObject("user") ?: error("Missing user profile in response.")
        val user = parseUser(userObj)
        val token = obj.optString("token").trim()
        val refreshToken = obj.optString("refreshToken").trim()
        require(user.uid.isNotBlank() && token.isNotBlank()) { "Incomplete auth session returned." }
        return CloudflareSession(
            user = user,
            accessToken = token,
            refreshToken = refreshToken,
            expiresAtMillis = obj.optLong("expiresAt", System.currentTimeMillis() + 86_400_000L),
            firebaseCustomToken = obj.optString("firebaseCustomToken", ""),
            firebaseSynced = obj.optBoolean("firebaseSynced", false),
            accountAction = obj.optString("accountAction", "")
        )
    }

    fun sanitizeErrorMessage(statusCode: Int, rawBody: String?, fallback: String? = null): String {
        val serverMsg = runCatching {
            val trimmed = rawBody?.trim().orEmpty()
            if (trimmed.startsWith("{")) JSONObject(trimmed).optString("error").trim() else ""
        }.getOrDefault("")
        if (serverMsg.isNotBlank() && !serverMsg.contains("{") && !serverMsg.contains("stack", ignoreCase = true)) {
            return serverMsg.take(220)
        }
        return when (statusCode) {
            409 ->
                "This phone number is already registered. Please enter another phone number."
            404, 405 ->
                "Your Cloudflare auth backend endpoints aren't deployed yet. Deploy the updated Worker to enable verification & sign-in."
            429 ->
                "Too many attempts right now. Please wait a minute and try again."
            401 ->
                "Verification failed or session expired. Please try again."
            503 ->
                "Cloudflare auth or SMS delivery is not configured yet. Set the Worker secrets and redeploy."
            else -> {
                val fb = fallback?.trim().orEmpty()
                when {
                    fb.contains("timeout", ignoreCase = true) ->
                        "Verification request timed out. Check your internet connection and try again."
                    fb.contains("unknownhost", ignoreCase = true) ||
                        fb.contains("connect", ignoreCase = true) ||
                        fb.contains("ssl", ignoreCase = true) ->
                        "Unable to reach the Cloudflare verification server. Check your internet connection."
                    else ->
                        "Could not reach the Cloudflare auth server right now. Please try again."
                }
            }
        }
    }

    private suspend fun executeRequest(
        method: String,
        path: String,
        bodyJson: JSONObject? = null,
        bearerToken: String? = null,
        baseUrl: String = DEFAULT_BASE_URL
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        require(cleanBase.isNotBlank()) {
            "New Cloudflare auth Worker URL is not set yet. Deploy elijah-auth-worker and add CLOUDFLARE_AUTH_WORKER_URL in Secrets."
        }
        val fullUrl = "$cleanBase$path"
        val url = URL(fullUrl)
        require(url.protocol.equals("https", ignoreCase = true)) {
            "Secure HTTPS connection is required for authentication."
        }
        var connection: HttpURLConnection? = null
        try {
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                setRequestProperty("Accept", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
                if (bodyJson != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }
            if (bodyJson != null) {
                connection.outputStream.use { out ->
                    out.write(bodyJson.toString().toByteArray(StandardCharsets.UTF_8))
                }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to text
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun registerWithPhoneNoSms(
        context: Context,
        e164Phone: String,
        displayName: String = "",
        countryIso: String = "UG",
        baseUrl: String = DEFAULT_BASE_URL
    ): Result<CloudflareSession> {
        val cleanPhone = e164Phone.trim()
        if (!PhoneLoginHelper.isValidE164Phone(cleanPhone)) {
            return Result.failure(
                IllegalArgumentException("Enter a valid phone number with country code (e.g. +256732884216).")
            )
        }
        return try {
            val (code, body) = executeRequest(
                method = "POST",
                path = "/api/auth/phone-register",
                bodyJson = JSONObject().apply {
                    put("phone", cleanPhone)
                    if (displayName.isNotBlank()) put("displayName", displayName.trim().take(60))
                    if (countryIso.isNotBlank()) put("countryIso", countryIso.trim().uppercase().take(2))
                },
                baseUrl = baseUrl
            )
            if (code == 409) {
                val msg = sanitizeErrorMessage(code, body)
                return Result.failure(PhoneAlreadyRegisteredException(msg))
            }
            if (code !in 200..299) {
                return Result.failure(IllegalStateException(sanitizeErrorMessage(code, body)))
            }
            val session = parseSessionResponse(JSONObject(body))
            saveSession(context, session)
            // Bridge into Firebase Auth when the Worker returns a signed custom token
            if (session.firebaseCustomToken.isNotBlank()) {
                runCatching {
                    Firebase.auth.signInWithCustomToken(session.firebaseCustomToken).await()
                }
            }
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeErrorMessage(0, null, e.message), e))
        }
    }

    suspend fun checkPhoneStatus(
        e164Phone: String,
        baseUrl: String = DEFAULT_BASE_URL
    ): Result<CloudflarePhoneCheckResult> {
        val cleanPhone = e164Phone.trim()
        if (!PhoneLoginHelper.isValidE164Phone(cleanPhone)) {
            return Result.failure(
                IllegalArgumentException("Enter a valid phone number with country code (e.g. +256732884216).")
            )
        }
        return try {
            val (code, body) = executeRequest(
                method = "POST",
                path = "/api/auth/check-phone",
                bodyJson = JSONObject().apply {
                    put("phone", cleanPhone)
                },
                baseUrl = baseUrl
            )
            if (code !in 200..299) {
                return Result.failure(IllegalStateException(sanitizeErrorMessage(code, body)))
            }
            val obj = JSONObject(body)
            Result.success(
                CloudflarePhoneCheckResult(
                    maskedPhone = obj.optString("maskedPhone").ifBlank { PhoneLoginHelper.maskPhoneForDisplay(cleanPhone) },
                    exists = obj.optBoolean("exists", false),
                    firebaseConfigured = obj.optBoolean("firebaseConfigured", false),
                    source = obj.optString("source", "firebase")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeErrorMessage(0, null, e.message), e))
        }
    }

    suspend fun sendVerificationCode(
        e164Phone: String,
        purpose: String = "LOGIN",
        baseUrl: String = DEFAULT_BASE_URL
    ): Result<CloudflareOtpChallenge> {
        val cleanPhone = e164Phone.trim()
        if (!PhoneLoginHelper.isValidE164Phone(cleanPhone)) {
            return Result.failure(
                IllegalArgumentException("Enter a valid phone number with country code (e.g. +256732884216).")
            )
        }
        return try {
            val (code, body) = executeRequest(
                method = "POST",
                path = "/api/auth/send-code",
                bodyJson = JSONObject().apply {
                    put("phone", cleanPhone)
                    put("purpose", if (purpose == "LINK_PHONE") "LINK_PHONE" else "LOGIN")
                },
                baseUrl = baseUrl
            )
            if (code !in 200..299) {
                return Result.failure(IllegalStateException(sanitizeErrorMessage(code, body)))
            }
            val obj = JSONObject(body)
            val challengeToken = obj.optString("challengeToken").trim()
            if (!obj.optBoolean("ok", false) || challengeToken.isBlank()) {
                return Result.failure(IllegalStateException(sanitizeErrorMessage(code, body)))
            }
            Result.success(
                CloudflareOtpChallenge(
                    maskedPhone = obj.optString("maskedPhone").ifBlank { PhoneLoginHelper.maskPhoneForDisplay(cleanPhone) },
                    expiresInSeconds = obj.optInt("expiresInSeconds", 300),
                    challengeToken = challengeToken,
                    deliveryChannel = obj.optString("deliveryChannel", "sms")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeErrorMessage(0, null, e.message), e))
        }
    }

    suspend fun verifyCode(
        context: Context,
        e164Phone: String,
        otpCode: String,
        challengeToken: String,
        displayName: String = "",
        countryIso: String = "UG",
        persistSession: Boolean = true,
        baseUrl: String = DEFAULT_BASE_URL
    ): Result<CloudflareSession> {
        val cleanPhone = e164Phone.trim()
        val cleanCode = otpCode.filter { it.isDigit() }
        if (!PhoneLoginHelper.isValidE164Phone(cleanPhone)) {
            return Result.failure(IllegalArgumentException("Invalid phone number format."))
        }
        if (cleanCode.length != 6) {
            return Result.failure(IllegalArgumentException("Enter the 6-digit verification code."))
        }
        if (challengeToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Verification session expired. Request a new code."))
        }
        return try {
            val activeBearer = currentSession(context)?.accessToken
            val (code, body) = executeRequest(
                method = "POST",
                path = "/api/auth/verify-code",
                bodyJson = JSONObject().apply {
                    put("phone", cleanPhone)
                    put("code", cleanCode)
                    put("challengeToken", challengeToken)
                    if (displayName.isNotBlank()) put("displayName", displayName.trim().take(60))
                    if (countryIso.isNotBlank()) put("countryIso", countryIso.trim().uppercase().take(2))
                },
                bearerToken = activeBearer,
                baseUrl = baseUrl
            )
            if (code !in 200..299) {
                return Result.failure(IllegalStateException(sanitizeErrorMessage(code, body)))
            }
            val session = parseSessionResponse(JSONObject(body))
            if (persistSession) {
                saveSession(context, session)
            } else {
                PhoneLoginHelper.saveVerifiedPhone(context, session.user.phone.ifBlank { cleanPhone })
            }
            // Bridge into Firebase Auth when the Worker returns a signed custom token
            if (session.firebaseCustomToken.isNotBlank()) {
                runCatching {
                    Firebase.auth.signInWithCustomToken(session.firebaseCustomToken).await()
                }
            }
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeErrorMessage(0, null, e.message), e))
        }
    }

    suspend fun loginWithEmail(
        context: Context,
        email: String,
        password: String,
        baseUrl: String = DEFAULT_BASE_URL
    ): Result<CloudflareSession> {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@") || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a valid email and password."))
        }
        return try {
            val (code, body) = executeRequest(
                method = "POST",
                path = "/api/auth/login",
                bodyJson = JSONObject().apply {
                    put("email", cleanEmail)
                    put("password", password)
                },
                baseUrl = baseUrl
            )
            if (code !in 200..299) {
                return Result.failure(IllegalStateException(sanitizeErrorMessage(code, body)))
            }
            val session = parseSessionResponse(JSONObject(body))
            saveSession(context, session)
            if (session.firebaseCustomToken.isNotBlank()) {
                runCatching {
                    Firebase.auth.signInWithCustomToken(session.firebaseCustomToken).await()
                }
            }
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeErrorMessage(0, null, e.message), e))
        }
    }

    suspend fun registerWithEmail(
        context: Context,
        email: String,
        password: String,
        displayName: String,
        countryIso: String = "UG",
        baseUrl: String = DEFAULT_BASE_URL
    ): Result<CloudflareSession> {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        if (password.length < 8) {
            return Result.failure(IllegalArgumentException("Password must be at least 8 characters."))
        }
        return try {
            val (code, body) = executeRequest(
                method = "POST",
                path = "/api/auth/register",
                bodyJson = JSONObject().apply {
                    put("email", cleanEmail)
                    put("password", password)
                    put("displayName", displayName.trim().take(60))
                    put("countryIso", countryIso.trim().uppercase().take(2))
                },
                baseUrl = baseUrl
            )
            if (code !in 200..299) {
                return Result.failure(IllegalStateException(sanitizeErrorMessage(code, body)))
            }
            val session = parseSessionResponse(JSONObject(body))
            saveSession(context, session)
            if (session.firebaseCustomToken.isNotBlank()) {
                runCatching {
                    Firebase.auth.signInWithCustomToken(session.firebaseCustomToken).await()
                }
            }
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeErrorMessage(0, null, e.message), e))
        }
    }

    suspend fun refreshSessionIfNeeded(
        context: Context,
        baseUrl: String = DEFAULT_BASE_URL
    ): Result<CloudflareSession?> {
        val current = hydrateSession(context) ?: return Result.success(null)
        if (!current.isExpired) return Result.success(current)
        if (baseUrl.isBlank()) return Result.success(current)
        if (current.refreshToken.isBlank()) {
            clearSession(context)
            return Result.success(null)
        }
        return try {
            val (code, body) = executeRequest(
                method = "POST",
                path = "/api/auth/refresh",
                bodyJson = JSONObject().apply {
                    put("refreshToken", current.refreshToken)
                },
                baseUrl = baseUrl
            )
            if (code !in 200..299) {
                clearSession(context)
                return Result.failure(IllegalStateException(sanitizeErrorMessage(code, body)))
            }
            val refreshed = parseSessionResponse(JSONObject(body))
            saveSession(context, refreshed)
            Result.success(refreshed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeErrorMessage(0, null, e.message), e))
        }
    }

    suspend fun verifyCurrentSession(
        context: Context,
        baseUrl: String = DEFAULT_BASE_URL
    ): Result<CloudflareUser> {
        val session = hydrateSession(context)
            ?: return Result.failure(IllegalStateException("Not signed in."))
        return try {
            val (code, body) = executeRequest(
                method = "GET",
                path = "/api/auth/me",
                bearerToken = session.accessToken,
                baseUrl = baseUrl
            )
            if (code !in 200..299) {
                return Result.failure(IllegalStateException(sanitizeErrorMessage(code, body)))
            }
            val obj = JSONObject(body)
            val userObj = obj.optJSONObject("user") ?: error("Missing user in response.")
            val user = parseUser(userObj)
            saveSession(context, session.copy(user = user))
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeErrorMessage(0, null, e.message), e))
        }
    }

    suspend fun deleteAccount(
        context: Context,
        baseUrl: String = DEFAULT_BASE_URL
    ): Result<Unit> {
        val current = currentSession(context)
            ?: return Result.failure(IllegalStateException("No active Cloudflare session."))
        return try {
            val (code, body) = executeRequest(
                method = "POST",
                path = "/api/auth/delete-account",
                bodyJson = JSONObject().apply {
                    if (current.refreshToken.isNotBlank()) put("refreshToken", current.refreshToken)
                },
                bearerToken = current.accessToken,
                baseUrl = baseUrl
            )
            if (code !in 200..299) {
                return Result.failure(IllegalStateException(sanitizeErrorMessage(code, body)))
            }
            clearSession(context)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeErrorMessage(0, null, e.message), e))
        }
    }

    suspend fun logout(
        context: Context,
        baseUrl: String = DEFAULT_BASE_URL
    ) {
        val existing = currentSession(context)
        if (existing != null && existing.refreshToken.isNotBlank()) {
            runCatching {
                executeRequest(
                    method = "POST",
                    path = "/api/auth/logout",
                    bodyJson = JSONObject().apply {
                        put("refreshToken", existing.refreshToken)
                    },
                    bearerToken = existing.accessToken,
                    baseUrl = baseUrl
                )
            }
        }
        clearSession(context)
    }
}
