package com.dollar.marketplace.b2b

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dollar.marketplace.Pal

/** Reusable components aligned with Dollar's existing dark-and-gold theme. */
@Composable
fun KitCard(
    modifier: Modifier = Modifier,
    tone: KitTone = KitTone.NEUTRAL,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val container = when (tone) {
        KitTone.NEUTRAL -> Pal.Surface
        KitTone.PRIMARY -> Pal.SurfaceAlt
        KitTone.SUCCESS -> Pal.SurfaceAlt
        KitTone.WARNING -> Pal.SurfaceAlt
        KitTone.DANGER -> Pal.SurfaceAlt
    }
    Card(
        modifier = modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(1.dp, kitColor(tone).copy(alpha = 0.28f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

enum class KitTone { NEUTRAL, PRIMARY, SUCCESS, WARNING, DANGER }

@Composable
fun kitColor(tone: KitTone): Color = when (tone) {
    KitTone.NEUTRAL -> Pal.Muted
    KitTone.PRIMARY -> Pal.Gold
    KitTone.SUCCESS -> Pal.Success
    KitTone.WARNING -> Pal.GoldSoft
    KitTone.DANGER -> Pal.Danger
}

@Composable
fun KitSectionTitle(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = Pal.Text, fontWeight = FontWeight.Bold)
        trailing?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Pal.Muted) }
    }
}

@Composable
fun KitInfoRow(label: String, value: String, valueColor: Color? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Pal.Muted)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = valueColor ?: Pal.Text)
    }
}

@Composable
fun KitBadge(text: String, tone: KitTone = KitTone.NEUTRAL) {
    val color = kitColor(tone)
    Surface(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun KitEmpty(title: String, subtitle: String = "") {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Filled.Info, null, Modifier.size(48.dp), tint = Pal.Muted.copy(alpha = 0.55f))
        Text(title, style = MaterialTheme.typography.titleMedium, color = Pal.Muted, textAlign = TextAlign.Center)
        if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Pal.Muted, textAlign = TextAlign.Center)
    }
}

@Composable
fun KitLoading() {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Pal.Gold) }
}

@Composable
fun KitBanner(text: String, tone: KitTone = KitTone.WARNING) {
    val color = kitColor(tone)
    Surface(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (tone == KitTone.DANGER) Icons.Filled.Warning else Icons.Filled.Info, null, tint = color, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = color)
        }
    }
}

@Composable
fun KitProgress(label: String, value: String, progress: Float, tone: KitTone = KitTone.PRIMARY) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = Pal.Muted)
            Text(value, style = MaterialTheme.typography.bodySmall, color = Pal.Text, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(7.dp), color = kitColor(tone), trackColor = Pal.SurfaceHigh)
    }
}

@Composable
fun KitAmountField(value: String, onChange: (String) -> Unit, label: String = "المبلغ", error: String? = null) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            val filtered = raw.filter { it.isDigit() || it == '.' }
            val point = filtered.indexOf('.')
            onChange(if (point < 0) filtered else filtered.take(point + 1) + filtered.drop(point + 1).filter(Char::isDigit).take(4))
        },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } }
    )
}

@Composable
fun KitQuantityStepper(qty: Int, unit: String, min: Int = 1, max: Int = 9999, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconButton(onClick = { if (qty > min) onChange(qty - 1) }, enabled = qty > min) { Icon(Icons.Filled.Remove, "تقليل", tint = Pal.Gold) }
        Text("$qty $unit", style = MaterialTheme.typography.titleMedium, color = Pal.Text, fontWeight = FontWeight.Bold)
        IconButton(onClick = { if (qty < max) onChange(qty + 1) }, enabled = qty < max) { Icon(Icons.Filled.Add, "زيادة", tint = Pal.Gold) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KitDropdown(label: String, options: List<String>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = selected, onValueChange = {}, readOnly = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false }) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KitSheet(show: Boolean, title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    if (!show) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Pal.Surface, contentColor = Pal.Text) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            HorizontalDivider(color = Pal.Stroke)
            content()
        }
    }
}

@Composable
fun KitSheetPeriodFilter(current: String, options: List<String>, onPick: (String) -> Unit) {
    KitSectionTitle("الفترة الزمنية")
    options.forEach { option ->
        Row(Modifier.fillMaxWidth().clickable { onPick(option) }.padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(option, color = Pal.Text)
            if (option == current) Icon(Icons.Filled.Check, null, tint = Pal.Success)
        }
    }
}

@Composable
fun KitDialogConfirm(show: Boolean, title: String, message: String, confirmText: String = "تأكيد", danger: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    if (!show) return
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(if (danger) Icons.Filled.Warning else Icons.Filled.Info, null, tint = if (danger) Pal.Danger else Pal.Gold) },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmText, color = if (danger) Pal.Danger else Pal.Gold, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", color = Pal.Muted) } },
        containerColor = Pal.Surface,
        titleContentColor = Pal.Text,
        textContentColor = Pal.Muted
    )
}
