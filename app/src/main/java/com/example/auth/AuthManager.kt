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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}.conflate()

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object PhoneLoginHelper {
    private const val PREFS_NAME = "vibereel_auth_prefs"
    private const val KEY_PENDING_PHONE = "pending_login_phone"
    private const val KEY_LAST_PHONE = "last_login_phone"

    fun normalizePhoneDigits(raw: String): String =
        raw.filter { it.isDigit() }

    fun normalizePhoneAsAccountId(raw: String): String =
        normalizePhoneDigits(raw).take(15)

    fun isValidLoginPhone(raw: String): Boolean {
        val len = normalizePhoneDigits(raw).length
        return len in 6..15
    }

    fun savePendingPhone(context: Context, rawPhone: String) {
        val clean = rawPhone.trim().take(32)
        if (!isValidLoginPhone(clean)) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_PHONE, clean)
            .putString(KEY_LAST_PHONE, clean)
            .apply()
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

    @Suppress("DiscouragedApi")
    private fun resolveDefaultWebClientId(context: Context): String {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        return if (resId != 0) context.getString(resId).trim() else ""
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
            val activityContext = context.findActivity() ?: context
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
            val activityContext = context.findActivity() ?: context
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

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed clearing credential state", e)
            } finally {
                Firebase.auth.signOut()
            }
        }
    }
}
