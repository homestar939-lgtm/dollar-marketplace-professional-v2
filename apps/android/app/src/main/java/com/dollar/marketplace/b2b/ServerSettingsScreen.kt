package com.dollar.marketplace.b2b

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
