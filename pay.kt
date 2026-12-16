
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

suspend fun collectPayment(
    phone: String,
    amount: Double,
    customerName: String,
    customerEmail: String,
    reference: String
): String = withContext(Dispatchers.IO) {

    val workerUrl =
        "https://floral-smoke-e09a.elijahnabimanya80.workers.dev/api/collect"

    var connection: HttpURLConnection? = null

    try {
        val url = URL(workerUrl)
        connection = url.openConnection() as HttpURLConnection

        connection.requestMethod = "POST"
        connection.connectTimeout = 30000
        connection.readTimeout = 60000
        connection.doOutput = true

        connection.setRequestProperty(
            "Content-Type",
            "application/json"
        )

        val body = JSONObject().apply {
            put("amount", amount)
            put("currency", "UGX")
            put("phone_number", phone)
            put("customer_name", customerName)
            put("customer_email", customerEmail)
            put("reference", reference)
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
            put("reference", reference)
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
