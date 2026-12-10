package com.example.data.repository

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException

enum class OperationType {
    CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String
): Nothing {
    val auth = Firebase.auth
    val user = auth.currentUser
    val code = (error as? FirebaseFirestoreException)?.code?.name ?: "UNKNOWN"

    val errInfo = buildString {
        append("{")
        append("\"error\": \"${error.message?.replace("\"", "'") ?: "Unknown error"}\", ")
        append("\"code\": \"$code\", ")
        append("\"operationType\": \"${operationType.name.lowercase()}\", ")
        append("\"path\": \"$path\", ")
        append("\"authInfo\": {")
        append("\"userId\": \"${user?.uid ?: "null"}\", ")
        append("\"email\": \"${user?.email ?: "null"}\", ")
        append("\"emailVerified\": ${user?.isEmailVerified ?: false}, ")
        append("\"isAnonymous\": ${user?.isAnonymous ?: false}")
        append("}")
        append("}")
    }

    Log.e("FirestoreError", "Firestore Error Details: $errInfo", error)
    throw RuntimeException(errInfo, error)
}
