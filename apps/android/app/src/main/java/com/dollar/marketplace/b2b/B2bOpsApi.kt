package com.dollar.marketplace.b2b

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class B2bOpsApi(
    private val base: () -> String,
    private val token: () -> String?
) {
    private fun root(): String {
        val t = base().trim().trimEnd('/')
        return if (t.endsWith("/api")) t else t + "/api"
    }

    suspend fun get(path: String): JSONObject = call("GET", path, null)
    suspend fun post(path: String, body: JSONObject = JSONObject()): JSONObject = call("POST", path, body)
    suspend fun put(path: String, body: JSONObject): JSONObject = call("PUT", path, body)

    private suspend fun call(method: String, path: String, body: JSONObject?): JSONObject =
        withContext(Dispatchers.IO) {
            var c: HttpURLConnection? = null
            try {
                c = (URL(root() + path).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 12000; readTimeout = 20000
                    setRequestProperty("Accept", "application/json")
                    token()?.takeIf { it.isNotBlank() }?.let {
                        setRequestProperty("Authorization", "Bearer " + it)
                    }
                    if (body != null) {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    }
                }
                val code = c.responseCode
                val text = runCatching {
                    (if (code in 200..299) c.inputStream else c.errorStream)
                        ?.bufferedReader()?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
                if (code !in 200..299) {
                    val msg = runCatching { JSONObject(text).optString("error") }.getOrNull()
                    throw RuntimeException(if (!msg.isNullOrBlank()) msg else "HTTP " + code)
                }
                if (text.isBlank()) JSONObject() else JSONObject(text)
            } finally { runCatching { c?.disconnect() } }
        }

    companion object {
        fun rows(json: JSONObject, key: String = "data"): List<JSONObject> {
            val arr: JSONArray = json.optJSONArray(key) ?: json.optJSONArray("items") ?: JSONArray()
            return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        }
    }
}
