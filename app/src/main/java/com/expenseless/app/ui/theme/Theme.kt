package com.expenseless.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.util.Locale

/**
 * Explicitly selectable visual theme modes persisted in SharedPreferences.
 */
enum class AppThemeStyle {
    WARM_LIGHT,
    WARM_DARK,
    NOTHING;

    companion object {
        fun fromPref(value: String?): AppThemeStyle = entries.find { it.name == value } ?: WARM_LIGHT
    }
}

val LocalAppThemeStyle = compositionLocalOf { AppThemeStyle.WARM_LIGHT }
val LocalIsNothingTheme = compositionLocalOf { false }
val LocalIsDarkTheme = compositionLocalOf { false }
val LocalCurrencySymbol = compositionLocalOf { "€" }

object CurrencyFormatConfig {
    @Volatile
    var currentSymbol: String = "€"

    val supportedCurrencies: List<String> = listOf("€", "$", "£", "CHF", "CA$")

    fun format(amount: Double, symbol: String = currentSymbol): String {
        return String.format(Locale.US, "%.2f %s", amount, symbol)
    }
}

// Nothing Design Language Palette: Pure Black, Crisp White, Technical Grey, and Nothing Red (#D71921)
val NothingRed = Color(0xFFD71921)
val NothingBlack = Color(0xFF000000)
val NothingSurfaceDark = Color(0xFF111111)
val NothingBorderDark = Color(0xFF292929)
val NothingWhite = Color(0xFFFFFFFF)
val NothingBackgroundLight = Color(0xFFF5F5F7)
val NothingSurfaceLight = Color(0xFFFFFFFF)
val NothingBorderLight = Color(0xFFE0E0E0)
val NothingGrey = Color(0xFF8E8E93)

// Warm & Playful Design Language Palette (Spendee / Monzo-inspired)
val WarmCoral = Color(0xFFFF6B6B)
val WarmTangerine = Color(0xFFFF8E53)
val WarmAmber = Color(0xFFF59E0B)
val WarmEmerald = Color(0xFF10B981)
val WarmTeal = Color(0xFF14B8A6)
val WarmSky = Color(0xFF0EA5E9)
val WarmIndigo = Color(0xFF6366F1)
val WarmViolet = Color(0xFF8B5CF6)
val WarmPink = Color(0xFFEC4899)

val WarmCreamLight = Color(0xFFFFFBF7)
val WarmSurfaceLight = Color(0xFFFFFFFF)
val WarmSurfaceVariantLight = Color(0xFFFFF5EE)
val WarmBorderLight = Color(0xFFF3E8EE)
val WarmTextLight = Color(0xFF1F1A24)
val WarmMutedLight = Color(0xFF78716C)

val WarmPlumDark = Color(0xFF1A1625)
val WarmSurfaceDark = Color(0xFF241E33)
val WarmSurfaceVariantDark = Color(0xFF2D2640)
val WarmBorderDark = Color(0xFF362E4A)
val WarmTextDark = Color(0xFFFAF5FF)
val WarmMutedDark = Color(0xFFA89EC2)

private val WarmPlayfulLightColorScheme = lightColorScheme(
    primary = WarmCoral,
    onPrimary = Color.White,
    secondary = WarmTangerine,
    onSecondary = Color.White,
    tertiary = WarmViolet,
    background = WarmCreamLight,
    onBackground = WarmTextLight,
    surface = WarmSurfaceLight,
    onSurface = WarmTextLight,
    surfaceVariant = Color(0xFFF5EFEA),
    onSurfaceVariant = WarmMutedLight,
    outline = WarmBorderLight,
    outlineVariant = WarmSurfaceVariantLight
)

private val WarmPlayfulDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF7B7B),
    onPrimary = Color.White,
    secondary = Color(0xFFFF9E64),
    onSecondary = Color.White,
    tertiary = WarmViolet,
    background = WarmPlumDark,
    onBackground = WarmTextDark,
    surface = WarmSurfaceDark,
    onSurface = WarmTextDark,
    surfaceVariant = WarmSurfaceVariantDark,
    onSurfaceVariant = WarmMutedDark,
    outline = WarmBorderDark,
    outlineVariant = Color(0xFF2F2743)
)

private val NothingDarkColorScheme = darkColorScheme(
    primary = NothingRed,
    onPrimary = NothingWhite,
    secondary = NothingWhite,
    onSecondary = NothingBlack,
    tertiary = NothingGrey,
    background = NothingBlack,
    onBackground = NothingWhite,
    surface = NothingSurfaceDark,
    onSurface = NothingWhite,
    surfaceVariant = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = NothingBorderDark,
    outlineVariant = Color(0xFF1F1F1F)
)

@Suppress("unused")
private val NothingLightColorScheme = lightColorScheme(
    primary = NothingRed,
    onPrimary = NothingWhite,
    secondary = NothingBlack,
    onSecondary = NothingWhite,
    tertiary = NothingGrey,
    background = NothingBackgroundLight,
    onBackground = NothingBlack,
    surface = NothingSurfaceLight,
    onSurface = NothingBlack,
    surfaceVariant = Color(0xFFEAECEF),
    onSurfaceVariant = Color(0xFF52525B),
    outline = NothingBorderLight
)

private val WarmPlayfulTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 31.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 0.2.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp
    )
)

private val NothingTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        letterSpacing = 0.5.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = 0.4.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 0.8.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.8.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 1.0.sp
    )
)

@Composable
fun ExpenselessTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.WARM_LIGHT,
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    useNothingTheme: Boolean = themeStyle == AppThemeStyle.NOTHING,
    currencySymbol: String = CurrencyFormatConfig.currentSymbol,
    content: @Composable () -> Unit
) {
    val resolvedIsNothing = useNothingTheme || themeStyle == AppThemeStyle.NOTHING
    val resolvedThemeStyle = if (resolvedIsNothing) AppThemeStyle.NOTHING else themeStyle
    val resolvedIsDark = when (resolvedThemeStyle) {
        AppThemeStyle.WARM_LIGHT -> false
        AppThemeStyle.WARM_DARK -> true
        AppThemeStyle.NOTHING -> true
    }

    val colorScheme = when {
        resolvedIsNothing -> NothingDarkColorScheme
        resolvedIsDark -> WarmPlayfulDarkColorScheme
        else -> WarmPlayfulLightColorScheme
    }
    val typography = if (resolvedIsNothing) NothingTypography else WarmPlayfulTypography

    CurrencyFormatConfig.currentSymbol = currencySymbol

    CompositionLocalProvider(
        LocalAppThemeStyle provides resolvedThemeStyle,
        LocalIsNothingTheme provides resolvedIsNothing,
        LocalIsDarkTheme provides resolvedIsDark,
        LocalCurrencySymbol provides currencySymbol
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}

fun nothingSegmentShade(index: Int, isDark: Boolean = true): Color {
    if (index == 0) return NothingRed
    val shadesDark = listOf(
        Color(0xFFFFFFFF),
        Color(0xFFB4B4BB),
        Color(0xFF808088),
        Color(0xFF52525B),
        Color(0xFF3F3F46)
    )
    val shadesLight = listOf(
        Color(0xFF111111),
        Color(0xFF3F3F46),
        Color(0xFF71717A),
        Color(0xFFA1A1AA),
        Color(0xFFD4D4D8)
    )
    val palette = if (isDark) shadesDark else shadesLight
    return palette[(index - 1).coerceAtLeast(0) % palette.size]
}

private val warmVibrantCycle = listOf(
    WarmCoral,
    WarmAmber,
    WarmIndigo,
    WarmSky,
    WarmEmerald,
    WarmPink,
    WarmViolet,
    WarmTeal
)

fun categoryAccentColor(
    categoryNameOrId: String?,
    index: Int = 0,
    isNothingTheme: Boolean = false,
    isDark: Boolean = false
): Color {
    val key = categoryNameOrId?.lowercase(Locale.ROOT).orEmpty()
    if (key.startsWith("other")) {
        return if (isNothingTheme) {
            Color(0xFF3F3F46)
        } else if (isDark) {
            Color(0xFF64748B)
        } else {
            Color(0xFFCBD5E1)
        }
    }
    if (isNothingTheme) return nothingSegmentShade(index, isDark = true)

    return when {
        key.contains("deliver") || key.contains("uber eats") -> Color(0xFFF97316)
        key.contains("restaurant") || key.contains("dining") || key.contains("food") -> Color(0xFFFF6B6B)
        key.contains("trip") || key.contains("travel") || key.contains("flight") || key.contains("vacat") -> Color(0xFFF59E0B)
        key.contains("paypal") || key.contains("shop") || key.contains("cloth") -> Color(0xFFEC4899)
        key.contains("grocer") || key.contains("market") || key.contains("carrefour") -> Color(0xFF10B981)
        key.contains("taxi") || key.contains("cab") -> Color(0xFF06B6D4)
        key.contains("gas") || key.contains("transport") || key.contains("fuel") || key.contains("auto") -> Color(0xFF0EA5E9)
        key.contains("loan") -> Color(0xFF6366F1)
        key.contains("rent") || key.contains("loyer") -> Color(0xFF3B82F6)
        key.contains("housing") -> Color(0xFF6366F1)
        key.contains("home") || key.contains("bill") -> Color(0xFFF43F5E)
        key.contains("insur") || key.contains("ndf") || key.contains("work") || key.contains("business") -> Color(0xFF14B8A6)
        key.contains("sub") || key.contains("stream") -> Color(0xFFA855F7)
        key.contains("misc") -> Color(0xFF8B5CF6)
        key.contains("office") -> Color(0xFF64748B)
        key.contains("park") -> Color(0xFF475569)
        key.contains("coffee") || key.contains("cafe") -> Color(0xFFD97706)
        else -> warmVibrantCycle[index.coerceAtLeast(0) % warmVibrantCycle.size]
    }
}

fun categorySquircleBackground(
    accentColor: Color,
    isNothingTheme: Boolean,
    isDark: Boolean
): Color {
    return when {
        isNothingTheme -> Color(0xFF1A1A1A)
        isDark -> accentColor.copy(alpha = 0.20f)
        else -> accentColor.copy(alpha = 0.15f)
    }
}

fun cardBrandColor(
    cardNameOrId: String?,
    index: Int = 0,
    isNothingTheme: Boolean = false,
    isDark: Boolean = false
): Color {
    if (isNothingTheme) return nothingSegmentShade(index, isDark = true)
    val key = cardNameOrId?.lowercase(Locale.ROOT).orEmpty()
    return when {
        key.contains("amex") -> Color(0xFF006FCF)
        key.contains("sg") || key.contains("societe") -> if (isDark) Color(0xFF334155) else Color(0xFF1E293B)
        key.contains("edenred") -> Color(0xFFFF5A5F)
        key.contains("revolut") -> Color(0xFF3B82F6)
        key.contains("paypal") -> Color(0xFF003087)
        else -> warmVibrantCycle[index.coerceAtLeast(0) % warmVibrantCycle.size]
    }
}

fun categoryIconVector(
    categoryName: String?,
    iconName: String? = null
): ImageVector {
    val name = "${categoryName.orEmpty()} ${iconName.orEmpty()}".lowercase(Locale.ROOT)
    return when {
        name.contains("deliver") || name.contains("fastfood") || name.contains("uber eats") -> Icons.Default.Fastfood
        name.contains("restaurant") || name.contains("dining") || name.contains("food") -> Icons.Default.Restaurant
        name.contains("trip") || name.contains("travel") || name.contains("flight") -> Icons.Default.Flight
        name.contains("paypal") || name.contains("shop") || name.contains("bag") -> Icons.Default.ShoppingBag
        name.contains("grocer") || name.contains("shoppingcart") -> Icons.Default.ShoppingCart
        name.contains("taxi") || name.contains("cab") -> Icons.Default.LocalTaxi
        name.contains("gas") || name.contains("fuel") -> Icons.Default.LocalGasStation
        name.contains("transport") || name.contains("car") -> Icons.Default.DirectionsCar
        name.contains("loan") -> Icons.Default.AccountBalance
        name.contains("rent") || name.contains("loyer") || name.contains("housing") || name.contains("home") -> Icons.Default.Home
        name.contains("insur") || name.contains("security") -> Icons.Default.Security
        name.contains("sub") || name.contains("renew") -> Icons.Default.Autorenew
        name.contains("ndf") || name.contains("work") || name.contains("business") -> Icons.Default.Work
        name.contains("coffee") || name.contains("cafe") -> Icons.Default.LocalCafe
        name.contains("park") -> Icons.Default.LocalParking
        else -> Icons.Default.Category
    }
}
