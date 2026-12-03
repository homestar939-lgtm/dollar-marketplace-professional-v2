package com.dollar.marketplace.b2b

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dollar.marketplace.Pal
import kotlinx.coroutines.launch

@Composable
fun B2bWarehouseInvoiceCreatorScreen(state: B2bState, order: B2bOrder, existingInvoiceId: String? = null, onBack: () -> Unit, onInvoiceSent: (B2bInvoice) -> Unit) {
    var quantities by remember(order.id) { mutableStateOf(order.items.associate { it.id to it.preparedQuantity }) }
    var draftInvoiceId by remember(order.id, existingInvoiceId) { mutableStateOf(existingInvoiceId) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
        B2bCard(title = "إنشاء فاتورة · ${order.orderNumber}") {
            Text("المشتري: ${order.buyer?.name ?: "—"} · العملة: ${order.currency}", color = Pal.Muted)
            order.items.forEach { item ->
                val prepared = item.preparedQuantity.coerceAtMost(item.quantity)
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(item.productName, color = Pal.Text, fontWeight = FontWeight.SemiBold)
                        Text("المجهز ${prepared} · سعر الوحدة ${item.unitPrice} ${item.currency}", color = Pal.Muted)
                    }
                    TextButton(onClick = { quantities = quantities + (item.id to ((quantities[item.id] ?: 0) - 1).coerceAtLeast(0)) }, enabled = draftInvoiceId == null) { Text("−", color = Pal.Gold) }
                    Text("${quantities[item.id] ?: 0}", color = Pal.Text)
                    TextButton(onClick = { quantities = quantities + (item.id to ((quantities[item.id] ?: 0) + 1).coerceAtMost(prepared)) }, enabled = draftInvoiceId == null) { Text("+", color = Pal.Gold) }
                }
            }
            Text("الكمية المفوترة لا تتجاوز الكمية التي اعتمدها المخزن. السعر والإجمالي يحسبهما الخادم من لقطة الطلب.", color = Pal.Muted)
            B2bMessage(message, isError = true)
            B2bPrimaryButton(
                text = if (busy) "جارٍ التنفيذ…" else if (draftInvoiceId == null) "إنشاء وإرسال الفاتورة" else "إعادة محاولة الإرسال",
                enabled = !busy && (draftInvoiceId != null || quantities.values.any { it > 0 })
            ) {
                busy = true
                message = null
                scope.launch {
                    runCatching {
                        val id = draftInvoiceId ?: state.api.createInvoice(
                            order.id,
                            order.items.mapNotNull { item ->
                                val quantity = quantities[item.id] ?: 0
                                if (quantity > 0) B2bInvoiceLineBody(item.id, quantity) else null
                            }
                        ).invoice.also { draftInvoiceId = it.id }.id
                        state.api.sendInvoice(id).invoice
                    }.onSuccess(onInvoiceSent)
                        .onFailure { message = it.message ?: "تعذر إنشاء/إرسال الفاتورة" }
                    busy = false
                }
            }
        }
    }
}
