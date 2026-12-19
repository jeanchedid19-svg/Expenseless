package com.expenseless.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expenseless.app.domain.TravelFxAnalyzer
import java.util.Locale

private val COMMON_RATES = listOf(
    "USD" to 0.92,
    "GBP" to 1.17,
    "CHF" to 1.06,
    "JPY" to 0.0061
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FxRateToolSheet(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember { mutableStateOf("100") }
    var selectedCurrency by remember { mutableStateOf("USD") }
    var rateText by remember { mutableStateOf("0.92") }
    var isWeekend by remember { mutableStateOf(false) }

    val amount = amountText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val rate = rateText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val conv = remember(amount, selectedCurrency, rate) {
        TravelFxAnalyzer.convert(amount, selectedCurrency, rate, feePercent = 0.0)
    }
    val comp = remember(conv.baseBeforeFeeEur, isWeekend) {
        TravelFxAnalyzer.compareCards(conv.baseBeforeFeeEur, isWeekend = isWeekend)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Travel FX & Fee Comparator",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                COMMON_RATES.forEach { (cur, defaultRate) ->
                    FilterChip(
                        selected = selectedCurrency == cur,
                        onClick = {
                            selectedCurrency = cur
                            rateText = defaultRate.toString()
                        },
                        label = { Text(cur) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($selectedCurrency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("Rate → EUR") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Weekend rate (Revolut +1%)")
                Switch(checked = isWeekend, onCheckedChange = { isWeekend = it })
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "Base: %.2f €", conv.baseBeforeFeeEur),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(Locale.US, "AMEX (2.8%% fee − 0.5%% pts): %.2f €", comp.amexNetCostEur),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = String.format(Locale.US, "Revolut (%s): %.2f €", if (isWeekend) "1.0% wknd" else "0.0% wkdy", comp.revolutNetCostEur),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = String.format(Locale.US, "Best card: %s (save %.2f €)", comp.recommendedCard, comp.savingsEur),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
