package com.dollar.marketplace.b2b

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dollar.marketplace.Pal
import kotlinx.coroutines.launch

/** شاشة بيانات مشتركة: المصدر دائماً طلب حي من واجهة B2bApi الممررة. */
@Composable
private fun AdminRecords(title: String, state: B2bState, refreshKey: Int = 0, emptyText: String = "لا توجد سجلات", load: suspend () -> List<String>) {
    var rows by remember(title) { mutableStateOf<List<String>?>(null) }
    var error by remember(title) { mutableStateOf<String?>(null) }
    var loading by remember(title) { mutableStateOf(true) }
    LaunchedEffect(refreshKey, state.realtimeRefreshVersion, title) {
        loading = true; error = null
        try { rows = load() } catch (e: Exception) { error = e.message ?: "تعذر تحميل البيانات" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (loading) CircularProgressIndicator(color = Pal.Gold)
        error?.let { Text("تعذر التحميل: $it", color = Pal.Danger) }
        if (!loading && error == null && rows.isNullOrEmpty()) Text(emptyText, color = Pal.Muted)
        rows.orEmpty().forEach { row ->
            B2bCard { Text(row, color = Pal.Text, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun AdminGap(title: String, missing: String) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        B2bCard(title = "غير متاح في الخادم الحالي") {
            Text("لا توجد واجهة API أو نموذج بيانات لهذه الوظيفة. لا يتم عرض بيانات تجريبية ولا حفظ تغييرات محلية على أنها حقيقية.", color = Pal.Text)
            Text("الفجوة: $missing", color = Pal.Muted, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
fun B2bAdminAuditLog(state: B2bState) = B2bOpsGap(state, "سجل التدقيق", "لا توجد نقطة نهاية لسجل التدقيق أو أحداثه.")

@Composable
fun B2bAdminNotifications(state: B2bState) = B2bOpsGap(state, "الإشعارات", "لا توجد نقطة نهاية لجلب الإشعارات أو تعليمها كمقروءة.")

@Composable
fun B2bAdminReports(state: B2bState) {
    AdminRecords("التقارير المالية", state) {
        val r = state.api.financialReport()
        buildList {
            add("عدد المشترين: ${r.buyers} · الذمم القائمة: ${r.outstanding}")
            add("دفتر الأستاذ — مدين: ${r.ledger.debit} · دائن: ${r.ledger.credit} · الرصيد: ${r.ledger.balance}")
            r.invoices.forEach { (status, bucket) -> add("الفواتير · $status: ${bucket.count} · ${bucket.total}") }
            r.receipts.forEach { (status, bucket) -> add("السندات · $status: ${bucket.count} · ${bucket.total}") }
        }
    }
}

@Composable
fun B2bAdminKpiDetail(state: B2bState, metric: String = "") {
    AdminRecords("تفاصيل المؤشرات${if (metric.isBlank()) "" else " · $metric"}", state) {
        val r = state.api.financialReport()
        listOf("عدد المشترين: ${r.buyers}", "الذمم القائمة: ${r.outstanding}", "المدين: ${r.ledger.debit}", "الدائن: ${r.ledger.credit}", "الرصيد: ${r.ledger.balance}")
    }
}

@Composable
fun B2bAdminInvoiceViewer(state: B2bState, invoiceId: String, onBack: () -> Unit = {}) {
    Column(Modifier.fillMaxSize()) {
        TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
        AdminRecords("عارض الفاتورة", state, emptyText = "لم يتم العثور على فواتير") {
        state.api.invoices(limit = 100).data.filter { invoiceId.isBlank() || it.id == invoiceId }.map { i ->
            "${i.invoiceNumber} · ${i.status} · ${i.buyer?.name ?: i.buyerId} · ${i.totalAmount} ${i.currency} · ${i.createdAt}" +
                i.items.joinToString(separator = "\n", prefix = "\n") { line -> "${line.description} × ${line.quantity} = ${line.lineTotal}" }
        }
        }
    }
}

@Composable
fun B2bAdminInvoiceCreator(state: B2bState, onInvoiceCreated: (String) -> Unit = {}) {
    var orders by remember { mutableStateOf<List<B2bOrder>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(state.realtimeRefreshVersion) {
        loading = true; error = null
        try { orders = state.api.orders(limit = 100).data } catch (e: Exception) { error = e.message ?: "تعذر تحميل الطلبات" } finally { loading = false }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("إنشاء فاتورة من طلبية", color = Pal.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (loading) CircularProgressIndicator(color = Pal.Gold)
        error?.let { Text("تعذر التحميل: $it", color = Pal.Danger) }
        if (!loading && error == null && orders.isEmpty()) Text("لا توجد طلبيات متاحة", color = Pal.Muted)
        orders.forEach { order ->
            B2bCard(title = "${order.orderNumber} · ${order.buyer?.name.orEmpty()}") {
                Text("${order.status} · ${order.totalAmount} ${order.currency}", color = Pal.Text)
                TextButton(enabled = creating == null, onClick = {
                    scope.launch {
                        creating = order.id; error = null
                        try { val result = state.api.createInvoice(order.id); onInvoiceCreated(result.invoice.id) }
                        catch (e: Exception) { error = e.message ?: "تعذر إنشاء الفاتورة" }
                        finally { creating = null }
                    }
                }) { Text(if (creating == order.id) "جارٍ الإنشاء…" else "إنشاء الفاتورة", color = Pal.Gold) }
            }
        }
    }
}

@Composable
fun B2bAdminBuyerLedger(state: B2bState, buyerId: String) {
    AdminRecords("دفتر المشتري", state) {
        val s = state.api.statement(buyerId)
        buildList {
            add("${s.buyer.name} · ${s.buyer.username}")
            add("الإجمالي — مدين: ${s.totals.debit} · دائن: ${s.totals.credit} · الرصيد الختامي: ${s.closingBalance}")
            s.outstanding.forEach { add("فاتورة ${it.invoiceNumber}: المتبقي ${it.remaining} ${it.currency} من ${it.total}") }
            s.statement.forEach { line -> add("${line.createdAt} · ${line.description ?: line.type} · ${line.amount} ${line.currency} · الرصيد ${line.runningBalance}") }
        }
    }
}

@Composable
fun B2bAdminReceiptViewer(state: B2bState, receiptId: String, onBack: () -> Unit = {}) {
    AdminRecords("عارض سند القبض", state, emptyText = "لم يتم العثور على السند") {
        val r = if (receiptId.isBlank()) state.api.receipts(limit = 100).data else listOf(state.api.receipt(receiptId).receipt)
        r.map { "${it.receiptNumber} · ${it.status} · ${it.buyer?.name.orEmpty()} · ${it.amount} ${it.currency} · ${it.paymentMethod} · ${it.createdAt}" +
            (it.commissionAmount?.let { c -> " · العمولة $c" } ?: "") }
    }
}

@Composable
fun B2bAdminCollections(state: B2bState) {
    AdminRecords("التحصيل والعمولات", state) {
        val receipts = state.api.receipts(limit = 100).data
        buildList { receipts.forEach { r -> add("${r.receiptNumber} · ${r.buyer?.name.orEmpty()} · ${r.amount} ${r.currency} · عمولة ${r.commissionAmount ?: "غير محددة"} · ${r.status}") } }
    }
}

@Composable
fun B2bAdminProductEditor(state: B2bState, productId: String, onSaved: () -> Unit = {}) {
    AdminRecords("محرر المنتج", state, emptyText = "المنتج غير موجود في قائمة المنتجات") {
        state.api.products(limit = 100).data.filter { productId.isBlank() || it.id == productId }.map {
            "${it.name} · SKU ${it.sku} · ${it.price} ${it.currency}/${it.unit} · التوفر ${it.availability} · أقل كمية ${it.minimumOrderQuantity}" +
                (it.description?.let { d -> "\n$d" } ?: "")
        }
    }
}

@Composable
fun B2bAdminStockMovements(state: B2bState) = B2bOpsGap(state, "حركات المخزون", "لا توجد واجهة API أو نماذج لحركات المخزون.")

@Composable
fun B2bAdminStockAlerts(state: B2bState) = B2bOpsGap(state, "تنبيهات المخزون", "لا توجد واجهة API أو نموذج لحدود المخزون والتنبيهات.")

@Composable
fun B2bAdminPermissions(state: B2bState) = B2bOpsGap(state, "المستخدمون والصلاحيات", "المتاح حالياً قراءة قائمة المستخدمين وإنشاء حساب بدور معروف؛ لا توجد واجهة لتعديل الصلاحيات أو مصفوفة الأذونات.")

@Composable
fun B2bAdminAgencySettings(state: B2bState) {
    AdminRecords("الوكالات", state, emptyText = "لا توجد وكالات") {
        state.api.agencies(limit = 100).data.map { "${it.name} · ${it.slug} · ${it.status}" + (it.description?.let { d -> " · $d" } ?: "") }
    }
}

@Composable
fun B2bAdminReceiptSettings(state: B2bState) = B2bOpsGap(state, "إعدادات السند", "لا توجد نقطة نهاية لإعدادات قوالب السند أو ترقيمه.")

@Composable
fun B2bAdminFinancialPolicies(state: B2bState) = B2bOpsGap(state, "السياسات المالية", "لا توجد واجهة API لقراءة السياسات المالية أو تعديلها.")

@Composable
fun B2bAdminApprovals(state: B2bState) = B2bOpsGap(state, "مركز الموافقات", "توجد إجراءات اعتماد/رفض لفاتورة أو سند معروف المعرّف، لكن لا توجد نقطة نهاية لقائمة الموافقات المعلقة. استخدم العارض المرتبط بسجل معروف.")

@Composable
fun B2bAdminArchive(state: B2bState) = B2bOpsGap(state, "الأرشيف والنسخ", "لا توجد واجهة API للبحث الأرشيفي أو النسخ الاحتياطي والاستعادة.")

@Composable
fun B2bAdminUsers(state: B2bState) {
    AdminRecords("المستخدمون", state, emptyText = "لا يوجد مستخدمون") {
        state.api.users(limit = 100).data.map { "${it.name} · ${it.username} · ${it.role} · ${it.status}" + (it.phone?.let { p -> " · $p" } ?: "") }
    }
}

@Composable
fun B2bAdminSystemSync(state: B2bState) = B2bOpsGap(state, "النظام والمزامنة", "المتاح تحديث حي عام عبر B2bState.realtime؛ لا توجد API لإدارة المزامنة أو عرض سجلها التشغيلي.")

@Composable
fun B2bAdminCategories(state: B2bState) = B2bOpsGap(state, "التصنيفات والوحدات", "لا توجد نقطة نهاية أو نماذج للتصنيفات والوحدات؛ لا يمكن تحريرها عبر المنتجات المتاحة.")

@Composable
fun B2bAdminOrderDetail(state: B2bState, orderId: String, onBack: () -> Unit = {}) {
    AdminRecords("تفاصيل الطلبية", state) {
        val o = state.api.order(orderId).order
        buildList {
            add("${o.orderNumber} · ${o.status} · ${o.buyer?.name.orEmpty()} · ${o.totalAmount} ${o.currency} · ${o.createdAt}")
            o.notes?.takeIf { it.isNotBlank() }?.let { add("ملاحظات: $it") }
            o.items.forEach { add("${it.productName} (${it.productSku}) · ${it.quantity} ${it.unit} × ${it.unitPrice} = ${it.lineTotal}") }
            o.invoices.forEach { add("فاتورة مرتبطة: ${it.invoiceNumber} · ${it.status}") }
        }
    }
}

@Composable
fun B2bAdminInvoiceActions(state: B2bState, invoiceId: String, onChanged: () -> Unit = {}) = B2bOpsGap(state, "إجراءات الفاتورة", "يمكن تنفيذ sendInvoice/approveInvoice/rejectInvoice عبر B2bApi عند ربط الإجراء؛ لا تعرض الشاشة عناصر تحكم قبل تحديد تدفق اعتماد فعلي.")

@Composable
fun B2bAdminReceiptActions(state: B2bState, receiptId: String, onChanged: () -> Unit = {}) = B2bOpsGap(state, "إجراءات السند", "يمكن تنفيذ sendReceipt/approveReceipt/rejectReceipt عبر B2bApi عند ربط الإجراء؛ لا توجد قائمة موافقات أو سياسة تحدد الحالات المسموحة.")
