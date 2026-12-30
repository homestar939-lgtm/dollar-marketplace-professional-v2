package com.dollar.marketplace.b2b

import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.dollar.marketplace.DollarTheme
import com.dollar.marketplace.DollarTokens

/**
 * نقطة إقلاع تطبيق B2B:
 * إعداد عنوان الخادم (عند الحاجة) ← دخول حقيقي ← لوحة الدور بهوية موحّدة
 * مع دعم الوضع الداكن والفاتح وقائمة عائمة مصقولة للتحكم بالجلسة والخادم.
 */
@Composable
fun B2bRoot() {
    val context = LocalContext.current
    val state = remember { B2bState(context.applicationContext) }
    LaunchedEffect(Unit) { state.bootstrap() }

    val view = LocalView.current
    val isDark = state.darkTheme
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    DollarTheme(darkTheme = isDark, role = state.user?.role) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            val routeKey = when {
                state.serverSettingsOpen -> "SERVER"
                state.bootstrapping -> "SPLASH"
                state.offlineWarning != null && state.token != null -> "OFFLINE"
                state.user == null -> "LOGIN"
                else -> "SHELL_${state.user?.role}"
            }
            AnimatedContent(
                targetState = routeKey,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                label = "b2bRootRoute"
            ) { key ->
                when {
                    key == "SERVER" -> ServerSettingsScreen(state)
                    key == "SPLASH" -> B2bSplash()
                    key == "OFFLINE" -> B2bOfflineScreen(state)
                    key == "LOGIN" -> UserLoginScreen(state)
                    else -> B2bShell(state)
                }
            }
        }
    }
}

@Composable
private fun B2bSplash() {
    val semantics = DollarTokens.semantics
    Box(
        Modifier
            .fillMaxSize()
            .background(semantics.heroBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(semantics.accentBrush),
                contentAlignment = Alignment.Center
            ) {
                Text("$", color = semantics.onAccent, fontWeight = FontWeight.Black, fontSize = 34.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "DOLLAR",
                    color = Color(0xFFF5F2EC),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp
                )
                Text(
                    "منصّة التجارة والمحاسبة المؤسسية",
                    color = Color(0xFFA9B5C4),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(Modifier.height(6.dp))
            EnterpriseShimmerCard(
                modifier = Modifier.width(200.dp),
                lines = 1,
                height = 36.dp
            )
        }
    }
}

private fun roleLabel(role: String): String = when (role) {
    "ADMIN" -> "لوحة المدير"
    "WAREHOUSE" -> "لوحة المخزن"
    "COLLECTOR" -> "لوحة المحصل"
    "ACCOUNTANT" -> "لوحة المحاسب"
    "BUYER" -> "لوحة المشتري"
    "SELLER" -> "لوحة البائع"
    "SUPPORT" -> "لوحة الدعم"
    else -> role
}

private enum class TopMenuAction { THEME, SERVER, REFRESH, LOGOUT }

/** القشرة: شريط علوي مصقول مع قائمة عائمة + محتوى لوحة الدور. */
@Composable
private fun B2bShell(state: B2bState) {
    val user = state.user ?: return
    val semantics = DollarTokens.semantics
    val role = DollarTokens.role
    var menuExpanded by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }

    DisposableEffect(state, state.token) {
        if (!state.token.isNullOrBlank()) state.startRealtime() else state.stopRealtime()
        onDispose { state.stopRealtime() }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(role.primary, semantics.accent)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "$",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 19.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            roleLabel(user.role),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            user.name.ifBlank { user.username },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    EnterpriseLivePill(connected = state.realtime.connected)
                    Spacer(Modifier.width(8.dp))
                    EnterpriseIconAction(
                        icon = if (state.darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (state.darkTheme) "التبديل للوضع الفاتح" else "التبديل للوضع الداكن",
                        onClick = state::toggleTheme,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(6.dp))
                    Box {
                        EnterpriseIconAction(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "قائمة الخيارات",
                            onClick = { menuExpanded = true },
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        EnterpriseFloatingDropdown(
                            expanded = menuExpanded,
                            onDismiss = { menuExpanded = false },
                            options = listOf(
                                FloatingMenuOption(
                                    value = TopMenuAction.THEME,
                                    label = if (state.darkTheme) "الوضع الفاتح" else "الوضع الداكن",
                                    subtitle = "تبديل مظهر التطبيق فوراً",
                                    icon = if (state.darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode
                                ),
                                FloatingMenuOption(
                                    value = TopMenuAction.SERVER,
                                    label = "إعدادات الخادم",
                                    subtitle = state.serverUrl.ifBlank { "غير مضبوط" },
                                    icon = Icons.Rounded.Dns
                                ),
                                FloatingMenuOption(
                                    value = TopMenuAction.REFRESH,
                                    label = "تحديث الاتصال الحي",
                                    subtitle = "إعادة مزامنة الجلسة الآن",
                                    icon = Icons.Rounded.Refresh
                                ),
                                FloatingMenuOption(
                                    value = TopMenuAction.LOGOUT,
                                    label = "تسجيل الخروج",
                                    subtitle = "إنهاء الجلسة الحالية بأمان",
                                    icon = Icons.AutoMirrored.Rounded.Logout,
                                    isDanger = true
                                )
                            ),
                            onSelect = { action ->
                                when (action) {
                                    TopMenuAction.THEME -> state.toggleTheme()
                                    TopMenuAction.SERVER -> state.openServerSettings()
                                    TopMenuAction.REFRESH -> {
                                        state.stopRealtime()
                                        state.startRealtime()
                                        state.retryBootstrap()
                                    }
                                    TopMenuAction.LOGOUT -> confirmLogout = true
                                }
                            }
                        )
                    }
                }
                HorizontalDivider(color = semantics.hairline)
            }
        }

        Box(Modifier.weight(1f)) {
            when (user.role) {
                "BUYER" -> B2bBuyerScreen(state)
                "WAREHOUSE" -> B2bWarehouseScreen(state)
                "COLLECTOR" -> B2bCollectorScreen(state)
                "ACCOUNTANT" -> B2bAccountantScreen(state)
                "ADMIN" -> B2bAdminScreen(state)
                else -> NoDashboard(state)
            }
        }
    }

    KitDialogConfirm(
        show = confirmLogout,
        title = "تأكيد تسجيل الخروج",
        message = "هل تريد إنهاء جلستك الحالية والعودة إلى شاشة الدخول؟",
        confirmText = "خروج",
        danger = true,
        onConfirm = {
            confirmLogout = false
            state.logout()
        },
        onDismiss = { confirmLogout = false }
    )
}

@Composable
private fun NoDashboard(state: B2bState) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        EnterpriseStatePanel(
            title = "لا توجد لوحة مخصّصة لدورك",
            subtitle = "تواصل مع مدير النظام لتعيين صلاحية نشطة لحسابك.",
            actionLabel = "تسجيل الخروج",
            onAction = { state.logout() }
        )
    }
}
