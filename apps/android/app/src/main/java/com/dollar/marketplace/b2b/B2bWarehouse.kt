package com.dollar.marketplace.b2b

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

@Composable
fun B2bWarehouseScreen(state: B2bState) {
    var orders by remember { mutableStateOf<List<B2bOrder>>(emptyList()) }
    var selected by remember { mutableStateOf<B2bOrder?>(null) }
    var existingDraftInvoiceId by remember { mutableStateOf<String?>(null) }
    var stage by remember { mutableStateOf("LIST") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableIntStateOf(0) }
    var expandedScreen by remember { mutableStateOf<String?>(null) }
    var selectedInvoice by remember { mutableStateOf<B2bInvoice?>(null) }
    val semantics = DollarTokens.semantics
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(refresh, state.realtimeRefreshVersion) {
        loading = true
        runCatching { state.api.orders() }
            .onSuccess { page ->
                orders = page.data
                selected?.let { old -> selected = page.data.firstOrNull { it.id == old.id } ?: old }
            }
            .onFailure {
                message = it.message ?: "تعذر تحميل الطلبات"
                isError = true
            }
        loading = false
    }

    selectedInvoice?.let { invoice ->
        B2bWarehouseInvoiceViewerScreen(invoice) { selectedInvoice = null }
        return
    }
    when (expandedScreen) {
        "INVOICES" -> {
            B2bWarehouseInvoiceListScreen(state, onOpenInvoice = { selectedInvoice = it }) { expandedScreen = null }
            return
        }
        "PROFILE" -> {
            B2bWarehouseProfileScreen(state) { expandedScreen = null }
            return
        }
        "STATS" -> {
            B2bWarehouseStatsScreen(state) { expandedScreen = null }
            return
        }
    }
    val order = selected
    if (order != null) {
        when (stage) {
            "PREPARE" -> B2bWarehousePreparationScreen(state, order, onBack = { stage = "LIST" }) { prepared ->
                selected = prepared
                stage = "INVOICE"
                refresh++
            }
            "INVOICE" -> B2bWarehouseInvoiceCreatorScreen(
                state,
                order,
                existingInvoiceId = existingDraftInvoiceId,
                onBack = { stage = "LIST" }
            ) { invoice ->
                message = "أُرسلت الفاتورة ${invoice.invoiceNumber} للمراجعة"
                isError = false
                existingDraftInvoiceId = null
                stage = "DISPATCH"
                refresh++
            }
            "DISPATCH" -> B2bWarehouseDispatchScreen(state, order, onBack = { stage = "LIST" }) {
                message = "تم تسجيل إرسال ${order.orderNumber} في الخادم"
                isError = false
                selected = null
                stage = "LIST"
                refresh++
            }
            else -> stage = "LIST"
        }
        return
    }

    val pendingCount = orders.count { it.status in listOf("PENDING", "CONFIRMED", "PROCESSING") }
    val readyCount = orders.count { it.status in listOf("PREPARED", "INVOICED") }
    val filtered = remember(orders, statusFilter) {
        when (statusFilter) {
            "PENDING" -> orders.filter { it.status in listOf("PENDING", "CONFIRMED", "PROCESSING") }
            "PREPARED" -> orders.filter { it.status == "PREPARED" }
            "INVOICED" -> orders.filter { it.status == "INVOICED" }
            "SHIPPED" -> orders.filter { it.status in listOf("SHIPPED", "DELIVERED") }
            else -> orders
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
                eyebrow = "إدارة التجهيز والشحن",
                title = "عمليات المخزن",
                subtitle = "تابع طابور الطلبات، جهّز الكميات، وأصدر الفواتير والشحنات.",
                icon = Icons.Rounded.Warehouse
            )

            if (loading && orders.isEmpty()) {
                EnterpriseShimmerDashboard(cards = 3)
                return@Column
            }

            B2bMessage(message, isError = isError)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EnterpriseKpiTile(
                    label = "قيد التنفيذ",
                    value = "$pendingCount",
                    icon = Icons.Rounded.PendingActions,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    onClick = { statusFilter = "PENDING" }
                )
                EnterpriseKpiTile(
                    label = "مجهّز / مفوتر",
                    value = "$readyCount",
                    icon = Icons.Rounded.AssignmentTurnedIn,
                    tint = semantics.info,
                    modifier = Modifier.weight(1f),
                    onClick = { statusFilter = "INVOICED" }
                )
                EnterpriseKpiTile(
                    label = "إجمالي الطلبات",
                    value = "${orders.size}",
                    icon = Icons.Rounded.Inventory2,
                    tint = semantics.success,
                    modifier = Modifier.weight(1f),
                    onClick = { statusFilter = "ALL" }
                )
            }

            EnterpriseFilterStrip(
                options = listOf(
                    "ALL" to "الكل (${orders.size})",
                    "PENDING" to "انتظار ($pendingCount)",
                    "PREPARED" to "مجهّز",
                    "INVOICED" to "مفوتر",
                    "SHIPPED" to "مشحون"
                ),
                selectedKey = statusFilter,
                onSelect = { statusFilter = it }
            )

            if (filtered.isEmpty()) {
                EnterpriseStatePanel(
                    title = "لا توجد طلبات في هذا التصنيف",
                    subtitle = "غيّر التصفية أو حدّث القائمة لعرض أحدث طلبات المشترين.",
                    icon = Icons.Rounded.Inventory2,
                    actionLabel = "تحديث الطابور",
                    onAction = { statusFilter = "ALL"; refresh++ }
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filtered.forEach { item ->
                        val activeDraft = item.invoices.firstOrNull { it.status == "DRAFT" || it.status == "REJECTED" }
                        val nextStage = when {
                            activeDraft != null -> "INVOICE"
                            item.invoices.any { it.status in listOf("SENT", "APPROVED", "PARTIALLY_PAID", "PAID") } -> "DISPATCH"
                            item.items.any { it.preparedQuantity > 0 } -> "INVOICE"
                            else -> "PREPARE"
                        }
                        val actionLabel = when (nextStage) {
                            "INVOICE" -> if (activeDraft != null) "تعديل الفاتورة" else "إصدار فاتورة"
                            "DISPATCH" -> "تسجيل شحن"
                            else -> "بدء التجهيز"
                        }
                        val actionIcon = when (nextStage) {
                            "INVOICE" -> Icons.AutoMirrored.Rounded.ReceiptLong
                            "DISPATCH" -> Icons.Rounded.LocalShipping
                            else -> Icons.Rounded.Inventory2
                        }
                        val totalQty = item.items.sumOf { it.quantity }.coerceAtLeast(1)
                        val preparedQty = item.items.sumOf { it.preparedQuantity }
                        val progress = preparedQty.toFloat() / totalQty.toFloat()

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
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            item.orderNumber,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            "${item.buyer?.name ?: "مشتري"} • ${formatMoneyString(item.totalAmount, item.currency)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    B2bStatus(item.status)
                                }

                                EnterpriseProgressRow(
                                    label = "نسبة التجهيز (${item.items.size} صنف)",
                                    valueText = "$preparedQty / ${item.items.sumOf { it.quantity }}",
                                    progress = progress,
                                    color = if (progress >= 1f) semantics.success else MaterialTheme.colorScheme.primary
                                )

                                HorizontalDivider(color = semantics.hairline.copy(alpha = 0.6f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selected = item
                                                existingDraftInvoiceId = activeDraft?.id
                                                stage = nextStage
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(actionIcon, contentDescription = actionLabel, modifier = Modifier.size(16.dp))
                                            Text(actionLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        EnterpriseFloatingActionMenu(
            mainLabel = "أدوات المخزن",
            mainIcon = Icons.Rounded.Warehouse,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            actions = listOf(
                FloatingFabAction("سجل الفواتير", Icons.AutoMirrored.Rounded.ReceiptLong) { expandedScreen = "INVOICES" },
                FloatingFabAction("المؤشرات المتاحة", Icons.Rounded.Analytics) { expandedScreen = "STATS" },
                FloatingFabAction("الملف الشخصي", Icons.Rounded.Person) { expandedScreen = "PROFILE" },
                FloatingFabAction("تحديث الطابور", Icons.Rounded.Refresh) { refresh++ }
            )
        )
    }
}
