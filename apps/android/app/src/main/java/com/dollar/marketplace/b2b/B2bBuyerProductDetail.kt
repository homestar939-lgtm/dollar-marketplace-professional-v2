package com.dollar.marketplace.b2b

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.dollar.marketplace.Pal

@Composable
fun B2bBuyerProductDetailScreen(
    product: B2bProduct,
    onBack: () -> Unit,
    onAddToCart: (quantity: Int) -> Unit
) {
    val minimum = product.minimumOrderQuantity.coerceAtLeast(1)
    var quantity by remember(product.id) { mutableIntStateOf(minimum) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("رجوع", color = Pal.Gold) }
            Text(product.name, color = Pal.Text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        B2bCard {
            if (!product.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = product.imageUrl,
                    contentDescription = "صورة ${product.name}",
                    modifier = Modifier.fillMaxWidth().height(220.dp)
                )
            }
            Text(product.name, color = Pal.Text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            B2bFieldValue("الوكالة", product.agency?.name ?: "—")
            B2bFieldValue("المعرف / SKU", product.sku.ifBlank { "—" })
            B2bFieldValue("السعر", "${product.price} ${product.currency}", emphasis = true)
            B2bFieldValue("الوحدة", product.unit.ifBlank { "—" })
            B2bFieldValue("أقل كمية للطلب", "$minimum")
            product.expiryDate?.let { B2bFieldValue("تاريخ الانتهاء", it) }
            product.countryOfOrigin?.let { B2bFieldValue("بلد الصنع", it) }
            product.description?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(8.dp))
                Text("التفاصيل", color = Pal.GoldSoft, fontWeight = FontWeight.Bold)
                Text(it, color = Pal.Muted)
            }
        }
        B2bCard(title = "الكمية") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = { if (quantity > minimum) quantity-- }, enabled = quantity > minimum) {
                    Text("−", color = Pal.Gold, style = MaterialTheme.typography.headlineSmall)
                }
                Text("$quantity ${product.unit}", color = Pal.Text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = { quantity++ }) {
                    Text("+", color = Pal.Gold, style = MaterialTheme.typography.headlineSmall)
                }
            }
            B2bPrimaryButton(text = "إضافة $quantity إلى السلة") { onAddToCart(quantity) }
        }
    }
}
