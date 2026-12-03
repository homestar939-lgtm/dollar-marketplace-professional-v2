package com.dollar.marketplace.b2b

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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

/** سجل الفواتير: حالات التصفية هي قيم الحالة المدعومة من endpoint invoices. */
@Composable
fun B2bAccountantInvoiceListScreen(
    state: B2bState,
    onInvoiceSelected: (String) -> Unit
) {
    var status by remember { mutableStateOf("") }
    var invoices by remember { mutableStateOf<List<B2bInvoice>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(status, reload, state.realtimeRefreshVersion) {
        loading = true
        error = null
        runCatching { state.api.invoices(status = status) }
            .onSuccess { invoices = it.data }
            .onFailure { error = it.message ?: "تعذّر تحميل الفواتير" }
        loading = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("سجل الفواتير", color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("" to "الكل", "SENT" to "مرسلة", "APPROVED" to "معتمدة", "REJECTED" to "مرفوضة", "PENDING" to "مسودة")
                .forEach { (value, label) ->
                    FilterChip(selected = status == value, onClick = { status = value }, label = { Text(label) })
                }
        }
        when {
            loading -> AccountantLoading()
            error != null -> AccountantError(error.orEmpty()) { reload++ }
            invoices.isEmpty() -> AccountantEmpty("لا توجد فواتير لهذه الحالة.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(invoices, key = { it.id }) { invoice ->
                    B2bCard {
                        Column(Modifier.fillMaxWidth().clickable { onInvoiceSelected(invoice.id) }.padding(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(invoice.invoiceNumber, color = Pal.GoldSoft, fontWeight = FontWeight.Bold)
                                B2bStatus(invoice.status)
                            }
                            Text("${invoice.buyer?.name.orEmpty()} · ${invoice.totalAmount} ${invoice.currency}", color = Pal.Text, fontSize = 13.sp)
                            Text(invoice.createdAt, color = Pal.Muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

/** تفاصيل الفاتورة من سجل الفواتير الحالي؛ لا يوجد endpoint مستقل لجلب فاتورة بالمعرّف. */
@Composable
fun B2bAccountantInvoiceDetailScreen(
    state: B2bState,
    invoiceId: String,
    onBack: () -> Unit
) {
    var invoice by remember(invoiceId) { mutableStateOf<B2bInvoice?>(null) }
    var loading by remember(invoiceId) { mutableStateOf(true) }
    var error by remember(invoiceId) { mutableStateOf<String?>(null) }
    var reload by remember(invoiceId) { mutableIntStateOf(0) }

    LaunchedEffect(invoiceId, reload, state.realtimeRefreshVersion) {
        loading = true
        error = null
        runCatching {
            val first = state.api.invoices(page = 1, limit = 40)
            var found = first.data.firstOrNull { it.id == invoiceId }
            var page = 2
            while (found == null && page <= first.meta.pages) {
                found = state.api.invoices(page = page, limit = 40).data.firstOrNull { it.id == invoiceId }
                page++
            }
            found
        }.onSuccess { invoice = it }
            .onFailure { error = it.message ?: "تعذّر تحميل الفاتورة" }
        loading = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
        when {
            loading -> AccountantLoading()
            error != null -> AccountantError(error.orEmpty()) { reload++ }
            invoice == null -> AccountantEmpty("لا توجد فاتورة بهذا المعرّف ضمن السجل المتاح.")
            else -> {
                val data = invoice!!
                Text(data.invoiceNumber, color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                B2bCard(title = "بيانات الفاتورة") {
                    B2bFieldValue("الحالة", data.status)
                    B2bFieldValue("المشتري", data.buyer?.name.orEmpty())
                    B2bFieldValue("تاريخ الإنشاء", data.createdAt)
                    B2bFieldValue("الإجمالي الفرعي", "${data.subtotal} ${data.currency}")
                    B2bFieldValue("الإجمالي", "${data.totalAmount} ${data.currency}", emphasis = true)
                    data.rejectionReason?.takeIf(String::isNotBlank)?.let { B2bFieldValue("سبب الرفض", it) }
                }
                B2bCard(title = "بنود الفاتورة") {
                    if (data.items.isEmpty()) AccountantEmpty("لا تحتوي الفاتورة على بنود.")
                    data.items.forEach { line ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text(line.description, color = Pal.Text, fontWeight = FontWeight.SemiBold)
                            Text("${line.quantity} × ${line.unitPrice} · ${line.lineTotal} ${data.currency}", color = Pal.Muted, fontSize = 12.sp)
                            HorizontalDivider(color = Pal.Stroke)
                        }
                    }
                }
            }
        }
    }
}

/** سجل السندات، مع الانتقال للعرض التفصيلي عبر معرّف السند. */
@Composable
fun B2bAccountantReceiptListScreen(
    state: B2bState,
    onReceiptSelected: (String) -> Unit
) {
    var status by remember { mutableStateOf("") }
    var receipts by remember { mutableStateOf<List<B2bReceipt>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(status, reload, state.realtimeRefreshVersion) {
        loading = true
        error = null
        runCatching { state.api.receipts(status = status) }
            .onSuccess { receipts = it.data }
            .onFailure { error = it.message ?: "تعذّر تحميل السندات" }
        loading = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("سجل السندات", color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("" to "الكل", "SENT" to "مرسلة", "APPROVED" to "معتمدة", "REJECTED" to "مرفوضة", "PENDING" to "مسودة")
                .forEach { (value, label) ->
                    FilterChip(selected = status == value, onClick = { status = value }, label = { Text(label) })
                }
        }
        when {
            loading -> AccountantLoading()
            error != null -> AccountantError(error.orEmpty()) { reload++ }
            receipts.isEmpty() -> AccountantEmpty("لا توجد سندات لهذه الحالة.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(receipts, key = { it.id }) { receipt ->
                    B2bCard {
                        Column(Modifier.fillMaxWidth().clickable { onReceiptSelected(receipt.id) }.padding(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(receipt.receiptNumber, color = Pal.GoldSoft, fontWeight = FontWeight.Bold)
                                B2bStatus(receipt.status)
                            }
                            Text("${receipt.buyer?.name.orEmpty()} · ${receipt.amount} ${receipt.currency}", color = Pal.Text, fontSize = 13.sp)
                            Text("${receipt.paymentMethod} · ${receipt.createdAt}", color = Pal.Muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

/** تفاصيل السند عبر endpoint receipts/{id} الموجود فعلياً. */
@Composable
fun B2bAccountantReceiptDetailScreen(
    state: B2bState,
    receiptId: String,
    onBack: () -> Unit
) {
    var receipt by remember(receiptId) { mutableStateOf<B2bReceipt?>(null) }
    var loading by remember(receiptId) { mutableStateOf(true) }
    var error by remember(receiptId) { mutableStateOf<String?>(null) }
    var reload by remember(receiptId) { mutableIntStateOf(0) }

    LaunchedEffect(receiptId, reload, state.realtimeRefreshVersion) {
        loading = true
        error = null
        runCatching { state.api.receipt(receiptId).receipt }
            .onSuccess { receipt = it }
            .onFailure { error = it.message ?: "تعذّر تحميل السند" }
        loading = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
        when {
            loading -> AccountantLoading()
            error != null -> AccountantError(error.orEmpty()) { reload++ }
            receipt == null -> AccountantEmpty("لا تتوفر بيانات لهذا السند.")
            else -> {
                val data = receipt!!
                Text(data.receiptNumber, color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                B2bCard(title = "بيانات السند") {
                    B2bFieldValue("الحالة", data.status)
                    B2bFieldValue("المبلغ", "${data.amount} ${data.currency}", emphasis = true)
                    B2bFieldValue("المشتري", data.buyer?.name.orEmpty())
                    B2bFieldValue("المحصل", data.collector?.name.orEmpty())
                    B2bFieldValue("طريقة الدفع", data.paymentMethod)
                    B2bFieldValue("تاريخ الإنشاء", data.createdAt)
                    data.commissionRate?.let { B2bFieldValue("معدل العمولة", it) }
                    data.commissionAmount?.let { B2bFieldValue("قيمة العمولة", it) }
                }
                B2bCard(title = "توزيع المبلغ على الفواتير") {
                    if (data.allocations.isEmpty()) AccountantEmpty("لا توجد تخصيصات مسجلة لهذا السند.")
                    data.allocations.forEach { allocation ->
                        B2bFieldValue(allocation.invoice?.invoiceNumber ?: allocation.invoice?.id.orEmpty(), "${allocation.amount} ${data.currency}")
                    }
                }
            }
        }
    }
}

/** تقرير مالي إجمالي من endpoint التقارير الفعلي؛ لا يدعم اختيار فترة زمنية. */
@Composable
fun B2bAccountantFinancialReportScreen(state: B2bState) {
    var report by remember { mutableStateOf<B2bFinancialReport?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload, state.realtimeRefreshVersion) {
        loading = true
        error = null
        runCatching { state.api.financialReport() }
            .onSuccess { report = it }
            .onFailure { error = it.message ?: "تعذّر تحميل التقرير المالي" }
        loading = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("التقرير المالي", color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        when {
            loading -> AccountantLoading()
            error != null -> AccountantError(error.orEmpty()) { reload++ }
            report == null -> AccountantEmpty("لا تتوفر بيانات للتقرير المالي.")
            else -> {
                val data = report!!
                B2bCard(title = "ملخص الدفتر") {
                    B2bFieldValue("مدين", data.ledger.debit)
                    B2bFieldValue("دائن", data.ledger.credit)
                    B2bFieldValue("الرصيد", data.ledger.balance, emphasis = true)
                    B2bFieldValue("المبالغ المستحقة", data.outstanding)
                    B2bFieldValue("عدد المشترين", data.buyers.toString())
                }
                B2bCard(title = "الفواتير حسب الحالة") {
                    if (data.invoices.isEmpty()) AccountantEmpty("لا توجد مجاميع فواتير في التقرير.")
                    data.invoices.toSortedMap().forEach { (status, bucket) ->
                        B2bFieldValue(status, "${bucket.count} · ${bucket.total}")
                    }
                }
                B2bCard(title = "السندات حسب الحالة") {
                    if (data.receipts.isEmpty()) AccountantEmpty("لا توجد مجاميع سندات في التقرير.")
                    data.receipts.toSortedMap().forEach { (status, bucket) ->
                        B2bFieldValue(status, "${bucket.count} · ${bucket.total}")
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountantLoading() {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = Pal.Gold, strokeWidth = 2.dp)
        Text("جارٍ التحميل…", color = Pal.Muted, fontSize = 12.sp)
    }
}

@Composable
private fun AccountantError(message: String, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, color = Pal.Danger, fontSize = 13.sp)
        TextButton(onClick = onRetry) { Text("إعادة المحاولة", color = Pal.Gold) }
    }
}

@Composable
private fun AccountantEmpty(message: String) {
    Text(message, color = Pal.Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
}
