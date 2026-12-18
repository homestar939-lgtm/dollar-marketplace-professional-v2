package com.dollar.marketplace.b2b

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
