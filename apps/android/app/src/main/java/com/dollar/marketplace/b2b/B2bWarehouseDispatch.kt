package com.dollar.marketplace.b2b

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dollar.marketplace.Pal
import kotlinx.coroutines.launch

@Composable
fun B2bWarehouseDispatchScreen(state: B2bState, order: B2bOrder, onBack: () -> Unit, onDispatched: (B2bOrder) -> Unit) {
    var phone by remember(order.id) { mutableStateOf("") }
    var name by remember(order.id) { mutableStateOf("") }
    var channel by remember(order.id) { mutableStateOf("DIRECT") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
        B2bCard(title = "إرسال الطلبية ${order.orderNumber}") {
            B2bFieldValue("المشتري", order.buyer?.name ?: "—")
            B2bFieldValue("القيمة", "${order.totalAmount} ${order.currency}")
            OutlinedTextField(value = phone, onValueChange = { phone = it.take(32) }, label = { Text("رقم الوصيل أو شركة الشحن") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = name, onValueChange = { name = it.take(120) }, label = { Text("اسم الوصيل (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("طريقة التسليم", color = Pal.GoldSoft)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("DIRECT" to "مباشر", "COMPANY" to "شركة شحن", "PICKUP" to "استلام").forEach { (value, label) ->
                    FilterChip(selected = channel == value, onClick = { channel = value }, label = { Text(label) })
                }
            }
            Text("تأكيد الشحن يسجل الوقت من الخادم ويرسل تحديثاً للمشتري.", color = Pal.Muted)
            B2bMessage(error, isError = true)
            B2bPrimaryButton("تأكيد إرسال الطلبية", enabled = !busy && phone.trim().length >= 3) {
                busy = true
                error = null
                scope.launch {
                    runCatching { state.api.ship(order.id, B2bShipBody(phone.trim(), name.trim().ifBlank { null }, channel)) .order }
                        .onSuccess(onDispatched)
                        .onFailure { error = it.message ?: "تعذر تسجيل الشحن" }
                    busy = false
                }
            }
        }
    }
}
