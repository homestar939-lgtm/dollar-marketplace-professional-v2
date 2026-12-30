package com.dollar.marketplace.b2b

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dollar.marketplace.DollarTokens
import com.dollar.marketplace.formatMoneyString
import kotlinx.coroutines.launch

private data class ApprovalTarget(val kind: String, val id: String, val number: String, val amount: String)

/**
 * لوحة المحاسب: اعتماد/رفض الفواتير والسندات ومؤشرات الدفتر.
 * الاعتماد هو المدخل الوحيد للترحيل المالي — لذا يمرّ عبر حوار تأكيد صريح،
 * والرفض يتم عبر ورقة سفلية أنيقة تتضمن أسباباً شائعة سريعة.
 */
@Composable
fun B2bAccountantScreen(state: B2bState) {
    var invoices by remember { mutableStateOf<List<B2bInvoice>>(emptyList()) }
    var receipts by remember { mutableStateOf<List<B2bReceipt>>(emptyList()) }
    var report by remember { mutableStateOf<B2bFinancialReport?>(null) }
    var activeTab by remember { mutableStateOf("INVOICES") }
    var rejectTarget by remember { mutableStateOf<ApprovalTarget?>(null) }
    var approveTarget by remember { mutableStateOf<ApprovalTarget?>(null) }
    var reason by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableIntStateOf(0) }
    var expandedScreen by remember { mutableStateOf<String?>(null) }
    var selectedInvoiceId by remember { mutableStateOf<String?>(null) }
    var selectedReceiptId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val semantics = DollarTokens.semantics
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(refresh, state.realtimeRefreshVersion) {
        loading = true
        runCatching { state.api.invoices(status = "SENT") }
            .onSuccess { invoices = it.data }
            .onFailure {
                message = it.message ?: "تعذر تحميل الفواتير المعلّقة"
                isError = true
            }
        runCatching { state.api.receipts(status = "SENT") }.onSuccess { receipts = it.data }
        runCatching { state.api.financialReport() }.onSuccess { report = it }
        loading = false
    }

    when {
        selectedInvoiceId != null -> {
            B2bAccountantInvoiceDetailScreen(state, selectedInvoiceId!!, onBack = { selectedInvoiceId = null })
            return
        }
        selectedReceiptId != null -> {
            B2bAccountantReceiptDetailScreen(state, selectedReceiptId!!, onBack = { selectedReceiptId = null })
            return
        }
        expandedScreen == "INVOICES" -> {
            B2bAccountantInvoiceListScreen(state) { selectedInvoiceId = it }
            return
        }
        expandedScreen == "RECEIPTS" -> {
            B2bAccountantReceiptListScreen(state) { selectedReceiptId = it }
            return
        }
        expandedScreen == "REPORT" -> {
            B2bAccountantFinancialReportScreen(state)
            return
        }
    }

    fun act(block: suspend () -> Unit, success: String) {
        scope.launch {
            runCatching { block() }
                .onSuccess {
                    message = success
                    isError = false
                    refresh += 1
                }
                .onFailure {
                    message = it.message ?: "تعذر تنفيذ العملية"
                    isError = true
                }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            EnterpriseHeroHeader(
                eyebrow = "المراجعة والترحيل المالي",
                title = "لوحة المحاسب",
                subtitle = "اعتماد الفواتير والسندات يرحّل القيود مباشرة إلى الدفتر العام.",
                icon = Icons.Rounded.AccountBalance
            )

            if (loading && invoices.isEmpty() && receipts.isEmpty() && report == null) {
                EnterpriseShimmerDashboard(cards = 3)
                return@Column
            }

            B2bMessage(message, isError = isError)

            report?.let { snap ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EnterpriseKpiTile(
                        label = "إجمالي المدين",
                        value = formatMoneyString(snap.ledger.debit),
                        icon = Icons.Rounded.ArrowUpward,
                        tint = semantics.danger,
                        modifier = Modifier.weight(1f),
                        onClick = { expandedScreen = "REPORT" }
                    )
                    EnterpriseKpiTile(
                        label = "إجمالي الدائن",
                        value = formatMoneyString(snap.ledger.credit),
                        icon = Icons.Rounded.ArrowDownward,
                        tint = semantics.success,
                        modifier = Modifier.weight(1f),
                        onClick = { expandedScreen = "REPORT" }
                    )
                }
                EnterpriseKpiTile(
                    label = "صافي الرصيد المستحق",
                    value = formatMoneyString(snap.outstanding),
                    icon = Icons.Rounded.AccountBalanceWallet,
                    tint = MaterialTheme.colorScheme.primary,
                    caption = "${snap.buyers} مشترٍ",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { expandedScreen = "REPORT" }
                )
            }

            EnterpriseSegmentedBar(
                tabs = listOf(
                    SegmentedTab("INVOICES", "فواتير للمراجعة", invoices.size.takeIf { it > 0 }),
                    SegmentedTab("RECEIPTS", "سندات للمراجعة", receipts.size.takeIf { it > 0 })
                ),
                selectedKey = activeTab,
                onSelect = { activeTab = it }
            )

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                label = "accountantTab"
            ) { tab ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (tab) {
                        "INVOICES" -> {
                            if (invoices.isEmpty()) {
                                EnterpriseStatePanel(
                                    title = "كل الفواتير مراجعة",
                                    subtitle = "لا توجد فواتير مرسلة بانتظار الاعتماد حالياً.",
                                    icon = Icons.Rounded.CheckCircle,
                                    tint = semantics.success,
                                    actionLabel = "فتح سجل الفواتير",
                                    onAction = { expandedScreen = "INVOICES" }
                                )
                            } else {
                                invoices.forEach { invoice ->
                                    AccountantReviewCard(
                                        number = invoice.invoiceNumber,
                                        subtitle = invoice.buyer?.name ?: "مشتري",
                                        amount = formatMoneyString(invoice.totalAmount, invoice.currency),
                                        status = invoice.status,
                                        onInspect = { selectedInvoiceId = invoice.id },
                                        onApprove = {
                                            approveTarget = ApprovalTarget(
                                                "invoice",
                                                invoice.id,
                                                invoice.invoiceNumber,
                                                formatMoneyString(invoice.totalAmount, invoice.currency)
                                            )
                                        },
                                        onReject = {
                                            rejectTarget = ApprovalTarget(
                                                "invoice",
                                                invoice.id,
                                                invoice.invoiceNumber,
                                                formatMoneyString(invoice.totalAmount, invoice.currency)
                                            )
                                            reason = ""
                                        }
                                    )
                                }
                            }
                        }

                        "RECEIPTS" -> {
                            if (receipts.isEmpty()) {
                                EnterpriseStatePanel(
                                    title = "كل السندات مراجعة",
                                    subtitle = "لا توجد سندات قبض بانتظار الاعتماد حالياً.",
                                    icon = Icons.Rounded.CheckCircle,
                                    tint = semantics.success,
                                    actionLabel = "فتح سجل السندات",
                                    onAction = { expandedScreen = "RECEIPTS" }
                                )
                            } else {
                                receipts.forEach { receipt ->
                                    AccountantReviewCard(
                                        number = receipt.receiptNumber,
                                        subtitle = "${receipt.buyer?.name ?: "—"} • المحصل: ${receipt.collector?.name ?: "—"}",
                                        amount = formatMoneyString(receipt.amount, receipt.currency),
                                        status = receipt.status,
                                        onInspect = { selectedReceiptId = receipt.id },
                                        onApprove = {
                                            approveTarget = ApprovalTarget(
                                                "receipt",
                                                receipt.id,
                                                receipt.receiptNumber,
                                                formatMoneyString(receipt.amount, receipt.currency)
                                            )
                                        },
                                        onReject = {
                                            rejectTarget = ApprovalTarget(
                                                "receipt",
                                                receipt.id,
                                                receipt.receiptNumber,
                                                formatMoneyString(receipt.amount, receipt.currency)
                                            )
                                            reason = ""
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        EnterpriseFloatingActionMenu(
            mainLabel = "السجلات المالية",
            mainIcon = Icons.Rounded.Assessment,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            actions = listOf(
                FloatingFabAction("التقرير المالي", Icons.Rounded.Assessment) { expandedScreen = "REPORT" },
                FloatingFabAction("سجل الفواتير", Icons.AutoMirrored.Rounded.ReceiptLong) { expandedScreen = "INVOICES" },
                FloatingFabAction("سجل السندات", Icons.Rounded.Receipt) { expandedScreen = "RECEIPTS" },
                FloatingFabAction("تحديث المعلّقات", Icons.Rounded.Refresh) { refresh++ }
            )
        )
    }

    // تأكيد الاعتماد (عملية مالية غير قابلة للتراجع)
    approveTarget?.let { target ->
        val kindLabel = if (target.kind == "invoice") "الفاتورة" else "سند القبض"
        KitDialogConfirm(
            show = true,
            title = "اعتماد $kindLabel ${target.number}",
            message = "سيتم ترحيل مبلغ ${target.amount} إلى الدفتر المالي بشكل نهائي لا يمكن التراجع عنه. هل تود المتابعة؟",
            confirmText = "اعتماد نهائي",
            danger = false,
            onConfirm = {
                approveTarget = null
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (target.kind == "invoice") {
                    act({ state.api.approveInvoice(target.id) }, "اعتُمدت الفاتورة ${target.number} ورُحّلت للدفتر")
                } else {
                    act({ state.api.approveReceipt(target.id) }, "اعتُمد السند ${target.number} ورُحّل للدفتر")
                }
            },
            onDismiss = { approveTarget = null }
        )
    }

    // ورقة سفلية مصقولة للرفض مع أسباب سريعة
    val rTarget = rejectTarget
    EnterpriseBottomSheet(
        visible = rTarget != null,
        title = "رفض وإعادة للتصحيح",
        subtitle = rTarget?.let { "${it.number} • ${it.amount}" },
        onDismiss = { rejectTarget = null }
    ) {
        val quickReasons = listOf(
            "عدم تطابق المبلغ",
            "بيانات ناقصة",
            "خطأ في الأصناف أو الكميات",
            "مستند مكرر"
        )
        EnterpriseFilterStrip(
            options = quickReasons.map { it to it },
            selectedKey = reason,
            onSelect = { reason = it }
        )
        OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("سبب الرفض (3 أحرف على الأقل)") },
            singleLine = false,
            minLines = 2,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = semantics.danger,
                unfocusedBorderColor = semantics.hairline,
                focusedLabelColor = semantics.danger,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            )
        )
        Spacer(Modifier.height(4.dp))
        B2bPrimaryButton(
            text = "تأكيد الرفض وإعادة المستند",
            enabled = reason.trim().length >= 3
        ) {
            if (rTarget != null) {
                val cleanReason = reason.trim()
                rejectTarget = null
                reason = ""
                act({
                    if (rTarget.kind == "invoice") state.api.rejectInvoice(rTarget.id, cleanReason)
                    else state.api.rejectReceipt(rTarget.id, cleanReason)
                }, "تم رفض ${rTarget.number} وإعادته للتصحيح")
            }
        }
    }
}

@Composable
private fun AccountantReviewCard(
    number: String,
    subtitle: String,
    amount: String,
    status: String,
    onInspect: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val semantics = DollarTokens.semantics
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onInspect),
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        number,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                B2bStatus(status)
            }

            Text(
                amount,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary
            )

            HorizontalDivider(color = semantics.hairline.copy(alpha = 0.65f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onApprove),
                    shape = RoundedCornerShape(14.dp),
                    color = semantics.success.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, semantics.success.copy(alpha = 0.30f))
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "اعتماد", tint = semantics.success, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("اعتماد", color = semantics.success, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onReject),
                    shape = RoundedCornerShape(14.dp),
                    color = semantics.danger.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, semantics.danger.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "رفض", tint = semantics.danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("رفض", color = semantics.danger, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
