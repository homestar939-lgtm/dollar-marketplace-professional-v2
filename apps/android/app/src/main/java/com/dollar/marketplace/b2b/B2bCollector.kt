package com.dollar.marketplace.b2b

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dollar.marketplace.DollarTokens
import com.dollar.marketplace.formatMoneyString

@Composable
fun B2bCollectorScreen(state: B2bState) {
    var buyers by remember { mutableStateOf<List<B2bBuyerRow>>(emptyList()) }
    var receipts by remember { mutableStateOf<List<B2bReceipt>>(emptyList()) }
    var commission by remember { mutableStateOf<B2bCommission?>(null) }
    var buyerQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf("BUYERS") }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableIntStateOf(0) }
    var showCreateReceipt by remember { mutableStateOf(false) }
    var initialBuyerId by remember { mutableStateOf<String?>(null) }
    var showStats by remember { mutableStateOf(false) }
    var selectedReceiptId by remember { mutableStateOf<String?>(null) }
    var expandedScreen by remember { mutableStateOf<String?>(null) }
    var selectedBuyerId by remember { mutableStateOf<String?>(null) }
    val semantics = DollarTokens.semantics

    LaunchedEffect(refresh, state.realtimeRefreshVersion) {
        loading = true
        runCatching { state.api.buyers() }
            .onSuccess { buyers = it.data }
            .onFailure {
                message = it.message ?: "تعذر تحميل قائمة المشترين"
                isError = true
            }
        runCatching { state.api.receipts() }.onSuccess { receipts = it.data }
        runCatching { state.api.myCommission().commission }.onSuccess { commission = it }
        loading = false
    }

    selectedBuyerId?.let { buyerId ->
        B2bCollectorBuyerDetailScreen(
            state,
            buyerId,
            onBack = { selectedBuyerId = null },
            onCreateReceipt = {
                initialBuyerId = it
                showCreateReceipt = true
            }
        )
        return
    }
    when (expandedScreen) {
        "BUYERS" -> {
            B2bCollectorBuyerListScreen(
                state,
                onBuyerSelected = { selectedBuyerId = it },
                onCreateReceipt = { initialBuyerId = it; showCreateReceipt = true }
            )
            return
        }
        "RECEIPTS" -> {
            B2bCollectorReceiptListScreen(state, onReceiptSelected = { selectedReceiptId = it })
            return
        }
        "PROFILE" -> {
            B2bCollectorProfileScreen(state, onBack = { expandedScreen = null })
            return
        }
    }
    selectedReceiptId?.let { receiptId ->
        B2bCollectorReceiptViewerScreen(state, receiptId) { selectedReceiptId = null }
        return
    }
    if (showStats) {
        B2bCollectorStatsScreen(state) { showStats = false }
        return
    }
    if (showCreateReceipt) {
        B2bCollectorCreateReceiptScreen(
            state = state,
            buyers = buyers,
            initialBuyerId = initialBuyerId,
            onBack = { showCreateReceipt = false },
            onReceiptSent = { receipt ->
                showCreateReceipt = false
                initialBuyerId = null
                message = "أُرسل السند ${receipt.receiptNumber} إلى المحاسب للمراجعة"
                isError = false
                activeTab = "RECEIPTS"
                refresh += 1
            }
        )
        return
    }

    val filteredBuyers = remember(buyers, buyerQuery) {
        if (buyerQuery.isBlank()) buyers
        else buyers.filter {
            it.name.contains(buyerQuery, ignoreCase = true) ||
                it.username.contains(buyerQuery, ignoreCase = true)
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
                eyebrow = "التحصيل الميداني والعمولات",
                title = "لوحة المحصل",
                subtitle = "أنشئ سندات القبض، تابع المستحقات، وراقب عمولتك المعتمدة.",
                icon = Icons.Rounded.Payments,
                trailing = {
                    EnterpriseIconAction(
                        icon = Icons.Rounded.AddCard,
                        contentDescription = "إنشاء سند قبض",
                        onClick = { initialBuyerId = null; showCreateReceipt = true },
                        tint = Color(0xFFF5F2EC),
                        containerColor = Color.White.copy(alpha = 0.14f)
                    )
                }
            )

            if (loading && buyers.isEmpty() && receipts.isEmpty()) {
                EnterpriseShimmerDashboard(cards = 3)
                return@Column
            }

            B2bMessage(message, isError = isError)

            commission?.let { snap ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EnterpriseKpiTile(
                        label = "المحصَّل المعتمد",
                        value = formatMoneyString(snap.collected),
                        icon = Icons.Rounded.Verified,
                        tint = semantics.success,
                        modifier = Modifier.weight(1f)
                    )
                    EnterpriseKpiTile(
                        label = "عمولتي المستحقة",
                        value = formatMoneyString(snap.commission),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        tint = MaterialTheme.colorScheme.primary,
                        caption = if (snap.effectiveRate.isNotBlank() && snap.effectiveRate != "0") "${snap.effectiveRate}%" else null,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EnterpriseKpiTile(
                        label = "السندات المعتمدة",
                        value = "${snap.receipts}",
                        icon = Icons.Rounded.Receipt,
                        tint = semantics.info,
                        modifier = Modifier.weight(1f),
                        onClick = { activeTab = "RECEIPTS" }
                    )
                    EnterpriseKpiTile(
                        label = "إجمالي المشترين",
                        value = "${buyers.size}",
                        icon = Icons.Rounded.Group,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        onClick = { activeTab = "BUYERS" }
                    )
                }
            }

            B2bPrimaryButton(text = "إنشاء سند قبض جديد") {
                initialBuyerId = null
                showCreateReceipt = true
            }

            EnterpriseSegmentedBar(
                tabs = listOf(
                    SegmentedTab("BUYERS", "المشترون", buyers.size.takeIf { it > 0 }),
                    SegmentedTab("RECEIPTS", "سجل السندات", receipts.size.takeIf { it > 0 })
                ),
                selectedKey = activeTab,
                onSelect = { activeTab = it }
            )

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                label = "collectorTab"
            ) { tab ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (tab) {
                        "BUYERS" -> {
                            EnterpriseSearchBar(
                                value = buyerQuery,
                                onValueChange = { buyerQuery = it },
                                placeholder = "ابحث عن مشترٍ بالاسم أو المستخدم…"
                            )
                            if (filteredBuyers.isEmpty()) {
                                EnterpriseStatePanel(
                                    title = "لا يوجد مشترون مطابقون",
                                    subtitle = "تحقق من نص البحث أو حدّث القائمة.",
                                    icon = Icons.Rounded.Group
                                )
                            } else {
                                EnterpriseGroupedSection(
                                    title = "المشترون المتاحون للتحصيل (${filteredBuyers.size})",
                                    trailing = {
                                        TextButton(onClick = { expandedScreen = "BUYERS" }) {
                                            Text("عرض الكل", color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                ) {
                                    filteredBuyers.forEachIndexed { idx, buyer ->
                                        EnterpriseListRow(
                                            title = buyer.name,
                                            subtitle = "مستحق ${formatMoneyString(buyer.outstanding)} • ${buyer.openInvoices} فاتورة مفتوحة",
                                            icon = Icons.Rounded.Person,
                                            iconTint = semantics.info,
                                            showDivider = idx < filteredBuyers.lastIndex,
                                            showChevron = false,
                                            onClick = { selectedBuyerId = buyer.id },
                                            trailing = {
                                                Surface(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable {
                                                            initialBuyerId = buyer.id
                                                            showCreateReceipt = true
                                                        },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                ) {
                                                    Text(
                                                        "تحصيل",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                                    )
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        "RECEIPTS" -> {
                            if (receipts.isEmpty()) {
                                EnterpriseStatePanel(
                                    title = "لا توجد سندات مسجّلة",
                                    subtitle = "أنشئ أول سند قبض لإرساله إلى المحاسب للاعتماد.",
                                    icon = Icons.Rounded.Receipt,
                                    actionLabel = "إنشاء سند قبض",
                                    onAction = { initialBuyerId = null; showCreateReceipt = true }
                                )
                            } else {
                                EnterpriseGroupedSection(
                                    title = "أرشيف السندات (${receipts.size})",
                                    trailing = {
                                        TextButton(onClick = { expandedScreen = "RECEIPTS" }) {
                                            Text("الأرشيف الكامل", color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                ) {
                                    receipts.forEachIndexed { idx, receipt ->
                                        EnterpriseListRow(
                                            title = receipt.receiptNumber,
                                            subtitle = "${receipt.buyer?.name ?: "—"} • ${formatMoneyString(receipt.amount, receipt.currency)}",
                                            icon = Icons.Rounded.Receipt,
                                            iconTint = MaterialTheme.colorScheme.primary,
                                            showDivider = idx < receipts.lastIndex,
                                            onClick = { selectedReceiptId = receipt.id },
                                            trailing = { B2bStatus(receipt.status) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        EnterpriseFloatingActionMenu(
            mainLabel = "إجراءات التحصيل",
            mainIcon = Icons.Rounded.AddCard,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            actions = listOf(
                FloatingFabAction("إنشاء سند قبض", Icons.Rounded.AddCard) {
                    initialBuyerId = null
                    showCreateReceipt = true
                },
                FloatingFabAction("إحصاءات الفترات", Icons.Rounded.Analytics) { showStats = true },
                FloatingFabAction("قائمة المشترين", Icons.Rounded.Group) { expandedScreen = "BUYERS" },
                FloatingFabAction("الملف الشخصي", Icons.Rounded.Person) { expandedScreen = "PROFILE" },
                FloatingFabAction("تحديث البيانات", Icons.Rounded.Refresh) { refresh++ }
            )
        )
    }
}
