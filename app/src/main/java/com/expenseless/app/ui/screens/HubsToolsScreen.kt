package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.ImpulseItemEntity
import com.expenseless.app.data.MerchantRuleEntity
import com.expenseless.app.data.MileageEntryEntity
import com.expenseless.app.data.SplitGroupEntity
import com.expenseless.app.data.StatementImportBatchEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.MerchantRuleEngine
import com.expenseless.app.domain.BurnTrajectoryCalculator
import com.expenseless.app.domain.CategoryEnvelopeCalculator
import com.expenseless.app.domain.CycleWrappedCalculator
import com.expenseless.app.domain.DashboardSummary
import com.expenseless.app.domain.EnvelopeStatus
import com.expenseless.app.domain.ImpulseLockerCalculator
import com.expenseless.app.domain.IntentRouter
import com.expenseless.app.widget.QuickLogWidgetProvider
import com.expenseless.app.domain.InstallmentHubSummary
import com.expenseless.app.domain.LoanHubSummary
import com.expenseless.app.domain.NdfLedgerSummary
import com.expenseless.app.domain.SplitLedgerBundle
import com.expenseless.app.domain.SplitLedgerSyncCodec
import com.expenseless.app.domain.SubscriptionHubSummary
import com.expenseless.app.domain.TripHubSummary
import com.expenseless.app.domain.WrappedCard
import com.expenseless.app.ui.components.LocalPrivacyBlurEnabled
import com.expenseless.app.ui.components.PrivacyEyeToggleButton
import com.expenseless.app.ui.components.formatMaskedAmount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.expenseless.app.ui.sheets.AccountReconciliationSheet
import com.expenseless.app.ui.sheets.AnnualReportSheet
import com.expenseless.app.ui.sheets.BillCalendarSheet
import com.expenseless.app.ui.sheets.CycleWrappedSheet
import com.expenseless.app.ui.sheets.SavingsGoalsSheet
import com.expenseless.app.ui.sheets.EnvelopeManagerSheet
import com.expenseless.app.ui.sheets.FxRateToolSheet
import com.expenseless.app.ui.sheets.ImpulseLockerSheet
import com.expenseless.app.ui.sheets.MerchantRulesSheet
import com.expenseless.app.ui.sheets.MileageSheet
import com.expenseless.app.ui.sheets.SplitLedgerHubSheet
import com.expenseless.app.ui.sheets.WhatIfSimulatorSheet
import com.expenseless.app.ui.theme.LocalIsDarkTheme
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo
import com.expenseless.app.ui.theme.WarmSky
import com.expenseless.app.ui.theme.WarmTeal
import com.expenseless.app.ui.theme.WarmViolet
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

@Composable
fun HubsToolsScreen(
    summary: DashboardSummary,
    installmentHubSummary: InstallmentHubSummary,
    ndfLedgerSummary: NdfLedgerSummary,
    subscriptionHubSummary: SubscriptionHubSummary,
    loanHubSummary: LoanHubSummary,
    tripHubSummary: TripHubSummary,
    onOpenInstallmentHub: () -> Unit,
    onOpenNdfHub: () -> Unit,
    onOpenSubscriptionHub: () -> Unit,
    onOpenLoanHub: () -> Unit,
    onOpenTripHub: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenIncomeHub: () -> Unit = {},
    onOpenPaydayRoutine: () -> Unit = {},
    onOpenReceiptVault: () -> Unit = {},
    onOpenDividendCalendar: () -> Unit = {},
    onOpenDebtPayoffSimulator: () -> Unit = {},
    onOpenWifiCompanion: () -> Unit = {},
    onOpenNfcQuickLog: () -> Unit = {},
    onTogglePrivacyBlur: () -> Unit = {}
) {
    val isNothing = LocalIsNothingTheme.current
    val isDark = LocalIsDarkTheme.current
    val context = LocalContext.current
    val db = remember(context) { AppDatabase.getInstance(context) }
    val scope = rememberCoroutineScope()
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.Default
    val cardCorner = if (isNothing) 12.dp else 18.dp

    var showEnvelopes by remember { mutableStateOf(false) }
    var showWhatIf by remember { mutableStateOf(false) }
    var showImpulseLocker by remember { mutableStateOf(false) }
    var showMileage by remember { mutableStateOf(false) }
    var showFxTool by remember { mutableStateOf(false) }
    var showSplits by remember { mutableStateOf(false) }
    var showWrapped by remember { mutableStateOf(false) }
    var showBillCalendar by remember { mutableStateOf(false) }
    var showSavingsGoals by remember { mutableStateOf(false) }
    var showAutomationDialog by remember { mutableStateOf(false) }
    var showAnnualReport by remember { mutableStateOf(false) }
    var showMerchantRules by remember { mutableStateOf(false) }
    var showImportHistory by remember { mutableStateOf(false) }
    var importBatches by remember { mutableStateOf<List<StatementImportBatchEntity>>(emptyList()) }
    var reconcileAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var allAccounts by remember { mutableStateOf<List<AccountEntity>>(emptyList()) }
    var merchantRules by remember { mutableStateOf<List<MerchantRuleEntity>>(emptyList()) }
    var ruleCategories by remember { mutableStateOf<List<CategoryEntity>>(emptyList()) }
    var ruleCards by remember { mutableStateOf<List<CardEntity>>(emptyList()) }
    var ruleTransactions by remember { mutableStateOf<List<TransactionEntity>>(emptyList()) }

    var envelopeStatuses by remember { mutableStateOf<List<EnvelopeStatus>>(emptyList()) }
    var allCategoryNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var impulseSummary by remember {
        mutableStateOf(
            ImpulseLockerCalculator.summarize(
                items = emptyList(),
                todayEpochDay = LocalDate.now().toEpochDay()
            )
        )
    }
    var mileageEntries by remember { mutableStateOf<List<MileageEntryEntity>>(emptyList()) }
    var groups by remember { mutableStateOf<List<SplitGroupEntity>>(emptyList()) }
    var wrappedCards by remember { mutableStateOf<List<WrappedCard>>(emptyList()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 120.dp + navBarBottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item(key = "hubs_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothing) "HUBS & TOOLS" else "Hubs & Tools",
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isNothing) {
                            "COMMITMENTS • TRAVEL • UTILITIES"
                        } else {
                            "Track commitments, travel & smart utilities"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PrivacyEyeToggleButton(
                        isPrivacyEnabled = LocalPrivacyBlurEnabled.current,
                        onToggle = onTogglePrivacyBlur
                    )
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            }
        }

        // Section 1: Commitments & Tracking
        item(key = "hubs_commitments_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HubSectionLabel(title = "COMMITMENTS & TRACKING", isNothing = isNothing)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HubMetricCard(
                        title = if (isNothing) "NDF OWED" else "Work Expenses",
                        value = formatMaskedAmount(ndfLedgerSummary.netCompanyOwesYou),
                        badge = "${ndfLedgerSummary.openReceiptsCount} open",
                        badgeAlert = false,
                        icon = Icons.Default.Work,
                        accentColor = if (isNothing) NothingRed else WarmTeal,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = onOpenNdfHub,
                        modifier = Modifier.weight(1f)
                    )
                    val dueCount = installmentHubSummary.dueToConfirmTransactions.size
                    HubMetricCard(
                        title = if (isNothing) "PAY IN X" else "Pay in X (BNPL)",
                        value = formatMaskedAmount(installmentHubSummary.totalOutstandingLiability),
                        badge = if (dueCount > 0) "$dueCount due" else "${installmentHubSummary.activePlans.size} plans",
                        badgeAlert = dueCount > 0,
                        icon = Icons.Default.CalendarMonth,
                        accentColor = if (isNothing) NothingRed else WarmAmber,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = onOpenInstallmentHub,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HubMetricCard(
                        title = if (isNothing) "SUBS" else "Subscriptions",
                        value = "${formatMaskedAmount(subscriptionHubSummary.activeMonthlyCommitment)}/mo",
                        badge = "${subscriptionHubSummary.activeCount} active",
                        badgeAlert = false,
                        icon = Icons.Default.Autorenew,
                        accentColor = if (isNothing) Color.White else WarmViolet,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = onOpenSubscriptionHub,
                        modifier = Modifier.weight(1f)
                    )
                    HubMetricCard(
                        title = if (isNothing) "LOANS" else "Loans",
                        value = formatMaskedAmount(loanHubSummary.totalRemainingDebt),
                        badge = "${loanHubSummary.activeLoanCount} active",
                        badgeAlert = false,
                        icon = Icons.Default.AccountBalance,
                        accentColor = if (isNothing) Color.White else WarmIndigo,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = onOpenLoanHub,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Trips full-width banner card
                val tripAccent = if (isNothing) NothingRed else WarmAmber
                val tripSubtitle = if (tripHubSummary.activeTripCount == 0) {
                    "Tag #WeekendTrip or #Tokyo27 to group travel costs"
                } else {
                    val previewTags = tripHubSummary.availableTags.take(2).joinToString(" • ")
                    "${tripHubSummary.activeTripCount} active • $previewTags"
                }
                Surface(
                    shape = RoundedCornerShape(cardCorner),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTripHub() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(if (isNothing) 8.dp else 12.dp))
                                .background(
                                    if (isNothing) Color(0xFF1E1E1E)
                                    else tripAccent.copy(alpha = if (isDark) 0.22f else 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flight,
                                contentDescription = null,
                                tint = tripAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isNothing) "TRIPS & GETAWAYS" else "Trips & Getaways",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = tripSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = formatMaskedAmount(tripHubSummary.totalTripSpend),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Section 2: Shared & Work Tools
        item(key = "hubs_shared_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HubSectionLabel(title = "SHARED & WORK TOOLS", isNothing = isNothing)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactToolTile(
                        label = if (isNothing) "SPLITS" else "Split Ledger",
                        icon = Icons.Default.Group,
                        accentColor = if (isNothing) Color.White else WarmSky,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = {
                            showSplits = true
                            scope.launch { groups = db.splitLedgerDao().getGroupsOnce() }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    CompactToolTile(
                        label = if (isNothing) "MILEAGE" else "Mileage",
                        icon = Icons.Default.DirectionsCar,
                        accentColor = if (isNothing) Color.White else WarmEmerald,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = {
                            showMileage = true
                            scope.launch { mileageEntries = db.mileageDao().getAllOnce() }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    CompactToolTile(
                        label = if (isNothing) "FX RATES" else "FX Rates",
                        icon = Icons.Default.CurrencyExchange,
                        accentColor = if (isNothing) Color.White else WarmViolet,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = { showFxTool = true },
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalToolCard(
                    title = if (isNothing) "MERCHANT RULES" else "Merchant Rules",
                    subtitle = "Auto-tag category, card, #Trip & NDF",
                    icon = Icons.Default.AutoFixHigh,
                    accentColor = if (isNothing) NothingRed else WarmAmber,
                    cardCorner = cardCorner,
                    isNothing = isNothing,
                    isDark = isDark,
                    onClick = {
                        showMerchantRules = true
                        scope.launch {
                            merchantRules = db.merchantRuleDao().getAll()
                            ruleCategories = db.expenseDao().getAllCategoriesOnce()
                            ruleCards = db.expenseDao().getAllCardsOnce()
                            ruleTransactions = db.expenseDao().getAllTransactionEntitiesOnce()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactToolTile(
                        label = if (isNothing) "RECONCILE" else "Reconcile",
                        icon = Icons.Default.Balance,
                        accentColor = if (isNothing) Color.White else WarmTeal,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = {
                            scope.launch {
                                val loaded = db.expenseDao().getAllAccountsOnce()
                                allAccounts = loaded
                                reconcileAccount = loaded.firstOrNull()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    CompactToolTile(
                        label = if (isNothing) "IMPORTS" else "Import Undo",
                        icon = Icons.Default.History,
                        accentColor = if (isNothing) Color.White else WarmIndigo,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = {
                            showImportHistory = true
                            scope.launch {
                                importBatches = db.statementImportDao().getBatchesOnce()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactToolTile(
                        label = if (isNothing) "CALENDAR" else "Calendar",
                        icon = Icons.Default.CalendarMonth,
                        accentColor = if (isNothing) NothingRed else WarmSky,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = { showBillCalendar = true },
                        modifier = Modifier.weight(1f)
                    )
                    CompactToolTile(
                        label = if (isNothing) "GOALS" else "Goals",
                        icon = Icons.Default.Savings,
                        accentColor = if (isNothing) Color.White else WarmEmerald,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = { showSavingsGoals = true },
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalToolCard(
                    title = if (isNothing) "WIDGETS & AUTOMATION" else "Widgets & Automation",
                    subtitle = "Pin Quick-Log widget & Tasker deep links",
                    icon = Icons.Default.Widgets,
                    accentColor = if (isNothing) Color.White else WarmViolet,
                    cardCorner = cardCorner,
                    isNothing = isNothing,
                    isDark = isDark,
                    onClick = { showAutomationDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalToolCard(
                    title = if (isNothing) "RECEIPT VAULT" else "Receipt Vault",
                    subtitle = "Return deadlines & warranty tracking",
                    icon = Icons.Default.Shield,
                    accentColor = if (isNothing) Color.White else WarmTeal,
                    cardCorner = cardCorner,
                    isNothing = isNothing,
                    isDark = isDark,
                    onClick = onOpenReceiptVault,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalToolCard(
                    title = if (isNothing) "ANNUAL TAX PACK" else "Annual Tax Pack",
                    subtitle = "Year-end PDF summary & YoY comparison",
                    icon = Icons.Default.Description,
                    accentColor = if (isNothing) NothingRed else WarmEmerald,
                    cardCorner = cardCorner,
                    isNothing = isNothing,
                    isDark = isDark,
                    onClick = { showAnnualReport = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Section 3: Planning & Insights
        item(key = "hubs_planning_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HubSectionLabel(title = "PLANNING & INSIGHTS", isNothing = isNothing)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalToolCard(
                        title = if (isNothing) "WI-FI WEB" else "Wi-Fi Companion",
                        subtitle = "QR LAN dashboard",
                        icon = Icons.Default.Tune,
                        accentColor = if (isNothing) NothingRed else WarmSky,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = onOpenWifiCompanion,
                        modifier = Modifier.weight(1f)
                    )
                    HorizontalToolCard(
                        title = if (isNothing) "NFC TAGS" else "NFC Quick-Log",
                        subtitle = "Tap-to-log stickers",
                        icon = Icons.Default.Inventory2,
                        accentColor = if (isNothing) Color.White else WarmIndigo,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = onOpenNfcQuickLog,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalToolCard(
                        title = if (isNothing) "DIVIDENDS" else "Dividend Calendar",
                        subtitle = "PEA 17.2% vs CTO",
                        icon = Icons.Default.Inventory2,
                        accentColor = if (isNothing) NothingRed else WarmEmerald,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = onOpenDividendCalendar,
                        modifier = Modifier.weight(1f)
                    )
                    HorizontalToolCard(
                        title = if (isNothing) "DEBT PLANNER" else "Debt Planner",
                        subtitle = "Snowball vs Avalanche",
                        icon = Icons.Default.Balance,
                        accentColor = if (isNothing) Color.White else WarmIndigo,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = onOpenDebtPayoffSimulator,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalToolCard(
                        title = if (isNothing) "ENVELOPES" else "Envelopes",
                        subtitle = "Rollover caps",
                        icon = Icons.Default.Inventory2,
                        accentColor = if (isNothing) NothingRed else WarmEmerald,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = {
                            showEnvelopes = true
                            scope.launch {
                                val today = LocalDate.now().toEpochDay()
                                val cats = db.expenseDao().getAllCategoriesOnce()
                                allCategoryNames = cats.associate { it.id to it.name }
                                val envs = db.envelopeDao().getAllOnce()
                                val spendByCat = summary.categoryBreakdowns.associate { it.categoryId to it.amount }
                                envelopeStatuses = envs.map {
                                    CategoryEnvelopeCalculator.computeStatus(
                                        envelope = it,
                                        spentInCycle = spendByCat[it.categoryId] ?: 0.0,
                                        todayEpochDay = today
                                    )
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    HorizontalToolCard(
                        title = if (isNothing) "WHAT-IF" else "What-If",
                        subtitle = "Simulate buy",
                        icon = Icons.Default.Tune,
                        accentColor = if (isNothing) Color.White else WarmSky,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = { showWhatIf = true },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalToolCard(
                        title = if (isNothing) "COOL-OFF" else "Cool-Off",
                        subtitle = "Impulse guard",
                        icon = Icons.Default.Shield,
                        accentColor = if (isNothing) NothingRed else WarmCoral,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = {
                            showImpulseLocker = true
                            scope.launch {
                                val items = db.impulseDao().getAllOnce()
                                impulseSummary = ImpulseLockerCalculator.summarize(
                                    items = items,
                                    todayEpochDay = LocalDate.now().toEpochDay()
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    HorizontalToolCard(
                        title = if (isNothing) "WRAPPED" else "Cycle Wrapped",
                        subtitle = "Monthly story",
                        icon = Icons.Default.AutoAwesome,
                        accentColor = if (isNothing) Color.White else WarmViolet,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = {
                            showWrapped = true
                            scope.launch {
                                val top = summary.categoryBreakdowns.maxByOrNull { it.amount }
                                val resisted = db.impulseDao().getAllOnce()
                                    .filter { it.status == "RESISTED" }
                                    .sumOf { it.estimatedAmount }
                                wrappedCards = CycleWrappedCalculator.buildCards(
                                    cycleLabel = summary.cycleWindow.label,
                                    monthlyBudget = summary.monthlyBudget,
                                    netSpend = summary.netSpend,
                                    topCategoryName = top?.categoryName,
                                    topCategoryAmount = top?.amount ?: 0.0,
                                    noSpendDays = 0,
                                    bestStreak = 0,
                                    resistedImpulsesEur = resisted
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalToolCard(
                        title = if (isNothing) "INCOME HUB" else "Income Hub",
                        subtitle = "Salary, vouchers & tax",
                        icon = Icons.Default.AccountBalance,
                        accentColor = if (isNothing) NothingRed else WarmEmerald,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = onOpenIncomeHub,
                        modifier = Modifier.weight(1f)
                    )
                    HorizontalToolCard(
                        title = if (isNothing) "PAYDAY ROUTINE" else "Payday Routine",
                        subtitle = "Monthly reset checklist",
                        icon = Icons.Default.Autorenew,
                        accentColor = if (isNothing) Color.White else WarmSky,
                        cardCorner = cardCorner,
                        isNothing = isNothing,
                        isDark = isDark,
                        onClick = onOpenPaydayRoutine,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showEnvelopes) {
        EnvelopeManagerSheet(
            statuses = envelopeStatuses,
            categoryNames = allCategoryNames.ifEmpty {
                summary.categoryBreakdowns.associate { it.categoryId to it.categoryName }
            },
            onUpsertEnvelope = { env ->
                scope.launch {
                    db.envelopeDao().upsert(env)
                    val today = LocalDate.now().toEpochDay()
                    val spendByCat = summary.categoryBreakdowns.associate { it.categoryId to it.amount }
                    envelopeStatuses = db.envelopeDao().getAllOnce().map {
                        CategoryEnvelopeCalculator.computeStatus(
                            envelope = it,
                            spentInCycle = spendByCat[it.categoryId] ?: 0.0,
                            todayEpochDay = today
                        )
                    }
                }
            },
            onDeleteEnvelope = { env ->
                scope.launch {
                    db.envelopeDao().delete(env)
                    val today = LocalDate.now().toEpochDay()
                    val spendByCat = summary.categoryBreakdowns.associate { it.categoryId to it.amount }
                    envelopeStatuses = db.envelopeDao().getAllOnce().map {
                        CategoryEnvelopeCalculator.computeStatus(
                            envelope = it,
                            spentInCycle = spendByCat[it.categoryId] ?: 0.0,
                            todayEpochDay = today
                        )
                    }
                }
            },
            onDismiss = { showEnvelopes = false }
        )
    }

    if (showWhatIf) {
        val baseTrajectory = remember(summary) {
            BurnTrajectoryCalculator.computeTrajectory(
                cycleStartEpochDay = summary.cycleWindow.startEpochDay,
                cycleEndEpochDay = summary.cycleWindow.endEpochDay,
                todayEpochDay = LocalDate.now().toEpochDay(),
                monthlyBudget = summary.monthlyBudget,
                dailyActualSpend = emptyMap(),
                rollingDiscretionaryDailyAvg = summary.netSpend / summary.cycleWindow.daysElapsed.coerceAtLeast(1).toDouble()
            )
        }
        WhatIfSimulatorSheet(
            monthlyBudget = summary.monthlyBudget,
            currentNetSpend = summary.netSpend,
            daysRemaining = summary.cycleWindow.daysRemaining,
            baseTrajectory = baseTrajectory,
            onBuyAndLog = { showWhatIf = false },
            onSendToLocker = { amount ->
                val today = LocalDate.now().toEpochDay()
                scope.launch {
                    db.impulseDao().upsert(
                        ImpulseItemEntity(
                            title = "Simulated Purchase",
                            estimatedAmount = amount,
                            coolingDays = 14,
                            addedAtEpochDay = today,
                            unlockAtEpochDay = today + 14
                        )
                    )
                }
                showWhatIf = false
            },
            onDismiss = { showWhatIf = false }
        )
    }

    if (showImpulseLocker) {
        ImpulseLockerSheet(
            summary = impulseSummary,
            onResist = { status ->
                scope.launch {
                    db.impulseDao().update(
                        status.item.copy(
                            status = "RESISTED",
                            resolvedAtEpochDay = LocalDate.now().toEpochDay()
                        )
                    )
                    impulseSummary = ImpulseLockerCalculator.summarize(
                        items = db.impulseDao().getAllOnce(),
                        todayEpochDay = LocalDate.now().toEpochDay()
                    )
                }
            },
            onExtend7Days = { status ->
                scope.launch {
                    db.impulseDao().update(
                        status.item.copy(unlockAtEpochDay = status.item.unlockAtEpochDay + 7)
                    )
                    impulseSummary = ImpulseLockerCalculator.summarize(
                        items = db.impulseDao().getAllOnce(),
                        todayEpochDay = LocalDate.now().toEpochDay()
                    )
                }
            },
            onDismiss = { showImpulseLocker = false }
        )
    }

    if (showMileage) {
        MileageSheet(
            entries = mileageEntries,
            onAddEntry = { entry ->
                scope.launch {
                    db.mileageDao().upsert(entry)
                    mileageEntries = db.mileageDao().getAllOnce()
                }
            },
            onDeleteEntry = { entry ->
                scope.launch {
                    db.mileageDao().delete(entry)
                    mileageEntries = db.mileageDao().getAllOnce()
                }
            },
            onDismiss = { showMileage = false }
        )
    }

    if (showFxTool) {
        FxRateToolSheet(onDismiss = { showFxTool = false })
    }

    if (showSplits) {
        var e2eeSpaces by remember { mutableStateOf<Map<String, com.expenseless.app.data.E2eeSyncSpaceEntity>>(emptyMap()) }
        androidx.compose.runtime.LaunchedEffect(showSplits) {
            e2eeSpaces = db.e2eeSyncDao().getAllSpacesOnce().associateBy { it.groupId }
        }
        SplitLedgerHubSheet(
            groups = groups,
            onCreateGroup = { name ->
                scope.launch {
                    db.splitLedgerDao().upsertGroup(SplitGroupEntity(name = name))
                    groups = db.splitLedgerDao().getGroupsOnce()
                }
            },
            onExportGroupPayload = { group ->
                val dao = db.splitLedgerDao()
                val bundle = SplitLedgerBundle(
                    group = dao.getGroupByIdIncludingDeleted(group.id) ?: group,
                    participants = dao.getParticipantsForGroupIncludingDeleted(group.id),
                    entries = dao.getEntriesForGroupIncludingDeleted(group.id)
                )
                SplitLedgerSyncCodec.encode(bundle)
            },
            onImportPayload = { raw ->
                val decoded = SplitLedgerSyncCodec.decode(raw)
                decoded.map { remote ->
                    val dao = db.splitLedgerDao()
                    val localGroup = dao.getGroupByIdIncludingDeleted(remote.group.id)
                    val local = localGroup?.let {
                        SplitLedgerBundle(
                            group = it,
                            participants = dao.getParticipantsForGroupIncludingDeleted(it.id),
                            entries = dao.getEntriesForGroupIncludingDeleted(it.id)
                        )
                    }
                    val merged = SplitLedgerSyncCodec.merge(local, remote)
                    dao.upsertGroup(merged.group)
                    merged.participants.forEach { dao.upsertParticipant(it) }
                    merged.entries.forEach { dao.upsertEntry(it) }
                    groups = dao.getGroupsOnce()
                    "Merged \"${merged.group.name}\" (+${merged.addedEntries} entries, +${merged.addedParticipants} members)"
                }
            },
            e2eeSpaces = e2eeSpaces,
            onSaveE2eeSpace = { space ->
                scope.launch {
                    db.e2eeSyncDao().upsertSpace(space)
                    e2eeSpaces = db.e2eeSyncDao().getAllSpacesOnce().associateBy { it.groupId }
                }
            },
            onRevokeE2eeSpace = { groupId ->
                scope.launch {
                    db.e2eeSyncDao().deleteSpace(groupId)
                    e2eeSpaces = db.e2eeSyncDao().getAllSpacesOnce().associateBy { it.groupId }
                }
            },
            onSyncE2eeSpace = { group, space ->
                val dao = db.splitLedgerDao()
                val bundle = SplitLedgerBundle(
                    group = dao.getGroupByIdIncludingDeleted(group.id) ?: group,
                    participants = dao.getParticipantsForGroupIncludingDeleted(group.id),
                    entries = dao.getEntriesForGroupIncludingDeleted(group.id)
                )
                val token = com.expenseless.app.data.GoogleDriveSyncManager(context).getValidAccessToken()
                val outcome = com.expenseless.app.data.E2eeDriveSyncManager.syncSpace(
                    context = context,
                    space = space,
                    localBundle = bundle,
                    accessToken = token,
                    onMergedBundle = { mergedBundle ->
                        dao.upsertGroup(mergedBundle.group)
                        mergedBundle.participants.forEach { dao.upsertParticipant(it) }
                        mergedBundle.entries.forEach { dao.upsertEntry(it) }
                        groups = dao.getGroupsOnce()
                    }
                )
                db.e2eeSyncDao().upsertSpace(
                    space.copy(
                        syncStatus = outcome.status,
                        lastEtag = outcome.newEtag ?: space.lastEtag,
                        lastSyncedAtEpochMs = if (outcome.status == "SYNCED") System.currentTimeMillis() else space.lastSyncedAtEpochMs
                    )
                )
                e2eeSpaces = db.e2eeSyncDao().getAllSpacesOnce().associateBy { it.groupId }
                outcome.message
            },
            onSyncHouseholdSpace = { space ->
                val scopes = com.expenseless.app.domain.HouseholdSyncCodec.parseScopes(space.syncScopesCsv)
                val envList = if (com.expenseless.app.domain.HouseholdSyncCodec.SCOPE_ENVELOPES in scopes) {
                    db.envelopeDao().getEnvelopesForSpaceOnce(space.groupId)
                        .map { com.expenseless.app.domain.SharedEnvelopePayload.fromEntity(it) }
                } else emptyList()
                val goalList = if (com.expenseless.app.domain.HouseholdSyncCodec.SCOPE_GOALS in scopes) {
                    db.savingsGoalDao().getGoalsForSpaceOnce(space.groupId)
                        .map { com.expenseless.app.domain.SharedGoalPayload.fromEntity(it) }
                } else emptyList()
                val localBundle = com.expenseless.app.domain.HouseholdSyncBundle(
                    spaceId = space.groupId,
                    envelopes = envList,
                    goals = goalList
                )
                val token = com.expenseless.app.data.GoogleDriveSyncManager(context).getValidAccessToken()
                val outcome = com.expenseless.app.data.E2eeDriveSyncManager.syncHouseholdBundle(
                    context = context,
                    space = space,
                    localBundle = localBundle,
                    accessToken = token,
                    onMergedBundle = { merged ->
                        if (merged.envelopes.isNotEmpty()) {
                            db.envelopeDao().upsertEnvelopes(merged.envelopes.map { it.toEntity(space.groupId) })
                        }
                        if (merged.goals.isNotEmpty()) {
                            db.savingsGoalDao().upsertGoals(merged.goals.map { it.toEntity(space.groupId) })
                        }
                    }
                )
                val now = System.currentTimeMillis()
                db.e2eeSyncDao().upsertSpace(
                    space.copy(
                        syncStatus = outcome.status,
                        envelopesLastSyncedAtEpochMs = if (outcome.status == "SYNCED" && com.expenseless.app.domain.HouseholdSyncCodec.SCOPE_ENVELOPES in scopes) now else space.envelopesLastSyncedAtEpochMs,
                        goalsLastSyncedAtEpochMs = if (outcome.status == "SYNCED" && com.expenseless.app.domain.HouseholdSyncCodec.SCOPE_GOALS in scopes) now else space.goalsLastSyncedAtEpochMs
                    )
                )
                e2eeSpaces = db.e2eeSyncDao().getAllSpacesOnce().associateBy { it.groupId }
                outcome.message
            },
            onDeleteGroup = { group ->
                scope.launch {
                    val now = System.currentTimeMillis()
                    db.splitLedgerDao().softDeleteGroupCascade(group.id, now)
                    val existingSpace = db.e2eeSyncDao().getSpaceForGroup(group.id)
                    if (existingSpace != null) {
                        com.expenseless.app.data.E2eeCryptoEngine.deleteWrappedSpaceKey(
                            context,
                            existingSpace.wrappedKeyAlias
                        )
                        db.e2eeSyncDao().deleteSpace(group.id)
                    }
                    groups = db.splitLedgerDao().getGroupsOnce()
                    e2eeSpaces = db.e2eeSyncDao().getAllSpacesOnce().associateBy { it.groupId }
                }
            },
            onDismiss = { showSplits = false }
        )
    }

    if (showWrapped) {
        CycleWrappedSheet(
            cards = wrappedCards,
            onDismiss = { showWrapped = false }
        )
    }

    if (showBillCalendar) {
        BillCalendarSheet(onDismiss = { showBillCalendar = false })
    }

    if (showSavingsGoals) {
        SavingsGoalsSheet(onDismiss = { showSavingsGoals = false })
    }

    if (showAnnualReport) {
        AnnualReportSheet(onDismiss = { showAnnualReport = false })
    }

    if (showAutomationDialog) {
        AlertDialog(
            onDismissRequest = { showAutomationDialog = false },
            title = { Text("Widgets & Automation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Supported Tasker / Samsung Routines deep links:",
                        style = MaterialTheme.typography.labelMedium
                    )
                    IntentRouter.SUPPORTED_URIS.forEach { (label, uri) ->
                        Column {
                            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text(uri, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val manager = android.appwidget.AppWidgetManager.getInstance(context)
                    val provider = android.content.ComponentName(context, QuickLogWidgetProvider::class.java)
                    if (manager.isRequestPinAppWidgetSupported) {
                        manager.requestPinAppWidget(provider, null, null)
                    }
                    showAutomationDialog = false
                }) {
                    Text("Pin Quick-Log")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutomationDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showMerchantRules) {
        MerchantRulesSheet(
            rules = merchantRules,
            categories = ruleCategories,
            cards = ruleCards,
            transactions = ruleTransactions,
            onUpsertRule = { rule ->
                scope.launch {
                    db.merchantRuleDao().upsert(rule)
                    merchantRules = db.merchantRuleDao().getAll()
                }
            },
            onDeleteRule = { rule ->
                scope.launch {
                    db.merchantRuleDao().delete(rule)
                    merchantRules = db.merchantRuleDao().getAll()
                }
            },
            onBulkApplyRule = { rule ->
                scope.launch {
                    val allTxs = db.expenseDao().getAllTransactionEntitiesOnce()
                    val matched = allTxs.filter { MerchantRuleEngine.matches(rule, it.place, it.comments) }
                    matched.forEach { tx ->
                        val updated = MerchantRuleEngine.applyRule(rule, tx)
                        db.expenseDao().updateTransaction(updated)
                    }
                    if (matched.isNotEmpty()) {
                        db.merchantRuleDao().incrementMatchCount(rule.id, matched.size)
                    }
                    ruleTransactions = db.expenseDao().getAllTransactionEntitiesOnce()
                    merchantRules = db.merchantRuleDao().getAll()
                }
            },
            onDismiss = { showMerchantRules = false }
        )
    }

    reconcileAccount?.let { account ->
        AccountReconciliationSheet(
            account = account,
            onReconciled = { },
            onDismiss = { reconcileAccount = null }
        )
    }

    if (showImportHistory) {
        AlertDialog(
            onDismissRequest = { showImportHistory = false },
            title = { Text("Statement Import History") },
            text = {
                if (importBatches.isEmpty()) {
                    Text("No statement imports yet.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        importBatches.take(6).forEach { batch ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(batch.fileName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${batch.sourceFormat} · +${batch.importedCount} new, ${batch.mergedCount} merged",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                TextButton(onClick = {
                                    scope.launch {
                                        db.statementImportDao().deleteTransactionsByBatchId(batch.id)
                                        db.statementImportDao().deleteBatchById(batch.id)
                                        importBatches = db.statementImportDao().getBatchesOnce()
                                    }
                                }) {
                                    Text("Undo")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showImportHistory = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun HubSectionLabel(title: String, isNothing: Boolean) {
    Text(
        text = title.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelSmall,
        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp, start = 2.dp)
    )
}

@Composable
private fun HubMetricCard(
    title: String,
    value: String,
    badge: String,
    badgeAlert: Boolean,
    icon: ImageVector,
    accentColor: Color,
    cardCorner: androidx.compose.ui.unit.Dp,
    isNothing: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(cardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (badgeAlert) (if (isNothing) NothingRed else WarmCoral).copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(if (isNothing) 8.dp else 12.dp))
                    .background(
                        if (isNothing) Color(0xFF1E1E1E)
                        else accentColor.copy(alpha = if (isDark) 0.22f else 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.size(4.dp))
                val badgeBg = when {
                    badgeAlert -> if (isNothing) NothingRed else WarmCoral
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val badgeFg = when {
                    badgeAlert -> Color.White
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = RoundedCornerShape(if (isNothing) 4.dp else 50.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactToolTile(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    cardCorner: androidx.compose.ui.unit.Dp,
    isNothing: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(cardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(if (isNothing) 8.dp else 12.dp))
                    .background(
                        if (isNothing) Color(0xFF1E1E1E)
                        else accentColor.copy(alpha = if (isDark) 0.22f else 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HorizontalToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    cardCorner: androidx.compose.ui.unit.Dp,
    isNothing: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(cardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(if (isNothing) 8.dp else 10.dp))
                    .background(
                        if (isNothing) Color(0xFF1E1E1E)
                        else accentColor.copy(alpha = if (isDark) 0.22f else 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
