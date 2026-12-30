package com.dollar.marketplace.b2b

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dollar.marketplace.DollarTokens
import com.dollar.marketplace.formatMoneyString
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
    var removeCandidate by remember { mutableStateOf<B2bCartLine?>(null) }
    val scope = rememberCoroutineScope()
    val semantics = DollarTokens.semantics
    val currency = state.cart.firstOrNull()?.product?.currency.orEmpty()
    val estimatedTotal = state.cart.fold(BigDecimal.ZERO) { total, line ->
        val lineTotal = runCatching {
            BigDecimal(line.product.price).multiply(BigDecimal(line.quantity))
        }.getOrDefault(BigDecimal.ZERO)
        total.add(lineTotal)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EnterpriseIconAction(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "رجوع",
                onClick = onBack
            )
            Column(Modifier.weight(1f)) {
                Text(
                    "سلة المشتريات",
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${state.cart.size} صنف جاهز للمراجعة",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        B2bMessage(error, isError = true)

        if (state.cart.isEmpty()) {
            EnterpriseStatePanel(
                title = "السلة فارغة",
                subtitle = "اختر المنتجات من الكتالوج لإضافتها وإرسال طلبية جملة جديدة.",
                icon = Icons.Rounded.ShoppingCart,
                actionLabel = "العودة إلى الكتالوج",
                onAction = onBack
            )
        } else {
            state.cart.toList().forEach { line ->
                val minimum = line.product.minimumOrderQuantity.coerceAtLeast(1)
                val lineTotal = runCatching {
                    BigDecimal(line.product.price).multiply(BigDecimal(line.quantity)).toPlainString()
                }.getOrDefault("0")

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, semantics.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    line.product.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${formatMoneyString(line.product.price, line.product.currency)} / ${line.product.unit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { removeCandidate = line }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "إزالة الصنف",
                                    tint = semantics.danger
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KitQuantityStepper(
                                qty = line.quantity,
                                unit = "",
                                min = minimum,
                                onChange = { state.setQuantity(line.product.id, it) }
                            )
                            Text(
                                formatMoneyString(lineTotal, line.product.currency),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (line.quantity < minimum) {
                            Text(
                                "الحد الأدنى لهذا المنتج هو $minimum",
                                color = semantics.danger,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            B2bCard(title = "ملخّص الطلبية") {
                B2bFieldValue("عدد الأصناف", "${state.cart.size}")
                B2bFieldValue("إجمالي الوحدات", "${state.cart.sumOf { it.quantity }}")
                B2bFieldValue(
                    "الإجمالي التقديري",
                    formatMoneyString(estimatedTotal.toPlainString(), currency),
                    emphasis = true
                )
                Text(
                    "الإجمالي المعتمد والأسعار النهائية تُحسب وتُوثّق على الخادم عند إرسال الطلب.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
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
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }

    removeCandidate?.let { item ->
        KitDialogConfirm(
            show = true,
            title = "إزالة الصنف من السلة",
            message = "هل تريد حذف «${item.product.name}» من السلة الحالية؟",
            confirmText = "حذف",
            danger = true,
            onConfirm = {
                state.setQuantity(item.product.id, 0)
                removeCandidate = null
            },
            onDismiss = { removeCandidate = null }
        )
    }
}
