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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dollar.marketplace.Pal

/** قائمة الفواتير التي يعيدها الخادم؛ اختيار عنصر يتركه للوالد للتنقل إلى العارض. */
@Composable
fun B2bWarehouseInvoiceListScreen(
    state: B2bState,
    onOpenInvoice: (B2bInvoice) -> Unit,
    onBack: () -> Unit = {}
) {
    var rows by remember { mutableStateOf<List<B2bInvoice>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(reload, state.realtimeRefreshVersion) {
        loading = true
        error = null
        runCatching { state.api.invoices() }
            .onSuccess { rows = it.data }
            .onFailure { error = it.message ?: "تعذر تحميل الفواتير" }
        loading = false
    }
    B2bExpandedPage("الفواتير", onBack) {
        when {
            loading -> B2bExpandedLoading()
            error != null -> B2bExpandedError(error!!, onRetry = { reload++ })
            rows.isEmpty() -> B2bExpandedEmpty("لا توجد فواتير في الخادم.")
            else -> rows.forEach { invoice ->
                B2bCard(title = invoice.invoiceNumber.ifBlank { "فاتورة" }) {
                    B2bFieldValue("المشتري", invoice.buyer?.name ?: invoice.buyerId)
                    B2bFieldValue("الحالة", statusLabel(invoice.status))
                    B2bFieldValue("الإجمالي", "${invoice.totalAmount} ${invoice.currency}", true)
                    TextButton(onClick = { onOpenInvoice(invoice) }) { Text("عرض التفاصيل", color = Pal.Gold) }
                }
            }
        }
    }
}

/** عرض تفاصيل فاتورة فعلية مُمررة من القائمة؛ لا ينشئ أو يغيّر الفاتورة. */
@Composable
fun B2bWarehouseInvoiceViewerScreen(invoice: B2bInvoice, onBack: () -> Unit = {}) {
    B2bExpandedPage("تفاصيل الفاتورة", onBack) {
        B2bCard(title = invoice.invoiceNumber.ifBlank { "فاتورة" }) {
            B2bFieldValue("الحالة", statusLabel(invoice.status))
            B2bFieldValue("المشتري", invoice.buyer?.name ?: invoice.buyerId)
            B2bFieldValue("تاريخ الإنشاء", invoice.createdAt)
            B2bFieldValue("المجموع", "${invoice.subtotal} ${invoice.currency}")
            B2bFieldValue("الإجمالي", "${invoice.totalAmount} ${invoice.currency}", true)
            invoice.rejectionReason?.takeIf { it.isNotBlank() }?.let { B2bFieldValue("سبب الرفض", it) }
        }
        if (invoice.items.isEmpty()) B2bExpandedEmpty("لا توجد بنود مسجلة لهذه الفاتورة.")
        else invoice.items.forEach { line ->
            B2bCard(title = line.description.ifBlank { "بند الفاتورة" }) {
                B2bFieldValue("الكمية", line.quantity.toString())
                B2bFieldValue("سعر الوحدة", line.unitPrice)
                B2bFieldValue("الإجمالي", line.lineTotal, true)
            }
        }
    }
}

/** تفاصيل الطلب تُحمّل من endpoint التفصيلي حسب المعرّف. */
@Composable
fun B2bWarehouseOrderDetailScreen(state: B2bState, orderId: String, onBack: () -> Unit = {}) {
    var order by remember(orderId) { mutableStateOf<B2bOrder?>(null) }
    var loading by remember(orderId) { mutableStateOf(true) }
    var error by remember(orderId) { mutableStateOf<String?>(null) }
    var reload by remember(orderId) { mutableStateOf(0) }
    LaunchedEffect(orderId, reload, state.realtimeRefreshVersion) {
        loading = true
        error = null
        runCatching { state.api.order(orderId).order }
            .onSuccess { order = it }
            .onFailure { error = it.message ?: "تعذر تحميل تفاصيل الطلب" }
        loading = false
    }
    B2bExpandedPage("تفاصيل الطلب", onBack) {
        when {
            loading -> B2bExpandedLoading()
            error != null -> B2bExpandedError(error!!, onRetry = { reload++ })
            order == null -> B2bExpandedEmpty("لم يعثر الخادم على الطلب.")
            else -> {
                val item = order!!
                B2bCard(title = item.orderNumber.ifBlank { item.id }) {
                    B2bFieldValue("الحالة", statusLabel(item.status))
                    B2bFieldValue("المشتري", item.buyer?.name ?: "غير متاح")
                    B2bFieldValue("تاريخ الإنشاء", item.createdAt)
                    B2bFieldValue("الإجمالي", "${item.totalAmount} ${item.currency}", true)
                    item.notes?.takeIf { it.isNotBlank() }?.let { B2bFieldValue("ملاحظات", it) }
                }
                if (item.items.isEmpty()) B2bExpandedEmpty("لا توجد بنود في الطلب.")
                else item.items.forEach { line ->
                    B2bCard(title = line.productName.ifBlank { line.productSku }) {
                        B2bFieldValue("الكمية المطلوبة", "${line.quantity} ${line.unit}")
                        B2bFieldValue("الكمية المحضّرة", line.preparedQuantity.toString())
                        B2bFieldValue("سعر الوحدة", "${line.unitPrice} ${line.currency}")
                        B2bFieldValue("الإجمالي", line.lineTotal, true)
                    }
                }
            }
        }
    }
}

/** الملف الشخصي من جلسة B2bState مع تحديث بيانات المستخدم من /auth/me. */
@Composable
fun B2bWarehouseProfileScreen(state: B2bState, onBack: () -> Unit = {}) {
    var user by remember { mutableStateOf(state.user) }
    var loading by remember { mutableStateOf(user == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(reload) {
        loading = true
        error = null
        runCatching { state.api.me().user }
            .onSuccess { user = it }
            .onFailure { error = it.message ?: "تعذر تحميل الملف الشخصي" }
        loading = false
    }
    B2bExpandedPage("الملف الشخصي", onBack) {
        when {
            loading -> B2bExpandedLoading()
            error != null && user == null -> B2bExpandedError(error!!, onRetry = { reload++ })
            user == null -> B2bExpandedEmpty("لا تتوفر بيانات مستخدم لهذه الجلسة.")
            else -> {
                error?.let { B2bExpandedError(it, onRetry = { reload++ }) }
                val profile = user!!
                B2bCard(title = profile.name.ifBlank { "حساب المستخدم" }) {
                    B2bFieldValue("اسم المستخدم", profile.username)
                    B2bFieldValue("الدور", profile.role)
                    B2bFieldValue("الحالة", statusLabel(profile.status))
                    profile.phone?.let { B2bFieldValue("الهاتف", it) }
                }
            }
        }
    }
}

/** مؤشرات التقرير المالي المتاحة حالياً؛ لا تدّعي قياس إنتاجية المخزن. */
@Composable
fun B2bWarehouseStatsScreen(state: B2bState, onBack: () -> Unit = {}) {
    var report by remember { mutableStateOf<B2bFinancialReport?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(reload, state.realtimeRefreshVersion) {
        loading = true
        error = null
        runCatching { state.api.financialReport() }
            .onSuccess { report = it }
            .onFailure { error = it.message ?: "تعذر تحميل التقرير المالي" }
        loading = false
    }
    B2bExpandedPage("ملخص العمل المتاح", onBack) {
        when {
            loading -> B2bExpandedLoading()
            error != null -> B2bExpandedError(error!!, onRetry = { reload++ })
            report == null -> B2bExpandedEmpty("لا توجد بيانات تقرير من الخادم.")
            else -> {
                val data = report!!
                B2bCard(title = "المؤشرات المالية") {
                    B2bFieldValue("عدد المشترين", data.buyers.toString())
                    B2bFieldValue("الذمم القائمة", data.outstanding, true)
                    B2bFieldValue("مدين", data.ledger.debit)
                    B2bFieldValue("دائن", data.ledger.credit)
                    B2bFieldValue("الرصيد", data.ledger.balance, true)
                }
                if (data.invoices.isEmpty() && data.receipts.isEmpty()) {
                    B2bExpandedEmpty("لا تتوفر تفاصيل حالات الفواتير أو السندات.")
                } else {
                    data.invoices.forEach { (status, bucket) ->
                        B2bCard(title = "الفواتير · ${statusLabel(status)}") {
                            B2bFieldValue("العدد", bucket.count.toString())
                            B2bFieldValue("الإجمالي", bucket.total, true)
                        }
                    }
                    data.receipts.forEach { (status, bucket) ->
                        B2bCard(title = "السندات · ${statusLabel(status)}") {
                            B2bFieldValue("العدد", bucket.count.toString())
                            B2bFieldValue("الإجمالي", bucket.total, true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun B2bExpandedPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
        }
        Spacer(Modifier.height(2.dp))
        content()
    }
}

@Composable
private fun B2bExpandedLoading() {
    Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
        CircularProgressIndicator(color = Pal.Gold, strokeWidth = 2.dp)
    }
}

@Composable
private fun B2bExpandedError(message: String, onRetry: () -> Unit) {
    B2bCard(title = "تعذر تحميل البيانات") {
        Text(message, color = Pal.Danger, fontSize = 13.sp)
        TextButton(onClick = onRetry) { Text("إعادة المحاولة", color = Pal.Gold) }
    }
}

@Composable
private fun B2bExpandedEmpty(message: String) {
    B2bCard { Text(message, color = Pal.Muted, fontSize = 13.sp) }
}
