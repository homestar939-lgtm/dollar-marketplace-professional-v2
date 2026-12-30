package com.dollar.marketplace.v3.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * سمات V3: متناغمة مع هوية Midnight Ink + Champagne Brass في الوضعين الداكن والفاتح.
 */
private val V3DarkColors = darkColorScheme(
    primary = RoyalGold,
    onPrimary = RoyalBlack,
    primaryContainer = Color(0xFF3A2E17),
    onPrimaryContainer = RoyalGoldLight,
    secondary = RoyalGoldLight,
    onSecondary = RoyalBlack,
    secondaryContainer = Color(0xFF263B56),
    onSecondaryContainer = TextPrimary,
    background = RoyalBlack,
    onBackground = TextPrimary,
    surface = RoyalBlackLight,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF1E3047),
    onSurfaceVariant = TextSecondary,
    outline = Color(0xFF31445C),
    outlineVariant = Color(0xFF24354B),
    error = ErrorRed,
    onError = Color(0xFF350B09)
)

private val V3LightColors = lightColorScheme(
    primary = Color(0xFF87652B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF2E5CA),
    onPrimaryContainer = Color(0xFF2B1D05),
    secondary = Color(0xFF283A52),
    onSecondary = Color.White,
    background = Color(0xFFF6F4EF),
    onBackground = Color(0xFF101A28),
    surface = Color.White,
    onSurface = Color(0xFF101A28),
    surfaceVariant = Color(0xFFEEEAE0),
    onSurfaceVariant = Color(0xFF526072),
    outline = Color(0xFFC8BFA9),
    outlineVariant = Color(0xFFE0D9CA),
    error = Color(0xFFC23B35),
    onError = Color.White
)

private val V3Shapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val V3Typography = Typography()

@Composable
fun DollarMarketplaceTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) V3DarkColors else V3LightColors,
        typography = V3Typography,
        shapes = V3Shapes,
        content = content
    )
}
