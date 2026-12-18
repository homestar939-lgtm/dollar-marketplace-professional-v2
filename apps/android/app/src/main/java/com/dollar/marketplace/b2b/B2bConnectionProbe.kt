package com.dollar.marketplace.b2b

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URL
import javax.net.ssl.SSLException

data class B2bProbeResult(
    val ok: Boolean, val httpCode: Int, val latencyMs: Long,
    val databaseOk: Boolean?, val message: String
)

object B2bConnectionProbe {
    private fun rootOf(raw: String): String {
        val t = raw.trim().trimEnd('/')
        return if (t.endsWith("/api")) t.dropLast(4) else t
    }

    suspend fun test(raw: String): B2bProbeResult = withContext(Dispatchers.IO) {
        val address = raw.trim().trimEnd('/')
        if (address.isBlank())
            return@withContext B2bProbeResult(false, 0, 0, null, "أدخل عنوان الخادم أولاً")
        if (!address.startsWith("http://") && !address.startsWith("https://"))
            return@withContext B2bProbeResult(false, 0, 0, null, "العنوان يجب أن يبدأ بـ http:// أو https://")
        val started = System.currentTimeMillis()
        var c: HttpURLConnection? = null
        try {
            c = (URL(rootOf(address) + "/health").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 6000; readTimeout = 6000
                setRequestProperty("Accept", "application/json"); useCaches = false
            }
            val code = c.responseCode
            val ms = System.currentTimeMillis() - started
            val body = runCatching {
                (if (code in 200..299) c.inputStream else c.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            val db = runCatching {
                val j = JSONObject(body)
                when {
                    j.has("database") -> j.optString("database").equals("ok", true) || j.optBoolean("database", false)
                    j.has("db") -> j.optString("db").equals("ok", true) || j.optBoolean("db", false)
                    j.has("postgres") -> j.optBoolean("postgres", false)
                    else -> null
                }
            }.getOrNull()
            if (code in 200..299) {
                val t = when (db) {
                    true -> " · قاعدة البيانات: متصلة"
                    false -> " · قاعدة البيانات: غير متصلة"
                    null -> ""
                }
                B2bProbeResult(true, code, ms, db, "الخادم يعمل (" + ms + " مللي ثانية)" + t)
            } else B2bProbeResult(false, code, ms, db, "الخادم ردّ برمز " + code)
        } catch (t: Throwable) {
            B2bProbeResult(false, 0, System.currentTimeMillis() - started, null, arabicNetError(t))
        } finally { runCatching { c?.disconnect() } }
    }
}

fun isAuthFailure(t: Throwable): Boolean {
    val m = (t.message ?: "").lowercase()
    return m.contains("401") || m.contains("403") || m.contains("unauthorized") ||
        m.contains("forbidden") || m.contains("invalid token") ||
        m.contains("token expired") || m.contains("انتهت الجلسة") || m.contains("غير مصرح")
}

fun arabicNetError(t: Throwable): String {
    val raw = t.message ?: ""
    if (isAuthFailure(t)) return "انتهت الجلسة أو بيانات الدخول غير صحيحة. سجّل الدخول من جديد."
    return when (t) {
        is UnknownHostException -> "تعذّر الوصول إلى العنوان. تأكد من رقم IP وأن الأجهزة على شبكة Wi-Fi واحدة."
        is ConnectException -> "الخادم لا يستجيب. تأكد أن طرفية Ubuntu تعمل وأن PostgreSQL يعمل."
        is SocketTimeoutException -> "انتهت مهلة الاتصال. الشبكة بطيئة أو الراوتر يمنع التواصل بين الأجهزة."
        is NoRouteToHostException -> "لا يوجد مسار إلى الخادم. استخدم Hotspot أو عطّل عزل الأجهزة."
        is SSLException -> "فشل التحقق من شهادة HTTPS. استخدم http:// على الشبكة المحلية."
        else -> when {
            raw.contains("ECONNREFUSED", true) -> "الاتصال مرفوض على المنفذ 4000. شغّل الخادم أولاً."
            raw.contains("cleartext", true) -> "التطبيق يمنع HTTP غير المشفّر. فعّل cleartext في Debug."
            raw.contains("404") -> "المسار غير موجود. تأكد أن العنوان ينتهي بـ /api"
            raw.contains("500") -> "خطأ داخل الخادم. راجع سجل الطرفية."
            raw.isBlank() -> "تعذّر الاتصال بالخادم. تحقق من الشبكة وعنوان IP."
            else -> "تعذّر الاتصال: " + raw
        }
    }
}
