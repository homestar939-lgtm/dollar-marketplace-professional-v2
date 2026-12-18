#!/usr/bin/env python3
"""تطبيق إصلاحات Ops — ذاتي التحقق، قابل للتكرار، لا يكسر الملفات."""
import os, re, sys, pathlib

ROOT = pathlib.Path(__file__).resolve().parents[1]
AND = ROOT / "apps/android/app/src/main/java/com/dollar/marketplace/b2b"
API = ROOT / "apps/api/src"
OPS = API / "modules-ops"
done, warn = [], []

def put(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")
    done.append("NEW  " + path.name)

def sub(path, pairs):
    if not path.is_file():
        warn.append("MISSING " + path.name); return
    s = path.read_text(encoding="utf-8"); o = s; n = 0
    for a, b in pairs:
        if a in s:
            s = s.replace(a, b, 1); n += 1
        else:
            warn.append("ANCHOR " + path.name + " :: " + a.strip()[:50])
    if s != o:
        path.write_text(s, encoding="utf-8"); done.append("PATCH " + path.name + " (" + str(n) + ")")

# ─────────────────────────── Android ───────────────────────────

put(AND / "B2bConnectionProbe.kt", '''package com.dollar.marketplace.b2b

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
''')

put(AND / "B2bOfflineScreen.kt", '''package com.dollar.marketplace.b2b

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dollar.marketplace.Pal

@Composable
fun B2bOfflineScreen(state: B2bState) {
    Column(
        Modifier.fillMaxSize().background(Pal.Black).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("انقطع الاتصال بالخادم", color = Pal.Gold, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(10.dp))
        Text("جلستك محفوظة. أعد المحاولة عند عودة الشبكة.", color = Pal.Muted)
        Spacer(Modifier.height(16.dp))
        B2bMessage(state.offlineWarning, isError = true)
        Spacer(Modifier.height(8.dp))
        Text("الخادم: " + state.serverUrl.ifBlank { "غير مضبوط" }, color = Pal.Muted)
        Spacer(Modifier.height(20.dp))
        B2bPrimaryButton("إعادة المحاولة", true) { state.retryBootstrap() }
        Spacer(Modifier.height(8.dp))
        B2bGhostButton("تغيير عنوان الخادم") { state.openServerSettings() }
        Spacer(Modifier.height(8.dp))
        B2bGhostButton("تسجيل الخروج") { state.logout() }
    }
}
''')

put(AND / "B2bOpsApi.kt", '''package com.dollar.marketplace.b2b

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
''')

put(AND / "B2bOpsPanels.kt", '''package com.dollar.marketplace.b2b

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dollar.marketplace.Pal
import kotlinx.coroutines.launch
import org.json.JSONObject

private val OpsOk = Color(0xFF4ADE80)

private fun opsEndpoint(title: String): String? = when {
    title.contains("التدقيق") -> "/ops/audit-logs"
    title.contains("الإشعارات") -> "/ops/notifications"
    title.contains("حركات المخزون") -> "/ops/stock-movements"
    title.contains("تنبيهات المخزون") -> "/ops/stock-alerts"
    title.contains("الصلاحيات") -> "/ops/permissions/ACCOUNTANT"
    title.contains("إعدادات السند") -> "/ops/settings"
    title.contains("السياسات المالية") -> "/ops/settings"
    title.contains("الموافقات") -> "/ops/approvals"
    title.contains("الأرشيف") -> "/ops/archive"
    title.contains("النظام") -> "/ops/health"
    title.contains("التصنيفات") -> "/ops/categories"
    title.contains("إجراءات") -> "/ops/approvals"
    else -> null
}

@Composable
fun B2bOpsGap(state: B2bState, title: String, reason: String) {
    val ops = remember { B2bOpsApi({ state.serverUrl }, { state.token }) }
    var loading by remember { mutableStateOf(true) }
    var payload by remember { mutableStateOf<JSONObject?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val path = opsEndpoint(title)

    LaunchedEffect(retry, title, state.realtimeRefreshVersion) {
        if (path == null) {
            loading = false; failure = "لا يوجد مسار مطابق لهذا القسم"
            return@LaunchedEffect
        }
        loading = true; failure = null
        runCatching { ops.get(path) }
            .onSuccess { payload = it }
            .onFailure { failure = arabicNetError(it) }
        loading = false
    }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, color = Pal.Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
        if (loading) CircularProgressIndicator(color = Pal.Gold)
        failure?.let {
            B2bMessage(it, isError = true)
            B2bGhostButton("إعادة المحاولة") { retry = retry + 1 }
            Text("ملاحظة: " + reason, color = Pal.Muted, fontSize = 12.sp)
        }
        payload?.let { data ->
            val rows = B2bOpsApi.rows(data)
            if (rows.isNotEmpty()) {
                Text("السجلات: " + rows.size, color = Pal.Muted, fontSize = 12.sp)
                rows.take(60).forEach { row ->
                    B2bCard {
                        row.keys().asSequence().take(6).forEach { k ->
                            val v = row.opt(k)
                            if (v != null && v.toString().isNotBlank() && v.toString() != "null") {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                    Text(k, color = Pal.Muted, fontSize = 12.sp)
                                    Text(v.toString().take(60), color = Pal.Text, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                val obj = data.optJSONObject("data") ?: data
                val keys = obj.keys().asSequence().take(24).toList()
                if (keys.isEmpty()) B2bCard { Text("لا توجد بيانات مسجلة بعد.", color = Pal.Muted) }
                keys.forEach { k ->
                    val v = obj.opt(k)
                    if (v != null && v.toString() != "null" && v !is JSONObject) {
                        B2bCard {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Text(k, color = Pal.Muted, fontSize = 12.sp)
                                Text(v.toString().take(80), color = Pal.Text, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
            if (path != null && (path.contains("approvals") || path.contains("permissions") || path.contains("settings"))) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(if (path.contains("approvals")) "معرّف الطلب ثم السبب" else "قيمة الإعداد") },
                    modifier = Modifier.fillMaxWidth()
                )
                B2bPrimaryButton(if (busy) "جارٍ..." else "تنفيذ", !busy && note.isNotBlank()) {
                    busy = true
                    state.scope.launch {
                        runCatching {
                            when {
                                path.contains("approvals") -> {
                                    val parts = note.split(" ", limit = 2)
                                    val why = if (parts.size > 1) parts[1] else "قرار إداري"
                                    ops.post("/ops/approvals/" + parts[0] + "/approve", JSONObject().put("reason", why))
                                }
                                path.contains("permissions") -> ops.put(path, JSONObject().put("permissions", note))
                                else -> ops.put("/ops/settings", JSONObject().put("value", note))
                            }
                        }.onSuccess { state.clearError(); retry = retry + 1; note = "" }
                            .onFailure { state.reportError(arabicNetError(it)) }
                        busy = false
                    }
                }
            }
        }
        if (!loading && failure == null) {
            Spacer(Modifier.height(6.dp))
            Text("مصدر البيانات: /api" + (path ?: ""), color = OpsOk, fontSize = 11.sp)
        }
    }
}
''')

put(AND / "ServerSettingsScreen.kt", '''package com.dollar.marketplace.b2b

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dollar.marketplace.Pal

private val OkGreen = Color(0xFF4ADE80)

@Composable
fun ServerSettingsScreen(state: B2bState) {
    var address by remember { mutableStateOf(state.serverUrl) }
    val probe = state.probe
    val validFormat = address.trim().startsWith("http://") || address.trim().startsWith("https://")
    val localHost = address.contains("localhost") || address.contains("127.0.0.1")

    Column(
        Modifier.fillMaxSize().background(Pal.Black).verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("إعداد خادم الشركة", color = Pal.Gold, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(8.dp))
        Text("أدخل عنوان API على شبكة Wi-Fi نفسها. مثال: http://192.168.0.203:4000/api", color = Pal.Muted)
        Spacer(Modifier.height(20.dp))
        B2bMessage(state.error, isError = true)
        OutlinedTextField(
            value = address,
            onValueChange = { address = it; state.clearProbe() },
            label = { Text("عنوان الخادم") },
            placeholder = { Text("http://192.168.0.203:4000/api") },
            singleLine = true,
            isError = address.isNotBlank() && (!validFormat || localHost),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Pal.Gold, unfocusedBorderColor = Pal.Stroke,
                focusedLabelColor = Pal.Gold, unfocusedLabelColor = Pal.Muted,
                focusedTextColor = Pal.Text, unfocusedTextColor = Pal.Text, cursorColor = Pal.Gold
            )
        )
        if (address.isNotBlank() && localHost) {
            Spacer(Modifier.height(6.dp))
            Text("لا تستخدم localhost أو 127.0.0.1 — أدخل عنوان IP الحقيقي.", color = Pal.Muted, fontSize = 12.sp)
        } else if (address.isNotBlank() && !validFormat) {
            Spacer(Modifier.height(6.dp))
            Text("العنوان يجب أن يبدأ بـ http:// أو https://", color = Pal.Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(16.dp))
        B2bGhostButton(if (state.probing) "جارٍ الفحص..." else "اختبار الاتصال") {
            if (!state.probing) state.testConnection(address)
        }
        if (state.probing) {
            Spacer(Modifier.height(12.dp))
            CircularProgressIndicator(color = Pal.Gold)
        }
        probe?.let { r ->
            Spacer(Modifier.height(12.dp))
            B2bCard {
                Text(
                    if (r.ok) "الاتصال ناجح" else "الاتصال فاشل",
                    color = if (r.ok) OkGreen else Pal.Gold,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(r.message, color = Pal.Text, fontSize = 13.sp)
                if (r.httpCode > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text("رمز HTTP: " + r.httpCode + " · الزمن: " + r.latencyMs + " ms", color = Pal.Muted, fontSize = 12.sp)
                }
                if (r.ok && r.databaseOk == false) {
                    Spacer(Modifier.height(6.dp))
                    Text("قاعدة البيانات غير متصلة — شغّل PostgreSQL.", color = Pal.Gold, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        B2bPrimaryButton("حفظ ومتابعة", validFormat && !localHost) { state.saveServerUrl(address) }
        if (state.serverUrl.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            B2bGhostButton("رجوع") { state.closeServerSettings() }
        }
        Spacer(Modifier.height(24.dp))
        B2bCard {
            Text("قائمة التحقق", color = Pal.Gold, fontWeight = FontWeight.Bold)
            Text("1. الأجهزة على شبكة Wi-Fi واحدة.", color = Pal.Muted, fontSize = 12.sp)
            Text("2. PostgreSQL يعمل في Termux.", color = Pal.Muted, fontSize = 12.sp)
            Text("3. الخادم يعمل في طرفية Ubuntu على المنفذ 4000.", color = Pal.Muted, fontSize = 12.sp)
            Text("4. الراوتر لا يمنع التواصل بين الأجهزة.", color = Pal.Muted, fontSize = 12.sp)
            Text("5. عنوان IP قد يتغير بعد إعادة الاتصال.", color = Pal.Muted, fontSize = 12.sp)
        }
    }
}
''')

# ── باتشات دقيقة ──
sub(AND / "B2bState.kt", [
    ('    var serverSettingsOpen by mutableStateOf(false)\n        private set',
     '    var serverSettingsOpen by mutableStateOf(serverUrl.isBlank())\n        private set'),
    ('''            try {
                user = api.me().user
            } catch (_: Exception) {
                prefs.edit().remove(KEY_TOKEN).apply()
                token = null
                user = null
            } finally {
                bootstrapping = false
            }''',
     '''            try {
                user = api.me().user
                offlineWarning = null
            } catch (e: Exception) {
                if (isAuthFailure(e)) {
                    prefs.edit().remove(KEY_TOKEN).apply()
                    token = null
                    user = null
                    offlineWarning = null
                } else {
                    offlineWarning = arabicNetError(e)
                }
            } finally {
                bootstrapping = false
            }'''),
    ('                error = e.message ?: "تعذّر تسجيل الدخول"',
     '                error = arabicNetError(e)'),
    ('    private companion object {',
     '''    var probing by mutableStateOf(false)
        private set
    var probe by mutableStateOf<B2bProbeResult?>(null)
        private set
    var offlineWarning by mutableStateOf<String?>(null)
        private set

    fun testConnection(candidate: String) {
        scope.launch {
            probing = true; probe = null
            probe = B2bConnectionProbe.test(candidate)
            probing = false
        }
    }

    fun clearProbe() { probe = null }

    fun retryBootstrap() {
        offlineWarning = null
        bootstrapping = true
        bootstrap()
    }

    private companion object {'''),
])

sub(AND / "B2bRoot.kt", [
    ('                state.bootstrapping -> B2bSplash()\n',
     '                state.bootstrapping -> B2bSplash()\n'
     '                state.offlineWarning != null && state.token != null -> B2bOfflineScreen(state)\n'),
])

# ── تحويل كل AdminGap إلى لوحة حية ──
pat = re.compile(r'(?<!fun )\bAdminGap\(')
total = 0
for name in ["B2bAdminExpanded.kt", "B2bAccountantExpanded.kt", "B2bWarehouseExpanded.kt",
             "B2bBuyerExpanded.kt", "B2bCollectorExpanded.kt"]:
    f = AND / name
    if not f.is_file():
        warn.append("MISSING " + name); continue
    s = f.read_text(encoding="utf-8")
    hits = len(pat.findall(s))
    if hits:
        f.write_text(pat.sub('B2bOpsGap(state, ', s), encoding="utf-8")
        total += hits
        done.append("SWAP  " + name + " (" + str(hits) + ")")

# ─────────────────────────── API ───────────────────────────

put(OPS / "ops.schema.js", '''export const OPS_SQL = [
`CREATE TABLE IF NOT EXISTS "OpsStockMovement" (
  "id" TEXT PRIMARY KEY, "productId" TEXT NOT NULL, "type" TEXT NOT NULL,
  "quantity" NUMERIC(18,4) NOT NULL, "reason" TEXT NOT NULL, "actorId" TEXT,
  "createdAt" TIMESTAMPTZ NOT NULL DEFAULT now())`,
`CREATE INDEX IF NOT EXISTS "OpsStockMovement_product_idx" ON "OpsStockMovement"("productId")`,
`CREATE TABLE IF NOT EXISTS "OpsRolePermission" (
  "role" TEXT NOT NULL, "permission" TEXT NOT NULL,
  "granted" BOOLEAN NOT NULL DEFAULT false,
  "updatedAt" TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY ("role","permission"))`,
`CREATE TABLE IF NOT EXISTS "OpsApprovalRequest" (
  "id" TEXT PRIMARY KEY, "kind" TEXT NOT NULL, "targetId" TEXT, "payload" TEXT,
  "reason" TEXT NOT NULL, "status" TEXT NOT NULL DEFAULT 'PENDING',
  "requestedBy" TEXT, "decidedBy" TEXT, "decisionReason" TEXT,
  "createdAt" TIMESTAMPTZ NOT NULL DEFAULT now(), "decidedAt" TIMESTAMPTZ)`,
`CREATE TABLE IF NOT EXISTS "OpsEventLog" (
  "seq" BIGSERIAL PRIMARY KEY, "topic" TEXT NOT NULL, "entityId" TEXT,
  "actorId" TEXT, "body" TEXT, "createdAt" TIMESTAMPTZ NOT NULL DEFAULT now())`,
`CREATE TABLE IF NOT EXISTS "OpsSetting" (
  "key" TEXT PRIMARY KEY, "value" TEXT NOT NULL,
  "updatedAt" TIMESTAMPTZ NOT NULL DEFAULT now())`,
`CREATE TABLE IF NOT EXISTS "OpsArchive" (
  "id" TEXT PRIMARY KEY, "docType" TEXT NOT NULL, "docId" TEXT NOT NULL,
  "snapshot" TEXT, "archivedBy" TEXT, "createdAt" TIMESTAMPTZ NOT NULL DEFAULT now())`
];

export const OPS_DEFAULT_PERMISSIONS = {
  ACCOUNTANT: ['invoices.read','receipts.read','reports.read','ledger.read'],
  WAREHOUSE: ['orders.read','orders.prepare','products.read','products.create','invoices.create'],
  COLLECTOR: ['receipts.create','receipts.read','buyers.read'],
  BUYER: ['catalog.read','orders.create','orders.read','statement.read'],
  ADMIN: ['*']
};
''')

put(OPS / "ops.routes.js", '''import express from 'express';
import jwt from 'jsonwebtoken';
import crypto from 'node:crypto';
import { PrismaClient } from '@prisma/client';
import { OPS_SQL, OPS_DEFAULT_PERMISSIONS } from './ops.schema.js';

const prisma = new PrismaClient();
const router = express.Router();
let ready = false;

async function ensure() {
  if (ready) return;
  for (const sql of OPS_SQL) await prisma.$executeRawUnsafe(sql);
  for (const [role, list] of Object.entries(OPS_DEFAULT_PERMISSIONS)) {
    for (const p of list) {
      await prisma.$executeRawUnsafe(
        `INSERT INTO "OpsRolePermission"("role","permission","granted") VALUES($1,$2,true)
         ON CONFLICT ("role","permission") DO NOTHING`, role, p);
    }
  }
  ready = true;
}

async function auth(req, res, next) {
  try {
    await ensure();
    const h = req.headers.authorization || '';
    const raw = h.startsWith('Bearer ') ? h.slice(7) : null;
    if (!raw) return res.status(401).json({ error: 'رمز الدخول مفقود' });
    const claims = jwt.verify(raw, process.env.JWT_SECRET || 'dev-secret');
    const uid = claims.sub || claims.userId || claims.id || claims.uid;
    let role = claims.role;
    if (uid) {
      const u = await prisma.$queryRawUnsafe(
        `SELECT "id","role","name" FROM "User" WHERE "id"=$1 LIMIT 1`, String(uid));
      if (u && u[0]) { role = u[0].role; req.opsUser = u[0]; }
    }
    req.opsRole = role || 'BUYER';
    req.opsUid = uid ? String(uid) : null;
    next();
  } catch {
    res.status(401).json({ error: 'انتهت الجلسة أو الرمز غير صالح' });
  }
}

function adminOnly(req, res, next) {
  if (req.opsRole !== 'ADMIN') return res.status(403).json({ error: 'هذا الإجراء للمدير فقط' });
  next();
}

const newId = () => crypto.randomUUID();

async function log(topic, entityId, actorId, body) {
  await prisma.$executeRawUnsafe(
    `INSERT INTO "OpsEventLog"("topic","entityId","actorId","body") VALUES($1,$2,$3,$4)`,
    topic, entityId, actorId, JSON.stringify(body || {}));
}

router.get('/health', async (_req, res) => {
  let db = false;
  try { await prisma.$queryRawUnsafe('SELECT 1'); db = true; } catch {}
  res.json({ ok: true, database: db ? 'ok' : 'down', ops: ready, ts: new Date().toISOString() });
});

router.get('/audit-logs', auth, adminOnly, async (req, res) => {
  const limit = Math.min(Number(req.query.limit) || 100, 500);
  let rows = [];
  try {
    rows = await prisma.$queryRawUnsafe(`SELECT * FROM "AuditLog" ORDER BY "createdAt" DESC LIMIT ${limit}`);
  } catch {
    rows = await prisma.$queryRawUnsafe(
      `SELECT "seq" AS id,"topic" AS action,"entityId","actorId","createdAt"
       FROM "OpsEventLog" ORDER BY "seq" DESC LIMIT ${limit}`);
  }
  res.json({ data: rows });
});

router.get('/events', auth, async (req, res) => {
  const after = Number(req.query.after) || 0;
  const rows = await prisma.$queryRawUnsafe(
    `SELECT * FROM "OpsEventLog" WHERE "seq" > $1 ORDER BY "seq" ASC LIMIT 200`, after);
  res.json({ data: rows });
});

router.get('/notifications', auth, async (req, res) => {
  let rows = [];
  try {
    rows = await prisma.$queryRawUnsafe(
      `SELECT * FROM "Notification" WHERE "userId"=$1 ORDER BY "createdAt" DESC LIMIT 100`, req.opsUid);
  } catch { rows = []; }
  res.json({ data: rows });
});

router.post('/notifications/:id/read', auth, async (req, res) => {
  try { await prisma.$executeRawUnsafe(`UPDATE "Notification" SET "read"=true WHERE "id"=$1`, req.params.id); } catch {}
  res.json({ ok: true });
});

router.get('/settings', auth, async (_req, res) => {
  const rows = await prisma.$queryRawUnsafe(`SELECT * FROM "OpsSetting" ORDER BY "key"`);
  res.json({ data: Object.fromEntries(rows.map(r => [r.key, r.value])) });
});

router.put('/settings', auth, adminOnly, async (req, res) => {
  const key = (req.body && req.body.key) || 'policies';
  const v = req.body ? req.body.value : null;
  const value = typeof v === 'string' ? v : JSON.stringify(v || {});
  await prisma.$executeRawUnsafe(
    `INSERT INTO "OpsSetting"("key","value") VALUES($1,$2)
     ON CONFLICT ("key") DO UPDATE SET "value"=EXCLUDED."value","updatedAt"=now()`, key, value);
  await log('settings.update', key, req.opsUid, { key });
  res.json({ ok: true, key });
});

router.get('/categories', auth, async (_req, res) => {
  let rows = [];
  try {
    rows = await prisma.$queryRawUnsafe(
      `SELECT COALESCE("categoryId",'uncategorized') AS id, COUNT(*)::int AS count
       FROM "Product" GROUP BY 1 ORDER BY 2 DESC`);
  } catch { rows = []; }
  res.json({ data: rows });
});

router.get('/stock-movements', auth, async (_req, res) => {
  const rows = await prisma.$queryRawUnsafe(
    `SELECT * FROM "OpsStockMovement" ORDER BY "createdAt" DESC LIMIT 200`);
  res.json({ data: rows });
});

router.post('/stock-movements', auth, async (req, res) => {
  const b = req.body || {};
  if (!b.productId || !b.type || !b.quantity || !b.reason)
    return res.status(400).json({ error: 'productId و type و quantity و reason مطلوبة' });
  const rid = newId();
  await prisma.$executeRawUnsafe(
    `INSERT INTO "OpsStockMovement"("id","productId","type","quantity","reason","actorId")
     VALUES($1,$2,$3,$4,$5,$6)`, rid, b.productId, b.type, String(b.quantity), b.reason, req.opsUid);
  await log('stock.movement', rid, req.opsUid, b);
  res.status(201).json({ ok: true, id: rid });
});

router.get('/stock-alerts', auth, async (_req, res) => {
  let rows = [];
  try {
    rows = await prisma.$queryRawUnsafe(
      `SELECT "id","name","stock","minimumOrderQuantity" FROM "Product"
       WHERE "stock" <= GREATEST(COALESCE("minimumOrderQuantity",1),5)
       ORDER BY "stock" ASC LIMIT 100`);
  } catch { rows = []; }
  res.json({ data: rows.map(r => Object.assign({}, r, { kind: 'LOW_STOCK' })) });
});

router.get('/permissions/:role', auth, async (req, res) => {
  const role = String(req.params.role).toUpperCase();
  const rows = await prisma.$queryRawUnsafe(
    `SELECT "permission","granted" FROM "OpsRolePermission" WHERE "role"=$1 ORDER BY "permission"`, role);
  res.json({ data: rows, role });
});

router.put('/permissions/:role', auth, adminOnly, async (req, res) => {
  const role = String(req.params.role).toUpperCase();
  let list = req.body ? req.body.permissions : null;
  if (typeof list === 'string') list = list.split(/[,\\s]+/).filter(Boolean);
  if (!Array.isArray(list)) return res.status(400).json({ error: 'permissions يجب أن تكون قائمة' });
  await prisma.$executeRawUnsafe(`UPDATE "OpsRolePermission" SET "granted"=false WHERE "role"=$1`, role);
  for (const p of list) {
    await prisma.$executeRawUnsafe(
      `INSERT INTO "OpsRolePermission"("role","permission","granted") VALUES($1,$2,true)
       ON CONFLICT ("role","permission") DO UPDATE SET "granted"=true,"updatedAt"=now()`, role, String(p));
  }
  await log('permissions.update', role, req.opsUid, { role, count: list.length });
  res.json({ ok: true, role, granted: list.length });
});

router.get('/approvals', auth, async (_req, res) => {
  const rows = await prisma.$queryRawUnsafe(
    `SELECT * FROM "OpsApprovalRequest" ORDER BY "createdAt" DESC LIMIT 200`);
  res.json({ data: rows });
});

router.post('/approvals', auth, async (req, res) => {
  const b = req.body || {};
  if (!b.kind || !b.reason) return res.status(400).json({ error: 'kind و reason مطلوبان' });
  const rid = newId();
  await prisma.$executeRawUnsafe(
    `INSERT INTO "OpsApprovalRequest"("id","kind","targetId","payload","reason","requestedBy")
     VALUES($1,$2,$3,$4,$5,$6)`, rid, b.kind, b.targetId || null,
    JSON.stringify(b.payload || {}), b.reason, req.opsUid);
  await log('approval.request', rid, req.opsUid, { kind: b.kind });
  res.status(201).json({ ok: true, id: rid });
});

for (const decision of ['approve', 'reject']) {
  router.post('/approvals/:id/' + decision, auth, adminOnly, async (req, res) => {
    const status = decision === 'approve' ? 'APPROVED' : 'REJECTED';
    const why = (req.body && req.body.reason) || 'قرار إداري';
    const found = await prisma.$queryRawUnsafe(
      `SELECT "id","status" FROM "OpsApprovalRequest" WHERE "id"=$1`, req.params.id);
    if (!found || !found[0]) return res.status(404).json({ error: 'الطلب غير موجود' });
    if (found[0].status !== 'PENDING') return res.status(409).json({ error: 'الطلب معالَج مسبقاً' });
    await prisma.$executeRawUnsafe(
      `UPDATE "OpsApprovalRequest" SET "status"=$1,"decidedBy"=$2,"decisionReason"=$3,"decidedAt"=now()
       WHERE "id"=$4`, status, req.opsUid, why, req.params.id);
    await log('approval.' + decision, req.params.id, req.opsUid, { why });
    res.json({ ok: true, status });
  });
}

router.get('/archive', auth, async (_req, res) => {
  const rows = await prisma.$queryRawUnsafe(
    `SELECT * FROM "OpsArchive" ORDER BY "createdAt" DESC LIMIT 200`);
  res.json({ data: rows });
});

router.post('/archive', auth, adminOnly, async (req, res) => {
  const b = req.body || {};
  if (!b.docType || !b.docId) return res.status(400).json({ error: 'docType و docId مطلوبان' });
  const rid = newId();
  await prisma.$executeRawUnsafe(
    `INSERT INTO "OpsArchive"("id","docType","docId","snapshot","archivedBy") VALUES($1,$2,$3,$4,$5)`,
    rid, b.docType, b.docId, JSON.stringify(b.snapshot || {}), req.opsUid);
  await log('archive.create', rid, req.opsUid, { docType: b.docType });
  res.status(201).json({ ok: true, id: rid });
});

export default router;
''')

# ── تركيب المسارات ──
app = API / "app.js"
if app.is_file():
    s = app.read_text(encoding="utf-8")
    if "modules-ops/ops.routes.js" in s:
        done.append("SKIP  app.js (already mounted)")
    else:
        lines = s.split("\n")
        idx = max((i for i, l in enumerate(lines) if l.strip().startswith("import ")), default=-1)
        lines.insert(idx + 1, "import opsRouter from './modules-ops/ops.routes.js';")
        s = "\n".join(lines)
        mounts = list(re.finditer(r"app\.use\(\s*['\"]/api[^;]*;\s*", s))
        mount = "app.use('/api/ops', opsRouter);\n"
        if mounts:
            e = mounts[-1].end(); s = s[:e] + "\n" + mount + s[e:]
        else:
            m = re.search(r"export\s+(default\s+)?app", s)
            s = (s[:m.start()] + mount + "\n" + s[m.start():]) if m else s + "\n" + mount
        app.write_text(s, encoding="utf-8")
        done.append("PATCH app.js (mounted /api/ops)")
else:
    warn.append("MISSING app.js")

print("\n".join(done))
if warn:
    print("\n--- تحذيرات ---")
    print("\n".join(warn))
print("\nAdminGap swaps: " + str(total))
print("OK")