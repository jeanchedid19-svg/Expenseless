package com.expenseless.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

import com.expenseless.app.ui.theme.CurrencyFormatConfig
import com.expenseless.app.ui.theme.LocalCurrencySymbol

val LocalPrivacyBlurEnabled = compositionLocalOf { false }

@Composable
fun formatMaskedAmount(
    amount: Double,
    currencySymbol: String = LocalCurrencySymbol.current
): String {
    val isPrivacy = LocalPrivacyBlurEnabled.current
    return if (isPrivacy) {
        if (currencySymbol.isNotBlank()) "•••• $currencySymbol" else "••••"
    } else {
        CurrencyFormatConfig.format(amount, currencySymbol)
    }
}

@Composable
fun maskIfPrivate(
    formatted: String,
    currencySymbol: String = LocalCurrencySymbol.current
): String {
    return if (LocalPrivacyBlurEnabled.current) {
        if (currencySymbol.isNotBlank()) "•••• $currencySymbol" else "••••"
    } else {
        formatted
    }
}

fun maskCurrencyValue(
    formattedAmount: String,
    isPrivacyEnabled: Boolean,
    currencySymbol: String = ""
): String {
    if (!isPrivacyEnabled) return formattedAmount
    return if (currencySymbol.isNotBlank()) "•••• $currencySymbol" else "••••"
}

fun Modifier.privacyBlur(enabled: Boolean): Modifier {
    return if (enabled) {
        this.blur(10.dp).alpha(0.65f)
    } else {
        this
    }
}

@Composable
fun PrivacyEyeToggleButton(
    isPrivacyEnabled: Boolean,
    onToggle: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    IconButton(onClick = onToggle, modifier = modifier) {
        Icon(
            imageVector = if (isPrivacyEnabled) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            contentDescription = if (isPrivacyEnabled) "Show monetary amounts" else "Hide monetary amounts",
            tint = if (isPrivacyEnabled) MaterialTheme.colorScheme.primary else tint
        )
    }
}
