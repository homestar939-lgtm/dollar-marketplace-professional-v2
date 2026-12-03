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
fun B2bCollectorScreen(state: B2bState) {
    var buyers by remember { mutableStateOf<List<B2bBuyerRow>>(emptyList()) }
    var receipts by remember { mutableStateOf<List<B2bReceipt>>(emptyList()) }
    var commission by remember { mutableStateOf<B2bCommission?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableIntStateOf(0) }
    var showCreateReceipt by remember { mutableStateOf(false) }
    var initialBuyerId by remember { mutableStateOf<String?>(null) }
    var showStats by remember { mutableStateOf(false) }
    var selectedReceiptId by remember { mutableStateOf<String?>(null) }
    var expandedScreen by remember { mutableStateOf<String?>(null) }
    var selectedBuyerId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refresh, state.realtimeRefreshVersion) {
        loading = true
        runCatching { state.api.buyers() }.onSuccess { buyers = it.data }.onFailure { message = it.message }
        runCatching { state.api.receipts() }.onSuccess { receipts = it.data }
        runCatching { state.api.myCommission().commission }.onSuccess { commission = it }
        loading = false
    }

    selectedBuyerId?.let { buyerId ->
        B2bCollectorBuyerDetailScreen(state, buyerId, onBack = { selectedBuyerId = null }, onCreateReceipt = { initialBuyerId = it; showCreateReceipt = true })
        return
    }
    when (expandedScreen) {
        "BUYERS" -> { B2bCollectorBuyerListScreen(state, onBuyerSelected = { selectedBuyerId = it }, onCreateReceipt = { initialBuyerId = it; showCreateReceipt = true }); return }
        "RECEIPTS" -> { B2bCollectorReceiptListScreen(state, onReceiptSelected = { selectedReceiptId = it }); return }
        "PROFILE" -> { B2bCollectorProfileScreen(state, onBack = { expandedScreen = null }); return }
    }
    selectedReceiptId?.let { receiptId ->
        B2bCollectorReceiptViewerScreen(state, receiptId) { selectedReceiptId = null }
        return
    }
    if (showStats) {
        B2bCollectorStatsScreen(state) { showStats = false }
        return
    }
    if (showCreateReceipt) {
        B2bCollectorCreateReceiptScreen(
            state = state,
            buyers = buyers,
            initialBuyerId = initialBuyerId,
            onBack = { showCreateReceipt = false },
            onReceiptSent = { receipt ->
                showCreateReceipt = false
                initialBuyerId = null
                message = "أُرسل السند ${receipt.receiptNumber} إلى المحاسب"
                refresh += 1
            }
        )
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp)) {
        if (loading) {
            CircularProgressIndicator(color = Pal.Gold, strokeWidth = 2.dp)
            return@Column
        }
        commission?.let {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                B2bStat("المحصَّل المعتمد", it.collected, Pal.Success)
                B2bStat("عمولتي", it.commission, Pal.Gold)
                B2bStat("السندات", "${it.receipts}")
            }
            Spacer(Modifier.height(10.dp))
        }
        B2bMessage(message, isError = false)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { expandedScreen = "BUYERS" }) { Text("قائمة المشترين", color = Pal.Gold) }
            TextButton(onClick = { expandedScreen = "RECEIPTS" }) { Text("سجل السندات", color = Pal.Gold) }
            TextButton(onClick = { expandedScreen = "PROFILE" }) { Text("الملف الشخصي", color = Pal.Gold) }
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            B2bPrimaryButton("إنشاء سند قبض") { initialBuyerId = null; showCreateReceipt = true }
            B2bGhostButton("إحصاءات الفترات") { showStats = true }
        }
        B2bCard(title = "المشترون المتاحون للتحصيل") {
            if (buyers.isEmpty()) Text("لا يوجد مشترون.", color = Pal.Muted, fontSize = 13.sp)
            buyers.forEach { buyer ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(buyer.name, color = Pal.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("مستحق ${buyer.outstanding} · فواتير مفتوحة ${buyer.openInvoices}", color = Pal.Muted, fontSize = 11.sp)
                    }
                    TextButton(onClick = { initialBuyerId = buyer.id; showCreateReceipt = true }) { Text("تحصيل", color = Pal.Gold) }
                }
            }
        }
        B2bCard(title = "أرشيف السندات (${receipts.size})") {
            if (receipts.isEmpty()) Text("لا توجد سندات.", color = Pal.Muted, fontSize = 13.sp)
            receipts.forEach { receipt ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(receipt.receiptNumber, color = Pal.GoldSoft, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("${receipt.buyer?.name ?: "—"} · ${receipt.amount} ${receipt.currency}", color = Pal.Muted, fontSize = 11.sp)
                    }
                    B2bStatus(receipt.status)
                    TextButton(onClick = { selectedReceiptId = receipt.id }) { Text("عرض", color = Pal.Gold) }
                }
            }
        }
    }
}
