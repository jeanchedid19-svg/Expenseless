package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.data.LoanEntity
import com.expenseless.app.data.RentalPropertyEntity
import com.expenseless.app.data.SubscriptionEntity
import com.expenseless.app.domain.CardRewardsSummary
import com.expenseless.app.domain.RentalHubSummary
import com.expenseless.app.ui.components.formatMaskedAmount
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RentalPropertyHubSheet(
    rentalHubSummary: RentalHubSummary,
    incomeSources: List<IncomeSourceEntity>,
    loans: List<LoanEntity>,
    currencySymbol: String,
    onSaveProperty: (
        name: String,
        addressNote: String,
        purchasePrice: Double,
        linkedIncomeSourceId: String?,
        linkedLoanId: String?,
        monthlyCondoFees: Double,
        annualPropertyTax: Double,
        annualInsurance: Double,
        isActive: Boolean,
        existingId: String?
    ) -> Unit,
    onDeleteProperty: (RentalPropertyEntity) -> Unit,
    onReportStatus: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current
    val primaryAccent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif
    val clipboardManager = LocalClipboardManager.current

    var showEditor by remember { mutableStateOf(false) }
    var editingProperty by remember { mutableStateOf<RentalPropertyEntity?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Apartment, contentDescription = null, tint = primaryAccent)
                    Text(
                        text = if (isNothing) "SUIVI LOCATIF // RENTAL HUB" else "Rental Property Hub",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = {
                        editingProperty = null
                        showEditor = true
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Property")
                }
            }

            // Portfolio Summary KPIs
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val netColor = if (rentalHubSummary.totalMonthlyNetCashFlow >= 0.0) WarmEmerald else WarmCoral
                    val sign = if (rentalHubSummary.totalMonthlyNetCashFlow >= 0.0) "+" else ""
                    Text(
                        text = "Monthly Net Cash Flow: $sign${formatMaskedAmount(rentalHubSummary.totalMonthlyNetCashFlow, currencySymbol)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = netColor
                    )
                    Text(
                        text = "Annual Rent ${formatMaskedAmount(rentalHubSummary.totalAnnualGrossRent, currencySymbol)} • Deductible ${formatMaskedAmount(rentalHubSummary.totalAnnualDeductibleExpenses, currencySymbol)} • Avg Net Yield ${String.format(Locale.US, "%.2f%%", rentalHubSummary.averageNetYieldPercent)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (rentalHubSummary.properties.isEmpty()) {
                Text(
                    text = "Add a rental property to track rent inflows vs. mortgage, condo fees, taxe foncière, insurance, and repair transactions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                rentalHubSummary.properties.forEach { item ->
                    val prop = item.property
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prop.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (prop.addressNote.isNotBlank()) {
                                        Text(
                                            text = prop.addressNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(item.taxPrepSummary))
                                            onReportStatus("Copied ${prop.name} annual tax-prep summary")
                                        }
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Tax Prep", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            editingProperty = prop
                                            showEditor = true
                                        }
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Property", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteProperty(prop) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Property", modifier = Modifier.size(18.dp), tint = WarmCoral)
                                    }
                                }
                            }

                            val cashFlowSign = if (item.monthlyNetCashFlow >= 0.0) "+" else ""
                            Text(
                                text = "Rent ${formatMaskedAmount(item.monthlyGrossRent, currencySymbol)}/mo • Net $cashFlowSign${formatMaskedAmount(item.monthlyNetCashFlow, currencySymbol)}/mo",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (item.monthlyNetCashFlow >= 0.0) WarmEmerald else WarmCoral
                            )
                            Text(
                                text = "Gross Yield ${String.format(Locale.US, "%.2f%%", item.grossYieldPercent)} • Net Yield ${String.format(Locale.US, "%.2f%%", item.netYieldPercent)} • Repairs YTD ${formatMaskedAmount(item.repairsYtd, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Outflows/mo: Mortgage ${formatMaskedAmount(item.monthlyMortgage, currencySymbol)}, Condo ${formatMaskedAmount(item.monthlyCondoFees, currencySymbol)}, Tax+Ins ${formatMaskedAmount(item.monthlyAmortizedTax + item.monthlyAmortizedInsurance, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Done")
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showEditor) {
        RentalPropertyEditorDialog(
            editing = editingProperty,
            incomeSources = incomeSources,
            loans = loans,
            onSave = { name, note, price, srcId, loanId, condo, tax, ins ->
                onSaveProperty(
                    name,
                    note,
                    price,
                    srcId,
                    loanId,
                    condo,
                    tax,
                    ins,
                    true,
                    editingProperty?.id
                )
                showEditor = false
            },
            onDismiss = { showEditor = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RentalPropertyEditorDialog(
    editing: RentalPropertyEntity?,
    incomeSources: List<IncomeSourceEntity>,
    loans: List<LoanEntity>,
    onSave: (
        name: String,
        addressNote: String,
        purchasePrice: Double,
        linkedIncomeSourceId: String?,
        linkedLoanId: String?,
        monthlyCondoFees: Double,
        annualPropertyTax: Double,
        annualInsurance: Double
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
    var note by remember(editing) { mutableStateOf(editing?.addressNote ?: "") }
    var priceText by remember(editing) { mutableStateOf(editing?.purchasePrice?.takeIf { it > 0 }?.toString() ?: "") }
    var condoText by remember(editing) { mutableStateOf(editing?.monthlyCondoFees?.takeIf { it > 0 }?.toString() ?: "") }
    var taxText by remember(editing) { mutableStateOf(editing?.annualPropertyTax?.takeIf { it > 0 }?.toString() ?: "") }
    var insText by remember(editing) { mutableStateOf(editing?.annualInsurance?.takeIf { it > 0 }?.toString() ?: "") }
    var selectedIncomeId by remember(editing) { mutableStateOf(editing?.linkedIncomeSourceId) }
    var selectedLoanId by remember(editing) { mutableStateOf(editing?.linkedLoanId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "Add Rental Property" else "Edit ${editing.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Property Name") }, singleLine = true)
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Address / Tenant Note") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Purchase Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = condoText,
                        onValueChange = { condoText = it },
                        label = { Text("Condo / mo") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = taxText,
                        onValueChange = { taxText = it },
                        label = { Text("Taxe foncière / yr") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = insText,
                        onValueChange = { insText = it },
                        label = { Text("Insurance / yr") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (incomeSources.isNotEmpty()) {
                    Text("Linked Rent Income Source", style = MaterialTheme.typography.labelSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        incomeSources.forEach { src ->
                            FilterChip(
                                selected = selectedIncomeId == src.id,
                                onClick = { selectedIncomeId = if (selectedIncomeId == src.id) null else src.id },
                                label = { Text(src.title) }
                            )
                        }
                    }
                }
                if (loans.isNotEmpty()) {
                    Text("Linked Mortgage / Loan", style = MaterialTheme.typography.labelSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        loans.forEach { loan ->
                            FilterChip(
                                selected = selectedLoanId == loan.id,
                                onClick = { selectedLoanId = if (selectedLoanId == loan.id) null else loan.id },
                                label = { Text(loan.title) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        note,
                        priceText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                        selectedIncomeId,
                        selectedLoanId,
                        condoText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                        taxText.replace(",", ".").toDoubleOrNull() ?: 0.0,
                        insText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    )
                },
                enabled = name.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CardRewardsDashboardCard(
    cardRewardsSummary: CardRewardsSummary,
    currencySymbol: String,
    isNothing: Boolean,
    cardCorner: Dp,
    titleFont: FontFamily,
    onOptimizeSubscription: (SubscriptionEntity, CardEntity) -> Unit
) {
    if (cardRewardsSummary.rewardCards.isEmpty() && cardRewardsSummary.optimizationCandidates.isEmpty()) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = WarmIndigo, modifier = Modifier.size(18.dp))
                Text(
                    text = if (isNothing) "CARD REWARDS // BREAK-EVEN" else "Card Rewards & Fee Break-Even",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
            }

            cardRewardsSummary.rewardCards.forEach { rc ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "${rc.card.name} (${rc.programName})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${rc.ytdPointsEarned.toInt()} pts (${formatMaskedAmount(rc.ytdRewardValueEur, currencySymbol)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (rc.isFeeCovered) WarmEmerald else WarmAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (rc.annualFeeEur > 0.0) {
                        LinearProgressIndicator(
                            progress = { rc.breakEvenProgressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (rc.isFeeCovered) WarmEmerald else WarmIndigo,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        val feeLabel = if (rc.isFeeCovered) {
                            "Annual fee covered (+${formatMaskedAmount(rc.netValueVsFeeEur, currencySymbol)} net value)"
                        } else {
                            "${(rc.breakEvenProgressFraction * 100).toInt()}% of ${formatMaskedAmount(rc.annualFeeEur, currencySymbol)} annual fee"
                        }
                        Text(
                            text = feeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (cardRewardsSummary.optimizationCandidates.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WarmIndigo.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = WarmIndigo, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Optimize Subscriptions (+${formatMaskedAmount(cardRewardsSummary.totalPotentialGainEur, currencySymbol)}/yr)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = WarmIndigo
                            )
                        }
                        cardRewardsSummary.optimizationCandidates.take(3).forEach { cand ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${cand.subscription.title} (${cand.currentCard?.name ?: "Card"} -> ${cand.recommendedCard.name})",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onOptimizeSubscription(cand.subscription, cand.recommendedCard) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Switch", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
