package com.dollar.marketplace.b2b

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.dollar.marketplace.DollarTokens
import kotlinx.coroutines.launch

/**
 * لوحة المدير: قيادة شاملة للمستخدمين والوكالات والعمليات،
 * مع تبويبات مقطعية، قوائم غائرة مصنّفة بدل صفوف الأزرار المزدحمة،
 * وقائمة منسدلة عائمة لاختيار الأدوار بأسماء عربية واضحة.
 */
@Composable
fun B2bAdminScreen(state: B2bState) {
    var users by remember { mutableStateOf<List<B2bUser>>(emptyList()) }
    var agencies by remember { mutableStateOf<List<B2bAgency>>(emptyList()) }
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var selectedRole by remember { mutableStateOf("WAREHOUSE") }
    var agencyName by remember { mutableStateOf("") }
    var agencySlug by remember { mutableStateOf("") }
    var directoryQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf("MODULES") }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableIntStateOf(0) }
    var expandedScreen by remember { mutableStateOf<String?>(null) }
    var selectedInvoiceId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val semantics = DollarTokens.semantics

    val roleOptions = remember {
        listOf(
            FloatingMenuOption("ADMIN", "مدير النظام", "صلاحيات إدارة كاملة", Icons.Rounded.AdminPanelSettings),
            FloatingMenuOption("WAREHOUSE", "أمين المخزن", "التجهيز والفوترة والشحن", Icons.Rounded.Warehouse),
            FloatingMenuOption("COLLECTOR", "المحصل الميداني", "سندات القبض والعمولات", Icons.Rounded.Payments),
            FloatingMenuOption("ACCOUNTANT", "المحاسب", "المراجعة والاعتماد المالي", Icons.Rounded.AccountBalance),
            FloatingMenuOption("BUYER", "مشتري", "تصفح الكتالوج وإنشاء الطلبات", Icons.Rounded.Storefront)
        )
    }

    LaunchedEffect(refresh, state.realtimeRefreshVersion) {
        loading = true
        runCatching { state.api.users() }
            .onSuccess { users = it.data }
            .onFailure {
                message = it.message ?: "تعذر تحميل قائمة المستخدمين"
                isError = true
            }
        runCatching { state.api.agencies() }.onSuccess { agencies = it.data }
        loading = false
    }

    if (selectedInvoiceId != null) {
        B2bAdminInvoiceViewer(state, selectedInvoiceId.orEmpty()) { selectedInvoiceId = null }
        return
    }
    expandedScreen?.let { screen ->
        B2bAdminExpandedRoute(
            state,
            screen,
            onBack = { expandedScreen = null },
            onInvoiceCreated = { selectedInvoiceId = it }
        )
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        EnterpriseHeroHeader(
            eyebrow = "مركز القيادة التنفيذية",
            title = "إدارة دولار ماركت",
            subtitle = "تحكم كامل في الحسابات، الوكالات، التدقيق، والسياسات المالية.",
            icon = Icons.Rounded.AdminPanelSettings
        )

        if (loading && users.isEmpty() && agencies.isEmpty()) {
            EnterpriseShimmerDashboard(cards = 4)
            return@Column
        }

        B2bMessage(message, isError = isError)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EnterpriseKpiTile(
                label = "المستخدمون",
                value = "${users.size}",
                icon = Icons.Rounded.Group,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
                onClick = { activeTab = "DIRECTORY" }
            )
            EnterpriseKpiTile(
                label = "الوكالات",
                value = "${agencies.size}",
                icon = Icons.Rounded.Business,
                tint = semantics.info,
                modifier = Modifier.weight(1f),
                onClick = { activeTab = "DIRECTORY" }
            )
            EnterpriseKpiTile(
                label = "حسابات نشطة",
                value = "${users.count { it.status == "ACTIVE" }}",
                icon = Icons.Rounded.VerifiedUser,
                tint = semantics.success,
                modifier = Modifier.weight(1f),
                onClick = { activeTab = "DIRECTORY" }
            )
        }

        EnterpriseSegmentedBar(
            tabs = listOf(
                SegmentedTab("MODULES", "الوحدات"),
                SegmentedTab("CREATE", "إنشاء سريع"),
                SegmentedTab("DIRECTORY", "الدليل", users.size.takeIf { it > 0 })
            ),
            selectedKey = activeTab,
            onSelect = { activeTab = it }
        )

        AnimatedContent(
            targetState = activeTab,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "adminTab"
        ) { tab ->
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (tab) {
                    "MODULES" -> {
                        AdminModuleGroup(
                            title = "التقارير والمالية",
                            tint = MaterialTheme.colorScheme.primary,
                            items = listOf(
                                AdminModule("REPORTS", "التقارير التنفيذية", "مؤشرات الأداء والإيرادات", Icons.Rounded.Assessment),
                                AdminModule("INVOICE_CREATE", "إنشاء فاتورة", "إصدار فاتورة رسمية مباشرة", Icons.AutoMirrored.Rounded.ReceiptLong),
                                AdminModule("COLLECTIONS", "متابعة التحصيل", "أداء المحصلين والعمولات", Icons.Rounded.Payments),
                                AdminModule("INVOICES", "سجل الفواتير", "بحث واستعراض كافة الفواتير", Icons.AutoMirrored.Rounded.ReceiptLong),
                                AdminModule("RECEIPTS", "سجل السندات", "سندات القبض المعتمدة والمعلقة", Icons.Rounded.Receipt)
                            ),
                            onOpen = { expandedScreen = it }
                        )
                        AdminModuleGroup(
                            title = "المستخدمون والوكالات",
                            tint = semantics.info,
                            items = listOf(
                                AdminModule("USERS", "إدارة المستخدمين", "الحسابات والأدوار والحالة", Icons.Rounded.Group),
                                AdminModule("AGENCIES", "الوكالات المعتمدة", "بيانات الموردين والوكالات", Icons.Rounded.Business),
                                AdminModule("PERMISSIONS", "الصلاحيات", "ضبط حدود الوصول لكل دور", Icons.Rounded.Security),
                                AdminModule("APPROVALS", "مركز الموافقات", "الطلبات المعلّقة للإدارة", Icons.Rounded.FactCheck)
                            ),
                            onOpen = { expandedScreen = it }
                        )
                        AdminModuleGroup(
                            title = "المخزون والعمليات",
                            tint = semantics.warning,
                            items = listOf(
                                AdminModule("STOCK", "حركات المخزون", "الداخل والخارج والتعديلات", Icons.Rounded.Inventory2),
                                AdminModule("CATEGORIES", "التصنيفات والوحدات", "هيكلة الكتالوج التجاري", Icons.Rounded.Category),
                                AdminModule("NOTIFICATIONS", "مركز الإشعارات", "تنبيهات النظام والعمليات", Icons.Rounded.Notifications)
                            ),
                            onOpen = { expandedScreen = it }
                        )
                        AdminModuleGroup(
                            title = "النظام والحوكمة",
                            tint = semantics.success,
                            items = listOf(
                                AdminModule("AUDIT", "سجل التدقيق", "توثيق كامل لكل عملية", Icons.Rounded.History),
                                AdminModule("POLICIES", "السياسات المالية", "قواعد الاعتماد والترحيل", Icons.Rounded.Gavel),
                                AdminModule("RECEIPT_SETTINGS", "إعدادات السند", "تخصيص ترقيم وشكل السندات", Icons.Rounded.Settings),
                                AdminModule("ARCHIVE", "الأرشيف العام", "المستندات المؤرشفة والمغلقة", Icons.Rounded.Archive),
                                AdminModule("SYNC", "حالة المزامنة", "صحة الاتصال والخادم الحي", Icons.Rounded.Sync)
                            ),
                            onOpen = { expandedScreen = it }
                        )
                    }

                    "CREATE" -> {
                        B2bCard(title = "إنشاء حساب موظف أو مشترٍ") {
                            AdminTextField("الاسم الكامل", name, Icons.Rounded.Badge) { name = it }
                            AdminTextField("اسم المستخدم", username, Icons.Rounded.Person) { username = it }
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("كلمة المرور المؤقتة (12 حرفاً فأكثر)") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (passwordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                supportingText = {
                                    val len = password.length
                                    Text(if (len in 1..11) "تبقى ${12 - len} حرف للوصول إلى الحد الأدنى الآمن" else "يُسلَّم للمستخدم مع اسم الدخول.")
                                },
                                isError = password.isNotEmpty() && password.length < 12,
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                                colors = adminFieldColors()
                            )
                            Spacer(Modifier.height(10.dp))
                            EnterpriseSelectField(
                                label = "الدور الوظيفي",
                                options = roleOptions,
                                selected = selectedRole,
                                onSelect = { selectedRole = it }
                            )
                            Spacer(Modifier.height(14.dp))
                            B2bPrimaryButton(
                                text = "إنشاء الحساب",
                                enabled = !state.busy && name.isNotBlank() && username.isNotBlank() && password.length >= 12
                            ) {
                                scope.launch {
                                    runCatching {
                                        state.api.createUser(
                                            B2bCreateUserBody(
                                                name = name.trim(),
                                                username = username.trim(),
                                                password = password,
                                                role = selectedRole
                                            )
                                        )
                                    }
                                        .onSuccess {
                                            message = "أُنشئ حساب ${it.user.username} بدور ${roleLabelArabic(it.user.role)}"
                                            isError = false
                                            name = ""
                                            username = ""
                                            password = ""
                                            refresh += 1
                                        }
                                        .onFailure {
                                            message = it.message ?: "تعذر إنشاء الحساب"
                                            isError = true
                                        }
                                }
                            }
                        }

                        B2bCard(title = "إنشاء وكالة جديدة") {
                            AdminTextField("اسم الوكالة", agencyName, Icons.Rounded.Business) { agencyName = it }
                            AdminTextField("المعرّف المختصر (slug)", agencySlug, Icons.Rounded.Category) { agencySlug = it }
                            Spacer(Modifier.height(6.dp))
                            B2bPrimaryButton(
                                text = "إنشاء الوكالة",
                                enabled = !state.busy && agencyName.isNotBlank() && agencySlug.isNotBlank()
                            ) {
                                scope.launch {
                                    runCatching {
                                        state.api.createAgency(
                                            B2bCreateAgencyBody(agencyName.trim(), agencySlug.trim())
                                        )
                                    }
                                        .onSuccess {
                                            message = "أُنشئت الوكالة ${it.agency.name}"
                                            isError = false
                                            agencyName = ""
                                            agencySlug = ""
                                            refresh += 1
                                        }
                                        .onFailure {
                                            message = it.message ?: "تعذر إنشاء الوكالة"
                                            isError = true
                                        }
                                }
                            }
                        }
                    }

                    "DIRECTORY" -> {
                        EnterpriseSearchBar(
                            value = directoryQuery,
                            onValueChange = { directoryQuery = it },
                            placeholder = "ابحث عن مستخدم أو وكالة…"
                        )
                        val filteredUsers = users.filter {
                            directoryQuery.isBlank() ||
                                it.name.contains(directoryQuery, ignoreCase = true) ||
                                it.username.contains(directoryQuery, ignoreCase = true) ||
                                it.role.contains(directoryQuery, ignoreCase = true)
                        }
                        val filteredAgencies = agencies.filter {
                            directoryQuery.isBlank() ||
                                it.name.contains(directoryQuery, ignoreCase = true) ||
                                it.slug.contains(directoryQuery, ignoreCase = true)
                        }
                        if (filteredUsers.isEmpty()) {
                            EnterpriseStatePanel(
                                title = "لا يوجد مستخدمون مطابقون",
                                subtitle = "عدّل البحث أو أضف حساباً جديداً من تبويب إنشاء سريع.",
                                icon = Icons.Rounded.Group
                            )
                        } else {
                            EnterpriseGroupedSection(title = "المستخدمون (${filteredUsers.size})") {
                                filteredUsers.forEachIndexed { idx, user ->
                                    EnterpriseListRow(
                                        title = user.name,
                                        subtitle = "${user.username} • ${roleLabelArabic(user.role)}",
                                        icon = Icons.Rounded.Person,
                                        iconTint = MaterialTheme.colorScheme.primary,
                                        showDivider = idx < filteredUsers.lastIndex,
                                        trailing = { B2bStatus(user.status) }
                                    )
                                }
                            }
                        }
                        if (filteredAgencies.isNotEmpty()) {
                            EnterpriseGroupedSection(title = "الوكالات (${filteredAgencies.size})") {
                                filteredAgencies.forEachIndexed { idx, agency ->
                                    EnterpriseListRow(
                                        title = agency.name,
                                        subtitle = agency.slug,
                                        icon = Icons.Rounded.Business,
                                        iconTint = semantics.info,
                                        showDivider = idx < filteredAgencies.lastIndex,
                                        trailing = { B2bStatus(agency.status) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class AdminModule(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

@Composable
private fun AdminModuleGroup(
    title: String,
    tint: Color,
    items: List<AdminModule>,
    onOpen: (String) -> Unit
) {
    EnterpriseGroupedSection(title = title) {
        items.forEachIndexed { idx, item ->
            EnterpriseListRow(
                title = item.title,
                subtitle = item.subtitle,
                icon = item.icon,
                iconTint = tint,
                showDivider = idx < items.lastIndex,
                onClick = { onOpen(item.route) }
            )
        }
    }
}

private fun roleLabelArabic(role: String): String = when (role) {
    "ADMIN" -> "مدير النظام"
    "WAREHOUSE" -> "أمين المخزن"
    "COLLECTOR" -> "المحصل الميداني"
    "ACCOUNTANT" -> "المحاسب"
    "BUYER" -> "مشتري"
    "SUPPORT" -> "الدعم الفني"
    else -> role
}

@Composable
private fun AdminTextField(label: String, value: String, icon: ImageVector, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = adminFieldColors()
    )
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun adminFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = DollarTokens.semantics.hairline,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = MaterialTheme.colorScheme.primary
)

@Composable
private fun B2bAdminExpandedRoute(
    state: B2bState,
    screen: String,
    onBack: () -> Unit,
    onInvoiceCreated: (String) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EnterpriseIconAction(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "رجوع إلى لوحة المدير",
                        onClick = onBack
                    )
                    Text(
                        "رجوع إلى لوحة المدير",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                HorizontalDivider(color = DollarTokens.semantics.hairline)
            }
        }
        when (screen) {
            "REPORTS" -> B2bAdminReports(state)
            "KPI" -> B2bAdminKpiDetail(state)
            "INVOICE_CREATE" -> B2bAdminInvoiceCreator(state, onInvoiceCreated)
            "INVOICES" -> B2bAdminInvoiceViewer(state, "")
            "RECEIPTS" -> B2bAdminReceiptViewer(state, "")
            "COLLECTIONS" -> B2bAdminCollections(state)
            "USERS" -> B2bAdminUsers(state)
            "AGENCIES" -> B2bAdminAgencySettings(state)
            "AUDIT" -> B2bAdminAuditLog(state)
            "NOTIFICATIONS" -> B2bAdminNotifications(state)
            "STOCK" -> B2bAdminStockMovements(state)
            "STOCK_ALERTS" -> B2bAdminStockAlerts(state)
            "PERMISSIONS" -> B2bAdminPermissions(state)
            "RECEIPT_SETTINGS" -> B2bAdminReceiptSettings(state)
            "POLICIES" -> B2bAdminFinancialPolicies(state)
            "APPROVALS" -> B2bAdminApprovals(state)
            "ARCHIVE" -> B2bAdminArchive(state)
            "SYNC" -> B2bAdminSystemSync(state)
            "CATEGORIES" -> B2bAdminCategories(state)
            else -> B2bAdminKpiDetail(state)
        }
    }
}
