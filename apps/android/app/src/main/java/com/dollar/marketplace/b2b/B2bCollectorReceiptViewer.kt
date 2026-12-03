package com.dollar.marketplace.b2b

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dollar.marketplace.Pal

@Composable
fun B2bCollectorReceiptViewerScreen(state: B2bState, receiptId: String, onBack: () -> Unit) {
    var receipt by remember(receiptId) { mutableStateOf<B2bReceipt?>(null) }
    var error by remember(receiptId) { mutableStateOf<String?>(null) }
    var loading by remember(receiptId) { mutableStateOf(true) }
    LaunchedEffect(receiptId) {
        runCatching { state.api.receipt(receiptId).receipt }
            .onSuccess { receipt = it }
            .onFailure { error = it.message ?: "تعذر تحميل السند" }
        loading = false
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
        if (loading) CircularProgressIndicator(color = Pal.Gold)
        B2bMessage(error, isError = true)
        receipt?.let { item ->
            B2bCard(title = "سند قبض رسمي") {
                Text(item.receiptNumber, color = Pal.Gold, style = androidx.compose.material3.MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                B2bFieldValue("الحالة", statusLabel(item.status))
                B2bFieldValue("المشتري", item.buyer?.name ?: "—")
                B2bFieldValue("المتحصل", item.collector?.name ?: "—")
                B2bFieldValue("المبلغ", "${item.amount} ${item.currency}", emphasis = true)
                B2bFieldValue("طريقة الدفع", item.paymentMethod.ifBlank { "—" })
                B2bFieldValue("تاريخ الإنشاء", item.createdAt)
                item.commissionRate?.let { B2bFieldValue("نسبة العمولة المحفوظة", "$it%") }
                item.commissionAmount?.let { B2bFieldValue("العمولة المعتمدة", it) }
            }
            B2bCard(title = "توزيع الدفعة على الفواتير") {
                if (item.allocations.isEmpty()) Text("لا توجد توزيعات مسجلة بعد أو لم يعتمد المحاسب السند.", color = Pal.Muted)
                item.allocations.forEach { allocation ->
                    B2bFieldValue(allocation.invoice?.invoiceNumber ?: "فاتورة", "${allocation.amount} ${item.currency}")
                }
            }
            Text("المعلومات المالية معروضة من الخادم؛ هذه الشاشة لا تنشئ أو تعدّل قيوداً مالية.", color = Pal.Muted, modifier = Modifier.padding(8.dp))
        }
    }
}
