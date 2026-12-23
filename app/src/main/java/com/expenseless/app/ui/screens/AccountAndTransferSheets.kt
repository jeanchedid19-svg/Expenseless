package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.LoanEntity
import com.expenseless.app.data.TrackedStockEntity
import com.expenseless.app.domain.CashFlowForecastEngine
import com.expenseless.app.domain.DeferredCardStatementSummary
import com.expenseless.app.domain.StockMarketParser
import com.expenseless.app.domain.WealthAssetBreakdownCalculator
import com.expenseless.app.ui.theme.CurrencyFormatConfig
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManageAccountSheet(
    editingAccount: AccountEntity?,
    cards: List<CardEntity> = emptyList(),
    accounts: List<AccountEntity> = emptyList(),
    loans: List<LoanEntity> = emptyList(),
    onSave: (
        name: String,
        type: String,
        balance: Double,
        minimumBuffer: Double,
        targetBalance: Double?,
        apyPercent: Double?,
        colorHex: String,
        existingId: String?,
        linkedCardIds: Set<String>,
        regulatedCapAmount: Double?,
        ytdInterestSeed: Double,
        openedDateEpochDay: Long?
    ) -> Unit,
    onSaveExtended: ((
        name: String,
        type: String,
        balance: Double,
        minimumBuffer: Double,
        targetBalance: Double?,
        apyPercent: Double?,
        colorHex: String,
        existingId: String?,
        linkedCardIds: Set<String>,
        regulatedCapAmount: Double?,
        ytdInterestSeed: Double,
        openedDateEpochDay: Long?,
        assetClass: String,
        currency: String,
        linkedLoanId: String?,
        valuationDateEpochDay: Long?,
        notes: String
    ) -> Unit)? = null,
    onDelete: ((AccountEntity) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current
    val primaryAccent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val sheetCorner = if (isNothing) 20.dp else 28.dp
    val buttonCorner = if (isNothing) 8.dp else 14.dp
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif
    val accountNameMap = remember(accounts) { accounts.associate { it.id to it.name } }

    var name by remember(editingAccount) { mutableStateOf(editingAccount?.name ?: "") }
    var type by remember(editingAccount) { mutableStateOf(editingAccount?.type ?: "CHECKING") }
    var balanceText by remember(editingAccount) {
        mutableStateOf(
            editingAccount?.let { String.format(Locale.US, "%.2f", it.balance) } ?: "0.00"
        )
    }
    var bufferText by remember(editingAccount) {
        mutableStateOf(
            editingAccount?.let { String.format(Locale.US, "%.0f", it.minimumBuffer) } ?: "300"
        )
    }
    var targetText by remember(editingAccount) {
        mutableStateOf(
            editingAccount?.targetBalance?.let { String.format(Locale.US, "%.0f", it) } ?: ""
        )
    }
    var apyText by remember(editingAccount) {
        mutableStateOf(
            editingAccount?.apyPercent?.let { String.format(Locale.US, "%.2f", it) } ?: ""
        )
    }
    var regulatedCapText by remember(editingAccount) {
        mutableStateOf(
            editingAccount?.regulatedCapAmount?.let { String.format(Locale.US, "%.0f", it) } ?: ""
        )
    }
    var ytdSeedText by remember(editingAccount) {
        mutableStateOf(
            editingAccount?.ytdInterestSeed?.takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.2f", it) } ?: ""
        )
    }
    var openedDateText by remember(editingAccount) {
        mutableStateOf(
            editingAccount?.openedDateEpochDay?.let { LocalDate.ofEpochDay(it).toString() } ?: ""
        )
    }
    var assetClass by remember(editingAccount) {
        mutableStateOf(editingAccount?.assetClass ?: "STANDARD")
    }
    var currency by remember(editingAccount) {
        mutableStateOf(editingAccount?.currency ?: "EUR")
    }
    var linkedLoanId by remember(editingAccount) {
        mutableStateOf(editingAccount?.linkedLoanId)
    }
    var valuationDateText by remember(editingAccount) {
        mutableStateOf(
            editingAccount?.valuationDateEpochDay?.let { LocalDate.ofEpochDay(it).toString() } ?: ""
        )
    }
    var notesText by remember(editingAccount) {
        mutableStateOf(editingAccount?.notes.orEmpty())
    }
    var selectedCardIds by remember(editingAccount, cards) {
        mutableStateOf(
            if (editingAccount != null) {
                cards.filter { it.linkedAccountId == editingAccount.id }.map { it.id }.toSet()
            } else {
                emptySet()
            }
        )
    }
    val hasCrossAccountReassignment = remember(selectedCardIds, cards, editingAccount) {
        cards.any { card ->
            card.id in selectedCardIds &&
                !card.linkedAccountId.isNullOrBlank() &&
                card.linkedAccountId != editingAccount?.id
        }
    }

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
                Text(
                    text = if (editingAccount == null) "Add Account or Vault" else "Rename & Edit Account",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Account Name") },
                placeholder = { Text("e.g., Main Checking, High-Yield Savings") },
                singleLine = true,
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Account Type",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("CHECKING", "SAVINGS", "VOUCHER", "INVESTMENT").forEach { option ->
                    FilterChip(
                        selected = type == option,
                        onClick = { type = option },
                        label = { Text(option) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryAccent.copy(alpha = 0.16f)
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = { Text("Current Balance") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = bufferText,
                    onValueChange = { bufferText = it },
                    label = { Text("Min Buffer") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.weight(1f)
                )
            }

            if (type == "SAVINGS" || type == "INVESTMENT") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = { Text("Goal Target (opt.)") },
                        placeholder = { Text("10000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = apyText,
                        onValueChange = { apyText = it },
                        label = { Text("APY % (opt.)") },
                        placeholder = { Text("2.4") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = regulatedCapText,
                        onValueChange = { regulatedCapText = it },
                        label = { Text("Regulated Cap (opt.)") },
                        placeholder = { Text("22950") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ytdSeedText,
                        onValueChange = { ytdSeedText = it },
                        label = { Text("YTD Seed (opt.)") },
                        placeholder = { Text("0.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val parsedBalance = balanceText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
            val parsedBuffer = bufferText.replace(",", ".").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val parsedTarget = targetText.replace(",", ".").trim().toDoubleOrNull()?.takeIf { it > 0.0 }
            val parsedApy = apyText.replace(",", ".").trim().toDoubleOrNull()?.takeIf { it >= 0.0 }
            val parsedRegulatedCap = regulatedCapText.replace(",", ".").trim().toDoubleOrNull()?.takeIf { it > 0.0 }
            val parsedYtdSeed = ytdSeedText.replace(",", ".").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val parsedOpenedEpochDay = openedDateText.trim().takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { LocalDate.parse(raw).toEpochDay() }.getOrNull()
            }

            if (type == "INVESTMENT") {
                OutlinedTextField(
                    value = openedDateText,
                    onValueChange = { openedDateText = it },
                    label = { Text("Account Opening Date (PEA 5y countdown)") },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = "Asset Class",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WealthAssetBreakdownCalculator.SUPPORTED_ASSET_CLASSES.forEach { cls ->
                    FilterChip(
                        selected = assetClass == cls,
                        onClick = { assetClass = cls },
                        label = { Text(cls.replace("_", " "), style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryAccent.copy(alpha = 0.16f)
                        )
                    )
                }
            }
            Text(
                text = "Account Currency",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WealthAssetBreakdownCalculator.SUPPORTED_CURRENCIES.forEach { cur ->
                    FilterChip(
                        selected = currency == cur,
                        onClick = { currency = cur },
                        label = { Text(cur, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryAccent.copy(alpha = 0.16f)
                        )
                    )
                }
            }
            if (assetClass == "REAL_ESTATE" || assetClass == "SCPI") {
                if (loans.isNotEmpty()) {
                    Text(
                        text = "Linked Mortgage / Loan (Home Equity)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = linkedLoanId == null,
                            onClick = { linkedLoanId = null },
                            label = { Text("None", style = MaterialTheme.typography.labelSmall) }
                        )
                        loans.forEach { loan ->
                            FilterChip(
                                selected = linkedLoanId == loan.id,
                                onClick = { linkedLoanId = loan.id },
                                label = { Text(loan.title, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = valuationDateText,
                    onValueChange = { valuationDateText = it },
                    label = { Text("Valuation Date (opt.)") },
                    placeholder = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedTextField(
                value = notesText,
                onValueChange = { notesText = it },
                label = { Text("Notes (opt.)") },
                singleLine = true,
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.fillMaxWidth()
            )
            val parsedValuationEpochDay = valuationDateText.trim().takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { LocalDate.parse(raw).toEpochDay() }.getOrNull()
            }
            val defaultColor = when (type) {
                "SAVINGS" -> "#10B981"
                "VOUCHER" -> "#FF5A5F"
                "INVESTMENT" -> "#6366F1"
                else -> "#1E293B"
            }

            if (cards.isNotEmpty()) {
                Text(
                    text = if (isNothing) "LINKED PAYMENT CARDS" else "Linked Payment Cards",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    cards.forEach { card ->
                        val otherAccName = card.linkedAccountId
                            ?.takeIf { it != editingAccount?.id }
                            ?.let { accountNameMap[it] }
                        val chipLabel = if (otherAccName != null) {
                            "${card.name} · currently $otherAccName"
                        } else {
                            card.name
                        }
                        val isSelected = card.id in selectedCardIds
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCardIds = if (isSelected) {
                                    selectedCardIds - card.id
                                } else {
                                    selectedCardIds + card.id
                                }
                            },
                            label = { Text(chipLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = primaryAccent.copy(alpha = 0.16f)
                            )
                        )
                    }
                }
                if (hasCrossAccountReassignment) {
                    Text(
                        text = "Reassigned cards apply going forward only. Reconcile affected account balances after saving if needed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmAmber
                    )
                }
            }

            Button(
                onClick = {
                    val safeCap = if (type == "SAVINGS" || assetClass == "PEA") parsedRegulatedCap else null
                    val safeSeed = if (type == "SAVINGS") parsedYtdSeed else 0.0
                    val safeOpened = if (type == "INVESTMENT" || assetClass == "PEA") parsedOpenedEpochDay else null
                    if (onSaveExtended != null) {
                        onSaveExtended(
                            name.trim(),
                            type,
                            parsedBalance,
                            parsedBuffer,
                            parsedTarget,
                            parsedApy,
                            editingAccount?.colorHex ?: defaultColor,
                            editingAccount?.id,
                            selectedCardIds,
                            safeCap,
                            safeSeed,
                            safeOpened,
                            assetClass,
                            currency,
                            if (assetClass == "REAL_ESTATE" || assetClass == "SCPI") linkedLoanId else null,
                            if (assetClass == "REAL_ESTATE" || assetClass == "SCPI") parsedValuationEpochDay else null,
                            notesText.trim()
                        )
                    } else {
                        onSave(
                            name.trim(),
                            type,
                            parsedBalance,
                            parsedBuffer,
                            parsedTarget,
                            parsedApy,
                            editingAccount?.colorHex ?: defaultColor,
                            editingAccount?.id,
                            selectedCardIds,
                            safeCap,
                            safeSeed,
                            safeOpened
                        )
                    }
                    onDismiss()
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = primaryAccent,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isNothing) "SAVE ACCOUNT" else "Save Account",
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
            }

            if (editingAccount != null && onDelete != null) {
                OutlinedButton(
                    onClick = {
                        onDelete(editingAccount)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = WarmCoral)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete Account", color = WarmCoral)
                }
            }
        }
    }
}

@Composable
fun ReconcileAccountDialog(
    account: AccountEntity,
    currencySymbol: String,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var balanceText by remember(account) {
        mutableStateOf(String.format(Locale.US, "%.2f", account.balance))
    }
    val parsedNew = balanceText.replace(",", ".").trim().toDoubleOrNull()
    val delta = parsedNew?.let { it - account.balance }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Reconcile ${account.name}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current recorded balance: ${CurrencyFormatConfig.format(account.balance, currencySymbol)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = { Text("Actual Bank Balance ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (delta != null) {
                    val sign = if (delta >= 0.0) "+" else ""
                    Text(
                        text = "Adjustment delta: $sign${CurrencyFormatConfig.format(delta, currencySymbol)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (delta >= 0.0) WarmEmerald else WarmCoral,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedNew != null) {
                        onConfirm(parsedNew)
                        onDismiss()
                    }
                },
                enabled = parsedNew != null
            ) {
                Text("Update Balance")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InternalTransferSheet(
    accounts: List<AccountEntity>,
    currencySymbol: String,
    onExecuteTransfer: (
        fromAccountId: String,
        toAccountId: String,
        amount: Double,
        date: LocalDate,
        note: String,
        kind: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current
    val primaryAccent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val sheetCorner = if (isNothing) 20.dp else 28.dp
    val buttonCorner = if (isNothing) 8.dp else 14.dp
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif

    var fromId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id ?: "") }
    var toId by remember(accounts) { mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id ?: "") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("TRANSFER") }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val fromAcc = accounts.firstOrNull { it.id == fromId }
    val toAcc = accounts.firstOrNull { it.id == toId }
    val involvesSavings = fromAcc?.type == "SAVINGS" || toAcc?.type == "SAVINGS"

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
                Text(
                    text = if (isNothing) "INTERNAL TRANSFER" else "Internal Transfer",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            Text("From Account", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.forEach { acc ->
                    FilterChip(
                        selected = fromId == acc.id,
                        onClick = { fromId = acc.id },
                        label = { Text("${acc.name} (${CurrencyFormatConfig.format(acc.balance, currencySymbol)})") }
                    )
                }
            }

            Text("To Account", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.filter { it.id != fromId }.forEach { acc ->
                    FilterChip(
                        selected = toId == acc.id,
                        onClick = {
                            toId = acc.id
                            if (acc.type == "INVESTMENT") kind = "INVESTMENT_CONTRIBUTION"
                        },
                        label = { Text(acc.name) }
                    )
                }
            }

            if (involvesSavings) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WarmEmerald.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, WarmEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = WarmEmerald, modifier = Modifier.size(16.dp))
                        Text(
                            text = CashFlowForecastEngine.livretAQuinzaineHint(selectedDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmEmerald
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount ($currencySymbol)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = kind == "TRANSFER",
                    onClick = { kind = "TRANSFER" },
                    label = { Text("Transfer") }
                )
                FilterChip(
                    selected = kind == "INVESTMENT_CONTRIBUTION",
                    onClick = { kind = "INVESTMENT_CONTRIBUTION" },
                    label = { Text("Investment Contribution") }
                )
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Date: ${selectedDate.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US))}")
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.fillMaxWidth()
            )

            val parsedAmount = amountText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
            val canSubmit = parsedAmount > 0.0 && fromId.isNotBlank() && toId.isNotBlank() && fromId != toId
            Button(
                onClick = {
                    onExecuteTransfer(fromId, toId, parsedAmount, selectedDate, note, kind)
                    onDismiss()
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = primaryAccent, contentColor = Color.White),
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isNothing) "RECORD TRANSFER" else "Record Transfer",
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        selectedDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
fun SettleCardStatementDialog(
    statement: DeferredCardStatementSummary,
    linkedAccountName: String,
    currencySymbol: String,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var amountText by remember(statement) {
        mutableStateOf(String.format(Locale.US, "%.2f", statement.unsettledAmount))
    }
    val parsed = amountText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Settle ${statement.card.name} Statement",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Statement ${statement.windowLabel} • Debits $linkedAccountName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Settlement Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsed > 0.0) {
                        onConfirm(parsed)
                        onDismiss()
                    }
                },
                enabled = parsed > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = WarmCoral, contentColor = Color.White)
            ) {
                Text("Settle Statement")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddIncomeEntryDialog(
    accounts: List<AccountEntity>,
    cards: List<CardEntity> = emptyList(),
    currencySymbol: String,
    onConfirm: (
        title: String,
        amount: Double,
        date: LocalDate,
        targetAccountId: String?,
        notes: String,
        markReceivedImmediately: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var targetAccountId by remember(accounts) { mutableStateOf(accounts.firstOrNull { it.type == "CHECKING" }?.id ?: accounts.firstOrNull()?.id) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var markReceived by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Add One-Off Income", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Label (e.g., Bonus, Tax Refund)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Date: ${selectedDate.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US))}")
                }
                if (accounts.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        accounts.forEach { acc ->
                            FilterChip(
                                selected = targetAccountId == acc.id,
                                onClick = { targetAccountId = acc.id },
                                label = {
                                    Text(CashFlowForecastEngine.formatAccountLabelWithLinkedCards(acc, cards))
                                }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Already received today", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = markReceived, onCheckedChange = { markReceived = it })
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amt = amountText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    onConfirm(title.trim(), amt, selectedDate, targetAccountId, notes, markReceived)
                    onDismiss()
                },
                enabled = title.isNotBlank() && amt > 0.0
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        selectedDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarkIncomeReceivedDialog(
    entry: IncomeEntryEntity,
    targetAccountName: String,
    currencySymbol: String,
    onConfirm: (actualAmount: Double, receivedDate: LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    var actualText by remember(entry) {
        mutableStateOf(String.format(Locale.US, "%.2f", entry.expectedAmount))
    }
    var receivedDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Mark Income Received", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${entry.title} -> credits $targetAccountName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = actualText,
                    onValueChange = { actualText = it },
                    label = { Text("Actual Received Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Received on ${receivedDate.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US))}")
                }
            }
        },
        confirmButton = {
            val parsed = actualText.replace(",", ".").trim().toDoubleOrNull()
            Button(
                onClick = {
                    if (parsed != null && parsed >= 0.0) {
                        onConfirm(parsed, receivedDate)
                        onDismiss()
                    }
                },
                enabled = parsed != null && parsed >= 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = WarmEmerald, contentColor = Color.White)
            ) {
                Text("Confirm & Credit")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = receivedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        receivedDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardSettlementConfigDialog(
    card: CardEntity,
    accounts: List<AccountEntity>,
    onSave: (CardEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember(card) { mutableStateOf(card.settlementMode) }
    var cutoffText by remember(card) { mutableStateOf(card.billingCutoffDay.toString()) }
    var debitDayText by remember(card) { mutableStateOf(card.debitDayOfMonth.toString()) }
    var linkedAccountId by remember(card) { mutableStateOf(card.linkedAccountId) }
    var rewardProgramText by remember(card) { mutableStateOf(card.rewardProgramName.orEmpty()) }
    var pointsPerEurText by remember(card) { mutableStateOf(if (card.pointsPerEuro > 0.0) card.pointsPerEuro.toString() else "") }
    var pointValueText by remember(card) { mutableStateOf(if (card.pointValueEur > 0.0) card.pointValueEur.toString() else "") }
    var annualFeeText by remember(card) { mutableStateOf(if (card.annualFeeEur > 0.0) card.annualFeeEur.toString() else "") }
    var renewalMonthText by remember(card) { mutableStateOf(card.annualFeeRenewalMonth?.toString() ?: "") }
    val linkChanged = linkedAccountId != card.linkedAccountId

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Card Timing, Link & Rewards: ${card.name}", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Settlement Behavior",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("IMMEDIATE", "DEFERRED_MONTHLY", "RINGFENCED").forEach { option ->
                        FilterChip(
                            selected = mode == option,
                            onClick = { mode = option },
                            label = {
                                Text(
                                    when (option) {
                                        "DEFERRED_MONTHLY" -> "Deferred"
                                        "RINGFENCED" -> "Ring-fenced"
                                        else -> "Immediate"
                                    }
                                )
                            }
                        )
                    }
                }

                if (mode == "DEFERRED_MONTHLY") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cutoffText,
                            onValueChange = { cutoffText = it },
                            label = { Text("Cutoff Day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = debitDayText,
                            onValueChange = { debitDayText = it },
                            label = { Text("Debit Day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text(
                    text = "Linked Account",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = linkedAccountId == null,
                        onClick = { linkedAccountId = null },
                        label = { Text("Unlinked (Track Only)") }
                    )
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = linkedAccountId == acc.id,
                            onClick = { linkedAccountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }

                if (linkChanged) {
                    Text(
                        text = "Applies going forward only — reconcile affected account balances if needed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmAmber
                    )
                }

                Text(
                    text = "Rewards & Annual Fee (Optional)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = rewardProgramText,
                    onValueChange = { rewardProgramText = it },
                    label = { Text("Program Name (e.g. Membership Rewards)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pointsPerEurText,
                        onValueChange = { pointsPerEurText = it },
                        label = { Text("Pts / €") },
                        placeholder = { Text("1.0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pointValueText,
                        onValueChange = { pointValueText = it },
                        label = { Text("€ / Pt") },
                        placeholder = { Text("0.01") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = annualFeeText,
                        onValueChange = { annualFeeText = it },
                        label = { Text("Annual Fee €") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = renewalMonthText,
                        onValueChange = { renewalMonthText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Renewal Mo (1-12)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cutoff = cutoffText.trim().toIntOrNull()?.coerceIn(1, 31) ?: card.billingCutoffDay
                    val debitDay = debitDayText.trim().toIntOrNull()?.coerceIn(1, 28) ?: card.debitDayOfMonth
                    onSave(
                        card.copy(
                            settlementMode = mode,
                            billingCutoffDay = cutoff,
                            debitDayOfMonth = debitDay,
                            linkedAccountId = linkedAccountId,
                            rewardProgramName = rewardProgramText.trim().takeIf { it.isNotEmpty() },
                            pointsPerEuro = pointsPerEurText.replace(",", ".").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            pointValueEur = pointValueText.replace(",", ".").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            annualFeeEur = annualFeeText.replace(",", ".").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            annualFeeRenewalMonth = renewalMonthText.trim().toIntOrNull()?.coerceIn(1, 12)
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddCardDialog(
    initialName: String = "",
    accounts: List<AccountEntity>,
    onConfirm: (
        name: String,
        settlementMode: String,
        cutoffDay: Int,
        debitDay: Int,
        linkedAccountId: String?,
        createMatchingAccount: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var mode by remember { mutableStateOf("IMMEDIATE") }
    var cutoffText by remember { mutableStateOf("25") }
    var debitDayText by remember { mutableStateOf("2") }
    var linkedAccountId by remember { mutableStateOf<String?>(null) }
    var createMatchingAccount by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Add Payment Card", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Card Name") },
                    placeholder = { Text("e.g., BoursoBank, Swile, AMEX") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Settlement Behavior",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("IMMEDIATE", "DEFERRED_MONTHLY", "RINGFENCED").forEach { option ->
                        FilterChip(
                            selected = mode == option,
                            onClick = { mode = option },
                            label = {
                                Text(
                                    when (option) {
                                        "DEFERRED_MONTHLY" -> "Deferred"
                                        "RINGFENCED" -> "Ring-fenced"
                                        else -> "Immediate"
                                    }
                                )
                            }
                        )
                    }
                }

                if (mode == "DEFERRED_MONTHLY") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cutoffText,
                            onValueChange = { cutoffText = it },
                            label = { Text("Cutoff Day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = debitDayText,
                            onValueChange = { debitDayText = it },
                            label = { Text("Debit Day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Create matching account",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    Switch(
                        checked = createMatchingAccount,
                        onCheckedChange = { createMatchingAccount = it }
                    )
                }

                if (!createMatchingAccount) {
                    Text(
                        text = "Linked Account",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = linkedAccountId == null,
                            onClick = { linkedAccountId = null },
                            label = { Text("Unlinked (Track Only)") }
                        )
                        accounts.forEach { acc ->
                            FilterChip(
                                selected = linkedAccountId == acc.id,
                                onClick = { linkedAccountId = acc.id },
                                label = { Text(acc.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cutoff = cutoffText.trim().toIntOrNull()?.coerceIn(1, 31) ?: 25
                    val debitDay = debitDayText.trim().toIntOrNull()?.coerceIn(1, 28) ?: 2
                    onConfirm(
                        name.trim(),
                        mode,
                        cutoff,
                        debitDay,
                        if (createMatchingAccount) null else linkedAccountId,
                        createMatchingAccount
                    )
                    onDismiss()
                },
                enabled = name.isNotBlank()
            ) {
                Text("Add Card")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditExpectedIncomeDialog(
    entry: IncomeEntryEntity,
    accounts: List<AccountEntity>,
    cards: List<CardEntity> = emptyList(),
    currencySymbol: String,
    onConfirm: (
        title: String,
        expectedAmount: Double,
        expectedDate: LocalDate,
        targetAccountId: String?,
        notes: String,
        updateSourceDefault: Boolean
    ) -> Unit,
    onDelete: ((IncomeEntryEntity) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isNothing = LocalIsNothingTheme.current
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif
    var title by remember(entry) { mutableStateOf(entry.title) }
    var amountText by remember(entry) {
        mutableStateOf(String.format(Locale.US, "%.2f", entry.expectedAmount))
    }
    var expectedDate by remember(entry) {
        mutableStateOf(LocalDate.ofEpochDay(entry.expectedDateEpochDay))
    }
    var targetAccountId by remember(entry) { mutableStateOf(entry.targetAccountId) }
    var notes by remember(entry) {
        val cleaned = if (entry.notes == "Recurring fixed" || entry.notes == "Recurring variable") {
            ""
        } else {
            entry.notes
        }
        mutableStateOf(cleaned)
    }
    var updateSourceDefault by remember(entry) { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedAmount = amountText.replace(",", ".").trim().toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isNothing) "EDIT EXPECTED INCOME" else "Edit Expected Income",
                fontFamily = titleFont,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Expected Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Expected: ${expectedDate.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.US))}")
                }
                if (accounts.isNotEmpty()) {
                    Text(
                        text = "Target Account",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        accounts.forEach { acc ->
                            FilterChip(
                                selected = targetAccountId == acc.id,
                                onClick = { targetAccountId = acc.id },
                                label = {
                                    Text(CashFlowForecastEngine.formatAccountLabelWithLinkedCards(acc, cards))
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note (e.g., 18 worked days, bonus)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (entry.sourceId != null) {
                    Text(
                        text = "Applies to this month only (keeps recurring template unchanged).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Also update default recurring amount",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = updateSourceDefault,
                            onCheckedChange = { updateSourceDefault = it }
                        )
                    }
                } else if (onDelete != null) {
                    TextButton(
                        onClick = {
                            onDelete(entry)
                            onDismiss()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = WarmCoral,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete One-Off Entry", color = WarmCoral)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedAmount != null && parsedAmount > 0.0 && title.isNotBlank()) {
                        onConfirm(
                            title.trim(),
                            parsedAmount,
                            expectedDate,
                            targetAccountId,
                            notes.trim(),
                            updateSourceDefault
                        )
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank() && parsedAmount != null && parsedAmount > 0.0
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = expectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        expectedDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditHoldingDialog(
    stock: TrackedStockEntity,
    accounts: List<AccountEntity>,
    currencySymbol: String,
    onConfirm: (sharesOwned: Double, averageBuyPrice: Double, holdingAccountId: String?) -> Unit,
    onTargetAllocationChange: ((Double?) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isNothing = LocalIsNothingTheme.current
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif
    var sharesText by remember(stock) {
        mutableStateOf(
            if (stock.sharesOwned > 0.0) {
                String.format(Locale.US, "%.4f", stock.sharesOwned).trimEnd('0').trimEnd('.')
            } else {
                ""
            }
        )
    }
    var pruText by remember(stock) {
        mutableStateOf(
            when {
                stock.averageBuyPrice > 0.0 -> String.format(Locale.US, "%.2f", stock.averageBuyPrice)
                stock.lastPrice > 0.0 -> String.format(Locale.US, "%.2f", stock.lastPrice)
                else -> ""
            }
        )
    }
    var holdingAccountId by remember(stock) { mutableStateOf(stock.holdingAccountId) }
    var targetAllocText by remember(stock) {
        mutableStateOf(
            stock.targetAllocationPercent?.let {
                String.format(Locale.US, "%.1f", it).trimEnd('0').trimEnd('.')
            } ?: ""
        )
    }
    val parsedTargetAlloc = targetAllocText.replace(",", ".").trim().toDoubleOrNull()?.coerceIn(0.0, 100.0)
    val sortedAccounts = remember(accounts) {
        accounts.sortedBy { if (it.type == "INVESTMENT") 0 else 1 }
    }

    val parsedShares = sharesText.replace(",", ".").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val parsedPru = pruText.replace(",", ".").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val effectivePrice = if (stock.lastPrice > 0.0) stock.lastPrice else parsedPru
    val costBasis = parsedShares * parsedPru
    val marketVal = parsedShares * effectivePrice
    val unrealizedPnl = marketVal - costBasis
    val unrealizedPct = if (costBasis > 0.0) (unrealizedPnl / costBasis) * 100.0 else 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isNothing) "EDIT HOLDING // ${stock.symbol}" else "Edit Holding: ${stock.symbol}",
                fontFamily = titleFont,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stock.displayName + if (stock.lastPrice > 0.0) {
                        " • Current ${StockMarketParser.formatPriceWithCurrency(stock.lastPrice, stock.currency)}"
                    } else {
                        ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sharesText,
                        onValueChange = { sharesText = it },
                        label = { Text("Shares Owned") },
                        placeholder = { Text("e.g. 5.2") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pruText,
                        onValueChange = { pruText = it },
                        label = { Text("Avg Buy (${stock.currency})") },
                        placeholder = { Text("PRU") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = targetAllocText,
                    onValueChange = { targetAllocText = it },
                    label = { Text("Target Allocation % (opt.)") },
                    placeholder = { Text("e.g. 60.0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (sortedAccounts.isNotEmpty()) {
                    Text(
                        text = "Account Wrapper (PEA, CTO, Vault)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = holdingAccountId == null,
                            onClick = { holdingAccountId = null },
                            label = { Text("Generic / Unassigned") }
                        )
                        sortedAccounts.forEach { acc ->
                            FilterChip(
                                selected = holdingAccountId == acc.id,
                                onClick = { holdingAccountId = acc.id },
                                label = { Text(acc.name) }
                            )
                        }
                    }
                }

                if (parsedShares > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Position Value: ${StockMarketParser.formatPriceWithCurrency(marketVal, stock.currency)} • Cost Basis: ${StockMarketParser.formatPriceWithCurrency(costBasis, stock.currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val pnlSign = if (unrealizedPnl >= 0.0) "+" else ""
                            Text(
                                text = "Unrealized P&L: $pnlSign${StockMarketParser.formatPriceWithCurrency(unrealizedPnl, stock.currency)} ($pnlSign${String.format(Locale.US, "%.2f%%", unrealizedPct)})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (unrealizedPnl >= 0.0) WarmEmerald else WarmCoral
                            )
                        }
                    }
                }

                if (stock.sharesOwned > 0.0) {
                    TextButton(
                        onClick = {
                            onConfirm(0.0, 0.0, null)
                            onDismiss()
                        }
                    ) {
                        Text("Clear Holding Position", color = WarmCoral)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(parsedShares, parsedPru, holdingAccountId)
                    onTargetAllocationChange?.invoke(parsedTargetAlloc)
                    onDismiss()
                }
            ) {
                Text("Save Holding")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
