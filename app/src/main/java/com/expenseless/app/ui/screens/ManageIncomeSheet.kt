package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.domain.CashFlowForecastEngine
import com.expenseless.app.ui.theme.CurrencyFormatConfig
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmEmerald
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManageIncomeSheet(
    incomeSources: List<IncomeSourceEntity>,
    accounts: List<AccountEntity> = emptyList(),
    cards: List<CardEntity> = emptyList(),
    initialSafetyBuffer: Double,
    currencySymbol: String,
    onSaveSafetyBuffer: (Double) -> Unit,
    onAddIncomeSource: (
        title: String,
        monthlyAmount: Double,
        payDayOfMonth: Int,
        targetAccountId: String?,
        incomeKind: String
    ) -> Unit,
    onToggleIncomeActive: (IncomeSourceEntity) -> Unit,
    onDeleteIncomeSource: (IncomeSourceEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current
    val accentColor = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val sheetCorner = if (isNothing) 20.dp else 28.dp
    val buttonCorner = if (isNothing) 8.dp else 14.dp
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif
    val accountMap = remember(accounts) { accounts.associateBy { it.id } }

    var bufferText by remember(initialSafetyBuffer) {
        mutableStateOf(String.format(Locale.US, "%.0f", initialSafetyBuffer))
    }
    var newTitle by remember { mutableStateOf("") }
    var newAmountText by remember { mutableStateOf("") }
    var newPayDayText by remember { mutableStateOf("26") }
    var selectedAccountId by remember(accounts) {
        mutableStateOf(accounts.firstOrNull { it.type == "CHECKING" }?.id ?: accounts.firstOrNull()?.id)
    }
    var selectedIncomeKind by remember { mutableStateOf("FIXED") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = sheetCorner, topEnd = sheetCorner)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothing) "INCOME & SAFETY BUFFER" else "Manage Income & Buffer",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Configure net monthly inflows and minimum cash cushion",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            // Safety Buffer Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = bufferText,
                    onValueChange = { bufferText = it },
                    label = { Text("Safety Buffer ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val parsed = bufferText.replace(",", ".").trim().toDoubleOrNull()
                        if (parsed != null && parsed >= 0.0) {
                            onSaveSafetyBuffer(parsed)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.height(54.dp)
                ) {
                    Text(
                        text = if (isNothing) "SAVE" else "Update",
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            Text(
                text = if (isNothing) "ADD INCOME SOURCE" else "Add Recurring Monthly Income",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = newTitle,
                onValueChange = { newTitle = it },
                label = { Text("Income Label") },
                placeholder = { Text("e.g., Salary, Freelance, Bonus") },
                singleLine = true,
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = newAmountText,
                    onValueChange = { newAmountText = it },
                    label = { Text("Net Monthly ($currencySymbol)") },
                    placeholder = { Text("3200") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = newPayDayText,
                    onValueChange = { newPayDayText = it },
                    label = { Text("Pay Day") },
                    placeholder = { Text("26") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.weight(0.9f)
                )
            }

            if (accounts.isNotEmpty()) {
                Text(
                    text = "Deposit Target Account",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = acc.id },
                            label = {
                                Text(CashFlowForecastEngine.formatAccountLabelWithLinkedCards(acc, cards))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentColor.copy(alpha = 0.16f)
                            )
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedIncomeKind == "FIXED",
                    onClick = { selectedIncomeKind = "FIXED" },
                    label = { Text("Fixed (e.g. Rent)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor.copy(alpha = 0.16f)
                    )
                )
                FilterChip(
                    selected = selectedIncomeKind == "VARIABLE_RECURRING",
                    onClick = { selectedIncomeKind = "VARIABLE_RECURRING" },
                    label = { Text("Variable (Salary/Voucher)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor.copy(alpha = 0.16f)
                    )
                )
            }

            val parsedNewAmount = newAmountText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
            val canAddIncome = newTitle.isNotBlank() && parsedNewAmount > 0.0
            Button(
                onClick = {
                    val day = newPayDayText.trim().toIntOrNull()?.coerceIn(1, 28) ?: 26
                    onAddIncomeSource(
                        newTitle.trim(),
                        parsedNewAmount,
                        day,
                        selectedAccountId,
                        selectedIncomeKind
                    )
                    newTitle = ""
                    newAmountText = ""
                },
                enabled = canAddIncome,
                colors = ButtonDefaults.buttonColors(
                    containerColor = WarmEmerald,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isNothing) "ADD INCOME SOURCE" else "Add Income Source",
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
            }

            if (incomeSources.isNotEmpty()) {
                Text(
                    text = if (isNothing) "CONFIGURED INFLOWS (${incomeSources.size})" else "Configured Income Sources",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    incomeSources.forEach { source ->
                        val targetName = source.targetAccountId?.let { accountMap[it]?.name }
                        val kindLabel = if (source.incomeKind == "FIXED") "Fixed" else "Variable"
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Switch(
                                    checked = source.isActive,
                                    onCheckedChange = { onToggleIncomeActive(source) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = source.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = buildString {
                                            append("${CurrencyFormatConfig.format(source.monthlyAmount, currencySymbol)} • Day ${source.payDayOfMonth} • $kindLabel")
                                            if (targetName != null) append(" -> $targetName")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteIncomeSource(source) }) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete ${source.title}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
