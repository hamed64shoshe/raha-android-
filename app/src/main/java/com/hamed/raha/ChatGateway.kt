package com.hamed.raha

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object ChatGateway {
    private val executor = Executors.newSingleThreadExecutor()

    fun send(baseUrl: String, idToken: String, userMessage: String, callback: (String?, String?) -> Unit) {
        executor.execute {
            var connection: HttpURLConnection? = null
            try {
                val endpoint = baseUrl.trimEnd('/') + "/v1/chat"
                connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 50_000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $idToken")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                val payload = JSONObject().put(
                    "messages",
                    JSONArray().put(JSONObject().put("role", "user").put("content", userMessage))
                )
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    val message = runCatching { JSONObject(body).optString("error") }.getOrNull()
                    callback(null, message?.takeIf { it.isNotBlank() } ?: "پاسخ‌گویی موقتاً در دسترس نیست.")
                } else {
                    val reply = JSONObject(body).optString("reply")
                    callback(reply.takeIf { it.isNotBlank() }, null)
                }
            } catch (_: Exception) {
                callback(null, "ارتباط با سرور برقرار نشد. اتصال اینترنت و نشانی سرور را بررسی کن.")
            } finally {
                connection?.disconnect()
            }
        }
    }
}
