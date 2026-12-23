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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.SubscriptionEntity
import com.expenseless.app.domain.SubscriptionHubSummary
import com.expenseless.app.domain.SubscriptionUiModel
import com.expenseless.app.ui.theme.LocalCurrencySymbol
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmViolet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubscriptionHubSheet(
    summary: SubscriptionHubSummary,
    cards: List<CardEntity>,
    categories: List<CategoryEntity>,
    onAddSubscription: (
        title: String,
        amount: Double,
        billingDayOfMonth: Int,
        startDate: LocalDate,
        endDate: LocalDate?,
        cardId: String,
        categoryId: String,
        billingPeriod: String
    ) -> Unit,
    onUpdateEndDate: (SubscriptionEntity, LocalDate?) -> Unit,
    onUpdateAmount: (SubscriptionEntity, Double) -> Unit = { _, _ -> },
    onDeleteSubscription: (SubscriptionEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT) }
    val isNothingTheme = LocalIsNothingTheme.current
    val currencySymbol = LocalCurrencySymbol.current
    val accentColor = if (isNothingTheme) NothingRed else WarmViolet
    val sheetCorner = if (isNothingTheme) 20.dp else 28.dp
    val cardCorner = if (isNothingTheme) 12.dp else 20.dp
    val titleFont = if (isNothingTheme) FontFamily.Monospace else FontFamily.SansSerif

    var showCreatePage by remember { mutableStateOf(false) }
    var titleText by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var billingPeriod by remember { mutableStateOf("MONTHLY") }
    var startDate by remember { mutableStateOf(LocalDate.now()) }
    var billingDayText by remember { mutableStateOf(LocalDate.now().dayOfMonth.toString()) }
    var hasOptionalEndDate by remember { mutableStateOf(false) }
    var draftEndDate by remember { mutableStateOf(LocalDate.now().plusMonths(6)) }
    var selectedCardId by remember(cards) { mutableStateOf(cards.firstOrNull()?.id ?: "") }
    var selectedCategoryId by remember(categories) {
        mutableStateOf(
            categories.firstOrNull { it.name.contains("sub", ignoreCase = true) }?.id
                ?: categories.firstOrNull()?.id.orEmpty()
        )
    }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showDraftEndDatePicker by remember { mutableStateOf(false) }
    var endDateEditTarget by remember { mutableStateOf<SubscriptionEntity?>(null) }
    var amountEditTarget by remember { mutableStateOf<SubscriptionEntity?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<SubscriptionEntity?>(null) }

    val context = androidx.compose.ui.platform.LocalContext.current
    var detectionReport by remember { mutableStateOf(com.expenseless.app.domain.RecurringDetectionReport()) }
    androidx.compose.runtime.LaunchedEffect(summary.subscriptions) {
        val todayEpoch = LocalDate.now().toEpochDay()
        val txs = com.expenseless.app.data.AppDatabase.getInstance(context)
            .expenseDao()
            .getTransactionsInRangeOnce(todayEpoch - 400L, todayEpoch)
        val activeEntities = summary.subscriptions.map { it.subscription }
        detectionReport = com.expenseless.app.domain.RecurringBillDetector.detect(txs, activeEntities)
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
                .padding(horizontal = 20.dp)
        ) {
            if (showCreatePage) {
                // Dedicated Creation Page
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showCreatePage = false }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to subscriptions list"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isNothingTheme) "NEW SUBSCRIPTION" else "New Monthly Subscription",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isNothingTheme) {
                                "DEFINE RECURRING MONTHLY DEBIT"
                            } else {
                                "Auto-schedules across upcoming billing cycles"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = titleText,
                        onValueChange = { titleText = it },
                        label = { Text("Service / Merchant") },
                        placeholder = { Text("e.g. iCloud+, Spotify, Gym") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = { Text(if (billingPeriod == "YEARLY") "Yearly ($currencySymbol)" else "Monthly ($currencySymbol)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = billingDayText,
                            onValueChange = { billingDayText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Billing Day (1-31)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }

                    val chipColors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (isNothingTheme) MaterialTheme.colorScheme.onSurface else accentColor,
                        selectedLabelColor = if (isNothingTheme) MaterialTheme.colorScheme.surface else Color.White
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MONTHLY" to "Monthly", "YEARLY" to "Yearly").forEach { (code, label) ->
                            FilterChip(
                                selected = billingPeriod == code,
                                onClick = { billingPeriod = code },
                                label = { Text(label) },
                                colors = chipColors
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(1, 5, 10, 15, 25, 28).forEach { presetDay ->
                            FilterChip(
                                selected = billingDayText.toIntOrNull() == presetDay,
                                onClick = { billingDayText = presetDay.toString() },
                                label = { Text("Day $presetDay", style = MaterialTheme.typography.labelSmall) },
                                colors = chipColors
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showStartDatePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isNothingTheme) {
                                "START DATE: ${startDate.format(dateFormatter)}"
                            } else {
                                "Start Date: ${startDate.format(dateFormatter)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = titleFont
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isNothingTheme) "STOP AT FUTURE END DATE" else "Stop at Future End Date",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (hasOptionalEndDate) {
                                    "Ends after ${draftEndDate.format(dateFormatter)}"
                                } else {
                                    "Renews automatically each month"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = hasOptionalEndDate,
                            onCheckedChange = { hasOptionalEndDate = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = accentColor
                            )
                        )
                    }

                    if (hasOptionalEndDate) {
                        val endColor = if (isNothingTheme) NothingRed else WarmAmber
                        OutlinedButton(
                            onClick = { showDraftEndDatePicker = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, endColor)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventBusy,
                                contentDescription = null,
                                tint = endColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isNothingTheme) {
                                    "END DATE: ${draftEndDate.format(dateFormatter)}"
                                } else {
                                    "End Date: ${draftEndDate.format(dateFormatter)}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = titleFont,
                                color = endColor
                            )
                        }
                    }

                    val resolvedCardId = selectedCardId.takeIf { id -> cards.any { it.id == id } }
                        ?: cards.firstOrNull()?.id.orEmpty()
                    val resolvedCategoryId = selectedCategoryId.takeIf { id -> categories.any { it.id == id } }
                        ?: categories.firstOrNull()?.id.orEmpty()

                    if (cards.isNotEmpty()) {
                        Text(
                            text = if (isNothingTheme) "PAYMENT CARD" else "Payment Card",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            cards.forEach { card ->
                                FilterChip(
                                    selected = resolvedCardId == card.id,
                                    onClick = { selectedCardId = card.id },
                                    label = { Text(card.name, style = MaterialTheme.typography.labelSmall) },
                                    colors = chipColors
                                )
                            }
                        }
                    }

                    if (categories.isNotEmpty()) {
                        Text(
                            text = if (isNothingTheme) "CATEGORY" else "Category",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            categories.forEach { cat ->
                                FilterChip(
                                    selected = resolvedCategoryId == cat.id,
                                    onClick = { selectedCategoryId = cat.id },
                                    label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) },
                                    colors = chipColors
                                )
                            }
                        }
                    }
                }

                val parsedAmount = amountText.replace(",", ".").replace(currencySymbol, "").trim().toDoubleOrNull()
                val parsedDay = billingDayText.toIntOrNull()?.coerceIn(1, 31)
                val resolvedCardId = selectedCardId.takeIf { id -> cards.any { it.id == id } }
                    ?: cards.firstOrNull()?.id.orEmpty()
                val resolvedCategoryId = selectedCategoryId.takeIf { id -> categories.any { it.id == id } }
                    ?: categories.firstOrNull()?.id.orEmpty()
                val isValid = titleText.isNotBlank() &&
                    parsedAmount != null && parsedAmount > 0.0 &&
                    parsedDay != null

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showCreatePage = false },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = if (isNothingTheme) "CANCEL" else "Cancel",
                            fontFamily = titleFont,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Button(
                        onClick = {
                            if (parsedAmount != null && parsedDay != null) {
                                onAddSubscription(
                                    titleText.trim(),
                                    parsedAmount,
                                    parsedDay,
                                    startDate,
                                    if (hasOptionalEndDate) draftEndDate else null,
                                    resolvedCardId,
                                    resolvedCategoryId,
                                    billingPeriod
                                )
                                titleText = ""
                                amountText = ""
                                billingPeriod = "MONTHLY"
                                hasOptionalEndDate = false
                                showCreatePage = false
                            }
                        },
                        enabled = isValid,
                        modifier = Modifier.weight(1.4f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = if (isNothingTheme) "SAVE SUBSCRIPTION" else "Save Subscription",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                // Dedicated List Page
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isNothingTheme) "SUBSCRIPTION HUB" else "Subscriptions",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isNothingTheme) {
                                "AUTO-SCHEDULES MONTHLY DEBITS"
                            } else {
                                "Auto-schedules recurring memberships & bills"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Hero Summary Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(cardCorner),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isNothingTheme) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        }
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isNothingTheme) "MONTHLY COMMITMENT" else "Monthly Commitment",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${formatEuro(summary.activeMonthlyCommitment)}/mo",
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Annualized ${formatEuro(summary.activeAnnualizedSpend)}/yr" +
                                    if (summary.priceHikeCount > 0) " • ${summary.priceHikeCount} price hike(s)" else "" +
                                    if (summary.upcomingRenewalCount > 0) " • ${summary.upcomingRenewalCount} renewing ≤7d" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (summary.priceHikeCount > 0) WarmCoral else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (summary.stoppedCount > 0) {
                                Text(
                                    text = "${summary.stoppedCount} stopped subscription(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            color = accentColor.copy(alpha = if (isNothingTheme) 0.18f else 0.14f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Autorenew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = accentColor
                                )
                                Text(
                                    text = if (isNothingTheme) {
                                        "${summary.activeCount} ACTIVE"
                                    } else {
                                        "${summary.activeCount} active"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { showCreatePage = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isNothingTheme) "NEW SUBSCRIPTION" else "New Subscription",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    if (detectionReport.hasFindings) {
                        item(key = "detected_bills_and_hikes") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(cardCorner),
                                colors = CardDefaults.cardColors(containerColor = WarmAmber.copy(alpha = 0.12f)),
                                border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (isNothingTheme) "DETECTED BILLS & PRICE HIKES" else "Detected Bills & Price Hikes",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = titleFont,
                                        fontWeight = FontWeight.Bold,
                                        color = WarmAmber
                                    )
                                    detectionReport.priceHikes.take(3).forEach { hike ->
                                        Text(
                                            text = "Price hike: ${hike.merchant} ${String.format(Locale.US, "%.2f", hike.previousAverageAmount)} → ${String.format(Locale.US, "%.2f", hike.latestAmount)} $currencySymbol (+${String.format(Locale.US, "%.0f", hike.increasePercent)}% • +${String.format(Locale.US, "%.0f", hike.annualImpactEur)} $currencySymbol/yr)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = WarmCoral
                                        )
                                    }
                                    detectionReport.untrackedBills.take(4).forEach { bill ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = bill.merchant,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${String.format(Locale.US, "%.2f", bill.suggestedAmount)} $currencySymbol • ${bill.billingPeriod} (seen ${bill.occurrenceCount}x)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    titleText = bill.merchant
                                                    amountText = String.format(Locale.US, "%.2f", bill.suggestedAmount)
                                                    billingDayText = bill.suggestedBillingDay.toString()
                                                    billingPeriod = bill.billingPeriod
                                                    bill.cardId?.let { selectedCardId = it }
                                                    bill.categoryId?.let { selectedCategoryId = it }
                                                    showCreatePage = true
                                                }
                                            ) {
                                                Text("Track", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (summary.subscriptions.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(cardCorner),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Autorenew,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = if (isNothingTheme) "NO SUBSCRIPTIONS DEFINED" else "No subscriptions yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Add your monthly memberships to automatically project them across future billing cycles.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = { showCreatePage = true },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = accentColor,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isNothingTheme) "NEW SUBSCRIPTION" else "New Subscription",
                                            fontFamily = titleFont,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(summary.subscriptions, key = { it.subscription.id }) { model ->
                            SubscriptionItemCard(
                                model = model,
                                dateFormatter = dateFormatter,
                                isNothingTheme = isNothingTheme,
                                accentColor = accentColor,
                                cardCorner = cardCorner,
                                titleFont = titleFont,
                                onSetEndDateClick = { endDateEditTarget = model.subscription },
                                onClearEndDateClick = { onUpdateEndDate(model.subscription, null) },
                                onEditPriceClick = { amountEditTarget = model.subscription },
                                onDeleteClick = { deleteConfirmTarget = model.subscription }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStartDatePicker) {
        SubscriptionDatePickerDialog(
            initialDate = startDate,
            accentColor = accentColor,
            onDismiss = { showStartDatePicker = false },
            onConfirm = { picked ->
                startDate = picked
                billingDayText = picked.dayOfMonth.toString()
                showStartDatePicker = false
            }
        )
    }

    if (showDraftEndDatePicker) {
        SubscriptionDatePickerDialog(
            initialDate = draftEndDate,
            accentColor = accentColor,
            onDismiss = { showDraftEndDatePicker = false },
            onConfirm = { picked ->
                draftEndDate = picked
                showDraftEndDatePicker = false
            }
        )
    }

    endDateEditTarget?.let { targetSub ->
        val initialPick = targetSub.endDateEpochDay?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now()
        SubscriptionDatePickerDialog(
            initialDate = initialPick,
            accentColor = accentColor,
            onDismiss = { endDateEditTarget = null },
            onConfirm = { picked ->
                onUpdateEndDate(targetSub, picked)
                endDateEditTarget = null
            }
        )
    }

    amountEditTarget?.let { targetSub ->
        var newAmtText by remember(targetSub) { mutableStateOf(String.format(Locale.US, "%.2f", targetSub.amount)) }
        AlertDialog(
            onDismissRequest = { amountEditTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Update ${targetSub.title} Price", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newAmtText,
                    onValueChange = { newAmtText = it },
                    label = { Text("New Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        newAmtText.replace(",", ".").trim().toDoubleOrNull()?.takeIf { it > 0.0 }?.let { amt ->
                            onUpdateAmount(targetSub, amt)
                        }
                        amountEditTarget = null
                    }
                ) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { amountEditTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteConfirmTarget?.let { targetSub ->
        val dangerColor = if (isNothingTheme) NothingRed else WarmCoral
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isNothingTheme) "DELETE SUBSCRIPTION?" else "Delete subscription?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "Remove ${targetSub.title} and all linked generated debits? Use Set End Date if you want to keep past history.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSubscription(targetSub)
                        deleteConfirmTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = dangerColor),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (isNothingTheme) "DELETE" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) {
                    Text(if (isNothingTheme) "CANCEL" else "Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubscriptionItemCard(
    model: SubscriptionUiModel,
    dateFormatter: DateTimeFormatter,
    isNothingTheme: Boolean,
    accentColor: Color,
    cardCorner: Dp,
    titleFont: FontFamily,
    onSetEndDateClick: () -> Unit,
    onClearEndDateClick: () -> Unit,
    onEditPriceClick: () -> Unit = {},
    onDeleteClick: () -> Unit
) {
    val sub = model.subscription
    val endDate = sub.endDateEpochDay?.let { LocalDate.ofEpochDay(it) }
    val statusColor = when {
        !model.isEffectiveActive -> if (isNothingTheme) NothingRed else WarmCoral
        endDate != null -> if (isNothingTheme) NothingRed else WarmAmber
        else -> if (isNothingTheme) accentColor else WarmEmerald
    }
    val statusLabel = when {
        !model.isEffectiveActive -> if (isNothingTheme) "STOPPED" else "Stopped"
        endDate != null -> if (isNothingTheme) "ENDS ${endDate.format(dateFormatter)}" else "Ends ${endDate.format(dateFormatter)}"
        else -> if (isNothingTheme) "ACTIVE" else "Active"
    }
    val endBtnColor = if (endDate != null) {
        if (isNothingTheme) NothingRed else WarmAmber
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (model.isEffectiveActive) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isNothingTheme) sub.title.uppercase(Locale.ROOT) else sub.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${sub.billingPeriod} Day ${sub.billingDayOfMonth} • ${model.card?.name ?: "Card"} • ${model.category?.name ?: "Category"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (model.hasPriceHike || model.isRenewalSoon) {
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (model.hasPriceHike) {
                                Surface(shape = RoundedCornerShape(6.dp), color = WarmCoral.copy(alpha = 0.16f)) {
                                    Text(
                                        text = "Price hike +${formatEuro(model.priceHikeDelta)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = WarmCoral,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (model.isRenewalSoon) {
                                Surface(shape = RoundedCornerShape(6.dp), color = WarmAmber.copy(alpha = 0.16f)) {
                                    Text(
                                        text = "Renews in ${model.daysUntilNextRenewal}d",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = WarmAmber,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "${formatEuro(sub.amount)}/${if (sub.billingPeriod == "YEARLY") "yr" else "mo"}",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SubscriptionMetricInline(
                        label = "Next",
                        value = model.nextBillingDate?.format(dateFormatter) ?: "None",
                        valueColor = MaterialTheme.colorScheme.onSurface
                    )
                    SubscriptionMetricInline(
                        label = "Scheduled",
                        value = "${model.scheduledFutureCount}x",
                        valueColor = accentColor
                    )
                    SubscriptionMetricInline(
                        label = "Paid",
                        value = formatEuro(model.totalPaidToDate),
                        valueColor = if (isNothingTheme) MaterialTheme.colorScheme.onSurface else WarmEmerald
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onSetEndDateClick,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (endDate != null) endBtnColor else MaterialTheme.colorScheme.outline
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EventBusy,
                            contentDescription = null,
                            tint = endBtnColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                endDate != null && isNothingTheme -> "CHANGE END DATE"
                                endDate != null -> "Change End Date"
                                isNothingTheme -> "SET END DATE"
                                else -> "Set End Date"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.SemiBold,
                            color = endBtnColor
                        )
                    }

                    if (endDate != null) {
                        TextButton(onClick = onClearEndDateClick) {
                            Text(
                                text = if (isNothingTheme) "NO END" else "No End",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    TextButton(onClick = onEditPriceClick) {
                        Text(
                            text = if (isNothingTheme) "EDIT PRICE" else "Edit Price",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Subscription",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SubscriptionMetricInline(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubscriptionDatePickerDialog(
    initialDate: LocalDate,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    val picked = if (millis != null) {
                        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    } else {
                        initialDate
                    }
                    onConfirm(picked)
                }
            ) {
                Text("OK", color = accentColor)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL")
            }
        }
    ) {
        DatePicker(
            state = pickerState,
            colors = DatePickerDefaults.colors(
                selectedDayContainerColor = accentColor,
                todayDateBorderColor = accentColor
            )
        )
    }
}
