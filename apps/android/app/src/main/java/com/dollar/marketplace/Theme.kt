package com.dollar.marketplace

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Dollar Marketplace — الهوية البصرية الموحّدة
 * Midnight Ink (كحلي ليلي عميق) + Champagne Brass (نحاسي شامباني مصقول)
 * مع تكافؤ كامل للوضعين الداكن والفاتح وتخصيص لوني هادئ لكل دور وظيفي.
 */
object Pal {
    // Midnight Ink + Champagne Brass: core enterprise dark palette.
    val Black = Color(0xFF101B29)
    val Onyx = Color(0xFF0B1420)
    val SurfaceLow = Color(0xFF142234)
    val Surface = Color(0xFF17263A)
    val SurfaceAlt = Color(0xFF1E3047)
    val SurfaceHigh = Color(0xFF263B56)
    val Stroke = Color(0xFF31445C)
    val OutlineVariant = Color(0xFF24354B)
    val Gold = Color(0xFFD7B77A)
    val GoldSoft = Color(0xFFF0DDB8)
    val GoldDeep = Color(0xFF9A7947)
    val Text = Color(0xFFF5F2EC)
    val Muted = Color(0xFFA9B5C4)
    val Danger = Color(0xFFEC6F66)
    val Warning = Color(0xFFE5B567)
    val Success = Color(0xFF43C08A)
    val Info = Color(0xFF64A0DA)

    val goldBrush: Brush get() = Brush.linearGradient(listOf(GoldDeep, Gold, GoldSoft))
    val goldFade: Brush get() = Brush.verticalGradient(listOf(Gold.copy(alpha = 0.22f), Color.Transparent))
    val heroBrush: Brush get() = Brush.linearGradient(
        listOf(Color(0xFF22344B), Color(0xFF142234), Color(0xFF0B1420))
    )
    val cardBrush: Brush get() = Brush.verticalGradient(listOf(SurfaceAlt, Surface))
    val dangerBrush: Brush get() = Brush.linearGradient(listOf(Color(0xFF7C2A25), Danger))
}

/** Light editorial alabaster counterparts tuned for WCAG AA contrast. */
private object LightPal {
    val Background = Color(0xFFF6F4EF)
    val SurfaceLowest = Color(0xFFFFFFFF)
    val SurfaceLow = Color(0xFFFBF9F5)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceHigh = Color(0xFFEEEAE0)
    val SurfaceHighest = Color(0xFFE5DFD2)
    val Outline = Color(0xFFC8BFA9)
    val OutlineVariant = Color(0xFFE0D9CA)
    val Brass = Color(0xFF87652B)
    val BrassContainer = Color(0xFFF2E5CA)
    val OnBrassContainer = Color(0xFF2B1D05)
    val Ink = Color(0xFF101A28)
    val Muted = Color(0xFF526072)
    val Success = Color(0xFF167956)
    val Warning = Color(0xFF9A630F)
    val Danger = Color(0xFFC23B35)
    val Info = Color(0xFF215E9E)
}

@Immutable
data class DollarSemanticColors(
    val isDark: Boolean,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val info: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentDeep: Color,
    val onAccent: Color,
    val hairline: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val elevatedOverlay: Color
) {
    val accentBrush: Brush get() = Brush.linearGradient(listOf(accentDeep, accent, accentSoft))
    val heroBrush: Brush get() = Brush.linearGradient(listOf(heroStart, heroMid, heroEnd))
}

@Immutable
data class DollarRoleAccent(
    val roleKey: String,
    val primary: Color,
    val container: Color,
    val onContainer: Color,
    val gradientStart: Color,
    val gradientEnd: Color
)

private val DarkSemantics = DollarSemanticColors(
    isDark = true,
    success = Pal.Success,
    warning = Pal.Warning,
    danger = Pal.Danger,
    info = Pal.Info,
    accent = Pal.Gold,
    accentSoft = Pal.GoldSoft,
    accentDeep = Pal.GoldDeep,
    onAccent = Pal.Onyx,
    hairline = Pal.OutlineVariant,
    heroStart = Color(0xFF203249),
    heroMid = Color(0xFF152436),
    heroEnd = Pal.Onyx,
    elevatedOverlay = Color(0xFF1E3047)
)

private val LightSemantics = DollarSemanticColors(
    isDark = false,
    success = LightPal.Success,
    warning = LightPal.Warning,
    danger = LightPal.Danger,
    info = LightPal.Info,
    accent = LightPal.Brass,
    accentSoft = Color(0xFFA98341),
    accentDeep = Color(0xFF6B4E1E),
    onAccent = Color.White,
    hairline = LightPal.OutlineVariant,
    heroStart = Color(0xFF17263A),
    heroMid = Color(0xFF1E3047),
    heroEnd = Color(0xFF101B29),
    elevatedOverlay = Color(0xFFFFFFFF)
)

private fun roleAccentFor(role: String?, dark: Boolean): DollarRoleAccent = when (role) {
    "BUYER" -> if (dark) {
        DollarRoleAccent("BUYER", Color(0xFF72ACE3), Color(0xFF173552), Color(0xFFD5E9FA), Color(0xFF1A314A), Color(0xFF0E1B2B))
    } else {
        DollarRoleAccent("BUYER", Color(0xFF1E5C99), Color(0xFFDCEBFA), Color(0xFF0D2B4A), Color(0xFF173452), Color(0xFF0F2135))
    }
    "WAREHOUSE" -> if (dark) {
        DollarRoleAccent("WAREHOUSE", Color(0xFFE3AA61), Color(0xFF422F15), Color(0xFFFCE7C6), Color(0xFF2E2A26), Color(0xFF111C2B))
    } else {
        DollarRoleAccent("WAREHOUSE", Color(0xFF9A5D12), Color(0xFFF9E9D2), Color(0xFF3E2200), Color(0xFF2B241C), Color(0xFF141E2C))
    }
    "COLLECTOR" -> if (dark) {
        DollarRoleAccent("COLLECTOR", Color(0xFF4CC997), Color(0xFF113C2E), Color(0xFFCBF3E3), Color(0xFF143133), Color(0xFF0D1A26))
    } else {
        DollarRoleAccent("COLLECTOR", Color(0xFF167956), Color(0xFFD4F1E5), Color(0xFF062C1E), Color(0xFF143832), Color(0xFF0D2124))
    }
    "ACCOUNTANT" -> if (dark) {
        DollarRoleAccent("ACCOUNTANT", Color(0xFFAEC2D6), Color(0xFF223447), Color(0xFFE1ECF5), Color(0xFF1E2E42), Color(0xFF0D1724))
    } else {
        DollarRoleAccent("ACCOUNTANT", Color(0xFF3A526B), Color(0xFFDFE8F0), Color(0xFF152433), Color(0xFF1D3044), Color(0xFF101C2B))
    }
    else -> if (dark) {
        DollarRoleAccent("ADMIN", Pal.Gold, Color(0xFF3B2F18), Pal.GoldSoft, Color(0xFF23344A), Color(0xFF0B1420))
    } else {
        DollarRoleAccent("ADMIN", LightPal.Brass, LightPal.BrassContainer, LightPal.OnBrassContainer, Color(0xFF18283C), Color(0xFF0E1826))
    }
}

val LocalDollarSemantics = staticCompositionLocalOf { DarkSemantics }
val LocalDollarRoleAccent = staticCompositionLocalOf { roleAccentFor("ADMIN", true) }

object DollarTokens {
    val semantics: DollarSemanticColors
        @Composable @ReadOnlyComposable get() = LocalDollarSemantics.current

    val role: DollarRoleAccent
        @Composable @ReadOnlyComposable get() = LocalDollarRoleAccent.current
}

private val DollarDarkColors: ColorScheme = darkColorScheme(
    primary = Pal.Gold,
    onPrimary = Pal.Onyx,
    primaryContainer = Color(0xFF3A2E17),
    onPrimaryContainer = Pal.GoldSoft,
    secondary = Pal.GoldSoft,
    onSecondary = Pal.Onyx,
    secondaryContainer = Pal.SurfaceHigh,
    onSecondaryContainer = Pal.Text,
    tertiary = Pal.Success,
    onTertiary = Color(0xFF062B1E),
    tertiaryContainer = Color(0xFF123B2D),
    onTertiaryContainer = Color(0xFFCBF3E3),
    background = Pal.Onyx,
    onBackground = Pal.Text,
    surface = Pal.Black,
    onSurface = Pal.Text,
    surfaceVariant = Pal.SurfaceAlt,
    onSurfaceVariant = Pal.Muted,
    surfaceContainerLowest = Color(0xFF08101A),
    surfaceContainerLow = Pal.SurfaceLow,
    surfaceContainer = Pal.Surface,
    surfaceContainerHigh = Pal.SurfaceAlt,
    surfaceContainerHighest = Pal.SurfaceHigh,
    outline = Pal.Stroke,
    outlineVariant = Pal.OutlineVariant,
    error = Pal.Danger,
    onError = Color(0xFF350B09),
    errorContainer = Color(0xFF4F1D1B),
    onErrorContainer = Color(0xFFFCDAD8)
)

private val DollarLightColors: ColorScheme = lightColorScheme(
    primary = LightPal.Brass,
    onPrimary = Color.White,
    primaryContainer = LightPal.BrassContainer,
    onPrimaryContainer = LightPal.OnBrassContainer,
    secondary = Color(0xFF283A52),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1E8F0),
    onSecondaryContainer = Color(0xFF101C2B),
    tertiary = LightPal.Success,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD4F1E5),
    onTertiaryContainer = Color(0xFF062C1E),
    background = LightPal.Background,
    onBackground = LightPal.Ink,
    surface = LightPal.Background,
    onSurface = LightPal.Ink,
    surfaceVariant = LightPal.SurfaceHigh,
    onSurfaceVariant = LightPal.Muted,
    surfaceContainerLowest = LightPal.SurfaceLowest,
    surfaceContainerLow = LightPal.SurfaceLow,
    surfaceContainer = LightPal.Surface,
    surfaceContainerHigh = LightPal.SurfaceHigh,
    surfaceContainerHighest = LightPal.SurfaceHighest,
    outline = LightPal.Outline,
    outlineVariant = LightPal.OutlineVariant,
    error = LightPal.Danger,
    onError = Color.White,
    errorContainer = Color(0xFFFCE2E0),
    onErrorContainer = Color(0xFF4A100E)
)

private val DollarShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val DollarTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp
    )
)

@Composable
fun DollarTheme(
    darkTheme: Boolean = true,
    role: String? = null,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DollarDarkColors else DollarLightColors
    val semantics = if (darkTheme) DarkSemantics else LightSemantics
    val roleAccent = roleAccentFor(role, darkTheme)

    CompositionLocalProvider(
        LocalDollarSemantics provides semantics,
        LocalDollarRoleAccent provides roleAccent
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = DollarShapes,
            typography = DollarTypography,
            content = content
        )
    }
}

/** تنسيق سعر موحّد عبر التطبيق بدون فقدان دقّة Double. */
fun money(value: Double, currency: String = "USD"): String {
    val normalized = runCatching { BigDecimal.valueOf(value) }.getOrDefault(BigDecimal.ZERO)
    return formatMoneyString(normalized.toPlainString(), currency)
}

/** تنسيق مبلغ نصي قادم من الخادم بفواصل آلاف ودقّة مالية سليمة. */
fun formatMoneyString(raw: String, currency: String = ""): String {
    val trimmed = raw.trim()
    val decimal = runCatching { BigDecimal(trimmed) }.getOrNull()
        ?: return if (currency.isBlank()) trimmed else "$trimmed $currency"
    val stripped = decimal.stripTrailingZeros()
    val scaled = if (stripped.scale() <= 0) {
        stripped.setScale(0, RoundingMode.HALF_UP)
    } else {
        decimal.setScale(2, RoundingMode.HALF_UP)
    }
    val parts = scaled.toPlainString().split('.')
    val intPart = parts[0]
    val negative = intPart.startsWith('-')
    val digits = if (negative) intPart.drop(1) else intPart
    val grouped = digits.reversed().chunked(3).joinToString(",").reversed()
    val body = buildString {
        if (negative) append('-')
        append(grouped)
        if (parts.size > 1 && parts[1] != "00") {
            append('.')
            append(parts[1])
        }
    }
    return if (currency.isBlank()) body else "$body $currency"
}
