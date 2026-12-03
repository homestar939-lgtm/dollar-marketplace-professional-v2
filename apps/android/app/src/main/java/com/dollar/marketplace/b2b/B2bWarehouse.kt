package com.dollar.marketplace.b2b

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dollar.marketplace.Pal

@Composable
fun B2bWarehouseScreen(state: B2bState) {
    var orders by remember { mutableStateOf<List<B2bOrder>>(emptyList()) }
    var selected by remember { mutableStateOf<B2bOrder?>(null) }
    var existingDraftInvoiceId by remember { mutableStateOf<String?>(null) }
    var stage by remember { mutableStateOf("LIST") }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableIntStateOf(0) }
    var expandedScreen by remember { mutableStateOf<String?>(null) }
    var selectedInvoice by remember { mutableStateOf<B2bInvoice?>(null) }

    LaunchedEffect(refresh, state.realtimeRefreshVersion) {
        loading = true
        runCatching { state.api.orders() }
            .onSuccess { page ->
                orders = page.data
                selected?.let { old -> selected = page.data.firstOrNull { it.id == old.id } ?: old }
            }
            .onFailure { message = it.message ?: "تعذر تحميل الطلبات" }
        loading = false
    }

    selectedInvoice?.let { invoice ->
        B2bWarehouseInvoiceViewerScreen(invoice) { selectedInvoice = null }
        return
    }
    when (expandedScreen) {
        "INVOICES" -> { B2bWarehouseInvoiceListScreen(state, onOpenInvoice = { selectedInvoice = it }) { expandedScreen = null }; return }
        "PROFILE" -> { B2bWarehouseProfileScreen(state) { expandedScreen = null }; return }
        "STATS" -> { B2bWarehouseStatsScreen(state) { expandedScreen = null }; return }
    }
    val order = selected
    if (order != null) {
        when (stage) {
            "PREPARE" -> B2bWarehousePreparationScreen(state, order, onBack = { stage = "LIST" }) { prepared ->
                selected = prepared
                stage = "INVOICE"
                refresh++
            }
            "INVOICE" -> B2bWarehouseInvoiceCreatorScreen(state, order, existingInvoiceId = existingDraftInvoiceId, onBack = { stage = "LIST" }) { invoice ->
                message = "أُرسلت الفاتورة ${invoice.invoiceNumber} للمراجعة"
                existingDraftInvoiceId = null
                stage = "DISPATCH"
                refresh++
            }
            "DISPATCH" -> B2bWarehouseDispatchScreen(state, order, onBack = { stage = "LIST" }) {
                message = "تم تسجيل إرسال ${order.orderNumber} في الخادم"
                selected = null
                stage = "LIST"
                refresh++
            }
            else -> stage = "LIST"
        }
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp)) {
        if (loading) {
            CircularProgressIndicator(color = Pal.Gold, strokeWidth = 2.dp)
            return@Column
        }
        B2bMessage(message, isError = false)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { expandedScreen = "INVOICES" }) { Text("الفواتير", color = Pal.Gold) }
            TextButton(onClick = { expandedScreen = "PROFILE" }) { Text("الملف الشخصي", color = Pal.Gold) }
            TextButton(onClick = { expandedScreen = "STATS" }) { Text("المؤشرات المتاحة", color = Pal.Gold) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            B2bStat("قيد التنفيذ", "${orders.count { it.status in listOf("PENDING", "CONFIRMED", "PREPARED", "INVOICED", "PROCESSING") }}")
            B2bStat("كل الطلبات", "${orders.size}", Pal.Success)
        }
        Spacer(Modifier.height(10.dp))
        B2bCard(title = "طابور الطلبات") {
            if (orders.isEmpty()) Text("لا توجد طلبات حالياً.", color = Pal.Muted, fontSize = 13.sp)
            orders.forEach { item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.orderNumber, color = Pal.GoldSoft, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("${item.buyer?.name ?: "—"} · ${item.totalAmount} ${item.currency}", color = Pal.Muted, fontSize = 11.sp)
                        Text("تجهيز ${item.items.sumOf { it.preparedQuantity }}/${item.items.sumOf { it.quantity }}", color = Pal.Muted, fontSize = 11.sp)
                    }
                    B2bStatus(item.status)
                    TextButton(onClick = {
                        selected = item
                        val activeDraft = item.invoices.firstOrNull { it.status == "DRAFT" || it.status == "REJECTED" }
                        existingDraftInvoiceId = activeDraft?.id
                        stage = when {
                            activeDraft != null -> "INVOICE"
                            item.invoices.any { it.status in listOf("SENT", "APPROVED", "PARTIALLY_PAID", "PAID") } -> "DISPATCH"
                            item.items.any { it.preparedQuantity > 0 } -> "INVOICE"
                            else -> "PREPARE"
                        }
                    }) { Text("فتح", color = Pal.Gold, fontSize = 12.sp) }
                }
            }
        }
        message?.let { Text(it, color = Pal.Success, modifier = Modifier.padding(top = 8.dp)) }
    }
}
