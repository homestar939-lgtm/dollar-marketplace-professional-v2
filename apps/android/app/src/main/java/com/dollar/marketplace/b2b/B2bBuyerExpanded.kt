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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dollar.marketplace.Pal
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** تأكيد الطلب وإرساله باستخدام محتويات السلة الحالية وحساب الخادم. */
@Composable
fun B2bBuyerOrderConfirmation(
    state: B2bState,
    onBack: () -> Unit,
    onOrderCreated: (B2bOrder) -> Unit
) {
    var notes by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var empty by remember { mutableStateOf(state.cart.isEmpty()) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("تأكيد الطلبية", color = Pal.GoldSoft, fontSize = 20.sp)
        Spacer(Modifier.height(12.dp))
        error?.let { B2bMessage(it, isError = true) }
        if (empty) {
            B2bCard { Text("السلة فارغة؛ أضف منتجات قبل تأكيد الطلب.", color = Pal.Muted) }
            B2bGhostButton("رجوع", onClick = onBack)
        } else {
            B2bCard(title = "مراجعة البنود") {
                state.cart.forEach { line ->
                    B2bFieldValue("${line.product.name} · ${line.product.unit}", "${line.quantity} × ${line.product.price} ${line.product.currency}")
                    Text("الحد الأدنى للطلب: ${line.product.minimumOrderQuantity}", color = Pal.Muted, fontSize = 11.sp)
                }
                Text("تُحتسب القيمة النهائية من الخادم عند إنشاء الطلب.", color = Pal.Muted, fontSize = 12.sp)
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("ملاحظات الطلب (اختياري)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            Spacer(Modifier.height(12.dp))
            B2bPrimaryButton("إرسال الطلب", enabled = !loading && !state.busy && state.cart.isNotEmpty()) {
                loading = true
                error = null
                val body = state.cart.map { B2bOrderLineBody(it.product.id, it.quantity) }
                scope.launch {
                    runCatching { state.api.createOrder(body, notes.trim().takeIf { it.isNotBlank() }) }
                        .onSuccess { envelope ->
                            state.clearCart()
                            empty = true
                            onOrderCreated(envelope.order)
                        }
                        .onFailure { error = it.message ?: "تعذّر إنشاء الطلب" }
                    loading = false
                }
            }
            if (loading) CircularProgressIndicator(color = Pal.Gold, modifier = Modifier.padding(12.dp))
            B2bGhostButton("رجوع دون إرسال", enabled = !loading, onClick = onBack)
        }
    }
}

/** تفاصيل حالة طلب موجود، مع إعادة جلب دورية من واجهة الطلبات؛ لا يوفر النظام موقعاً جغرافياً. */
@Composable
fun B2bBuyerOrderTracking(
    state: B2bState,
    orderId: String,
    onBack: () -> Unit,
    refreshIntervalMillis: Long = 15_000L
) {
    var order by remember(orderId) { mutableStateOf<B2bOrder?>(null) }
    var loading by remember(orderId) { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember(orderId) { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(orderId, reload) {
        refreshing = true
        if (order == null) loading = true
        runCatching { state.api.order(orderId).order }
            .onSuccess { order = it; error = null }
            .onFailure { error = it.message ?: "تعذّر تحميل حالة الطلب" }
        loading = false
        refreshing = false
    }
    LaunchedEffect(orderId) {
        while (true) {
            delay(refreshIntervalMillis.coerceAtLeast(5_000L))
            reload++
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("تتبع الطلب", color = Pal.GoldSoft, fontSize = 20.sp)
        B2bGhostButton("رجوع", onClick = onBack)
        if (loading && order == null) CircularProgressIndicator(color = Pal.Gold)
        error?.let { B2bMessage(it, isError = true) }
        val current = order
        if (!loading && current == null && error == null) B2bCard { Text("تعذر العثور على الطلب.", color = Pal.Muted) }
        current?.let { item ->
            B2bCard(title = item.orderNumber.ifBlank { "الطلب" }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    B2bStatus(item.status)
                    if (refreshing) CircularProgressIndicator(color = Pal.Gold, modifier = Modifier.height(20.dp), strokeWidth = 2.dp)
                }
                B2bFieldValue("الحالة", statusLabel(item.status), emphasis = true)
                B2bFieldValue("تاريخ الإنشاء", item.createdAt)
                B2bFieldValue("الإجمالي", "${item.totalAmount} ${item.currency}")
                val prepared = item.items.sumOf { it.preparedQuantity }
                val requested = item.items.sumOf { it.quantity }
                B2bFieldValue("التحضير", "$prepared من $requested")
                item.shippedAt?.let { B2bFieldValue("تاريخ الشحن", it) }
                item.courierName?.let { B2bFieldValue("اسم المندوب", it) }
                item.courierPhone?.let { B2bFieldValue("هاتف المندوب", it) }
                Text("تُحدّث حالة الطلب من الخادم تلقائياً. لا تتوفر إحداثيات أو خريطة تتبع ضمن الواجهات الحالية.", color = Pal.Muted, fontSize = 12.sp)
                item.items.forEach { line ->
                    B2bFieldValue(line.productName, "${line.preparedQuantity}/${line.quantity} · ${line.lineTotal} ${line.currency}")
                }
            }
            B2bGhostButton("تحديث الآن", enabled = !refreshing, onClick = { reload++ })
        }
    }
}

/** أرشيف/كشف حساب المشتري من كشف الحساب الشخصي الذي يعيده الخادم. */
@Composable
fun B2bBuyerArchive(
    state: B2bState,
    onBack: () -> Unit,
    onOpenOrder: (String) -> Unit = {}
) {
    var statement by remember { mutableStateOf<B2bStatement?>(null) }
    var orders by remember { mutableStateOf<List<B2bOrder>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(false) }

    LaunchedEffect(retry) {
        loading = true
        error = null
        val failures = mutableListOf<String>()
        runCatching { state.api.myStatement() }.onSuccess { statement = it }.onFailure { failures += it.message ?: "فشل تحميل كشف الحساب" }
        runCatching { state.api.orders() }.onSuccess { orders = it.data }.onFailure { failures += it.message ?: "فشل تحميل الطلبات" }
        error = failures.takeIf { it.isNotEmpty() }?.joinToString(" · ")
        loading = false
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("الأرشيف وكشف الحساب", color = Pal.GoldSoft, fontSize = 20.sp)
        B2bGhostButton("رجوع", onClick = onBack)
        error?.let { B2bMessage(it, isError = true); B2bGhostButton("إعادة المحاولة", onClick = { retry = !retry }) }
        if (loading) CircularProgressIndicator(color = Pal.Gold)
        statement?.let { snapshot ->
            B2bCard(title = "ملخص الحساب") {
                B2bFieldValue("مدين", "${snapshot.totals.debit}")
                B2bFieldValue("دائن", "${snapshot.totals.credit}")
                B2bFieldValue("الرصيد الختامي", snapshot.closingBalance, emphasis = true)
                B2bFieldValue("الفواتير المفتوحة", snapshot.outstanding.size.toString())
            }
            B2bCard(title = "الفواتير المستحقة") {
                if (snapshot.outstanding.isEmpty()) Text("لا توجد مبالغ مستحقة مسجلة.", color = Pal.Muted)
                snapshot.outstanding.forEach { due ->
                    B2bFieldValue(due.invoiceNumber.ifBlank { due.invoiceId }, "متبقٍ ${due.remaining} ${due.currency}")
                    B2bFieldValue("الإجمالي / المخصص", "${due.total} / ${due.allocated}")
                }
            }
            B2bCard(title = "حركات كشف الحساب") {
                if (snapshot.statement.isEmpty()) Text("لا توجد حركات مالية في كشف الحساب.", color = Pal.Muted)
                snapshot.statement.asReversed().forEach { line ->
                    B2bFieldValue(line.description ?: line.referenceType, "${line.amount} ${line.currency}", emphasis = line.type == "CREDIT")
                    Text("${line.createdAt} · ${if (line.type == "DEBIT") "مدين" else if (line.type == "CREDIT") "دائن" else line.type} · الرصيد ${line.runningBalance}", color = Pal.Muted, fontSize = 11.sp)
                }
            }
        }
        B2bCard(title = "الطلبات السابقة") {
            if (!loading && orders.isEmpty()) Text("لا توجد طلبات محفوظة.", color = Pal.Muted)
            orders.forEach { item ->
                B2bFieldValue(item.orderNumber, "${item.totalAmount} ${item.currency}")
                B2bStatus(item.status)
                B2bGhostButton("عرض التتبع", onClick = { onOpenOrder(item.id) })
            }
        }
    }
}

/** بيانات المستخدم الحالي من واجهة المصادقة، دون حقول أو تعديل غير مدعوم. */
@Composable
fun B2bBuyerProfile(
    state: B2bState,
    onBack: () -> Unit,
    onLogout: () -> Unit = { state.logout() }
) {
    var user by remember { mutableStateOf<B2bUser?>(state.user) }
    var loading by remember { mutableStateOf(user == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(false) }

    LaunchedEffect(retry) {
        loading = true
        runCatching { state.api.me().user }
            .onSuccess { user = it; error = null }
            .onFailure { error = it.message ?: "تعذّر تحميل الملف الشخصي" }
        loading = false
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("الملف الشخصي", color = Pal.GoldSoft, fontSize = 20.sp)
        B2bGhostButton("رجوع", onClick = onBack)
        error?.let { B2bMessage(it, isError = true); B2bGhostButton("إعادة المحاولة", onClick = { retry = !retry }) }
        if (loading && user == null) CircularProgressIndicator(color = Pal.Gold)
        val current = user
        if (!loading && current == null && error == null) B2bCard { Text("لا تتوفر بيانات مستخدم للحساب الحالي.", color = Pal.Muted) }
        current?.let {
            B2bCard(title = it.name.ifBlank { "الحساب" }) {
                B2bFieldValue("اسم المستخدم", it.username)
                B2bFieldValue("الدور", it.role)
                B2bFieldValue("الحالة", statusLabel(it.status))
                it.phone?.let { phone -> B2bFieldValue("الهاتف", phone) }
                Text("لا تدعم الواجهات الحالية تعديل بيانات الملف الشخصي.", color = Pal.Muted, fontSize = 12.sp)
            }
            B2bPrimaryButton("تسجيل الخروج", onClick = onLogout)
        }
    }
}

/** قائمة الوكالات من نقطة النهاية الموجودة؛ قد يرفض الخادم الوصول حسب دور المستخدم. */
@Composable
fun B2bBuyerAgencies(
    state: B2bState,
    onBack: () -> Unit
) {
    var agencies by remember { mutableStateOf<List<B2bAgency>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(false) }

    LaunchedEffect(retry) {
        loading = true
        runCatching { state.api.agencies() }
            .onSuccess { agencies = it.data; error = null }
            .onFailure { error = it.message ?: "تعذّر تحميل الوكالات" }
        loading = false
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("الوكالات", color = Pal.GoldSoft, fontSize = 20.sp)
        B2bGhostButton("رجوع", onClick = onBack)
        error?.let { B2bMessage(it, isError = true); B2bGhostButton("إعادة المحاولة", onClick = { retry = !retry }) }
        if (loading) CircularProgressIndicator(color = Pal.Gold)
        if (!loading && agencies.isEmpty() && error == null) B2bCard { Text("لا توجد وكالات متاحة لهذا الحساب.", color = Pal.Muted) }
        agencies.forEach { agency ->
            B2bCard(title = agency.name.ifBlank { agency.slug }) {
                B2bFieldValue("المعرّف", agency.slug)
                B2bFieldValue("الحالة", statusLabel(agency.status))
                agency.description?.takeIf { it.isNotBlank() }?.let { Text(it, color = Pal.Muted, fontSize = 12.sp) }
            }
        }
    }
}
