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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dollar.marketplace.Pal
import kotlinx.coroutines.launch

/**
 * لوحة المدير: منح الأدوار، إنشاء الوكالات،
 * ومتابعة المستخدمين. إنشاء الحساب هنا هو الطريق الوحيد لمنح دور موظف.
 */
@Composable
fun B2bAdminScreen(state: B2bState) {
    var users by remember { mutableStateOf<List<B2bUser>>(emptyList()) }
    var agencies by remember { mutableStateOf<List<B2bAgency>>(emptyList()) }
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var roleIndex by remember { mutableIntStateOf(0) }
    var agencyName by remember { mutableStateOf("") }
    var agencySlug by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refresh by remember { mutableIntStateOf(0) }
    var expandedScreen by remember { mutableStateOf<String?>(null) }
    var selectedInvoiceId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val roles = listOf("ADMIN", "WAREHOUSE", "COLLECTOR", "ACCOUNTANT", "BUYER")

    LaunchedEffect(refresh, state.realtimeRefreshVersion) {
        loading = true
        runCatching { state.api.users() }.onSuccess { users = it.data }.onFailure { message = it.message }
        runCatching { state.api.agencies() }.onSuccess { agencies = it.data }
        loading = false
    }

    if (selectedInvoiceId != null) {
        B2bAdminInvoiceViewer(state, selectedInvoiceId.orEmpty()) { selectedInvoiceId = null }
        return
    }
    expandedScreen?.let { screen ->
        B2bAdminExpandedRoute(state, screen, onBack = { expandedScreen = null }, onInvoiceCreated = { selectedInvoiceId = it })
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(color = Pal.Gold, strokeWidth = 2.dp)
            return@Column
        }

        B2bMessage(message, isError = true)
        B2bCard(title = "الشاشات الإدارية والتقارير") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = { expandedScreen = "REPORTS" }) { Text("التقارير", color = Pal.Gold) }
                TextButton(onClick = { expandedScreen = "INVOICE_CREATE" }) { Text("إنشاء فاتورة", color = Pal.Gold) }
                TextButton(onClick = { expandedScreen = "COLLECTIONS" }) { Text("التحصيل", color = Pal.Gold) }
                TextButton(onClick = { expandedScreen = "USERS" }) { Text("المستخدمون", color = Pal.Gold) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = { expandedScreen = "AGENCIES" }) { Text("الوكالات", color = Pal.Gold) }
                TextButton(onClick = { expandedScreen = "INVOICES" }) { Text("الفواتير", color = Pal.Gold) }
                TextButton(onClick = { expandedScreen = "RECEIPTS" }) { Text("السندات", color = Pal.Gold) }
                TextButton(onClick = { expandedScreen = "AUDIT" }) { Text("التدقيق", color = Pal.Gold) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = { expandedScreen = "NOTIFICATIONS" }) { Text("الإشعارات", color = Pal.Gold) }
                TextButton(onClick = { expandedScreen = "STOCK" }) { Text("حركات المخزون", color = Pal.Gold) }
                TextButton(onClick = { expandedScreen = "PERMISSIONS" }) { Text("الصلاحيات", color = Pal.Gold) }
                TextButton(onClick = { expandedScreen = "APPROVALS" }) { Text("الموافقات", color = Pal.Gold) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = { expandedScreen = "RECEIPT_SETTINGS" }) { Text("إعدادات السند", color = Pal.Gold) }
                TextButton(onClick = { expandedScreen = "POLICIES" }) { Text("السياسات المالية", color = Pal.Gold) }
                TextButton(onClick = { expandedScreen = "ARCHIVE" }) { Text("الأرشيف", color = Pal.Gold) }
                TextButton(onClick = { expandedScreen = "SYNC" }) { Text("المزامنة", color = Pal.Gold) }
            }
            TextButton(onClick = { expandedScreen = "CATEGORIES" }) { Text("التصنيفات والوحدات", color = Pal.Gold) }
        }

        B2bCard(title = "إنشاء حساب موظف") {
            field("الاسم", name) { name = it }
            field("اسم المستخدم", username) { username = it }
            field("كلمة المرور المؤقتة", password) { password = it }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                roles.forEachIndexed { index, role ->
                    TextButton(onClick = { roleIndex = index }) {
                        Text(
                            roleLabelShort(role),
                            color = if (roleIndex == index) Pal.Success else Pal.Muted,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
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
                                role = roles[roleIndex]
                            )
                        )
                    }
                        .onSuccess {
                            message = "أُنشئ حساب ${it.user.username} بدور ${it.user.role}"
                            name = ""; username = ""; password = ""
                            refresh += 1
                        }
                        .onFailure { message = it.message }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("الحسابات تُنشأ من الإدارة، ثم يستخدم صاحب الحساب اسم المستخدم وكلمة المرور.", color = Pal.Muted, fontSize = 11.sp)
        }

        B2bCard(title = "إنشاء وكالة") {
            field("اسم الوكالة", agencyName) { agencyName = it }
            field("المعرّف (slug)", agencySlug) { agencySlug = it }
            Spacer(Modifier.height(8.dp))
            B2bPrimaryButton(
                text = "إنشاء",
                enabled = !state.busy && agencyName.isNotBlank() && agencySlug.isNotBlank()
            ) {
                scope.launch {
                    runCatching { state.api.createAgency(B2bCreateAgencyBody(agencyName.trim(), agencySlug.trim())) }
                        .onSuccess {
                            message = "أُنشئت الوكالة ${it.agency.name}"
                            agencyName = ""; agencySlug = ""
                            refresh += 1
                        }
                        .onFailure { message = it.message }
                }
            }
        }

        B2bCard(title = "المستخدمون (${users.size})") {
            users.forEach { user ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(user.name, color = Pal.Text, fontSize = 13.sp)
                        Text("${user.username} · ${user.role}", color = Pal.Muted, fontSize = 11.sp)
                    }
                    B2bStatus(user.status)
                }
            }
        }

        B2bCard(title = "الوكالات (${agencies.size})") {
            agencies.forEach { agency ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(agency.name, color = Pal.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(agency.slug, color = Pal.Muted, fontSize = 11.sp)
                    }
                    B2bStatus(agency.status)
                }
            }
        }
    }
}

private fun roleLabelShort(role: String): String = when (role) {
    "WAREHOUSE" -> "مخزن"
    "COLLECTOR" -> "محصل"
    "ACCOUNTANT" -> "محاسب"
    "SUPPORT" -> "دعم"
    else -> role
}

@Composable
private fun field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Pal.Gold,
            unfocusedBorderColor = Pal.Stroke,
            focusedTextColor = Pal.Text,
            unfocusedTextColor = Pal.Text,
            cursorColor = Pal.Gold
        )
    )
    Spacer(Modifier.height(8.dp))
}


@Composable
private fun B2bAdminExpandedRoute(
    state: B2bState,
    screen: String,
    onBack: () -> Unit,
    onInvoiceCreated: (String) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        TextButton(onClick = onBack) { Text("رجوع إلى لوحة المدير", color = Pal.Gold) }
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
