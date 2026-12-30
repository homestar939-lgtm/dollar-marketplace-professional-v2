package com.dollar.marketplace.b2b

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dollar.marketplace.DollarTokens

@Composable
fun ServerSettingsScreen(state: B2bState) {
    var address by remember { mutableStateOf(state.serverUrl) }
    val probe = state.probe
    val trimmed = address.trim()
    val validFormat = trimmed.startsWith("http://") || trimmed.startsWith("https://")
    val localHost = trimmed.contains("localhost", ignoreCase = true) || trimmed.contains("127.0.0.1")
    val semantics = DollarTokens.semantics

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (state.serverUrl.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EnterpriseIconAction(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "رجوع",
                    onClick = state::closeServerSettings
                )
                Text(
                    "إعدادات الاتصال",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        EnterpriseHeroHeader(
            title = "إعداد خادم الشركة",
            subtitle = "اربط التطبيق بخادم API على شبكة Wi-Fi المحلية.",
            eyebrow = "الشبكة الداخلية • LAN",
            icon = Icons.Rounded.Dns
        )

        B2bMessage(state.error, isError = true)

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, semantics.hairline)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it; state.clearProbe() },
                    label = { Text("عنوان الخادم") },
                    placeholder = { Text("http://192.168.0.203:4000/api") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Lan, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    isError = address.isNotBlank() && (!validFormat || localHost),
                    supportingText = {
                        when {
                            address.isNotBlank() && localHost -> Text("لا تستخدم localhost أو 127.0.0.1 — أدخل عنوان IP الحقيقي.")
                            address.isNotBlank() && !validFormat -> Text("العنوان يجب أن يبدأ بـ http:// أو https://")
                            else -> Text("مثال: http://192.168.0.203:4000/api")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = semantics.hairline,
                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        cursorColor = MaterialTheme.colorScheme.primary
                    )
                )

                B2bGhostButton(
                    text = if (state.probing) "جارٍ فحص الاتصال…" else "اختبار الاتصال",
                    enabled = !state.probing && validFormat && !localHost
                ) {
                    if (!state.probing) state.testConnection(address)
                }

                if (state.probing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "يتم التحقق من استجابة الخادم…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                probe?.let { r ->
                    val statusColor = if (r.ok) semantics.success else semantics.danger
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = statusColor.copy(alpha = 0.11f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.28f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (r.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    if (r.ok) "الاتصال ناجح" else "تعذر الاتصال",
                                    color = statusColor,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(r.message, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
                            if (r.httpCode > 0) {
                                EnterpriseStatusPill(
                                    label = "HTTP ${r.httpCode} • ${r.latencyMs} ms",
                                    color = statusColor
                                )
                            }
                            if (r.ok && r.databaseOk == false) {
                                Text(
                                    "قاعدة البيانات غير متصلة — تأكد من تشغيل PostgreSQL.",
                                    color = semantics.warning,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                B2bPrimaryButton(text = "حفظ ومتابعة", enabled = validFormat && !localHost) {
                    state.saveServerUrl(address)
                }
            }
        }

        EnterpriseGroupedSection(title = "قائمة التحقق السريعة") {
            EnterpriseListRow(
                title = "نفس شبكة Wi-Fi",
                subtitle = "تأكد أن الجهاز والخادم متصلان بنفس الشبكة المحلية.",
                icon = Icons.Rounded.Wifi,
                showDivider = true
            )
            EnterpriseListRow(
                title = "قاعدة البيانات PostgreSQL",
                subtitle = "تحقق من تشغيل الخدمة في Termux.",
                icon = Icons.Rounded.Storage,
                showDivider = true
            )
            EnterpriseListRow(
                title = "خادم API على المنفذ 4000",
                subtitle = "شغّل الخادم في طرفية Ubuntu وتأكد من استجابته.",
                icon = Icons.Rounded.Terminal,
                showDivider = true
            )
            EnterpriseListRow(
                title = "عدم عزل الأجهزة في الراوتر",
                subtitle = "عنوان IP قد يتغير بعد إعادة الاتصال بالشبكة.",
                icon = Icons.Rounded.Router
            )
        }
    }
}
