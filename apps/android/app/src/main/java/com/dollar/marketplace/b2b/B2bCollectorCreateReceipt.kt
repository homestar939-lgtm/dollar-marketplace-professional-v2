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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dollar.marketplace.Pal
import kotlinx.coroutines.launch

@Composable
fun B2bCollectorCreateReceiptScreen(
    state: B2bState,
    buyers: List<B2bBuyerRow>,
    initialBuyerId: String? = null,
    onBack: () -> Unit,
    onReceiptSent: (B2bReceipt) -> Unit
) {
    var selectedBuyer by remember(buyers, initialBuyerId) { mutableStateOf(buyers.firstOrNull { it.id == initialBuyerId }) }
    var amount by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("USD") }
    var method by remember { mutableStateOf("CASH") }
    var note by remember { mutableStateOf("") }
    var pendingReceiptId by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var outstandingError by remember { mutableStateOf<String?>(null) }
    var buyerStatement by remember(selectedBuyer?.id) { mutableStateOf<B2bStatement?>(null) }
    var statementLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val buyer = selectedBuyer
    val decimalAmount = amount.toBigDecimalOrNull()
    val payableInvoices = buyerStatement?.outstanding.orEmpty().filter { it.currency == currency && (it.remaining.toBigDecimalOrNull()?.signum() ?: 0) > 0 }
    val availableCurrencies = buyerStatement?.outstanding.orEmpty().filter { (it.remaining.toBigDecimalOrNull()?.signum() ?: 0) > 0 }.map { it.currency }.distinct()
    val due = payableInvoices.mapNotNull { it.remaining.toBigDecimalOrNull() }.fold(java.math.BigDecimal.ZERO) { total, value -> total.add(value) }
    val validAmount = decimalAmount != null && decimalAmount.signum() > 0 && due.signum() > 0 && decimalAmount <= due

    LaunchedEffect(availableCurrencies) {
        if (availableCurrencies.isNotEmpty() && currency !in availableCurrencies) currency = availableCurrencies.first()
    }

    LaunchedEffect(buyer?.id) {
        buyerStatement = null
        outstandingError = null
        val buyerId = buyer?.id ?: return@LaunchedEffect
        statementLoading = true
        runCatching { state.api.statement(buyerId) }
            .onSuccess { buyerStatement = it }
            .onFailure { outstandingError = it.message ?: "تعذر تحميل الفواتير المفتوحة" }
        statementLoading = false
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
            Text("إنشاء سند قبض", color = Pal.Text, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        B2bMessage(error, isError = true)
        B2bCard(title = "اختر المشتري") {
            buyers.forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(row.name, color = Pal.Text, fontWeight = FontWeight.SemiBold)
                    Text("إجمالي الرصيد المفتوح: ${row.outstanding}", color = Pal.Muted, fontSize = 11.sp)
                    }
                    TextButton(onClick = { selectedBuyer = row; error = null }) {
                        Text(if (buyer?.id == row.id) "محدد ✓" else "اختيار", color = if (buyer?.id == row.id) Pal.Success else Pal.Gold)
                    }
                }
            }
            if (buyers.isEmpty()) Text("لا يوجد مشترون متاحون.", color = Pal.Muted)
        }
        buyer?.let { selected ->
            B2bCard(title = "بيانات السند") {
                B2bFieldValue("المشتري", selected.name)
                if (statementLoading) Text("جارٍ تحميل الفواتير المفتوحة…", color = Pal.Muted)
                outstandingError?.let { Text(it, color = Pal.Danger, fontSize = 12.sp) }
                B2bFieldValue("المستحق بعملة $currency", due.stripTrailingZeros().toPlainString(), emphasis = true)
                if (availableCurrencies.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableCurrencies.forEach { code ->
                            FilterChip(selected = currency == code, onClick = { currency = code }, label = { Text(code) })
                        }
                    }
                }
                if (!statementLoading && outstandingError == null && payableInvoices.isEmpty()) {
                    Text("لا توجد فواتير مفتوحة بهذه العملة.", color = Pal.Muted, fontSize = 12.sp)
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { value ->
                        val raw = value.filter { it.isDigit() || it == '.' }
                        val point = raw.indexOf('.')
                        amount = if (point < 0) raw else raw.take(point + 1) + raw.drop(point + 1).filter { it.isDigit() }.take(4)
                    },
                    label = { Text("المبلغ المستلم") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("وسيلة الدفع", color = Pal.GoldSoft, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("CASH" to "نقداً", "BANK_TRANSFER" to "تحويل").forEach { (code, label) ->
                        FilterChip(selected = method == code, onClick = { method = code }, label = { Text(label) })
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("ملاحظة اختيارية") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("سيُرسل السند للمحاسب للمراجعة. لا يُخصم الرصيد قبل اعتماد المحاسب.", color = Pal.Muted, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                B2bPrimaryButton(
                    text = if (sending) "جارٍ الإرسال…" else if (pendingReceiptId == null) "إنشاء وإرسال السند" else "إعادة محاولة الإرسال",
                    enabled = !sending && (pendingReceiptId != null || validAmount)
                ) {
                    sending = true
                    error = null
                    scope.launch {
                        runCatching {
                            val id = pendingReceiptId ?: state.api.createReceipt(
                                B2bReceiptBody(selected.id, amount.trim(), currency, method, note.trim().ifBlank { null }, payableInvoices.map { it.invoiceId })
                            ).receipt.also { pendingReceiptId = it.id }.id
                            state.api.sendReceipt(id).receipt
                        }.onSuccess(onReceiptSent)
                            .onFailure { error = it.message ?: "تعذر إنشاء السند" }
                        sending = false
                    }
                }
                if (!validAmount && amount.isNotBlank()) Text("أدخل مبلغاً موجباً لا يتجاوز المستحق بعملة $currency.", color = Pal.Danger, fontSize = 11.sp)
            }
        }
    }
}
