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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dollar.marketplace.Pal
import java.math.BigDecimal
import kotlinx.coroutines.launch

@Composable
fun B2bBuyerCartScreen(
    state: B2bState,
    onBack: () -> Unit,
    onOrderCreated: (orderNumber: String) -> Unit
) {
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val estimatedTotal = state.cart.fold(BigDecimal.ZERO) { total, line ->
        val lineTotal = runCatching {
            BigDecimal(line.product.price).multiply(BigDecimal(line.quantity))
        }.getOrDefault(BigDecimal.ZERO)
        total.add(lineTotal)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
            Text("سلة المشتريات", color = Pal.Text, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        B2bMessage(error, isError = true)
        if (state.cart.isEmpty()) {
            B2bCard { Text("السلة فارغة. اختر منتجات من الكتالوج للمتابعة.", color = Pal.Muted) }
        } else {
            state.cart.toList().forEach { line ->
                val minimum = line.product.minimumOrderQuantity.coerceAtLeast(1)
                B2bCard(title = line.product.name) {
                    Text("${line.product.price} ${line.product.currency} / ${line.product.unit}", color = Pal.Muted, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { state.setQuantity(line.product.id, line.quantity - 1) }, enabled = line.quantity > minimum) {
                                Text("−", color = Pal.Gold)
                            }
                            Text("${line.quantity}", color = Pal.Text, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { state.setQuantity(line.product.id, line.quantity + 1) }) {
                                Text("+", color = Pal.Gold)
                            }
                        }
                        TextButton(onClick = { state.setQuantity(line.product.id, 0) }) { Text("إزالة", color = Pal.Danger) }
                    }
                    if (line.quantity < minimum) Text("الحد الأدنى لهذا المنتج هو $minimum", color = Pal.Danger, fontSize = 11.sp)
                }
            }
            B2bCard(title = "مراجعة الطلب") {
                B2bFieldValue("عدد الأصناف", "${state.cart.size}")
                B2bFieldValue("الإجمالي التقديري", "${estimatedTotal.stripTrailingZeros().toPlainString()} ${state.cart.firstOrNull()?.product?.currency.orEmpty()}", emphasis = true)
                Text("الإجمالي المعتمد والأسعار النهائية يحسبها الخادم عند إرسال الطلب.", color = Pal.Muted, fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
                B2bPrimaryButton(
                    text = if (submitting) "جارٍ إرسال الطلب…" else "تأكيد وإرسال الطلبية",
                    enabled = !submitting && state.cart.isNotEmpty() && state.cart.all { it.quantity >= it.product.minimumOrderQuantity.coerceAtLeast(1) }
                ) {
                    submitting = true
                    error = null
                    val lines = state.cart.map { B2bOrderLineBody(it.product.id, it.quantity) }
                    scope.launch {
                        runCatching { state.api.createOrder(lines) }
                            .onSuccess { created ->
                                state.clearCart()
                                onOrderCreated(created.order.orderNumber)
                            }
                            .onFailure { error = it.message ?: "تعذر إرسال الطلب" }
                        submitting = false
                    }
                }
                if (submitting) {
                    Spacer(Modifier.height(10.dp))
                    CircularProgressIndicator(color = Pal.Gold)
                }
            }
        }
    }
}
