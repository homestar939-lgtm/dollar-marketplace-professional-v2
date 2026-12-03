package com.dollar.marketplace.b2b

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dollar.marketplace.Pal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters
import java.time.format.DateTimeFormatter

@Composable
fun B2bCollectorStatsScreen(state: B2bState, onBack: () -> Unit) {
    var period by remember { mutableStateOf("MONTH") }
    var stats by remember { mutableStateOf<B2bCommission?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val today = LocalDate.now(ZoneOffset.UTC)
    val (start, endExclusive) = when (period) {
        "WEEK" -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) to today.plusDays(1)
        "YEAR" -> today.withDayOfYear(1) to today.plusDays(1)
        else -> today.withDayOfMonth(1) to today.plusDays(1)
    }
    val formatter = DateTimeFormatter.ISO_INSTANT
    val from = start.atStartOfDay().toInstant(ZoneOffset.UTC).format(formatter)
    val to = endExclusive.atStartOfDay().minusNanos(1).toInstant(ZoneOffset.UTC).format(formatter)

    LaunchedEffect(period) {
        loading = true
        error = null
        runCatching { state.api.myCommission(from, to).commission }
            .onSuccess { stats = it }
            .onFailure { error = it.message ?: "تعذر تحميل الإحصاءات" }
        loading = false
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
            Text("إحصاءات التحصيل والعمولة", color = Pal.Text, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("WEEK" to "أسبوع", "MONTH" to "شهر", "YEAR" to "سنة").forEach { (value, label) ->
                FilterChip(selected = period == value, onClick = { period = value }, label = { Text(label) })
            }
        }
        Text("الفترة: $from — $to", color = Pal.Muted, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
        if (loading) CircularProgressIndicator(color = Pal.Gold)
        B2bMessage(error, isError = true)
        stats?.let { current ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                B2bStat("إجمالي التحصيل", current.collected, Pal.Success)
                B2bStat("العمولة", current.commission, Pal.Gold)
                B2bStat("السندات", "${current.receipts}")
            }
            B2bCard(title = "السندات المعتمدة") {
                if (current.lines.isEmpty()) Text("لا توجد سندات معتمدة خلال هذه الفترة.", color = Pal.Muted)
                current.lines.forEach { line ->
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text(line.receiptNumber, color = Pal.GoldSoft, fontWeight = FontWeight.Bold)
                        Text("تحصيل ${line.amount} · عمولة ${line.commissionAmount} · ${line.approvedAt ?: ""}", color = Pal.Muted)
                    }
                }
            }
            Text("العمولة محسوبة من السندات المعتمدة وبالنسبة المحفوظة على كل سند.", color = Pal.Muted, modifier = Modifier.padding(8.dp))
        }
    }
}
