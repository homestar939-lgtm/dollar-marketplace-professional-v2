package com.dollar.marketplace.b2b

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.dollar.marketplace.DollarTokens
import com.dollar.marketplace.formatMoneyString
import java.math.BigDecimal

@Composable
fun B2bBuyerProductDetailScreen(
    product: B2bProduct,
    onBack: () -> Unit,
    onAddToCart: (quantity: Int) -> Unit
) {
    val minimum = product.minimumOrderQuantity.coerceAtLeast(1)
    var quantity by remember(product.id) { mutableIntStateOf(minimum) }
    val semantics = DollarTokens.semantics
    val lineEstimate = remember(product.price, quantity) {
        runCatching { BigDecimal(product.price).multiply(BigDecimal(quantity)).toPlainString() }
            .getOrDefault("0")
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EnterpriseIconAction(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "رجوع",
                onClick = onBack
            )
            Column(Modifier.weight(1f)) {
                Text(
                    product.name,
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    product.agency?.name ?: "وكالة معتمدة",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, semantics.hairline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!product.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = product.imageUrl,
                        contentDescription = "صورة ${product.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Inventory2,
                            contentDescription = product.name,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            formatMoneyString(product.price, product.currency),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black
                        )
                        EnterpriseStatusPill(
                            label = "أقل طلب $minimum ${product.unit}",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        product.name,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                HorizontalDivider(color = semantics.hairline.copy(alpha = 0.7f))

                B2bFieldValue("الوكالة", product.agency?.name ?: "—")
                B2bFieldValue("المعرّف / SKU", product.sku.ifBlank { "—" })
                B2bFieldValue("الوحدة", product.unit.ifBlank { "—" })
                B2bFieldValue("الحد الأدنى للطلب", "$minimum")
                product.expiryDate?.takeIf { it.isNotBlank() }?.let { B2bFieldValue("تاريخ الانتهاء", it) }
                product.countryOfOrigin?.takeIf { it.isNotBlank() }?.let { B2bFieldValue("بلد المنشأ", it) }

                product.description?.takeIf { it.isNotBlank() }?.let { desc ->
                    HorizontalDivider(color = semantics.hairline.copy(alpha = 0.7f))
                    Text(
                        "التفاصيل",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        desc,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        B2bCard(title = "الكمية المطلوبة") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KitQuantityStepper(
                    qty = quantity,
                    unit = product.unit.ifBlank { "وحدة" },
                    min = minimum,
                    onChange = { quantity = it }
                )
                B2bFieldValue(
                    "الإجمالي التقديري للسطر",
                    formatMoneyString(lineEstimate, product.currency),
                    emphasis = true
                )
                Spacer(Modifier.height(2.dp))
                B2bPrimaryButton(text = "إضافة $quantity إلى السلة") { onAddToCart(quantity) }
            }
        }
    }
}
