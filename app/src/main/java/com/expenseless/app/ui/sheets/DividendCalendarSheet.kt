package com.expenseless.app.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.DividendEntryEntity
import com.expenseless.app.data.TrackedStockEntity
import com.expenseless.app.domain.DividendIncomeCalculator
import com.expenseless.app.domain.PortfolioSummary
import com.expenseless.app.ui.components.formatMaskedAmount
import com.expenseless.app.ui.theme.LocalCurrencySymbol
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DividendCalendarSheet(
    dividends: List<DividendEntryEntity>,
    trackedStocks: List<TrackedStockEntity>,
    portfolioSummary: PortfolioSummary,
    accounts: List<AccountEntity>,
    fxRatesToBase: Map<String, Double>,
    onSaveDividend: (DividendEntryEntity) -> Unit,
    onDeleteDividend: (DividendEntryEntity) -> Unit,
    onMarkReceived: (DividendEntryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isNothing = LocalIsNothingTheme.current
    val currencySymbol = LocalCurrencySymbol.current
    val accent = if (isNothing) NothingRed else WarmEmerald
    val expectedColor = if (isNothing) MaterialTheme.colorScheme.outline else WarmAmber
    val sheetCorner = if (isNothing) 20.dp else 28.dp
    val cardCorner = if (isNothing) 12.dp else 18.dp
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif

    var selectedYear by remember { mutableIntStateOf(LocalDate.now().year) }
    var editingEntry by remember { mutableStateOf<DividendEntryEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val summary = remember(selectedYear, dividends, trackedStocks, portfolioSummary, accounts, fxRatesToBase) {
        DividendIncomeCalculator.buildCalendarSummary(
            year = selectedYear,
            entries = dividends,
            trackedStocks = trackedStocks,
            portfolioSummary = portfolioSummary,
            accounts = accounts,
            fxRatesToBase = fxRatesToBase
        )
    }

    val yearEntries = remember(selectedYear, dividends) {
        dividends
            .filter { LocalDate.ofEpochDay(it.payDateEpochDay).year == selectedYear }
            .sortedByDescending { it.payDateEpochDay }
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
            if (showEditor) {
                DividendEditorPane(
                    existing = editingEntry,
                    trackedStocks = trackedStocks,
                    accounts = accounts,
                    fxRatesToBase = fxRatesToBase,
                    isNothing = isNothing,
                    accent = accent,
                    titleFont = titleFont,
                    onBack = {
                        showEditor = false
                        editingEntry = null
                    },
                    onSave = { entry ->
                        onSaveDividend(entry)
                        showEditor = false
                        editingEntry = null
                    },
                    onClose = onDismiss
                )
            } else {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isNothing) "DIVIDEND CALENDAR" else "Dividend Calendar",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Passive income, Yield-on-Cost & PEA vs CTO tax",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // Year selector + Add button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedYear -= 1 }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous year")
                        }
                        Text(
                            text = selectedYear.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { selectedYear += 1 }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next year")
                        }
                    }

                    Button(
                        onClick = {
                            editingEntry = null
                            showEditor = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isNothing) "ADD" else "Log Dividend",
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    // KPI strip
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DividendKpiCard(
                                label = "Annual Net",
                                value = formatMaskedAmount(summary.totalAnnualNet, currencySymbol),
                                valueColor = accent,
                                cardCorner = cardCorner,
                                modifier = Modifier.weight(1f)
                            )
                            DividendKpiCard(
                                label = "Monthly Avg",
                                value = formatMaskedAmount(summary.monthlyAverageNet, currencySymbol),
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                cardCorner = cardCorner,
                                modifier = Modifier.weight(1f)
                            )
                            DividendKpiCard(
                                label = "PEA Saved",
                                value = formatMaskedAmount(summary.peaVsCtoBreakdown.taxSavedByPeaVsCtoEur, currencySymbol),
                                valueColor = if (isNothing) NothingRed else WarmIndigo,
                                cardCorner = cardCorner,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 12-Month Canvas Stacked Bar Chart
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(cardCorner),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isNothing) "12-MONTH PAYOUTS" else "12-Month Payouts (Net)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = titleFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LegendDot(color = accent, label = "Received")
                                        LegendDot(color = expectedColor, label = "Expected")
                                    }
                                }
                                val maxBucket = summary.monthlyBuckets
                                    .maxOfOrNull { it.receivedNet + it.expectedNet }
                                    ?.coerceAtLeast(1.0) ?: 1.0
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                ) {
                                    val count = summary.monthlyBuckets.size.coerceAtLeast(1)
                                    val slotW = size.width / count
                                    val barW = slotW * 0.62f
                                    summary.monthlyBuckets.forEachIndexed { idx, bucket ->
                                        val x = idx * slotW + (slotW - barW) / 2f
                                        val recH = ((bucket.receivedNet / maxBucket) * (size.height - 6f)).toFloat()
                                        val expH = ((bucket.expectedNet / maxBucket) * (size.height - 6f)).toFloat()
                                        if (recH > 0f) {
                                            drawRoundRect(
                                                color = accent,
                                                topLeft = Offset(x, size.height - recH),
                                                size = Size(barW, recH),
                                                cornerRadius = CornerRadius(4f, 4f)
                                            )
                                        }
                                        if (expH > 0f) {
                                            drawRoundRect(
                                                color = expectedColor,
                                                topLeft = Offset(x, size.height - recH - expH - if (recH > 0f) 2f else 0f),
                                                size = Size(barW, expH),
                                                cornerRadius = CornerRadius(4f, 4f)
                                            )
                                        }
                                        if (recH == 0f && expH == 0f) {
                                            drawLine(
                                                color = Color.Gray.copy(alpha = 0.25f),
                                                start = Offset(x, size.height - 2f),
                                                end = Offset(x + barW, size.height - 2f),
                                                strokeWidth = 3f
                                            )
                                        }
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    summary.monthlyBuckets.forEach { bucket ->
                                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                            Text(
                                                text = bucket.label.take(1),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // PEA vs CTO Tax Comparison
                    item {
                        val comp = summary.peaVsCtoBreakdown
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(cardCorner),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isNothing) "PEA (17.2%) VS CTO (30% PFU)" else "PEA (17.2%) vs. CTO (30% PFU)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = titleFont,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("PEA Net", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            formatMaskedAmount(comp.peaNetEur, currencySymbol),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = accent
                                        )
                                        Text(
                                            "Tax: ${formatMaskedAmount(comp.peaTaxEur, currencySymbol)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("CTO Net", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            formatMaskedAmount(comp.ctoNetEur, currencySymbol),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "Tax: ${formatMaskedAmount(comp.ctoTaxEur, currencySymbol)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (comp.taxSavedByPeaVsCtoEur > 0.01) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = accent.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = "Tax saved in PEA vs CTO PFU: ${formatMaskedAmount(comp.taxSavedByPeaVsCtoEur, currencySymbol)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Per-holding Yield on Cost
                    if (summary.perHoldingStats.isNotEmpty()) {
                        item {
                            Text(
                                text = if (isNothing) "BY HOLDING & YOC" else "By Holding & Yield-on-Cost",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(summary.perHoldingStats, key = { "stat_${it.symbol}" }) { stat ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(cardCorner),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${stat.symbol} • ${stat.wrapperType}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = titleFont,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${stat.paymentCount} payout(s)" + if (stat.yieldOnCostPercent > 0.0) {
                                                " • YoC ${String.format(Locale.US, "%.2f", stat.yieldOnCostPercent)}%"
                                            } else {
                                                ""
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = formatMaskedAmount(stat.annualNetEur, currencySymbol),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = accent
                                    )
                                }
                            }
                        }
                    }

                    // Entries list
                    item {
                        Text(
                            text = if (isNothing) "DIVIDEND ENTRIES (${yearEntries.size})" else "Dividend Entries (${yearEntries.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (yearEntries.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(cardCorner),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = "No dividends recorded for $selectedYear. Tap Log Dividend to track expected or received payouts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        val df = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
                        items(yearEntries, key = { it.id }) { entry ->
                            val isReceived = entry.status.equals("RECEIVED", ignoreCase = true)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(cardCorner),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = entry.symbol,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontFamily = titleFont,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = (if (isReceived) accent else expectedColor).copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = if (isReceived) "RECEIVED" else "EXPECTED",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isReceived) accent else expectedColor,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${entry.payLocalDate.format(df)} • ${entry.wrapperType} • Gross ${formatMaskedAmount(entry.grossAmount, entry.currency)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = formatMaskedAmount(entry.netAmount, entry.currency),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isReceived) accent else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (!isReceived) {
                                            IconButton(onClick = { onMarkReceived(entry) }) {
                                                Icon(
                                                    Icons.Default.CheckCircle,
                                                    contentDescription = "Mark received",
                                                    tint = accent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        IconButton(onClick = {
                                            editingEntry = entry
                                            showEditor = true
                                        }) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "Edit dividend",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(onClick = { onDeleteDividend(entry) }) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Delete dividend",
                                                modifier = Modifier.size(18.dp)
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DividendEditorPane(
    existing: DividendEntryEntity?,
    trackedStocks: List<TrackedStockEntity>,
    accounts: List<AccountEntity>,
    fxRatesToBase: Map<String, Double>,
    isNothing: Boolean,
    accent: Color,
    titleFont: FontFamily,
    onBack: () -> Unit,
    onSave: (DividendEntryEntity) -> Unit,
    onClose: () -> Unit
) {
    var symbol by remember(existing) { mutableStateOf(existing?.symbol ?: trackedStocks.firstOrNull()?.symbol.orEmpty()) }
    var wrapperType by remember(existing) { mutableStateOf(existing?.wrapperType ?: "PEA") }
    var grossText by remember(existing) { mutableStateOf(existing?.grossAmount?.toString().orEmpty()) }
    var taxOverrideText by remember(existing) { mutableStateOf(existing?.withholdingTaxAmount?.toString().orEmpty()) }
    var currency by remember(existing) { mutableStateOf(existing?.currency ?: "EUR") }
    var payDateText by remember(existing) {
        mutableStateOf(
            (existing?.payLocalDate ?: LocalDate.now()).toString()
        )
    }
    var status by remember(existing) { mutableStateOf(existing?.status ?: "RECEIVED") }
    var reinvested by remember(existing) { mutableStateOf(existing?.reinvested ?: false) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var selectedAccountId by remember(existing) { mutableStateOf(existing?.accountId) }

    val parsedGross = grossText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val parsedTaxOverride = taxOverrideText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0)
    val taxBreakdown = DividendIncomeCalculator.computeNetDividend(parsedGross, wrapperType, parsedTaxOverride)
    val fxRate = if (currency.equals("EUR", ignoreCase = true)) 1.0 else (fxRatesToBase["${currency}_EUR"] ?: 1.0)
    val parsedDate = runCatching { LocalDate.parse(payDateText.trim()) }.getOrNull() ?: LocalDate.now()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(
            text = if (existing == null) "Log Dividend" else "Edit Dividend",
            style = MaterialTheme.typography.titleLarge,
            fontFamily = titleFont,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = "Close")
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = symbol,
            onValueChange = { symbol = it.uppercase(Locale.ROOT) },
            label = { Text("Ticker / Symbol") },
            placeholder = { Text("e.g. TTE.PA, CW8.PA, AAPL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (trackedStocks.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                trackedStocks.take(6).forEach { stock ->
                    FilterChip(
                        selected = symbol.equals(stock.symbol, ignoreCase = true),
                        onClick = {
                            symbol = stock.symbol
                            currency = stock.currency.ifBlank { "EUR" }
                        },
                        label = { Text(stock.symbol, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        Text("Wrapper Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("PEA", "CTO", "ASSURANCE_VIE", "SCPI", "OTHER").forEach { w ->
                FilterChip(
                    selected = wrapperType == w,
                    onClick = { wrapperType = w },
                    label = { Text(w, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = grossText,
                onValueChange = { grossText = it },
                label = { Text("Gross Amount") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = taxOverrideText,
                onValueChange = { taxOverrideText = it },
                label = { Text("Tax (auto)") },
                placeholder = { Text(String.format(Locale.US, "%.2f", taxBreakdown.taxAmount)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("EUR", "USD", "GBP", "CHF").forEach { cur ->
                FilterChip(
                    selected = currency == cur,
                    onClick = { currency = cur },
                    label = { Text(cur, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = accent.copy(alpha = 0.12f)
        ) {
            Text(
                text = "Preview: Net ${String.format(Locale.US, "%.2f", taxBreakdown.netAmount)} $currency " +
                    "(Tax ${String.format(Locale.US, "%.2f", taxBreakdown.taxAmount)} • ${String.format(Locale.US, "%.1f", taxBreakdown.effectiveRatePercent)}%)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                modifier = Modifier.padding(10.dp)
            )
        }

        OutlinedTextField(
            value = payDateText,
            onValueChange = { payDateText = it },
            label = { Text("Pay Date (YYYY-MM-DD)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("RECEIVED", "EXPECTED").forEach { st ->
                FilterChip(
                    selected = status == st,
                    onClick = { status = st },
                    label = { Text(st, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        if (accounts.isNotEmpty()) {
            Text("Account (optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                accounts.filter { it.type == "INVESTMENT" || it.assetClass in setOf("PEA", "CTO", "SCPI", "ASSURANCE_VIE") }.forEach { acc ->
                    FilterChip(
                        selected = selectedAccountId == acc.id,
                        onClick = { selectedAccountId = if (selectedAccountId == acc.id) null else acc.id },
                        label = { Text(acc.name, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Reinvested (DRIP)", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = reinvested, onCheckedChange = { reinvested = it })
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes") },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val entry = DividendEntryEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        symbol = symbol.trim().uppercase(Locale.ROOT),
                        accountId = selectedAccountId,
                        wrapperType = wrapperType,
                        exDateEpochDay = existing?.exDateEpochDay,
                        payDateEpochDay = parsedDate.toEpochDay(),
                        grossAmount = taxBreakdown.grossAmount,
                        withholdingTaxAmount = taxBreakdown.taxAmount,
                        netAmount = taxBreakdown.netAmount,
                        currency = currency,
                        fxRateToBase = fxRate,
                        status = status,
                        reinvested = reinvested,
                        notes = notes.trim(),
                        createdAtEpochMs = existing?.createdAtEpochMs ?: System.currentTimeMillis()
                    )
                    onSave(entry)
                },
                enabled = symbol.isNotBlank() && parsedGross > 0.0,
                modifier = Modifier.weight(1.3f),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
            ) {
                Text(if (isNothing) "SAVE" else "Save Dividend", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DividendKpiCard(
    label: String,
    value: String,
    valueColor: Color,
    cardCorner: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
