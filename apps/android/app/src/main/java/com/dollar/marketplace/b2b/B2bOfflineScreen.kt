package com.dollar.marketplace.b2b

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
