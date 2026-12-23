package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.LoanEntity
import com.expenseless.app.domain.LoanHubSummary
import com.expenseless.app.domain.LoanUiModel
import com.expenseless.app.ui.theme.LocalCurrencySymbol
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LoanHubSheet(
    summary: LoanHubSummary,
    cards: List<CardEntity>,
    categories: List<CategoryEntity>,
    onAddLoan: (
        title: String,
        startDate: LocalDate,
        durationMonths: Int,
        paymentDayOfMonth: Int,
        monthlyInstallment: Double,
        cardId: String,
        categoryId: String
    ) -> Unit,
    onAddLoanWithApr: ((
        title: String,
        startDate: LocalDate,
        durationMonths: Int,
        paymentDayOfMonth: Int,
        monthlyInstallment: Double,
        cardId: String,
        categoryId: String,
        annualInterestRatePercent: Double,
        remainingPrincipalOverride: Double?
    ) -> Unit)? = null,
    onOpenDebtPayoffSimulator: () -> Unit = {},
    onDeleteLoan: (LoanEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT) }
    val isNothingTheme = LocalIsNothingTheme.current
    val currencySymbol = LocalCurrencySymbol.current
    val accentColor = if (isNothingTheme) NothingRed else WarmIndigo
    val sheetCorner = if (isNothingTheme) 20.dp else 28.dp
    val cardCorner = if (isNothingTheme) 12.dp else 20.dp
    val titleFont = if (isNothingTheme) FontFamily.Monospace else FontFamily.SansSerif

    var showCreatePage by remember { mutableStateOf(false) }
    var titleText by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf(LocalDate.now()) }
    var durationText by remember { mutableStateOf("12") }
    var paymentDayText by remember { mutableStateOf(LocalDate.now().dayOfMonth.toString()) }
    var monthlyInstallmentText by remember { mutableStateOf("") }
    var aprText by remember { mutableStateOf("") }
    var remainingPrincipalOverrideText by remember { mutableStateOf("") }
    var selectedCardId by remember(cards) { mutableStateOf(cards.firstOrNull()?.id ?: "") }
    var selectedCategoryId by remember(categories) {
        mutableStateOf(
            categories.firstOrNull { it.name.contains("housing", ignoreCase = true) }?.id
                ?: categories.firstOrNull()?.id.orEmpty()
        )
    }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var deleteConfirmTarget by remember { mutableStateOf<LoanEntity?>(null) }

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
                            contentDescription = "Back to loans list"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isNothingTheme) "NEW LOAN SCHEDULE" else "New Loan Schedule",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isNothingTheme) {
                                "DEFINE MONTHLY AMORTIZATION"
                            } else {
                                "Generate monthly repayment installments"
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
                        label = { Text("Loan Label") },
                        placeholder = { Text("e.g. Car Loan, Mortgage, Laptop 12x") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = monthlyInstallmentText,
                            onValueChange = { monthlyInstallmentText = it },
                            label = { Text("Monthly ($currencySymbol)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = durationText,
                            onValueChange = { durationText = it.filter(Char::isDigit).take(3) },
                            label = { Text("Duration (Mo)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }

                    // Quick Duration Chips
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(6, 12, 24, 36, 48, 60).forEach { months ->
                            AssistChip(
                                onClick = { durationText = months.toString() },
                                label = { Text("${months}M", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showStartDatePicker = true },
                            modifier = Modifier.weight(1.2f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = startDate.format(dateFormatter),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = titleFont
                            )
                        }
                        OutlinedTextField(
                            value = paymentDayText,
                            onValueChange = { paymentDayText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Pay Day (1-31)") },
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = aprText,
                            onValueChange = { aprText = it },
                            label = { Text("APR % (opt.)") },
                            placeholder = { Text("e.g. 3.45") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = remainingPrincipalOverrideText,
                            onValueChange = { remainingPrincipalOverrideText = it },
                            label = { Text("Principal Ovrd") },
                            placeholder = { Text("Optional €") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }

                    val parsedMonthlyPreview = monthlyInstallmentText.replace(",", ".").replace(currencySymbol, "").trim().toDoubleOrNull()
                    val parsedDurationPreview = durationText.toIntOrNull()?.coerceIn(1, 360)

                    if (parsedMonthlyPreview != null && parsedMonthlyPreview > 0.0 && parsedDurationPreview != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = accentColor.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                        ) {
                            val totalRepayable = parsedMonthlyPreview * parsedDurationPreview
                            Text(
                                text = if (isNothingTheme) {
                                    "TOTAL COMMITMENT: ${parsedDurationPreview}x ${formatEuro(parsedMonthlyPreview)} = ${formatEuro(totalRepayable)}"
                                } else {
                                    "Total commitment: ${parsedDurationPreview}x ${formatEuro(parsedMonthlyPreview)} = ${formatEuro(totalRepayable)}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                val parsedMonthly = monthlyInstallmentText.replace(",", ".").replace(currencySymbol, "").trim().toDoubleOrNull()
                val parsedDuration = durationText.toIntOrNull()?.coerceIn(1, 360)
                val parsedPayDay = paymentDayText.toIntOrNull()?.coerceIn(1, 31)
                val resolvedCardId = selectedCardId.takeIf { id -> cards.any { it.id == id } }
                    ?: cards.firstOrNull()?.id.orEmpty()
                val resolvedCategoryId = selectedCategoryId.takeIf { id -> categories.any { it.id == id } }
                    ?: categories.firstOrNull()?.id.orEmpty()
                val isValid = titleText.isNotBlank() &&
                    parsedMonthly != null && parsedMonthly > 0.0 &&
                    parsedDuration != null && parsedDuration > 0 &&
                    parsedPayDay != null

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
                            if (parsedMonthly != null && parsedDuration != null && parsedPayDay != null) {
                                val parsedApr = aprText.replace(",", ".").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                val parsedPrincipalOvrd = remainingPrincipalOverrideText.replace(",", ".").trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                                if (onAddLoanWithApr != null) {
                                    onAddLoanWithApr(
                                        titleText.trim(),
                                        startDate,
                                        parsedDuration,
                                        parsedPayDay,
                                        parsedMonthly,
                                        resolvedCardId,
                                        resolvedCategoryId,
                                        parsedApr,
                                        parsedPrincipalOvrd
                                    )
                                } else {
                                    onAddLoan(
                                        titleText.trim(),
                                        startDate,
                                        parsedDuration,
                                        parsedPayDay,
                                        parsedMonthly,
                                        resolvedCardId,
                                        resolvedCategoryId
                                    )
                                }
                                titleText = ""
                                monthlyInstallmentText = ""
                                aprText = ""
                                remainingPrincipalOverrideText = ""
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
                            text = if (isNothingTheme) "CREATE LOAN SCHEDULE" else "Create Loan Schedule",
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
                            text = if (isNothingTheme) "LOAN HUB" else "Loans & Debt",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isNothingTheme) {
                                "MONTHLY INSTALLMENTS & REMAINING DEBT"
                            } else {
                                "Amortized monthly schedules & payoff progress"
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isNothingTheme) "REMAINING LOAN DEBT" else "Remaining Loan Debt",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatEuro(summary.totalRemainingDebt),
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Monthly installments: ${formatEuro(summary.totalMonthlyLoanPayments)}/mo",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = accentColor
                                )
                                Text(
                                    text = if (isNothingTheme) {
                                        "${summary.activeLoanCount} ACTIVE"
                                    } else {
                                        "${summary.activeLoanCount} active"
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AssistChip(
                        onClick = onOpenDebtPayoffSimulator,
                        label = { Text("Simulate Payoff ›", style = MaterialTheme.typography.labelSmall) }
                    )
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
                            text = if (isNothingTheme) "NEW LOAN" else "New Loan",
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
                    if (summary.loans.isEmpty()) {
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
                                        imageVector = Icons.Default.AccountBalance,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = if (isNothingTheme) "NO ACTIVE LOANS" else "No active loans yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Define your monthly loan installments to track payoff progress and future billing cycles.",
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
                                            text = if (isNothingTheme) "NEW LOAN" else "New Loan",
                                            fontFamily = titleFont,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(summary.loans, key = { it.loan.id }) { model ->
                            LoanItemCard(
                                model = model,
                                dateFormatter = dateFormatter,
                                isNothingTheme = isNothingTheme,
                                accentColor = accentColor,
                                cardCorner = cardCorner,
                                titleFont = titleFont,
                                onDeleteClick = { deleteConfirmTarget = model.loan }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStartDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = pickerState.selectedDateMillis
                        if (millis != null) {
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            startDate = picked
                            paymentDayText = picked.dayOfMonth.toString()
                        }
                        showStartDatePicker = false
                    }
                ) {
                    Text("OK", color = accentColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) {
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

    deleteConfirmTarget?.let { targetLoan ->
        val dangerColor = if (isNothingTheme) NothingRed else WarmCoral
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isNothingTheme) "DELETE LOAN?" else "Delete loan?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "Delete ${targetLoan.title} and all ${targetLoan.durationMonths} generated monthly loan installments?",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteLoan(targetLoan)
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
private fun LoanItemCard(
    model: LoanUiModel,
    dateFormatter: DateTimeFormatter,
    isNothingTheme: Boolean,
    accentColor: Color,
    cardCorner: Dp,
    titleFont: FontFamily,
    onDeleteClick: () -> Unit
) {
    val loan = model.loan
    val isDone = loan.status == "COMPLETED" || model.remainingBalance <= 0.0
    val progress = (model.paidInstallments.toFloat() / loan.durationMonths.coerceAtLeast(1)).coerceIn(0f, 1f)
    val badgeColor = when {
        isDone -> if (isNothingTheme) MaterialTheme.colorScheme.onSurface else WarmEmerald
        else -> accentColor
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDone) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outline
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
                            text = if (isNothingTheme) loan.title.uppercase(Locale.ROOT) else loan.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = when {
                                    isDone && isNothingTheme -> "COMPLETED"
                                    isDone -> "Completed"
                                    isNothingTheme -> "ACTIVE"
                                    else -> "Active"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${loan.durationMonths} mo • Day ${loan.paymentDayOfMonth} • ${model.card?.name ?: "Card"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "${formatEuro(loan.monthlyInstallment)}/mo",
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
                    LoanMetricInline(
                        label = "Paid",
                        value = "${model.paidInstallments}/${loan.durationMonths} (${formatEuro(model.paidAmount)})",
                        valueColor = if (isNothingTheme) MaterialTheme.colorScheme.onSurface else WarmEmerald
                    )
                    LoanMetricInline(
                        label = "Remaining",
                        value = formatEuro(model.remainingBalance),
                        valueColor = badgeColor
                    )
                    LoanMetricInline(
                        label = "Total",
                        value = formatEuro(model.totalRepayable),
                        valueColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Smooth rounded progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.coerceIn(0.03f, 1f))
                        .clip(RoundedCornerShape(999.dp))
                        .background(badgeColor)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Next: ${model.nextPaymentDate?.format(dateFormatter) ?: "Paid"} • Ends: ${model.endDate?.format(dateFormatter) ?: "-"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Loan",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LoanMetricInline(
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
