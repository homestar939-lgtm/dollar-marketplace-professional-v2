package com.dollar.marketplace.b2b

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.dollar.marketplace.DollarTokens
import com.dollar.marketplace.formatMoneyString

/**
 * لوحة المشتري: بحث حقيقي في الكتالوج، إضافة سريعة للسلة، متابعة الطلبات
 * وكشف الحساب، مع قائمة إجراءات عائمة وتبديل مقطعي نظيف.
 */
@Composable
fun B2bBuyerScreen(state: B2bState) {
    var query by remember { mutableStateOf("") }
    var products by remember { mutableStateOf<List<B2bProduct>>(emptyList()) }
    var orders by remember { mutableStateOf<List<B2bOrder>>(emptyList()) }
    var statement by remember { mutableStateOf<B2bStatement?>(null) }
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var activeTab by remember { mutableStateOf("CATALOG") }
    var selectedProduct by remember { mutableStateOf<B2bProduct?>(null) }
    var showCart by remember { mutableStateOf(false) }
    var expandedScreen by remember { mutableStateOf<String?>(null) }
    var trackedOrderId by remember { mutableStateOf<String?>(null) }
    val semantics = DollarTokens.semantics
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(refresh, state.realtimeRefreshVersion) {
        loading = true
        errorMessage = null
        runCatching { state.api.products(q = query) }
            .onSuccess { products = it.data }
            .onFailure { errorMessage = it.message ?: "تعذر تحميل الكتالوج" }
        runCatching { state.api.orders() }.onSuccess { orders = it.data }
        runCatching { state.api.myStatement() }.onSuccess { statement = it }
        loading = false
    }

    trackedOrderId?.let { orderId ->
        B2bBuyerOrderTracking(state, orderId, onBack = { trackedOrderId = null })
        return
    }
    when (expandedScreen) {
        "CONFIRM" -> {
            B2bBuyerOrderConfirmation(state, onBack = { expandedScreen = null }) { order ->
                expandedScreen = null
                trackedOrderId = order.id
                refresh++
            }
            return
        }
        "ARCHIVE" -> {
            B2bBuyerArchive(state, onBack = { expandedScreen = null }, onOpenOrder = { trackedOrderId = it })
            return
        }
        "PROFILE" -> {
            B2bBuyerProfile(state, onBack = { expandedScreen = null })
            return
        }
        "AGENCIES" -> {
            B2bBuyerAgencies(state, onBack = { expandedScreen = null })
            return
        }
    }
    selectedProduct?.let { product ->
        B2bBuyerProductDetailScreen(
            product = product,
            onBack = { selectedProduct = null },
            onAddToCart = { quantity ->
                state.addToCart(product, quantity)
                selectedProduct = null
                infoMessage = "أُضيف ${product.name} ($quantity) إلى السلة"
            }
        )
        return
    }
    if (showCart) {
        B2bBuyerCartScreen(
            state = state,
            onBack = { showCart = false },
            onOrderCreated = { orderNumber ->
                showCart = false
                infoMessage = "تم إنشاء الطلب $orderNumber بنجاح"
                activeTab = "ORDERS"
                refresh += 1
            }
        )
        return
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
            EnterpriseReveal {
                EnterpriseHeroHeader(
                    eyebrow = "حساب المشتري المعتمد",
                    title = "مرحباً، ${state.user?.name?.ifBlank { state.user?.username ?: "" } ?: ""}",
                    subtitle = "أسعار جملة مباشرة من الوكالات وفواتير نظامية فورية.",
                    icon = Icons.Rounded.Storefront,
                    trailing = {
                        EnterpriseIconAction(
                            icon = Icons.Rounded.ShoppingCart,
                            contentDescription = "فتح السلة",
                            badgeCount = state.cart.size,
                            onClick = { showCart = true },
                            tint = Color(0xFFF5F2EC),
                            containerColor = Color.White.copy(alpha = 0.14f)
                        )
                    }
                )
            }

            if (loading && products.isEmpty() && orders.isEmpty()) {
                EnterpriseShimmerDashboard(cards = 3)
                return@Column
            }

            statement?.let { snapshot ->
                EnterpriseReveal(delayMillis = 40) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EnterpriseKpiTile(
                            label = "الرصيد المستحق",
                            value = formatMoneyString(snapshot.totals.balance),
                            icon = Icons.Rounded.AccountBalanceWallet,
                            tint = semantics.danger,
                            modifier = Modifier.weight(1f),
                            onClick = { activeTab = "STATEMENT" }
                        )
                        EnterpriseKpiTile(
                            label = "المدفوع المعتمد",
                            value = formatMoneyString(snapshot.totals.credit),
                            icon = Icons.Rounded.CheckCircle,
                            tint = semantics.success,
                            modifier = Modifier.weight(1f),
                            onClick = { activeTab = "STATEMENT" }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EnterpriseKpiTile(
                        label = "فواتير مفتوحة",
                        value = "${snapshot.outstanding.size}",
                        icon = Icons.Rounded.Receipt,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        onClick = { expandedScreen = "ARCHIVE" }
                    )
                    EnterpriseKpiTile(
                        label = "الطلبات النشطة",
                        value = "${orders.count { it.status !in listOf("DELIVERED", "CANCELLED") }}",
                        icon = Icons.Rounded.ShoppingBag,
                        tint = semantics.info,
                        modifier = Modifier.weight(1f),
                        onClick = { activeTab = "ORDERS" }
                    )
                }
            }

            infoMessage?.let { B2bMessage(it, isError = false) }
            errorMessage?.let { EnterpriseErrorBanner(it, onRetry = { refresh++ }) }

            EnterpriseSegmentedBar(
                tabs = listOf(
                    SegmentedTab("CATALOG", "الكتالوج", products.size.takeIf { it > 0 }),
                    SegmentedTab("ORDERS", "طلباتي", orders.size.takeIf { it > 0 }),
                    SegmentedTab("STATEMENT", "كشف الحساب")
                ),
                selectedKey = activeTab,
                onSelect = { activeTab = it }
            )

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                label = "buyerTabContent"
            ) { tab ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (tab) {
                        "CATALOG" -> {
                            EnterpriseSearchBar(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = "ابحث بالاسم أو SKU أو الوكالة…",
                                onSearch = { refresh++ }
                            )
                            if (state.cart.isNotEmpty()) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { showCart = true },
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.ShoppingCart,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "سلتك جاهزة (${state.cart.size} صنف)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                "اضغط للمراجعة وتأكيد الطلبية",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            )
                                        }
                                        Text(
                                            "فتح السلة",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            if (loading) {
                                EnterpriseShimmerCard(lines = 3, height = 110.dp)
                                EnterpriseShimmerCard(lines = 3, height = 110.dp)
                            } else if (products.isEmpty()) {
                                EnterpriseStatePanel(
                                    title = "لا توجد منتجات مطابقة",
                                    subtitle = if (query.isBlank()) "لم تُضف منتجات إلى الكتالوج بعد." else "جرّب البحث بكلمة مختلفة أو امسح التصفية.",
                                    icon = Icons.Rounded.Inventory2,
                                    actionLabel = "إعادة التحميل",
                                    onAction = { query = ""; refresh++ }
                                )
                            } else {
                                products.forEach { product ->
                                    BuyerProductCard(
                                        product = product,
                                        onOpenDetail = { selectedProduct = product },
                                        onQuickAdd = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            state.addToCart(product, product.minimumOrderQuantity.coerceAtLeast(1))
                                            infoMessage = "أُضيف ${product.name} إلى السلة"
                                        }
                                    )
                                }
                            }
                        }

                        "ORDERS" -> {
                            if (orders.isEmpty()) {
                                EnterpriseStatePanel(
                                    title = "لا توجد طلبات حتى الآن",
                                    subtitle = "ابدأ بتصفح الكتالوج وإضافة الأصناف المطلوبة لإنشاء أول طلب.",
                                    icon = Icons.Rounded.ShoppingBag,
                                    actionLabel = "تصفّح الكتالوج",
                                    onAction = { activeTab = "CATALOG" }
                                )
                            } else {
                                EnterpriseGroupedSection(
                                    title = "سجل الطلبات (${orders.size})",
                                    trailing = {
                                        TextButton(onClick = { expandedScreen = "ARCHIVE" }) {
                                            Text("الأرشيف الكامل", color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                ) {
                                    orders.forEachIndexed { idx, order ->
                                        val totalQty = order.items.sumOf { it.quantity }.coerceAtLeast(1)
                                        val preparedQty = order.items.sumOf { it.preparedQuantity }
                                        val progress = preparedQty.toFloat() / totalQty.toFloat()
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { trackedOrderId = order.id }
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    order.orderNumber,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                B2bStatus(order.status)
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    formatMoneyString(order.totalAmount, order.currency),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    "${order.items.size} صنف",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            EnterpriseProgressRow(
                                                label = "تقدّم التجهيز",
                                                valueText = "$preparedQty / ${order.items.sumOf { it.quantity }}",
                                                progress = progress,
                                                color = if (progress >= 1f) semantics.success else MaterialTheme.colorScheme.primary
                                            )
                                            order.shippedAt?.let {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.LocalShipping,
                                                        contentDescription = null,
                                                        tint = semantics.info,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        "شُحن عبر: ${order.courierName ?: order.courierPhone ?: "مندوب التوصيل"}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = semantics.info
                                                    )
                                                }
                                            }
                                        }
                                        if (idx < orders.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                color = semantics.hairline
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        "STATEMENT" -> {
                            val snapshot = statement
                            if (snapshot == null || snapshot.statement.isEmpty()) {
                                EnterpriseStatePanel(
                                    title = "لا توجد حركات مالية بعد",
                                    subtitle = "ستظهر الفواتير والسندات المعتمدة تلقائياً في كشف حسابك.",
                                    icon = Icons.AutoMirrored.Rounded.ReceiptLong
                                )
                            } else {
                                EnterpriseGroupedSection(
                                    title = "آخر الحركات المالية",
                                    trailing = {
                                        Text(
                                            "الرصيد: ${formatMoneyString(snapshot.closingBalance)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                ) {
                                    val recent = snapshot.statement.takeLast(20).reversed()
                                    recent.forEachIndexed { idx, line ->
                                        val isDebit = line.type == "DEBIT"
                                        val tone = if (isDebit) semantics.danger else semantics.success
                                        EnterpriseListRow(
                                            title = line.description ?: line.referenceType,
                                            subtitle = "الرصيد التراكمي: ${formatMoneyString(line.runningBalance, line.currency)}",
                                            icon = if (isDebit) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                            iconTint = tone,
                                            showDivider = idx < recent.lastIndex,
                                            trailing = {
                                                Text(
                                                    text = (if (isDebit) "−" else "+") + formatMoneyString(line.amount, line.currency),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = tone
                                                )
                                            }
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
            mainLabel = "السلة والاختصارات",
            mainIcon = Icons.Rounded.ShoppingCart,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            actions = listOf(
                FloatingFabAction(
                    label = "فتح السلة",
                    icon = Icons.Rounded.ShoppingCart,
                    badge = state.cart.size.takeIf { it > 0 }?.toString()
                ) { showCart = true },
                FloatingFabAction("الأرشيف والكشف", Icons.Rounded.History) { expandedScreen = "ARCHIVE" },
                FloatingFabAction("دليل الوكالات", Icons.Rounded.Business) { expandedScreen = "AGENCIES" },
                FloatingFabAction("الملف الشخصي", Icons.Rounded.Person) { expandedScreen = "PROFILE" },
                FloatingFabAction("تحديث البيانات", Icons.Rounded.Refresh) { refresh++ }
            )
        )
    }
}

@Composable
private fun BuyerProductCard(
    product: B2bProduct,
    onOpenDetail: () -> Unit,
    onQuickAdd: () -> Unit
) {
    val semantics = DollarTokens.semantics
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenDetail),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, semantics.hairline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!product.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = product.imageUrl,
                        contentDescription = product.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Inventory2,
                            contentDescription = product.name,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${product.agency?.name ?: "وكالة معتمدة"} • ${product.sku.ifBlank { "بدون رمز" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EnterpriseStatusPill(
                            label = "أقل طلب ${product.minimumOrderQuantity.coerceAtLeast(1)}",
                            color = MaterialTheme.colorScheme.primary
                        )
                        product.countryOfOrigin?.takeIf { it.isNotBlank() }?.let { origin ->
                            Text(
                                origin,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = semantics.hairline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        formatMoneyString(product.price, product.currency),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "لكل ${product.unit.ifBlank { "وحدة" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onOpenDetail) {
                        Text("التفاصيل", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onQuickAdd),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.AddShoppingCart, contentDescription = "إضافة سريعة", modifier = Modifier.size(16.dp))
                            Text("أضف", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
