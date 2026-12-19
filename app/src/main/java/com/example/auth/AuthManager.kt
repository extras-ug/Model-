package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.pnv.FirebasePhoneNumberVerification
import com.google.firebase.pnv.FirebasePhoneNumberVerificationException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}.conflate()

tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

object PhoneLoginHelper {
    private const val PREFS_NAME = "vibereel_auth_prefs"
    private const val KEY_PENDING_PHONE = "pending_login_phone"
    private const val KEY_LAST_PHONE = "last_login_phone"
    private const val KEY_VERIFIED_PHONE = "verified_login_phone"
    private const val KEY_LOGIN_COUNTRY_ISO = "login_country_iso"
    private const val KEY_LOGIN_CURRENCY_CODE = "login_currency_code"
    private const val KEY_VERIFICATION_IN_PROGRESS = "phone_verification_in_progress"
    private const val KEY_PENDING_VERIFY_E164 = "phone_verification_pending_e164"

    const val VIP_UGX_PHONE_LOCAL = "0732884216"
    const val VIP_UGX_PHONE_E164 = "+256732884216"
    const val VIP_UGX_PHONE_TAIL = "732884216"

    fun normalizePhoneDigits(raw: String): String =
        raw.filter { it.isDigit() }

    fun normalizePhoneAsAccountId(raw: String): String =
        normalizePhoneDigits(raw).take(15)

    fun isValidLoginPhone(raw: String): Boolean {
        val len = normalizePhoneDigits(raw).length
        return len in 6..15
    }

    /**
     * Converts local or international phone formats into strict E.164 format (e.g. +256732884216).
     * Handles spaces/dashes, 00 international prefixes, accidental trunk zeros (+25607...),
     * leading-0 local numbers (07...), country-prefixed digits (2567...), and bare 9-digit local numbers (7...).
     */
    fun toE164Phone(raw: String, defaultCountryCode: String = "256"): String {
        val trimmed = raw.trim()
        val digits = normalizePhoneDigits(trimmed)
        val cleanCountry = defaultCountryCode.filter { it.isDigit() }.ifBlank { "256" }
        if (digits.isEmpty()) return ""

        val international = when {
            trimmed.startsWith("+") -> digits
            digits.startsWith("00") && digits.length > 4 -> digits.drop(2)
            digits.startsWith("${cleanCountry}0") && digits.length == cleanCountry.length + 10 ->
                cleanCountry + digits.drop(cleanCountry.length + 1)
            digits.startsWith("0") && digits.length in 9..11 ->
                cleanCountry + digits.drop(1)
            digits.startsWith(cleanCountry) && digits.length in (cleanCountry.length + 8)..(cleanCountry.length + 10) ->
                digits
            digits.length == 9 && !digits.startsWith("0") ->
                cleanCountry + digits
            else -> digits
        }

        // Guard against accidental trunk zero after the active country code (e.g. +2560732884216 -> +256732884216)
        val normalized = if (
            international.startsWith("${cleanCountry}0") &&
            international.length == cleanCountry.length + 10
        ) {
            cleanCountry + international.drop(cleanCountry.length + 1)
        } else {
            international
        }
        return "+$normalized"
    }

    /**
     * Formats a phone number into readable international form (e.g. "+256 732 884 216").
     */
    fun formatPhoneDisplay(raw: String, defaultCountryCode: String = "256"): String {
        val e164 = toE164Phone(raw, defaultCountryCode)
        if (e164.isBlank()) return raw.trim()
        val threeDigitCodes = setOf("+256", "+254", "+255", "+250", "+234", "+233", "+251", "+260", "+263")
        for (code in threeDigitCodes) {
            if (e164.startsWith(code) && e164.length == code.length + 9) {
                val local = e164.drop(code.length)
                return "$code ${local.substring(0, 3)} ${local.substring(3, 6)} ${local.substring(6)}"
            }
        }
        if (e164.startsWith("+1") && e164.length == 12) {
            val local = e164.drop(2)
            return "+1 ${local.substring(0, 3)} ${local.substring(3, 6)} ${local.substring(6)}"
        }
        return e164
    }

    fun isValidE164Phone(e164: String): Boolean =
        e164.matches(Regex("^\\+[1-9][0-9]{6,14}$"))

    fun isVipPhoneNumber(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val digits = normalizePhoneDigits(raw)
        return digits == VIP_UGX_PHONE_LOCAL ||
            digits == "256$VIP_UGX_PHONE_TAIL" ||
            (digits.length >= 9 && digits.takeLast(9) == VIP_UGX_PHONE_TAIL)
    }

    fun saveLoginCountry(context: Context, isoCode: String, currencyCode: String) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LOGIN_COUNTRY_ISO, isoCode.trim().uppercase())
            .putString(KEY_LOGIN_CURRENCY_CODE, currencyCode.trim().uppercase())
            .apply()
    }

    fun getSavedCountryIso(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LOGIN_COUNTRY_ISO, "")
            .orEmpty()
    }

    fun getSavedCurrencyCode(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LOGIN_CURRENCY_CODE, "")
            .orEmpty()
    }

    fun maskPhoneForDisplay(e164OrRaw: String): String {
        val clean = e164OrRaw.trim()
        if (clean.length <= 6) return clean
        val prefix = clean.take(if (clean.startsWith("+")) 6 else 4)
        val suffix = clean.takeLast(3)
        return "$prefix••••$suffix"
    }

    fun savedDialDigits(context: Context): String {
        val iso = getSavedCountryIso(context)
        val currency = getSavedCurrencyCode(context)
        val country = com.example.data.model.CountryCurrencyHelper.findByIso(iso)
            ?: com.example.data.model.CountryCurrencyHelper.findByCurrency(currency)
            ?: com.example.data.model.CountryCurrencyHelper.defaultUganda
        return country.dialCode.filter { it.isDigit() }.ifBlank { "256" }
    }

    fun savePendingPhone(context: Context, rawPhone: String) {
        val trimmed = rawPhone.trim().take(32)
        if (!isValidLoginPhone(trimmed)) return
        val clean = toE164Phone(trimmed, savedDialDigits(context)).take(32)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_PHONE, clean)
            .apply()
    }

    fun saveVerifiedPhone(context: Context, e164Phone: String) {
        val trimmed = e164Phone.trim().take(32)
        if (!isValidLoginPhone(trimmed)) return
        val clean = toE164Phone(trimmed, savedDialDigits(context)).take(32)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_VERIFIED_PHONE, clean)
            .putString(KEY_PENDING_PHONE, clean)
            .putString(KEY_LAST_PHONE, clean)
            .apply()
    }

    fun getVerifiedPhone(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_VERIFIED_PHONE, "")
            .orEmpty()
    }

    fun isPhoneVerified(context: Context, candidatePhone: String? = null): Boolean {
        val dial = savedDialDigits(context)
        val cfUser = CloudflareAuthClient.currentSession(context)?.user
        if (cfUser != null && cfUser.phoneVerified && cfUser.phone.isNotBlank()) {
            if (candidatePhone.isNullOrBlank()) return true
            return toE164Phone(cfUser.phone, dial) == toE164Phone(candidatePhone, dial)
        }
        val authPhone = Firebase.auth.currentUser?.phoneNumber.orEmpty()
        if (authPhone.isNotBlank()) {
            if (candidatePhone.isNullOrBlank()) return true
            return toE164Phone(authPhone, dial) == toE164Phone(candidatePhone, dial)
        }
        val saved = getVerifiedPhone(context)
        if (saved.isBlank()) return false
        if (candidatePhone.isNullOrBlank()) return true
        return toE164Phone(saved, dial) == toE164Phone(candidatePhone, dial)
    }

    /**
     * Returns the single registered phone number tied to the active signed-in session
     * normalized to canonical E.164 format (e.g. +256732884216).
     */
    fun getRegisteredPhone(context: Context): String {
        val dial = savedDialDigits(context)
        val cfPhone = CloudflareAuthClient.currentSession(context)?.user?.phone?.trim().orEmpty()
        if (cfPhone.isNotBlank()) return toE164Phone(cfPhone, dial)
        val authPhone = Firebase.auth.currentUser?.phoneNumber?.trim().orEmpty()
        if (authPhone.isNotBlank()) return toE164Phone(authPhone, dial)
        val verified = getVerifiedPhone(context).trim()
        return if (verified.isNotBlank()) toE164Phone(verified, dial) else ""
    }

    /**
     * Checks whether [candidatePhone] refers to the same phone number as [registeredPhone]
     * using canonical E.164 normalization (falling back to last 9 digits for local formats).
     */
    fun matchesRegisteredPhone(registeredPhone: String, candidatePhone: String): Boolean {
        val regClean = registeredPhone.trim()
        val candClean = candidatePhone.trim()
        if (regClean.isBlank() || candClean.isBlank()) return false
        val regDigits = normalizePhoneDigits(regClean)
        val candDigits = normalizePhoneDigits(candClean)
        if (regDigits.length < 6 || candDigits.length < 6) return false
        if (toE164Phone(regClean) == toE164Phone(candClean)) return true
        return regDigits.length >= 9 && candDigits.length >= 9 &&
            regDigits.takeLast(9) == candDigits.takeLast(9)
    }

    fun setVerificationInProgress(context: Context, inProgress: Boolean, e164Phone: String = "") {
        val editor = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_VERIFICATION_IN_PROGRESS, inProgress)
        if (inProgress && e164Phone.isNotBlank()) {
            editor.putString(KEY_PENDING_VERIFY_E164, e164Phone.trim().take(32))
        } else if (!inProgress) {
            editor.remove(KEY_PENDING_VERIFY_E164)
        }
        editor.apply()
    }

    fun isVerificationInProgress(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_VERIFICATION_IN_PROGRESS, false)
    }

    fun getPendingVerifyE164(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PENDING_VERIFY_E164, "")
            .orEmpty()
    }

    fun clearVerifiedPhone(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_VERIFIED_PHONE)
            .remove(KEY_PENDING_PHONE)
            .remove(KEY_LAST_PHONE)
            .remove(KEY_VERIFICATION_IN_PROGRESS)
            .remove(KEY_PENDING_VERIFY_E164)
            .apply()
    }

    fun clearAllSavedPhones(context: Context) {
        clearVerifiedPhone(context)
    }

    fun consumePendingPhone(context: Context): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pending = prefs.getString(KEY_PENDING_PHONE, null)?.trim()?.takeIf { it.isNotEmpty() }
        if (pending != null) {
            prefs.edit().remove(KEY_PENDING_PHONE).apply()
        }
        return pending
    }

    fun getLastPhone(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_PHONE, "")
            .orEmpty()
    }
}

object AuthManager {
    private const val TAG = "ElijahAuth"
    private const val OTP_TIMEOUT_SECONDS = 60L

    @Volatile
    private var fpnvTestSessionInitialized = false

    private fun getFpnvClient(): FirebasePhoneNumberVerification {
        val client = FirebasePhoneNumberVerification.getInstance()
        if (BuildConfig.DEBUG && BuildConfig.FPNV_TEST_TOKEN.isNotBlank() && !fpnvTestSessionInitialized) {
            synchronized(this) {
                if (!fpnvTestSessionInitialized) {
                    runCatching {
                        client.enableTestSession(BuildConfig.FPNV_TEST_TOKEN)
                    }.onFailure { err ->
                        Log.w(TAG, "FPNV test session init skipped", err)
                    }
                    fpnvTestSessionInitialized = true
                }
            }
        }
        return client
    }

    suspend fun checkPnvSupport(): Boolean {
        return try {
            val results = getFpnvClient().getVerificationSupportInfo().await()
            results.any { it.isSupported() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "PNV support check unavailable", e)
            false
        }
    }

    suspend fun verifyWithFirebasePnv(context: Context): Result<String> {
        val activity = context.findHostActivity()
            ?: return Result.failure(
                IllegalStateException("Unable to open carrier verification on this screen. Please reopen the app.")
            )
        return try {
            val client = getFpnvClient()
            val tokenResult = client.getVerifiedPhoneNumber(activity).await()
            val verifiedPhone = tokenResult.getPhoneNumber().trim()
            if (verifiedPhone.isBlank() || !PhoneLoginHelper.isValidLoginPhone(verifiedPhone)) {
                return Result.failure(
                    IllegalStateException("Carrier SIM verification did not return a valid phone number. Try SMS verification instead.")
                )
            }
            PhoneLoginHelper.saveVerifiedPhone(context, verifiedPhone)
            Result.success(verifiedPhone)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebasePhoneNumberVerificationException) {
            Log.w(TAG, "Firebase PNV verification failed", e)
            Result.failure(IllegalStateException(friendlyPnvError(e), e))
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected PNV verification error", e)
            Result.failure(
                IllegalStateException(
                    "Instant SIM verification could not complete on this connection. You can verify via 6-digit SMS code or Continue with Google.",
                    e
                )
            )
        }
    }

    private fun friendlyPnvError(e: FirebasePhoneNumberVerificationException): String {
        val msg = e.localizedMessage.orEmpty()
        return when {
            msg.contains("cancel", ignoreCase = true) || msg.contains("denied", ignoreCase = true) ->
                "Phone number consent was cancelled."
            msg.contains("unsupported", ignoreCase = true) || msg.contains("sim", ignoreCase = true) ->
                "Instant SIM verification is not supported by this SIM or carrier. Use 6-digit SMS verification instead."
            msg.contains("network", ignoreCase = true) || msg.contains("cellular", ignoreCase = true) ->
                "Turn on mobile data or retry on a cellular SIM connection for instant verification, or use SMS verification."
            else ->
                "Instant SIM verification is currently unavailable on this device. Use 6-digit SMS verification or Continue with Google."
        }
    }

    @Suppress("DiscouragedApi")
    private fun resolveDefaultWebClientId(context: Context): String {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        return if (resId != 0) context.getString(resId).trim() else ""
    }

    /**
     * Starts real Firebase Phone Authentication SMS OTP verification.
     * Note: Requires the Phone sign-in provider to be enabled in Firebase Console.
     */
    fun sendPhoneVerificationCode(
        context: Context,
        e164Phone: String,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null,
        onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
        onAutoVerified: (credential: PhoneAuthCredential) -> Unit,
        onCodeAutoRetrievalTimeout: (verificationId: String) -> Unit = {},
        onFailed: (message: String, canFallbackToGoogle: Boolean) -> Unit
    ) {
        val activity = context.findHostActivity()
        if (activity == null) {
            PhoneLoginHelper.setVerificationInProgress(context, false)
            onFailed("Unable to start phone verification from this screen. Please reopen the app.", false)
            return
        }
        if (!PhoneLoginHelper.isValidE164Phone(e164Phone)) {
            PhoneLoginHelper.setVerificationInProgress(context, false)
            onFailed("Enter a valid phone number with country code (for example +256732884216).", false)
            return
        }

        PhoneLoginHelper.setVerificationInProgress(context, true, e164Phone)

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                // Instant verification or SMS auto-retrieval completed without manual code entry
                PhoneLoginHelper.setVerificationInProgress(context, false)
                onAutoVerified(credential)
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.w(TAG, "Phone verification failed for $e164Phone", e)
                PhoneLoginHelper.setVerificationInProgress(context, false)
                val needsFallback = isSmsProviderUnavailable(e)
                onFailed(friendlyPhoneAuthError(e), needsFallback)
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                // SMS code dispatched and verificationId issued; do not resend automatically on resume
                PhoneLoginHelper.setVerificationInProgress(context, false)
                onCodeSent(verificationId, token)
            }

            override fun onCodeAutoRetrievalTimeOut(verificationId: String) {
                PhoneLoginHelper.setVerificationInProgress(context, false)
                onCodeAutoRetrievalTimeout(verificationId)
            }
        }

        try {
            val optionsBuilder = PhoneAuthOptions.newBuilder(Firebase.auth)
                .setPhoneNumber(e164Phone)
                .setTimeout(OTP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)
            if (resendToken != null) {
                optionsBuilder.setForceResendingToken(resendToken)
            }
            PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initiate PhoneAuthProvider", e)
            PhoneLoginHelper.setVerificationInProgress(context, false)
            onFailed(friendlyPhoneAuthError(e), isSmsProviderUnavailable(e))
        }
    }

    private fun isSmsProviderUnavailable(throwable: Throwable): Boolean {
        val code = (throwable as? FirebaseAuthException)?.errorCode.orEmpty()
        val rawMsg = throwable.localizedMessage.orEmpty()
        return code == "ERROR_OPERATION_NOT_ALLOWED" ||
            code == "ERROR_APP_NOT_AUTHORIZED" ||
            code == "ERROR_MISSING_CLIENT_IDENTIFIER" ||
            rawMsg.contains("operation-not-allowed", ignoreCase = true) ||
            rawMsg.contains("region", ignoreCase = true) ||
            rawMsg.contains("BILLING_NOT_ENABLED", ignoreCase = true)
    }

    suspend fun verifyPhoneCredential(
        context: Context,
        credential: PhoneAuthCredential,
        expectedE164Phone: String
    ): Result<FirebaseUser> {
        return try {
            val existingUser = Firebase.auth.currentUser
            val authResult = if (existingUser != null) {
                existingUser.linkWithCredential(credential).await()
            } else {
                Firebase.auth.signInWithCredential(credential).await()
            }
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Phone verification succeeded without a Firebase user."))
            val confirmedPhone = user.phoneNumber?.takeIf { it.isNotBlank() } ?: expectedE164Phone
            PhoneLoginHelper.saveVerifiedPhone(context, confirmedPhone)
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Phone credential verification failed", e)
            Result.failure(IllegalStateException(friendlyPhoneAuthError(e), e))
        }
    }

    suspend fun verifyPhoneCode(
        context: Context,
        verificationId: String,
        smsCode: String,
        expectedE164Phone: String
    ): Result<FirebaseUser> {
        val cleanCode = smsCode.filter { it.isDigit() }
        if (cleanCode.length != 6) {
            return Result.failure(IllegalArgumentException("Enter the 6-digit verification code sent by SMS."))
        }
        val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
        return verifyPhoneCredential(context, credential, expectedE164Phone)
    }

    fun friendlyPhoneAuthError(throwable: Throwable): String {
        val code = (throwable as? FirebaseAuthException)?.errorCode.orEmpty()
        val rawMsg = throwable.localizedMessage.orEmpty()
        val diagnostic = listOf(code, rawMsg).filter { it.isNotBlank() }.joinToString(": ")
        return when {
            rawMsg.contains("region", ignoreCase = true) ->
                "SMS is blocked for this country in Firebase project gen-lang-client-0263915713. Open Authentication → Settings → SMS region policy and allow your country code (e.g. +256), or use a Firebase test phone number."
            rawMsg.contains("BILLING_NOT_ENABLED", ignoreCase = true) ->
                "Real carrier SMS requires billing (Blaze plan) on Firebase project gen-lang-client-0263915713. To test for free, add your number under Phone numbers for testing in Firebase Console."
            code == "ERROR_OPERATION_NOT_ALLOWED" || rawMsg.contains("operation-not-allowed", ignoreCase = true) ->
                buildString {
                    append("Firebase rejected SMS sign-in on project gen-lang-client-0263915713. Turn on Phone under Sign-in method → click Save (and allow +256 in SMS region policy, or add your exact test number under Phone numbers for testing).")
                    if (diagnostic.isNotBlank()) {
                        append("\n\nFirebase reply: ")
                        append(diagnostic)
                    }
                }
            code == "ERROR_INVALID_PHONE_NUMBER" ->
                "Invalid phone number format. Include your country code (for example +256732884216)."
            code == "ERROR_INVALID_VERIFICATION_CODE" || throwable is FirebaseAuthInvalidCredentialsException ->
                "That verification code is incorrect. Check your SMS and try again."
            code == "ERROR_SESSION_EXPIRED" ->
                "This verification code expired. Tap Resend code to receive a new SMS."
            code == "ERROR_CREDENTIAL_ALREADY_IN_USE" || code == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                "This phone number is already linked to another Elijah account. Sign out and log in directly with that phone number."
            throwable is FirebaseTooManyRequestsException || code == "ERROR_TOO_MANY_REQUESTS" ->
                "Too many SMS requests from this device right now. Wait a few minutes before requesting another code."
            code == "ERROR_APP_NOT_AUTHORIZED" || code == "ERROR_MISSING_CLIENT_IDENTIFIER" ->
                "SMS verification needs your SHA-256 fingerprint configured in Firebase Console (gen-lang-client-0263915713). You can verify & continue with Google right now below."
            else ->
                rawMsg.ifBlank { "Phone verification failed. Please check your number and try again." }
        }
    }

    suspend fun attemptAutoSignIn(context: Context): Result<Boolean> {
        if (Firebase.auth.currentUser != null) return Result.success(true)
        return try {
            val webClientId = resolveDefaultWebClientId(context)
            if (webClientId.isBlank()) return Result.success(false)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val activityContext = context.findHostActivity() ?: context
            val result = CredentialManager.create(activityContext)
                .getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                Firebase.auth.signInWithCredential(firebaseCred).await()
                Result.success(true)
            } else {
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            Result.success(false)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Auto sign-in cancelled by user", e)
            Result.success(false)
        } catch (e: Exception) {
            Log.w(TAG, "Silent auto sign-in skipped", e)
            Result.success(false)
        }
    }

    suspend fun signInWithGoogle(context: Context): Result<FirebaseUser> {
        return try {
            val webClientId = resolveDefaultWebClientId(context)
            require(webClientId.isNotBlank()) {
                "Google Sign-In is not configured (missing google-services.json default_web_client_id)."
            }
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()
            val activityContext = context.findHostActivity() ?: context
            val result = CredentialManager.create(activityContext)
                .getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authResult = Firebase.auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException("Google authentication succeeded without a Firebase user."))
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Unsupported credential returned from Credential Manager."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google sign-in cancelled by user", e)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Google sign-in failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(
        context: Context,
        accountNumber: String = "",
        handle: String = "",
        phone: String = ""
    ): Result<Unit> = withContext(NonCancellable) {
        try {
            val firebaseUser = Firebase.auth.currentUser
            val cfSession = CloudflareAuthClient.currentSession(context)
            val uid = firebaseUser?.uid?.takeIf { it.isNotBlank() } ?: cfSession?.user?.uid.orEmpty()

            // 1. Delete Firestore profile & lookup keys directly when signed into Firebase Auth
            if (firebaseUser != null && uid.isNotBlank()) {
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance(
                    context.getString(com.example.R.string.firestore_database_id)
                )
                val lookupKeys = buildSet {
                    val resolvedPhone = phone.ifBlank { firebaseUser.phoneNumber.orEmpty() }
                    val digits = resolvedPhone.filter { it.isDigit() }
                    if (digits.length >= 6) add("p_${digits.takeLast(9)}")
                    val acctSlug = accountNumber.trim().lowercase().filter { it.isLetterOrDigit() }.take(24)
                    if (acctSlug.length >= 4) add("a_$acctSlug")
                    val handleSlug = handle.trim().removePrefix("@").lowercase().filter { it.isLetterOrDigit() }.take(32)
                    if (handleSlug.length >= 2) add("h_$handleSlug")
                }
                for (key in lookupKeys) {
                    runCatching {
                        val snap = db.collection("user_lookup").document(key).get().await()
                        if (snap.exists() && snap.getString("ownerUid") == uid) {
                            db.collection("user_lookup").document(key).delete().await()
                        }
                    }
                }
                runCatching { db.collection("users").document(uid).delete().await() }
            }

            // 2. Ask Cloudflare Worker to delete KV + Firestore records (handles phone-only sessions too)
            if (cfSession != null) {
                runCatching { CloudflareAuthClient.deleteAccount(context) }
                CloudflareAuthClient.clearSession(context)
            }

            // 3. Delete Firebase Auth account if signed in (may require recent login on old Google sessions)
            if (firebaseUser != null) {
                runCatching { firebaseUser.delete().await() }
            }

            PhoneLoginHelper.clearVerifiedPhone(context)
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }
            Firebase.auth.signOut()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Account deletion failed", e)
            Result.failure(e)
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                CloudflareAuthClient.logout(context)
                PhoneLoginHelper.clearVerifiedPhone(context)
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed clearing credential state", e)
            } finally {
                Firebase.auth.signOut()
            }
        }
    }
}

