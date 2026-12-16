package com.example.payments

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class ObPayCollectResult(
    val isHttpSuccess: Boolean,
    val isConfirmedSettled: Boolean,
    val httpStatus: Int,
    val reference: String,
    val phone: String,
    val amount: Double,
    val currency: String = "UGX",
    val gatewayStatus: String,
    val gatewayMessage: String,
    val rawBody: String,
    val formattedJson: String,
    val errorMessage: String? = null
)

data class ObPayCollectionRecord(
    val id: String,
    val reference: String,
    val phone: String,
    val customerName: String,
    val customerEmail: String,
    val amount: Double,
    val currency: String = "UGX",
    val httpStatus: Int,
    val gatewayStatus: String,
    val gatewayMessage: String,
    val rawJson: String,
    val isHttpSuccess: Boolean,
    val isConfirmedSettled: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

data class ObPayUiState(
    val isProcessing: Boolean = false,
    val lastResult: ObPayCollectResult? = null,
    val history: List<ObPayCollectionRecord> = emptyList()
)

/**
 * OBPay Mobile Money collection client backed by the configured HTTPS Cloudflare Worker.
 */
object ObPayClient {
    const val WORKER_URL = "https://floral-smoke-e09a.elijahnabimanya80.workers.dev/api/collect"
    private const val CONNECT_TIMEOUT_MS = 30_000
    private const val READ_TIMEOUT_MS = 60_000
    private const val MAX_UGX_AMOUNT = 500_000_000.0

    fun generateReference(): String {
        val suffix = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
        return "OBP-${System.currentTimeMillis().toString().takeLast(6)}-$suffix"
    }

    fun sanitizePhoneInput(raw: String): String {
        val trimmed = raw.trim()
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return if (hasPlus) "+$digits" else digits
    }

    fun validateInputs(
        phone: String,
        amount: Double,
        customerName: String,
        customerEmail: String,
        reference: String
    ): String? {
        val cleanPhone = sanitizePhoneInput(phone)
        val digitCount = cleanPhone.count { it.isDigit() }
        if (digitCount !in 9..15) {
            return "Enter a valid mobile money phone number (9 to 15 digits)."
        }
        if (amount.isNaN() || amount.isInfinite() || amount <= 0.0) {
            return "Amount must be greater than zero."
        }
        if (amount > MAX_UGX_AMOUNT) {
            return "Amount exceeds single transaction limit (UGX 500,000,000)."
        }
        val cleanRef = reference.trim()
        if (cleanRef.isBlank() || cleanRef.length > 80) {
            return "Provide a valid payment reference (1 to 80 characters)."
        }
        if (customerName.trim().length > 100) {
            return "Customer name is too long."
        }
        if (customerEmail.trim().length > 120) {
            return "Customer email is too long."
        }
        return null
    }

    suspend fun collectPayment(
        phone: String,
        amount: Double,
        customerName: String,
        customerEmail: String,
        reference: String
    ): String = withContext(Dispatchers.IO) {
        val cleanPhone = sanitizePhoneInput(phone)
        val cleanName = customerName.trim().ifBlank { "Elijah Customer" }.take(100)
        val cleanEmail = customerEmail.trim().ifBlank { "payments@elijah.app" }.take(120)
        val cleanReference = reference.trim().ifBlank { generateReference() }.take(80)

        val validationError = validateInputs(
            phone = cleanPhone,
            amount = amount,
            customerName = cleanName,
            customerEmail = cleanEmail,
            reference = cleanReference
        )
        if (validationError != null) {
            return@withContext JSONObject().apply {
                put("error", validationError)
            }.toString(4)
        }

        val workerUrl = WORKER_URL
        var connection: HttpURLConnection? = null

        try {
            val url = URL(workerUrl)
            require(url.protocol.equals("https", ignoreCase = true)) {
                "HTTPS is required for payment requests"
            }
            connection = url.openConnection() as HttpURLConnection

            connection.requestMethod = "POST"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.doOutput = true
            connection.useCaches = false

            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )
            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            val body = JSONObject().apply {
                put("amount", amount)
                put("currency", "UGX")
                put("phone_number", cleanPhone)
                put("customer_name", cleanName)
                put("customer_email", cleanEmail)
                put("reference", cleanReference)
            }

            connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }

            val status = connection.responseCode

            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val result = stream?.bufferedReader()?.use {
                it.readText()
            } ?: ""

            JSONObject().apply {
                put("http_status", status)
                put("reference", cleanReference)
                put("response", result)
            }.toString(4)
        } catch (e: Exception) {
            JSONObject().apply {
                put("error", e.message ?: "Payment request failed")
            }.toString(4)
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun collectPaymentParsed(
        phone: String,
        amount: Double,
        customerName: String,
        customerEmail: String,
        reference: String
    ): ObPayCollectResult {
        val cleanPhone = sanitizePhoneInput(phone)
        val cleanRef = reference.trim().ifBlank { generateReference() }.take(80)
        val rawJson = collectPayment(
            phone = cleanPhone,
            amount = amount,
            customerName = customerName,
            customerEmail = customerEmail,
            reference = cleanRef
        )
        return parseCollectResponse(
            formattedJson = rawJson,
            fallbackReference = cleanRef,
            phone = cleanPhone,
            amount = amount
        )
    }

    fun parseCollectResponse(
        formattedJson: String,
        fallbackReference: String,
        phone: String,
        amount: Double
    ): ObPayCollectResult {
        return try {
            val outer = JSONObject(formattedJson)
            if (outer.has("error") && !outer.has("http_status")) {
                val err = outer.optString("error").ifBlank { "Payment request failed" }
                return ObPayCollectResult(
                    isHttpSuccess = false,
                    isConfirmedSettled = false,
                    httpStatus = 0,
                    reference = fallbackReference,
                    phone = phone,
                    amount = amount,
                    gatewayStatus = "ERROR",
                    gatewayMessage = err,
                    rawBody = "",
                    formattedJson = formattedJson,
                    errorMessage = err
                )
            }

            val httpStatus = outer.optInt("http_status", 0)
            val ref = outer.optString("reference").ifBlank { fallbackReference }
            val rawBody = outer.optString("response", "")
            val isHttpOk = httpStatus in 200..299

            val innerJson = runCatching {
                val trimmed = rawBody.trim()
                if (trimmed.startsWith("{")) JSONObject(trimmed) else null
            }.getOrNull()

            val nestedData = innerJson?.optJSONObject("data")
            val rawStatus = listOf(
                innerJson?.optString("status").orEmpty(),
                innerJson?.optString("state").orEmpty(),
                nestedData?.optString("status").orEmpty(),
                nestedData?.optString("payment_status").orEmpty()
            ).firstOrNull { it.isNotBlank() }
                ?.trim()
                ?.uppercase()
                ?: if (isHttpOk) "INITIATED" else "FAILED"

            val rawMessage = listOf(
                innerJson?.optString("message").orEmpty(),
                innerJson?.optString("detail").orEmpty(),
                innerJson?.optString("error").orEmpty(),
                nestedData?.optString("message").orEmpty()
            ).firstOrNull { it.isNotBlank() }
                ?: rawBody.trim().take(200).ifBlank {
                    if (isHttpOk) "Payment collection request sent to $phone."
                    else "Payment gateway returned HTTP $httpStatus."
                }

            val settledStatuses = setOf("SUCCESS", "SUCCESSFUL", "COMPLETED", "PAID", "SETTLED", "APPROVED")
            val failedStatuses = setOf("FAILED", "ERROR", "DECLINED", "CANCELLED", "REJECTED")
            val explicitOkFlag = (innerJson?.optBoolean("success", true) ?: true) &&
                (innerJson?.optBoolean("ok", true) ?: true)

            val isSettled = isHttpOk && explicitOkFlag && rawStatus in settledStatuses
            val isActuallyOk = isHttpOk && explicitOkFlag && rawStatus !in failedStatuses

            ObPayCollectResult(
                isHttpSuccess = isActuallyOk,
                isConfirmedSettled = isSettled,
                httpStatus = httpStatus,
                reference = ref,
                phone = phone,
                amount = amount,
                gatewayStatus = rawStatus,
                gatewayMessage = rawMessage,
                rawBody = rawBody,
                formattedJson = formattedJson,
                errorMessage = if (isActuallyOk) null else rawMessage
            )
        } catch (e: Exception) {
            val msg = e.message ?: "Unable to parse OBPay response"
            ObPayCollectResult(
                isHttpSuccess = false,
                isConfirmedSettled = false,
                httpStatus = 0,
                reference = fallbackReference,
                phone = phone,
                amount = amount,
                gatewayStatus = "ERROR",
                gatewayMessage = msg,
                rawBody = formattedJson,
                formattedJson = formattedJson,
                errorMessage = msg
            )
        }
    }
}
