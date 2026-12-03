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
fun B2bWarehousePreparationScreen(state: B2bState, order: B2bOrder, onBack: () -> Unit, onPrepared: (B2bOrder) -> Unit) {
    var quantities by remember(order.id) { mutableStateOf(order.items.associate { it.id to it.preparedQuantity }) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
        B2bCard(title = "تحضير ${order.orderNumber}") {
            Text("المشتري: ${order.buyer?.name ?: "—"}", color = Pal.Muted)
            order.items.forEach { item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(item.productName, color = Pal.Text, fontWeight = FontWeight.SemiBold)
                        Text("المطلوب ${item.quantity} ${item.unit} · المحضر سابقاً ${item.preparedQuantity}", color = Pal.Muted)
                    }
                    TextButton(onClick = { quantities = quantities + (item.id to ((quantities[item.id] ?: 0) - 1).coerceAtLeast(0)) }) { Text("−", color = Pal.Gold) }
                    Text("${quantities[item.id] ?: 0}", color = Pal.Text, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { quantities = quantities + (item.id to ((quantities[item.id] ?: 0) + 1).coerceAtMost(item.quantity)) }) { Text("+", color = Pal.Gold) }
                }
            }
            B2bMessage(error, isError = true)
            B2bPrimaryButton("حفظ التحضير", enabled = !busy) {
                busy = true
                error = null
                val lines = order.items.map { B2bPrepareLineBody(it.id, quantities[it.id] ?: it.preparedQuantity) }
                scope.launch {
                    runCatching { state.api.prepare(order.id, lines).order }
                        .onSuccess(onPrepared)
                        .onFailure { error = it.message ?: "تعذر حفظ التحضير" }
                    busy = false
                }
            }
        }
    }
}
