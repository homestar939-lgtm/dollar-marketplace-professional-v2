package com.dollar.marketplace.b2b

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dollar.marketplace.DollarTokens

@Composable
fun B2bOfflineScreen(state: B2bState) {
    val semantics = DollarTokens.semantics
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            EnterpriseStatePanel(
                title = "انقطع الاتصال بالخادم",
                subtitle = "جلستك محفوظة بأمان. أعد المحاولة عند عودة شبكة الشركة أو راجع عنوان الخادم.",
                icon = Icons.Rounded.WifiOff,
                tint = semantics.warning,
                actionLabel = "إعادة المحاولة",
                onAction = { state.retryBootstrap() }
            )
            B2bMessage(state.offlineWarning, isError = true)
            Text(
                text = "الخادم الحالي: ${state.serverUrl.ifBlank { "غير مضبوط" }}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            B2bGhostButton(text = "تغيير عنوان الخادم") { state.openServerSettings() }
            B2bGhostButton(text = "تسجيل الخروج") { state.logout() }
        }
    }
}
