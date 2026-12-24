package com.example.payments

import com.example.data.model.CountryCurrencyHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

enum class ObPayPurpose(
    val label: String,
    val ledgerTitle: String,
    val pendingLedgerTitle: String
) {
    WALLET_TOPUP(
        label = "Wallet Top-Up",
        ledgerTitle = "ST Deposit",
        pendingLedgerTitle = "ST Deposit Request"
    ),
    SAVINGS_DEPOSIT(
        label = "Savings Deposit",
        ledgerTitle = "Savings ST Deposit",
        pendingLedgerTitle = "Savings ST Request"
    ),
    LOAN_REPAYMENT(
        label = "Loan Repayment",
        ledgerTitle = "Loan ST Repayment",
        pendingLedgerTitle = "Loan ST Request"
    ),
    BILL_PAYMENT(
        label = "Bill Payment",
        ledgerTitle = "ST Bill Payment",
        pendingLedgerTitle = "Bill ST Request"
    ),
    AD_BOOST(
        label = "Ad Campaign",
        ledgerTitle = "Ad Boost via ST",
        pendingLedgerTitle = "Ad Boost ST Request"
    ),
    LAB_SERVICE(
        label = "Lab Service",
        ledgerTitle = "ZR AH Lab Service Pass",
        pendingLedgerTitle = "ZR AH Lab Service Request"
    )
}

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
    val userTitle: String = "",
    val userMessage: String = "",
    val purpose: ObPayPurpose = ObPayPurpose.WALLET_TOPUP,
    val targetLabel: String = "",
    val rawBody: String = "",
    val formattedJson: String = "",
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
    val gatewayStatus: String,
    val userTitle: String,
    val userMessage: String,
    val purpose: ObPayPurpose = ObPayPurpose.WALLET_TOPUP,
    val targetLabel: String = "",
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
 * All client-facing messages are sanitized so programmatic HTTP/JSON/exception details are never exposed.
 */
object ObPayClient {
    private const val WORKER_URL = "https://floral-smoke-e09a.elijahnabimanya80.workers.dev/api/collect"
    private const val CONNECT_TIMEOUT_MS = 30_000
    private const val READ_TIMEOUT_MS = 60_000
    private const val MAX_UGX_AMOUNT = 500_000_000.0

    fun generateReference(): String {
        val suffix = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
        return "ELJ-${System.currentTimeMillis().toString().takeLast(6)}-$suffix"
    }

    fun sanitizePhoneInput(raw: String): String {
        val trimmed = raw.trim()
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return if (hasPlus) "+$digits" else digits
    }

    /**
     * Formats local or international phone numbers into international E.164 format (+256...)
     * required by Mobile Money collection requests.
     */
    fun toInternationalPhone(raw: String, defaultCountryDigits: String = "256"): String =
        com.example.auth.PhoneLoginHelper.toE164Phone(raw, defaultCountryDigits)

    fun formatPhoneForDisplay(raw: String, defaultCountryDigits: String = "256"): String =
        com.example.auth.PhoneLoginHelper.formatPhoneDisplay(raw, defaultCountryDigits)

    fun validateInputs(
        phone: String,
        amount: Double,
        customerName: String,
        customerEmail: String,
        reference: String,
        currency: String = "UGX"
    ): String? {
        val cleanPhone = sanitizePhoneInput(phone)
        val digitCount = cleanPhone.count { it.isDigit() }
        if (digitCount !in 9..15) {
            return "Enter a valid ST phone number (9 to 15 digits)."
        }
        if (amount.isNaN() || amount.isInfinite() || amount <= 0.0) {
            return "Enter an amount greater than zero."
        }
        val cleanCurrency = currency.trim().uppercase().ifBlank { "UGX" }
        val maxInCurrency = CountryCurrencyHelper.convertAmount(MAX_UGX_AMOUNT, "UGX", cleanCurrency)
            .takeIf { it > 0.0 } ?: MAX_UGX_AMOUNT
        if (amount > maxInCurrency) {
            return "Amount exceeds single transaction limit (${CountryCurrencyHelper.formatAmount(maxInCurrency, cleanCurrency)})."
        }
        val cleanRef = reference.trim()
        if (cleanRef.isBlank() || cleanRef.length > 80) {
            return "Payment reference is missing."
        }
        if (customerName.trim().length > 100) {
            return "Customer name is too long."
        }
        if (customerEmail.trim().length > 120) {
            return "Customer email is too long."
        }
        return null
    }

    fun buildCollectPayloadJson(
        internationalPhone: String,
        amount: Double,
        customerName: String,
        customerEmail: String,
        reference: String,
        currency: String = "UGX"
    ): JSONObject {
        val cleanCurrency = currency.trim().uppercase().ifBlank { "UGX" }
        val decimals = CountryCurrencyHelper.findByCurrency(cleanCurrency)?.decimals ?: 2
        val normalizedAmount = if (decimals == 0) {
            kotlin.math.round(amount)
        } else {
            kotlin.math.round(amount * 100.0) / 100.0
        }
        return JSONObject().apply {
            put("amount", normalizedAmount)
            put("currency", cleanCurrency)
            put("currency_code", cleanCurrency)
            put("amount_sent", normalizedAmount)
            put("sent_currency", cleanCurrency)
            if (cleanCurrency == "USD") {
                put("is_usd", true)
                put("amount_usd", normalizedAmount)
            }
            put("phone_number", internationalPhone)
            put("customer_name", customerName)
            put("customer_email", customerEmail)
            put("reference", reference)
        }
    }

    suspend fun collectPayment(
        phone: String,
        amount: Double,
        customerName: String,
        customerEmail: String,
        reference: String,
        currency: String = "UGX"
    ): String = withContext(Dispatchers.IO) {
        val cleanPhone = sanitizePhoneInput(phone)
        val internationalPhone = toInternationalPhone(cleanPhone)
        val cleanName = customerName.trim().ifBlank { "ZR AH Customer" }.take(100)
        val cleanEmail = customerEmail.trim().ifBlank { "payments@zr.app" }.take(120)
        val cleanReference = reference.trim().ifBlank { generateReference() }.take(80)
        val cleanCurrency = currency.trim().uppercase().ifBlank { "UGX" }

        val validationError = validateInputs(
            phone = cleanPhone,
            amount = amount,
            customerName = cleanName,
            customerEmail = cleanEmail,
            reference = cleanReference,
            currency = cleanCurrency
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
                "Secure connection is required for payments"
            }
            connection = url.openConnection() as HttpURLConnection

            connection.requestMethod = "POST"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.doOutput = true
            connection.useCaches = false

            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")

            val body = buildCollectPayloadJson(
                internationalPhone = internationalPhone,
                amount = amount,
                customerName = cleanName,
                customerEmail = cleanEmail,
                reference = cleanReference,
                currency = cleanCurrency
            )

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
                put("currency", cleanCurrency)
                put("amount", amount)
                put("response", result)
            }.toString(4)
        } catch (e: Exception) {
            JSONObject().apply {
                put("error", sanitizeErrorMessage(e.message))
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
        reference: String,
        purpose: ObPayPurpose = ObPayPurpose.WALLET_TOPUP,
        targetLabel: String = "",
        currency: String = "UGX"
    ): ObPayCollectResult {
        val cleanPhone = toInternationalPhone(sanitizePhoneInput(phone))
        val cleanRef = reference.trim().ifBlank { generateReference() }.take(80)
        val cleanCurrency = currency.trim().uppercase().ifBlank { "UGX" }
        val rawJson = collectPayment(
            phone = cleanPhone,
            amount = amount,
            customerName = customerName,
            customerEmail = customerEmail,
            reference = cleanRef,
            currency = cleanCurrency
        )
        return parseCollectResponse(
            formattedJson = rawJson,
            fallbackReference = cleanRef,
            phone = cleanPhone,
            amount = amount,
            purpose = purpose,
            targetLabel = targetLabel,
            currency = cleanCurrency
        )
    }

    fun sanitizeErrorMessage(raw: String?): String {
        val text = raw?.trim().orEmpty()
        val lower = text.lowercase()
        return when {
            text.isBlank() ->
                "We couldn't reach ST right now. Please try again in a moment."
            lower.contains("timeout") || lower.contains("timed out") ->
                "The payment request timed out. Please check your connection and try again."
            lower.contains("unknownhost") || lower.contains("unable to resolve") ||
                lower.contains("network") || lower.contains("connect") || lower.contains("ssl") ->
                "Unable to connect to ST. Check your internet connection and try again."
            lower.contains("insufficient") ->
                "Insufficient ST mobile balance on this phone number."
            lower.contains("invalid") && (lower.contains("phone") || lower.contains("number")) ->
                "Please check your ST phone number and try again."
            containsProgrammaticDetails(text) ->
                "We couldn't complete this ST payment right now. Please try again."
            else -> text.take(140)
        }
    }

    private fun containsProgrammaticDetails(text: String): Boolean {
        val lower = text.lowercase()
        val markers = listOf(
            "{", "}", "[", "]", "http", "https://", "workers.dev", "exception",
            "throwable", "stacktrace", "java.", "kotlin.", "org.json", "sql",
            "status code", "http_", "nullpointer", "eof", "socket", "certificate",
            "malformed", "unexpected token", "cloudflare", "error 1"
        )
        if (markers.any { lower.contains(it) }) return true
        return Regex("\\b[45]\\d{2}\\b").containsMatchIn(lower)
    }

    fun parseCollectResponse(
        formattedJson: String,
        fallbackReference: String,
        phone: String,
        amount: Double,
        purpose: ObPayPurpose = ObPayPurpose.WALLET_TOPUP,
        targetLabel: String = "",
        currency: String = "UGX"
    ): ObPayCollectResult {
        val cleanCurrency = currency.trim().uppercase().ifBlank { "UGX" }
        val displayPhone = formatPhoneForDisplay(phone)
        val formattedAmount = CountryCurrencyHelper.formatAmount(amount, cleanCurrency)
        val currencyNote = if (cleanCurrency == "USD") " (USD / US Dollars)" else " ($cleanCurrency)"
        val targetPhrase = targetLabel.trim().takeIf { it.isNotBlank() }?.let { " for $it" }
            ?: " for ${purpose.label.lowercase()}"

        return try {
            val outer = JSONObject(formattedJson)
            if (outer.has("error") && !outer.has("http_status")) {
                val friendlyErr = sanitizeErrorMessage(outer.optString("error"))
                return ObPayCollectResult(
                    isHttpSuccess = false,
                    isConfirmedSettled = false,
                    httpStatus = 0,
                    reference = fallbackReference,
                    phone = phone,
                    amount = amount,
                    currency = cleanCurrency,
                    gatewayStatus = "UNAVAILABLE",
                    gatewayMessage = friendlyErr,
                    userTitle = "Payment Not Completed",
                    userMessage = friendlyErr,
                    purpose = purpose,
                    targetLabel = targetLabel,
                    rawBody = "",
                    formattedJson = "",
                    errorMessage = friendlyErr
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
                ?: if (isHttpOk) "PENDING" else "FAILED"

            val rawMessage = listOf(
                innerJson?.optString("message").orEmpty(),
                innerJson?.optString("detail").orEmpty(),
                innerJson?.optString("error").orEmpty(),
                nestedData?.optString("message").orEmpty()
            ).firstOrNull { it.isNotBlank() }
                .orEmpty()

            val settledStatuses = setOf("SUCCESS", "SUCCESSFUL", "COMPLETED", "PAID", "SETTLED", "APPROVED")
            val failedStatuses = setOf("FAILED", "ERROR", "DECLINED", "CANCELLED", "REJECTED")
            val explicitOkFlag = (innerJson?.optBoolean("success", true) ?: true) &&
                (innerJson?.optBoolean("ok", true) ?: true)

            val isSettled = isHttpOk && explicitOkFlag && rawStatus in settledStatuses
            val isActuallyOk = isHttpOk && explicitOkFlag && rawStatus !in failedStatuses

            val friendlyTitle = when {
                isSettled -> "Payment Confirmed"
                isActuallyOk -> "Check Your Phone"
                else -> "Payment Not Completed"
            }

            val friendlyMessage = when {
                isSettled ->
                    "Received $formattedAmount$currencyNote from $displayPhone$targetPhrase. Your balance has been updated."
                isActuallyOk ->
                    "An ST prompt for $formattedAmount$currencyNote has been sent to $displayPhone$targetPhrase. Enter your PIN on your phone to confirm."
                else ->
                    sanitizeErrorMessage(rawMessage)
            }

            ObPayCollectResult(
                isHttpSuccess = isActuallyOk,
                isConfirmedSettled = isSettled,
                httpStatus = httpStatus,
                reference = ref,
                phone = phone,
                amount = amount,
                currency = cleanCurrency,
                gatewayStatus = rawStatus,
                gatewayMessage = friendlyMessage,
                userTitle = friendlyTitle,
                userMessage = friendlyMessage,
                purpose = purpose,
                targetLabel = targetLabel,
                rawBody = "",
                formattedJson = "",
                errorMessage = if (isActuallyOk) null else friendlyMessage
            )
        } catch (_: Exception) {
            val friendly = "We couldn't confirm the payment status right now. Please try again."
            ObPayCollectResult(
                isHttpSuccess = false,
                isConfirmedSettled = false,
                httpStatus = 0,
                reference = fallbackReference,
                phone = phone,
                amount = amount,
                currency = cleanCurrency,
                gatewayStatus = "UNAVAILABLE",
                gatewayMessage = friendly,
                userTitle = "Payment Not Completed",
                userMessage = friendly,
                purpose = purpose,
                targetLabel = targetLabel,
                rawBody = "",
                formattedJson = "",
                errorMessage = friendly
            )
        }
    }
}
