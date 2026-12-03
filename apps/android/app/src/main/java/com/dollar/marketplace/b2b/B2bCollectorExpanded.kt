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

/** قائمة المشترين كما يعيدها endpoint المحاسبة؛ تمرير معرّف المشتري للوالد عند الاختيار. */
@Composable
fun B2bCollectorBuyerListScreen(
    state: B2bState,
    onBuyerSelected: (String) -> Unit,
    onCreateReceipt: (String) -> Unit = {}
) {
    var buyers by remember { mutableStateOf<List<B2bBuyerRow>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload, state.realtimeRefreshVersion) {
        loading = true
        error = null
        runCatching { state.api.buyers() }
            .onSuccess { buyers = it.data }
            .onFailure { error = it.message ?: "تعذّر تحميل المشترين" }
        loading = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("المشترون", color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        when {
            loading -> CollectorLoading()
            error != null -> CollectorError(error.orEmpty()) { reload++ }
            buyers.isEmpty() -> CollectorEmpty("لا يوجد مشترون متاحون.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(buyers, key = { it.id }) { buyer ->
                    B2bCard {
                        Column {
                            Text(buyer.name, color = Pal.Text, fontWeight = FontWeight.Bold)
                            buyer.phone?.takeIf(String::isNotBlank)?.let { Text(it, color = Pal.Muted, fontSize = 12.sp) }
                            Text("المستحق ${buyer.outstanding} · فواتير مفتوحة ${buyer.openInvoices}", color = Pal.Muted, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onBuyerSelected(buyer.id) }) { Text("التفاصيل", color = Pal.Gold) }
                                TextButton(onClick = { onCreateReceipt(buyer.id) }) { Text("تحصيل", color = Pal.Gold) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** تفاصيل المشتري وبيان حسابه من API الحالي. */
@Composable
fun B2bCollectorBuyerDetailScreen(
    state: B2bState,
    buyerId: String,
    onBack: () -> Unit,
    onCreateReceipt: (String) -> Unit = {}
) {
    var statement by remember(buyerId) { mutableStateOf<B2bStatement?>(null) }
    var loading by remember(buyerId) { mutableStateOf(true) }
    var error by remember(buyerId) { mutableStateOf<String?>(null) }
    var reload by remember(buyerId) { mutableIntStateOf(0) }

    LaunchedEffect(buyerId, reload) {
        loading = true
        error = null
        runCatching { state.api.statement(buyerId) }
            .onSuccess { statement = it }
            .onFailure { error = it.message ?: "تعذّر تحميل بيان المشتري" }
        loading = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
        when {
            loading -> CollectorLoading()
            error != null -> CollectorError(error.orEmpty()) { reload++ }
            statement == null -> CollectorEmpty("لا تتوفر بيانات لهذا المشتري.")
            else -> {
                val data = statement!!
                Text(data.buyer.name, color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                data.buyer.phone?.let { Text(it, color = Pal.Muted, fontSize = 12.sp) }
                B2bPrimaryButton("إنشاء سند قبض") { onCreateReceipt(buyerId) }
                B2bCard(title = "ملخص الحساب") {
                    B2bFieldValue("المدين", data.totals.debit)
                    B2bFieldValue("الدائن", data.totals.credit)
                    B2bFieldValue("الرصيد الختامي", data.closingBalance, emphasis = true)
                }
                B2bCard(title = "الفواتير المستحقة") {
                    if (data.outstanding.isEmpty()) CollectorEmpty("لا توجد فواتير مستحقة.")
                    data.outstanding.forEach { invoice ->
                        B2bFieldValue(invoice.invoiceNumber, "${invoice.remaining} ${invoice.currency}")
                    }
                }
                B2bCard(title = "حركة الحساب") {
                    if (data.statement.isEmpty()) CollectorEmpty("لا توجد حركات مسجلة.")
                    data.statement.forEach { line ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text(line.description?.takeIf(String::isNotBlank) ?: line.referenceType, color = Pal.Text, fontSize = 13.sp)
                            Text("${line.amount} ${line.currency} · ${line.createdAt}", color = Pal.Muted, fontSize = 11.sp)
                            HorizontalDivider(color = Pal.Stroke)
                        }
                    }
                }
            }
        }
    }
}

/** سجل السندات مع تصفية الحالة التي يدعمها endpoint receipts الحالي. */
@Composable
fun B2bCollectorReceiptListScreen(
    state: B2bState,
    onReceiptSelected: (String) -> Unit,
    onOpenFilters: (() -> Unit)? = null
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("سجل السندات", color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (onOpenFilters != null) TextButton(onClick = onOpenFilters) { Text("الفلاتر", color = Pal.Gold) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("" to "الكل", "PENDING" to "مسودة", "SENT" to "مرسل", "APPROVED" to "معتمد", "REJECTED" to "مرفوض").forEach { (value, label) ->
                FilterChip(selected = status == value, onClick = { status = value }, label = { Text(label) })
            }
        }
        when {
            loading -> CollectorLoading()
            error != null -> CollectorError(error.orEmpty()) { reload++ }
            receipts.isEmpty() -> CollectorEmpty("لا توجد سندات لهذه الحالة.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(receipts, key = { it.id }) { receipt ->
                    B2bCard {
                        Column(Modifier.fillMaxWidth().clickable { onReceiptSelected(receipt.id) }) {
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

/** فلاتر توافقية: واجهة حالة السند فقط؛ تواريخ/مبالغ/بحث غير مدعومة من B2bApi.receipts. */
@Composable
fun B2bCollectorFiltersScreen(
    initialStatus: String = "",
    onApply: (String) -> Unit,
    onBack: () -> Unit
) {
    var selected by remember(initialStatus) { mutableStateOf(initialStatus) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
        Text("تصفية السندات", color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        listOf("" to "كل الحالات", "PENDING" to "مسودة", "SENT" to "مرسل", "APPROVED" to "معتمد", "REJECTED" to "مرفوض").forEach { (value, label) ->
            FilterChip(selected = selected == value, onClick = { selected = value }, label = { Text(label) })
        }
        B2bPrimaryButton("تطبيق") { onApply(selected) }
    }
}

/** ملف المتحصل من الجلسة ثم تحديث بيانات المستخدم من auth/me. */
@Composable
fun B2bCollectorProfileScreen(state: B2bState, onLogout: () -> Unit = { state.logout() }, onBack: () -> Unit = {}) {
    var profile by remember { mutableStateOf(state.user) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        loading = true
        error = null
        runCatching { state.api.me().user }
            .onSuccess { profile = it }
            .onFailure { error = it.message ?: "تعذّر تحميل الملف الشخصي" }
        loading = false
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
        Text("الملف الشخصي", color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        when {
            loading && profile == null -> CollectorLoading()
            error != null && profile == null -> CollectorError(error.orEmpty()) { reload++ }
            profile == null -> CollectorEmpty("لا تتوفر بيانات للملف الشخصي.")
            else -> {
                error?.let { CollectorError(it) { reload++ } }
                B2bCard(title = "بيانات الحساب") {
                    B2bFieldValue("الاسم", profile?.name.orEmpty())
                    B2bFieldValue("اسم المستخدم", profile?.username.orEmpty())
                    B2bFieldValue("الدور", profile?.role.orEmpty())
                    B2bFieldValue("الحالة", profile?.status.orEmpty())
                    profile?.phone?.let { B2bFieldValue("الهاتف", it) }
                    profile?.commissionRate?.let { B2bFieldValue("معدل العمولة", it) }
                }
                B2bPrimaryButton("تسجيل الخروج", onClick = onLogout)
            }
        }
    }
}

@Composable
private fun CollectorLoading() {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = Pal.Gold, strokeWidth = 2.dp)
        Text("جارٍ التحميل…", color = Pal.Muted, fontSize = 12.sp)
    }
}

@Composable
private fun CollectorError(message: String, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, color = Pal.Danger, fontSize = 13.sp)
        TextButton(onClick = onRetry) { Text("إعادة المحاولة", color = Pal.Gold) }
    }
}

@Composable
private fun CollectorEmpty(message: String) {
    Text(message, color = Pal.Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
}
