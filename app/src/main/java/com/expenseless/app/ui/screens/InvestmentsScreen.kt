package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.NetWorthSnapshotEntity
import com.expenseless.app.data.TaxMilestoneEntity
import com.expenseless.app.data.TrackedStockEntity
import com.expenseless.app.domain.CashFlowForecastSummary
import com.expenseless.app.domain.CashFlowSurplusSummary
import com.expenseless.app.domain.DividendCalendarSummary
import com.expenseless.app.domain.FrenchTaxRadarSummary
import com.expenseless.app.domain.NetWorthSummary
import com.expenseless.app.domain.PortfolioAllocationSummary
import com.expenseless.app.domain.PortfolioAnalyticsCalculator
import com.expenseless.app.domain.PortfolioSummary
import com.expenseless.app.domain.PositionValuation
import com.expenseless.app.domain.QuinzaineOptimizationReport
import com.expenseless.app.domain.StockMarketParser
import com.expenseless.app.domain.WealthAssetBreakdown
import com.expenseless.app.ui.components.LocalPrivacyBlurEnabled
import com.expenseless.app.ui.components.PrivacyEyeToggleButton
import com.expenseless.app.ui.components.formatMaskedAmount
import com.expenseless.app.ui.theme.CurrencyFormatConfig
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo
import com.expenseless.app.ui.theme.WarmViolet
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvestmentsScreen(
    surplusSummary: CashFlowSurplusSummary,
    forecastSummary: CashFlowForecastSummary = CashFlowForecastSummary(),
    portfolioSummary: PortfolioSummary = PortfolioSummary(),
    netWorthSummary: NetWorthSummary = NetWorthSummary(),
    includeVouchersInNetWorth: Boolean = false,
    onToggleIncludeVouchers: (Boolean) -> Unit = {},
    trackedStocks: List<TrackedStockEntity>,
    riskProfile: String,
    accountType: String,
    currencySymbol: String,
    isRefreshingStocks: Boolean,
    stockRefreshError: String?,
    isActivePage: Boolean = true,
    onRefreshStocks: (silent: Boolean) -> Unit,
    onOpenManageIncome: () -> Unit,
    onOpenCashFlow: () -> Unit = {},
    onOpenAddStock: () -> Unit,
    onEditHolding: (TrackedStockEntity) -> Unit = {},
    onRemoveStock: (TrackedStockEntity) -> Unit,
    onSelectRiskProfile: (String) -> Unit,
    onSelectAccountType: (String) -> Unit,
    onOpenInvestmentAdvisor: (initialPrompt: String) -> Unit,
    onOpenSettings: () -> Unit,
    portfolioAllocationSummary: PortfolioAllocationSummary = PortfolioAllocationSummary(),
    accounts: List<AccountEntity> = emptyList(),
    onExecuteDcaContribution: (fromAccountId: String, toAccountId: String, symbol: String, amount: Double, executionPrice: Double) -> Unit = { _, _, _, _, _ -> },
    onTogglePrivacyBlur: () -> Unit = {},
    netWorthSnapshots: List<NetWorthSnapshotEntity> = emptyList(),
    frenchTaxRadarSummary: FrenchTaxRadarSummary = FrenchTaxRadarSummary(),
    onCaptureNetWorthSnapshotNow: () -> Unit = {},
    onAddTaxMilestone: (title: String, dueDate: LocalDate, category: String, estimatedAmount: Double?, isRecurringAnnual: Boolean) -> Unit = { _, _, _, _, _ -> },
    onToggleTaxMilestoneCompleted: (TaxMilestoneEntity) -> Unit = {},
    onDeleteTaxMilestone: (TaxMilestoneEntity) -> Unit = {},
    dividendCalendarSummary: DividendCalendarSummary = DividendCalendarSummary(year = LocalDate.now().year),
    wealthAssetBreakdown: WealthAssetBreakdown = WealthAssetBreakdown(),
    includeHomeEquityInNetWorth: Boolean = true,
    onToggleIncludeHomeEquity: (Boolean) -> Unit = {},
    onOpenDividendCalendar: () -> Unit = {},
    quinzaineReport: QuinzaineOptimizationReport? = null
) {
    var showDcaSheet by remember { mutableStateOf(false) }
    var dcaInitialSymbol by remember { mutableStateOf<String?>(null) }
    var dcaInitialAmount by remember { mutableStateOf<Double?>(null) }
    var showCompoundProjectorSheet by remember { mutableStateOf(false) }
    var showSavingsGoalsSheet by remember { mutableStateOf(false) }
    var showAnnualReportSheet by remember { mutableStateOf(false) }
    val invContext = androidx.compose.ui.platform.LocalContext.current
    var topSavingsGoals by remember { mutableStateOf<List<com.expenseless.app.data.SavingsGoalEntity>>(emptyList()) }
    LaunchedEffect(showSavingsGoalsSheet) {
        topSavingsGoals = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.expenseless.app.data.AppDatabase.getInstance(invContext).savingsGoalDao().getAllGoalsOnce().filter { !it.isArchived }.take(3)
        }
    }
    if (showSavingsGoalsSheet) {
        com.expenseless.app.ui.sheets.SavingsGoalsSheet(onDismiss = { showSavingsGoalsSheet = false })
    }
    if (showAnnualReportSheet) {
        com.expenseless.app.ui.sheets.AnnualReportSheet(onDismiss = { showAnnualReportSheet = false })
    }
    val isNothing = LocalIsNothingTheme.current
    val primaryAccent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val advisorAccent = if (isNothing) NothingRed else WarmViolet
    val cardCorner = if (isNothing) 12.dp else 20.dp
    val buttonCorner = if (isNothing) 8.dp else 14.dp
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif

    // Auto-refresh live stock prices every 60 seconds only while Investments tab is active.
    LaunchedEffect(isActivePage, trackedStocks.size) {
        if (isActivePage && trackedStocks.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val needsImmediateSync = trackedStocks.any {
                it.lastUpdatedEpochMs == 0L || (now - it.lastUpdatedEpochMs) > 60_000L
            }
            if (needsImmediateSync) {
                onRefreshStocks(true)
            }
            while (true) {
                delay(60_000L)
                onRefreshStocks(true)
            }
        }
    }

    val coPilotPrompts = remember {
        listOf(
            "Analyze my watchlist & today's market events",
            "Allocate my investable surplus this cycle",
            "DCA strategy for my risk profile",
            "Key earnings & macro risks on my tracked stocks"
        )
    }

    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 164.dp + navBarBottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothing) "INVESTMENTS // MARKETS" else "Investments",
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isNothing) {
                            "CASH-FLOW SURPLUS • WATCHLIST • AI CO-PILOT"
                        } else {
                            "Cash-flow surplus & live market watchlist"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isRefreshingStocks) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .size(20.dp),
                            strokeWidth = 2.dp,
                            color = primaryAccent
                        )
                    } else {
                        IconButton(onClick = { onRefreshStocks(false) }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh quotes",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    PrivacyEyeToggleButton(
                        isPrivacyEnabled = LocalPrivacyBlurEnabled.current,
                        onToggle = onTogglePrivacyBlur
                    )
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Open Settings",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Section 0: Total Net Worth Cockpit (Patrimoine Global)
        item {
            NetWorthCockpitCard(
                netWorthSummary = netWorthSummary,
                currencySymbol = currencySymbol,
                includeVouchers = includeVouchersInNetWorth,
                onToggleIncludeVouchers = onToggleIncludeVouchers,
                isNothing = isNothing,
                cardCorner = cardCorner,
                titleFont = titleFont,
                wealthAssetBreakdown = wealthAssetBreakdown,
                includeHomeEquity = includeHomeEquityInNetWorth,
                onToggleIncludeHomeEquity = onToggleIncludeHomeEquity
            )
        }

        // Section 0A-Div: Passive Income & Dividends Summary Card (v5.3.0)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDividendCalendar() },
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isNothing) "PASSIVE INCOME & DIVIDENDS" else "Passive Income & Dividends",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Open Calendar ›",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryAccent
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("YTD Net Dividends", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = formatMaskedAmount(dividendCalendarSummary.ytdReceivedNet, currencySymbol),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = WarmEmerald
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Monthly Avg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = formatMaskedAmount(dividendCalendarSummary.monthlyAverageNet, currencySymbol),
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (dividendCalendarSummary.peaVsCtoBreakdown.taxSavedByPeaVsCtoEur > 0.01) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = WarmEmerald.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = "PEA saved ${formatMaskedAmount(dividendCalendarSummary.peaVsCtoBreakdown.taxSavedByPeaVsCtoEur, currencySymbol)} vs CTO 30% PFU",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = WarmEmerald,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Section 0A: Savings Goals Summary Card & Year-End Tax Report Shortcut (v4.6.1)
        item {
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isNothing) "SAVINGS GOALS" else "Savings Goals",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isNothing) "MANAGE GOALS ›" else "Manage Goals ›",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryAccent,
                            modifier = Modifier.clickable { showSavingsGoalsSheet = true }
                        )
                    }
                    if (topSavingsGoals.isEmpty()) {
                        Text(
                            text = "No active goals yet — tap Manage Goals to track Emergency Fund, Vacation, or House targets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        topSavingsGoals.forEach { goal ->
                            val progress = if (goal.targetAmount > 0.0) (goal.currentAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(goal.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${formatMaskedAmount(goal.currentAmount)} / ${formatMaskedAmount(goal.targetAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                                    color = WarmEmerald
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAnnualReportSheet = true }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isNothing) "YEAR-END TAX REPORT" else "Year-End Tax Report",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${LocalDate.now().year} ›",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = primaryAccent
                        )
                    }
                }
            }
        }

        // Section 0B: Historical Net Worth Curve & 5/10/20Y Compound Simulator
        item {
            NetWorthHistoryCard(
                snapshots = netWorthSnapshots,
                currentNetWorth = netWorthSummary.netWorth,
                currencySymbol = currencySymbol,
                isNothing = isNothing,
                cardCorner = cardCorner,
                buttonCorner = buttonCorner,
                titleFont = titleFont,
                primaryAccent = primaryAccent,
                onSaveSnapshotNow = onCaptureNetWorthSnapshotNow,
                onOpenCompoundProjector = { showCompoundProjectorSheet = true }
            )
        }

        // Section 0C: French Tax & Regulated-Account Radar
        if (frenchTaxRadarSummary.peaSummaries.isNotEmpty() ||
            frenchTaxRadarSummary.regulatedCaps.isNotEmpty() ||
            frenchTaxRadarSummary.upcomingMilestones.isNotEmpty()
        ) {
            item {
                FrenchTaxRadarCard(
                    radarSummary = frenchTaxRadarSummary,
                    currencySymbol = currencySymbol,
                    isNothing = isNothing,
                    cardCorner = cardCorner,
                    titleFont = titleFont,
                    onAddTaxMilestone = onAddTaxMilestone,
                    onToggleMilestoneCompleted = onToggleTaxMilestoneCompleted,
                    onDeleteMilestone = onDeleteTaxMilestone,
                    peaContributionMeters = quinzaineReport?.meters?.filter { it.isContributionCapOnly }.orEmpty()
                )
            }
        }

        // Section A: Cash-Flow & Investable Surplus Hero Card
        item {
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(WarmEmerald.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = WarmEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (isNothing) "INVESTABLE SURPLUS" else "Investable Surplus",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = titleFont,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (surplusSummary.hasIncomeConfigured) {
                                        "${surplusSummary.activeIncomeCount} active income source(s)"
                                    } else {
                                        "Add monthly income to unlock surplus math"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        val ratePositive = surplusSummary.savingsRatePercent >= 0.0
                        val pillColor = if (surplusSummary.hasIncomeConfigured) {
                            if (ratePositive) WarmEmerald else WarmCoral
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = pillColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (surplusSummary.hasIncomeConfigured) {
                                    "${String.format(Locale.US, "%.1f", surplusSummary.savingsRatePercent)}% savings"
                                } else {
                                    "Not set"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = pillColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = formatMaskedAmount(surplusSummary.investableSurplus, currencySymbol),
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = if (surplusSummary.investableSurplus > 0.0) {
                            WarmEmerald
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SurplusMetricRow(
                            label = "Monthly Income",
                            value = formatMaskedAmount(surplusSummary.totalMonthlyIncome, currencySymbol),
                            valueColor = WarmEmerald
                        )
                        SurplusMetricRow(
                            label = "Fixed Commitments (Subs + Loans + BNPL)",
                            value = "-${formatMaskedAmount(surplusSummary.fixedCommitmentsTotal, currencySymbol)}",
                            valueColor = MaterialTheme.colorScheme.onSurface
                        )
                        SurplusMetricRow(
                            label = "Day-to-Day Spend (Current Cycle)",
                            value = "-${formatMaskedAmount(surplusSummary.dayToDaySpend, currencySymbol)}",
                            valueColor = MaterialTheme.colorScheme.onSurface
                        )
                        SurplusMetricRow(
                            label = "Monthly Safety Buffer",
                            value = "-${formatMaskedAmount(surplusSummary.safetyBuffer, currencySymbol)}",
                            valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (surplusSummary.hasAccountsConfigured) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Text(
                            text = if (isNothing) "SMART SURPLUS WATERFALL" else "Smart Surplus Waterfall",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            SurplusMetricRow(
                                label = "True Free Cash Today",
                                value = formatMaskedAmount(surplusSummary.trueFreeCashToday, currencySymbol),
                                valueColor = if (surplusSummary.trueFreeCashToday >= 0.0) WarmEmerald else WarmCoral
                            )
                            if (surplusSummary.unsettledDeferredCardsTotal > 0.0) {
                                SurplusMetricRow(
                                    label = "Ring-fenced Deferred Card Debits",
                                    value = "-${formatMaskedAmount(surplusSummary.unsettledDeferredCardsTotal, currencySymbol)}",
                                    valueColor = WarmCoral
                                )
                            }
                            if (surplusSummary.livretATargetGap > 0.0) {
                                SurplusMetricRow(
                                    label = "Emergency Savings Gap to Target",
                                    value = "-${formatMaskedAmount(surplusSummary.livretATargetGap, currencySymbol)}",
                                    valueColor = WarmAmber
                                )
                            }
                            SurplusMetricRow(
                                label = "Deployable After Savings Target",
                                value = formatMaskedAmount(surplusSummary.waterfallDeployableSurplus, currencySymbol),
                                valueColor = WarmEmerald
                            )
                        }
                        if (forecastSummary.deferredStatements.isNotEmpty() || forecastSummary.totalTrueFreeCash != 0.0) {
                            OutlinedButton(
                                onClick = onOpenCashFlow,
                                shape = RoundedCornerShape(buttonCorner),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isNothing) "OPEN CASH FLOW & ACCOUNTS" else "Open Cash Flow & Accounts",
                                    fontFamily = titleFont,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onOpenManageIncome,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isNothing) "MANAGE INCOME & BUFFER" else "Manage Income & Buffer",
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Section B: Risk Profile & Account Focus
        item {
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
                        text = if (isNothing) "INVESTOR PREFERENCES" else "Investor Profile & Account Focus",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            "CONSERVATIVE" to "Conservative",
                            "BALANCED" to "Balanced",
                            "GROWTH" to "Growth"
                        ).forEach { (key, label) ->
                            val selected = riskProfile.equals(key, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectRiskProfile(key) },
                                label = {
                                    Text(
                                        text = if (isNothing) label.uppercase(Locale.ROOT) else label,
                                        fontFamily = titleFont,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = primaryAccent,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("PEA / ETF", "CTO / Stocks", "Mixed").forEach { account ->
                            val selected = accountType.equals(account, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectAccountType(account) },
                                label = {
                                    Text(
                                        text = account,
                                        fontFamily = titleFont,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = advisorAccent,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }

        // Section B2: Target Allocation, Drift & 1-Tap DCA
        if (trackedStocks.isNotEmpty()) {
            item {
                TargetAllocationAndDcaCard(
                    allocationSummary = portfolioAllocationSummary,
                    deployableSurplus = forecastSummary.waterfall.deployableSurplus,
                    currencySymbol = currencySymbol,
                    isNothing = isNothing,
                    cardCorner = cardCorner,
                    buttonCorner = buttonCorner,
                    titleFont = titleFont,
                    primaryAccent = primaryAccent,
                    onOpenDcaSheet = { symbol, suggestedAmt ->
                        dcaInitialSymbol = symbol
                        dcaInitialAmount = suggestedAmt
                        showDcaSheet = true
                    }
                )
            }
        }

        // Section C: Real-Time Watchlist Header & Error Banner
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ShowChart,
                        contentDescription = null,
                        tint = primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isNothing) {
                            "LIVE WATCHLIST (${trackedStocks.size})"
                        } else {
                            "Stock & ETF Watchlist (${trackedStocks.size})"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onOpenAddStock,
                    shape = RoundedCornerShape(buttonCorner),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isNothing) "ADD" else "Track",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (!stockRefreshError.isNullOrBlank()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = WarmAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = stockRefreshError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (portfolioSummary.holdingCount > 0) {
            item {
                PortfolioSummaryBannerCard(
                    portfolioSummary = portfolioSummary,
                    currencySymbol = currencySymbol,
                    isNothing = isNothing,
                    cardCorner = cardCorner,
                    titleFont = titleFont
                )
            }
        }

        if (trackedStocks.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(cardCorner),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isNothing) "NO TICKERS TRACKED YET" else "Build your real-time watchlist",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Track stocks & ETFs like AAPL, NVDA, CW8.PA or SPY with live prices, intraday sparklines, and market-grounded Gemini insights.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenAddStock,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(buttonCorner)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isNothing) "TRACK FIRST STOCK" else "Track Stock",
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else {
            val positionsBySymbol = portfolioSummary.positions.associateBy { it.stock.symbol }
            items(trackedStocks, key = { it.symbol }) { stock ->
                WatchlistStockCard(
                    stock = stock,
                    valuation = positionsBySymbol[stock.symbol],
                    cardCorner = cardCorner,
                    isNothingTheme = isNothing,
                    accentColor = primaryAccent,
                    onEditHolding = { onEditHolding(stock) },
                    onRemove = { onRemoveStock(stock) }
                )
            }
        }

        // Section D: Market-Grounded Gemini Investment Co-Pilot
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(cardCorner),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, advisorAccent.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(advisorAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = advisorAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (isNothing) {
                                    "GEMINI // INVESTMENT CO-PILOT"
                                } else {
                                    "Gemini Investment Co-Pilot"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold,
                                color = advisorAccent
                            )
                            Text(
                                text = "Grounded in your cash-flow surplus, watchlist & live web search",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        coPilotPrompts.forEach { prompt ->
                            AssistChip(
                                onClick = { onOpenInvestmentAdvisor(prompt) },
                                label = {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }

                    Button(
                        onClick = { onOpenInvestmentAdvisor("") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = advisorAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isNothing) "OPEN INVESTMENT CO-PILOT" else "Open Investment Co-Pilot",
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Mandatory Educational Disclaimer Banner
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "For educational & informational research only — not regulated financial or investment advice.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showDcaSheet) {
        OneTapDcaSheet(
            trackedStocks = trackedStocks,
            accounts = accounts,
            currencySymbol = currencySymbol,
            defaultAmount = dcaInitialAmount ?: forecastSummary.waterfall.deployableSurplus.coerceAtLeast(0.0),
            initialSymbol = dcaInitialSymbol,
            isNothing = isNothing,
            onExecute = { fromAccId, toAccId, sym, amt, execPrice ->
                onExecuteDcaContribution(fromAccId, toAccId, sym, amt, execPrice)
                showDcaSheet = false
            },
            onDismiss = { showDcaSheet = false }
        )
    }

    if (showCompoundProjectorSheet) {
        CompoundProjectorSheet(
            netWorthSummary = netWorthSummary,
            accounts = accounts,
            defaultMonthlyContribution = forecastSummary.waterfall.deployableSurplus.coerceAtLeast(0.0),
            currencySymbol = currencySymbol,
            isNothing = isNothing,
            onDismiss = { showCompoundProjectorSheet = false }
        )
    }
}

@Composable
private fun SurplusMetricRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@Composable
private fun NetWorthCockpitCard(
    netWorthSummary: NetWorthSummary,
    currencySymbol: String,
    includeVouchers: Boolean,
    onToggleIncludeVouchers: (Boolean) -> Unit,
    isNothing: Boolean,
    cardCorner: androidx.compose.ui.unit.Dp,
    titleFont: FontFamily,
    wealthAssetBreakdown: WealthAssetBreakdown = WealthAssetBreakdown(),
    includeHomeEquity: Boolean = true,
    onToggleIncludeHomeEquity: (Boolean) -> Unit = {}
) {
    val netWorthPositive = netWorthSummary.netWorth >= 0.0
    val netWorthColor = if (netWorthPositive) WarmEmerald else WarmCoral
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (isNothing) 1.dp else 1.5.dp, MaterialTheme.colorScheme.outline)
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(WarmIndigo.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = WarmIndigo,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isNothing) "PATRIMOINE // NET WORTH" else "Total Net Worth",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Assets minus deferred cards, loans & BNPL",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (netWorthSummary.totalAssets > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = WarmIndigo.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.0f%% eq", netWorthSummary.equityAllocationPercent),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = WarmIndigo,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = formatMaskedAmount(netWorthSummary.netWorth, currencySymbol),
                style = MaterialTheme.typography.headlineLarge,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = netWorthColor
            )

            // Segmented Asset Allocation Bar (Cash vs Equities/Vaults)
            if (netWorthSummary.totalAssets > 0.0) {
                val cashWeight = netWorthSummary.cashAllocationPercent.toFloat().coerceAtLeast(0f)
                val eqWeight = netWorthSummary.equityAllocationPercent.toFloat().coerceAtLeast(0f)
                val voucherWeight = (100f - cashWeight - eqWeight).coerceAtLeast(0f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (cashWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(cashWeight)
                                .height(8.dp)
                                .background(WarmEmerald)
                        )
                    }
                    if (eqWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(eqWeight)
                                .height(8.dp)
                                .background(WarmIndigo)
                        )
                    }
                    if (voucherWeight > 0.5f) {
                        Box(
                            modifier = Modifier
                                .weight(voucherWeight)
                                .height(8.dp)
                                .background(WarmAmber)
                        )
                    }
                }
                Text(
                    text = String.format(
                        Locale.US,
                        "Cash & Savings %.0f%% • Equities & Vaults %.0f%% • Debt Ratio %.0f%%",
                        netWorthSummary.cashAllocationPercent,
                        netWorthSummary.equityAllocationPercent,
                        netWorthSummary.debtToAssetPercent
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SurplusMetricRow(
                    label = "Total Assets (Cash + Portfolio)",
                    value = formatMaskedAmount(netWorthSummary.totalAssets, currencySymbol),
                    valueColor = WarmEmerald
                )
                SurplusMetricRow(
                    label = "Cash & Savings Accounts",
                    value = formatMaskedAmount(netWorthSummary.cashAndSavingsTotal, currencySymbol),
                    valueColor = MaterialTheme.colorScheme.onSurface
                )
                SurplusMetricRow(
                    label = "Portfolio Holdings & Vaults",
                    value = formatMaskedAmount(
                        netWorthSummary.portfolioValue + netWorthSummary.unlinkedInvestmentVaultsTotal,
                        currencySymbol
                    ),
                    valueColor = WarmIndigo
                )
                if (netWorthSummary.realEstateTotal > 0.0) {
                    SurplusMetricRow(
                        label = "Real Estate (Gross / Net Equity ${formatMaskedAmount(netWorthSummary.totalHomeEquity, currencySymbol)})",
                        value = formatMaskedAmount(netWorthSummary.realEstateTotal, currencySymbol),
                        valueColor = WarmIndigo
                    )
                }
                if (netWorthSummary.scpiTotal > 0.0) {
                    SurplusMetricRow(
                        label = "SCPI Real Estate Funds",
                        value = formatMaskedAmount(netWorthSummary.scpiTotal, currencySymbol),
                        valueColor = WarmIndigo
                    )
                }
                if (netWorthSummary.retirementTotal > 0.0) {
                    SurplusMetricRow(
                        label = "Retirement (PEE / PERCO / PER)",
                        value = formatMaskedAmount(netWorthSummary.retirementTotal, currencySymbol),
                        valueColor = WarmEmerald
                    )
                }
                if (netWorthSummary.cryptoTotal > 0.0) {
                    SurplusMetricRow(
                        label = "Crypto Assets",
                        value = formatMaskedAmount(netWorthSummary.cryptoTotal, currencySymbol),
                        valueColor = WarmAmber
                    )
                }
                if (netWorthSummary.totalLiabilities > 0.0) {
                    SurplusMetricRow(
                        label = "Total Liabilities (Deferred + Loans + BNPL)",
                        value = "-${formatMaskedAmount(netWorthSummary.totalLiabilities, currencySymbol)}",
                        valueColor = WarmCoral
                    )
                }
            }

            if (wealthAssetBreakdown.homeEquities.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                wealthAssetBreakdown.homeEquities.forEach { eq ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = WarmIndigo.copy(alpha = 0.09f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${eq.propertyName} (Home Equity)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = formatMaskedAmount(eq.netEquityEur, currencySymbol),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmEmerald
                                )
                            }
                            Text(
                                text = "Value ${formatMaskedAmount(eq.grossValueEur, currencySymbol)} − Loan ${formatMaskedAmount(eq.remainingLoanDebtEur, currencySymbol)} • LTV ${String.format(Locale.US, "%.1f", eq.ltvPercent)}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Include Home Equity in Net Worth",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(
                        checked = includeHomeEquity,
                        onCheckedChange = onToggleIncludeHomeEquity
                    )
                }
            }

            if (netWorthSummary.voucherTotal > 0.0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Include Vouchers (${formatMaskedAmount(netWorthSummary.voucherTotal, currencySymbol)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(
                        checked = includeVouchers,
                        onCheckedChange = onToggleIncludeVouchers
                    )
                }
            }
        }
    }
}

@Composable
private fun PortfolioSummaryBannerCard(
    portfolioSummary: PortfolioSummary,
    currencySymbol: String,
    isNothing: Boolean,
    cardCorner: androidx.compose.ui.unit.Dp,
    titleFont: FontFamily
) {
    val pnlPositive = portfolioSummary.totalUnrealizedGainLoss >= 0.0
    val dayPositive = portfolioSummary.totalDayChangeValue >= 0.0
    val pnlColor = if (pnlPositive) WarmEmerald else WarmCoral
    val dayColor = if (dayPositive) WarmEmerald else WarmCoral
    val pnlSign = if (pnlPositive) "+" else ""
    val daySign = if (dayPositive) "+" else ""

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNothing) "PORTFOLIO (${portfolioSummary.holdingCount} HOLDINGS)" else "Portfolio Performance (${portfolioSummary.holdingCount} holdings)",
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = formatMaskedAmount(portfolioSummary.totalMarketValue, currencySymbol),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
            SurplusMetricRow(
                label = "Total Cost Basis (PRU)",
                value = formatMaskedAmount(portfolioSummary.totalCostBasis, currencySymbol),
                valueColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SurplusMetricRow(
                label = "All-Time Unrealized P&L",
                value = "$pnlSign${formatMaskedAmount(portfolioSummary.totalUnrealizedGainLoss, currencySymbol)} ($pnlSign${String.format(Locale.US, "%.2f%%", portfolioSummary.totalUnrealizedGainPercent)})",
                valueColor = pnlColor
            )
            SurplusMetricRow(
                label = "Today 1-Day Move",
                value = "$daySign${formatMaskedAmount(portfolioSummary.totalDayChangeValue, currencySymbol)} ($daySign${String.format(Locale.US, "%.2f%%", portfolioSummary.totalDayChangePercent)})",
                valueColor = dayColor
            )
        }
    }
}

@Composable
private fun WatchlistStockCard(
    stock: TrackedStockEntity,
    valuation: PositionValuation? = null,
    cardCorner: androidx.compose.ui.unit.Dp,
    isNothingTheme: Boolean,
    accentColor: Color,
    onEditHolding: () -> Unit = {},
    onRemove: () -> Unit
) {
    val isPositive = stock.changeAmount >= 0.0
    val trendColor = if (stock.lastPrice <= 0.0) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else if (isPositive) {
        WarmEmerald
    } else {
        WarmCoral
    }
    val sparklinePoints = remember(stock.sparklineCsv) {
        StockMarketParser.parseSparklineCsv(stock.sparklineCsv)
    }
    val updatedLabel = remember(stock.lastUpdatedEpochMs) {
        if (stock.lastUpdatedEpochMs > 0L) {
            val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            "Updated ${fmt.format(Date(stock.lastUpdatedEpochMs))}"
        } else {
            "Cached / pending"
        }
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = stock.symbol,
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stock.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            stock.exchange.takeIf { it.isNotBlank() },
                            stock.assetType.takeIf { it.isNotBlank() },
                            stock.currency
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (sparklinePoints.size >= 2) {
                    MiniStockSparkline(
                        points = sparklinePoints,
                        strokeColor = trendColor,
                        modifier = Modifier
                            .width(64.dp)
                            .height(28.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (stock.lastPrice > 0.0) {
                            StockMarketParser.formatPriceWithCurrency(stock.lastPrice, stock.currency)
                        } else {
                            "—"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    if (stock.lastPrice > 0.0) {
                        val sign = if (isPositive) "+" else ""
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = trendColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%s%.2f%%", sign, stock.changePercent),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = trendColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remove ${stock.symbol}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val rangeText = if (stock.dayLow > 0.0 && stock.dayHigh > 0.0) {
                    val lowStr = StockMarketParser.formatPriceWithCurrency(stock.dayLow, stock.currency)
                    val highStr = StockMarketParser.formatPriceWithCurrency(stock.dayHigh, stock.currency)
                    "Day range: $lowStr – $highStr"
                } else {
                    if (isNothingTheme) "LIVE MARKET QUOTE" else "Live quote"
                }
                Text(
                    text = rangeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = updatedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            if (valuation != null && valuation.hasHolding) {
                val sharesLabel = String.format(Locale.US, "%.4f", valuation.sharesOwned).trimEnd('0').trimEnd('.')
                val pnlSign = if (valuation.unrealizedGainLoss >= 0.0) "+" else ""
                val pnlColor = if (valuation.unrealizedGainLoss >= 0.0) WarmEmerald else WarmCoral
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = buildString {
                                append("$sharesLabel sh @ PRU ${StockMarketParser.formatPriceWithCurrency(valuation.averageBuyPrice, stock.currency)}")
                                valuation.holdingAccountName?.let { append(" • $it") }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Value ${StockMarketParser.formatPriceWithCurrency(valuation.marketValue, stock.currency)} • P&L $pnlSign${StockMarketParser.formatPriceWithCurrency(valuation.unrealizedGainLoss, stock.currency)} ($pnlSign${String.format(Locale.US, "%.2f%%", valuation.unrealizedGainPercent)})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = pnlColor
                        )
                    }
                    androidx.compose.material3.TextButton(onClick = onEditHolding) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Holding")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    androidx.compose.material3.TextButton(onClick = onEditHolding) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Holding (Shares & PRU)")
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStockSparkline(
    points: List<Double>,
    strokeColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val minVal = points.minOrNull() ?: return@Canvas
        val maxVal = points.maxOrNull() ?: return@Canvas
        val span = maxVal - minVal
        val w = size.width
        val h = size.height
        val padY = 2.dp.toPx()
        val usableHeight = (h - padY * 2f).coerceAtLeast(1f)

        val coordinates = points.mapIndexed { index, value ->
            val x = if (points.size <= 1) 0f else (index.toFloat() / (points.size - 1).toFloat()) * w
            val normalizedY = if (span <= 1e-9) 0.5f else ((value - minVal) / span).toFloat()
            val y = h - padY - (normalizedY * usableHeight)
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(coordinates.first().x, coordinates.first().y)
            for (i in 1 until coordinates.size) {
                lineTo(coordinates[i].x, coordinates[i].y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(coordinates.last().x, h)
            lineTo(coordinates.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(strokeColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TargetAllocationAndDcaCard(
    allocationSummary: PortfolioAllocationSummary,
    deployableSurplus: Double,
    currencySymbol: String,
    isNothing: Boolean,
    cardCorner: androidx.compose.ui.unit.Dp,
    buttonCorner: androidx.compose.ui.unit.Dp,
    titleFont: FontFamily,
    primaryAccent: Color,
    onOpenDcaSheet: (symbol: String?, suggestedAmount: Double?) -> Unit
) {
    val targetedItems = allocationSummary.items.filter { it.targetPercent != null }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothing) "TARGET ALLOCATION & DCA" else "Target Allocation & Smart DCA",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (targetedItems.isEmpty()) {
                            "Tap a holding to set Target % weights and unlock drift tracking"
                        } else {
                            "Assigned ${String.format(Locale.US, "%.1f%%", allocationSummary.totalAssignedTargetPercent)} of 100%"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (allocationSummary.exceedsHundredPercent) WarmCoral else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        val topSplit = allocationSummary.items.maxByOrNull { it.recommendedDcaAmount }
                        onOpenDcaSheet(
                            topSplit?.takeIf { it.recommendedDcaAmount > 0.0 }?.symbol,
                            topSplit?.takeIf { it.recommendedDcaAmount > 0.0 }?.recommendedDcaAmount
                        )
                    },
                    shape = RoundedCornerShape(buttonCorner),
                    colors = ButtonDefaults.buttonColors(containerColor = primaryAccent, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isNothing) "1-TAP DCA" else "1-Tap DCA",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (allocationSummary.exceedsHundredPercent) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WarmCoral.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Total assigned target weights exceed 100% (${String.format(Locale.US, "%.1f%%", allocationSummary.totalAssignedTargetPercent)}). Adjust holding targets.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmCoral,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (targetedItems.isNotEmpty()) {
                targetedItems.forEach { item ->
                    val drift = item.driftPercent ?: 0.0
                    val driftSign = if (drift >= 0.0) "+" else ""
                    val driftColor = when {
                        drift < -1.5 -> WarmAmber
                        drift > 1.5 -> WarmIndigo
                        else -> WarmEmerald
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.symbol} • ${String.format(Locale.US, "%.1f%%", item.actualPercent)} vs ${String.format(Locale.US, "%.1f%%", item.targetPercent ?: 0.0)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Drift $driftSign${String.format(Locale.US, "%.1f%%", drift)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = driftColor
                            )
                        }
                        if (item.recommendedDcaAmount > 0.0) {
                            OutlinedButton(
                                onClick = { onOpenDcaSheet(item.symbol, item.recommendedDcaAmount) },
                                shape = RoundedCornerShape(buttonCorner),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "DCA ${formatMaskedAmount(item.recommendedDcaAmount, currencySymbol)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else if (deployableSurplus > 0.0) {
                Text(
                    text = "Deployable surplus available: ${formatMaskedAmount(deployableSurplus, currencySymbol)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmEmerald,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun OneTapDcaSheet(
    trackedStocks: List<TrackedStockEntity>,
    accounts: List<AccountEntity>,
    currencySymbol: String,
    defaultAmount: Double,
    initialSymbol: String?,
    isNothing: Boolean,
    onExecute: (fromAccountId: String, toAccountId: String, symbol: String, amount: Double, executionPrice: Double) -> Unit,
    onDismiss: () -> Unit
) {
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }
    val checkingAccounts = remember(activeAccounts) { activeAccounts.filter { it.type == "CHECKING" }.ifEmpty { activeAccounts } }
    val investmentAccounts = remember(activeAccounts) { activeAccounts.filter { it.type == "INVESTMENT" }.ifEmpty { activeAccounts } }

    var selectedSymbol by remember(initialSymbol, trackedStocks) {
        mutableStateOf(initialSymbol ?: trackedStocks.firstOrNull()?.symbol.orEmpty())
    }
    val selectedStock = trackedStocks.firstOrNull { it.symbol == selectedSymbol }
    var selectedFromId by remember(checkingAccounts) {
        mutableStateOf(checkingAccounts.firstOrNull()?.id.orEmpty())
    }
    var selectedToId by remember(selectedStock, investmentAccounts) {
        mutableStateOf(
            selectedStock?.holdingAccountId?.takeIf { id -> investmentAccounts.any { it.id == id } }
                ?: investmentAccounts.firstOrNull()?.id.orEmpty()
        )
    }
    var amountText by remember(defaultAmount) {
        mutableStateOf(if (defaultAmount > 0.0) String.format(Locale.US, "%.2f", defaultAmount) else "100.00")
    }
    var priceText by remember(selectedStock) {
        val defaultPrice = selectedStock?.let { if (it.lastPrice > 0.0) it.lastPrice else it.averageBuyPrice } ?: 0.0
        mutableStateOf(if (defaultPrice > 0.0) String.format(Locale.US, "%.2f", defaultPrice) else "")
    }

    val parsedAmount = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val parsedPrice = priceText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val addedShares = if (parsedAmount > 0.0 && parsedPrice > 0.0) parsedAmount / parsedPrice else 0.0
    val (newTotalShares, newPru) = remember(selectedStock, addedShares, parsedPrice) {
        if (selectedStock != null && addedShares > 0.0) {
            PortfolioAnalyticsCalculator.computeWeightedPru(
                existingShares = selectedStock.sharesOwned,
                existingAveragePrice = selectedStock.averageBuyPrice,
                addedShares = addedShares,
                executionPrice = parsedPrice
            )
        } else {
            (selectedStock?.sharesOwned ?: 0.0) to (selectedStock?.averageBuyPrice ?: 0.0)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isNothing) "1-TAP DCA CONTRIBUTION" else "1-Tap DCA Contribution",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (trackedStocks.isNotEmpty()) {
                Text("Select Holding / Ticker", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    trackedStocks.forEach { stock ->
                        FilterChip(
                            selected = selectedSymbol == stock.symbol,
                            onClick = {
                                selectedSymbol = stock.symbol
                                val p = if (stock.lastPrice > 0.0) stock.lastPrice else stock.averageBuyPrice
                                if (p > 0.0) priceText = String.format(Locale.US, "%.2f", p)
                                stock.holdingAccountId?.let { accId ->
                                    if (investmentAccounts.any { it.id == accId }) selectedToId = accId
                                }
                            },
                            label = { Text(stock.symbol) }
                        )
                    }
                }
            }

            if (checkingAccounts.isNotEmpty()) {
                Text("Source Account", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    checkingAccounts.forEach { acc ->
                        FilterChip(
                            selected = selectedFromId == acc.id,
                            onClick = { selectedFromId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
            }

            if (investmentAccounts.isNotEmpty()) {
                Text("Destination PEA / CTO", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    investmentAccounts.forEach { acc ->
                        FilterChip(
                            selected = selectedToId == acc.id,
                            onClick = { selectedToId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currencySymbol)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Share Price") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }

            if (addedShares > 0.0 && selectedStock != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WarmEmerald.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Preview: +${String.format(Locale.US, "%.4f", addedShares)} sh -> ${String.format(Locale.US, "%.4f", newTotalShares)} sh total",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = WarmEmerald
                        )
                        Text(
                            text = "New Weighted PRU: ${StockMarketParser.formatPriceWithCurrency(newPru, selectedStock.currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onExecute(selectedFromId, selectedToId, selectedSymbol, parsedAmount, parsedPrice)
                    },
                    enabled = selectedSymbol.isNotBlank() && selectedFromId.isNotBlank() && selectedToId.isNotBlank() && parsedAmount > 0.0 && parsedPrice > 0.0,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Execute DCA")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
