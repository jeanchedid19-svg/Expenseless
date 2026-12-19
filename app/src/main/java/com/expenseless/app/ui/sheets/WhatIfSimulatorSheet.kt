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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expenseless.app.domain.BurnTrajectoryCalculator
import com.expenseless.app.domain.BurnTrajectoryResult
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatIfSimulatorSheet(
    monthlyBudget: Double,
    currentNetSpend: Double,
    daysRemaining: Int,
    baseTrajectory: BurnTrajectoryResult,
    onBuyAndLog: (Double) -> Unit,
    onSendToLocker: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountInput by remember { mutableStateOf("180") }
    val amount = amountInput.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val impact = remember(amount, monthlyBudget, currentNetSpend, daysRemaining, baseTrajectory) {
        BurnTrajectoryCalculator.simulateWhatIf(
            monthlyBudget = monthlyBudget,
            currentNetSpend = currentNetSpend,
            daysRemaining = daysRemaining,
            baseTrajectory = baseTrajectory,
            hypotheticalAmount = amount
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "What-If Simulator",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Hypothetical purchase (€)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "Safe Daily Allowance: %.2f € → %.2f €/day (%.2f €)",
                            impact.previousDailyAllowance,
                            impact.newDailyAllowance,
                            impact.dailyAllowanceDelta
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "Projected end-of-cycle: %.2f € (3× split: %.2f €/mo)",
                            impact.newProjectedEndOfCycleSpend,
                            impact.suggestedInstallment3x
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onSendToLocker(amount) },
                    modifier = Modifier.weight(1f),
                    enabled = amount > 0.0
                ) {
                    Text("Cool Off")
                }
                Button(
                    onClick = { onBuyAndLog(amount) },
                    modifier = Modifier.weight(1f),
                    enabled = amount > 0.0
                ) {
                    Text("Buy & Log")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
