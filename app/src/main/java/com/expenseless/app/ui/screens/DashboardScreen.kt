package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.SubscriptionEntity
import com.expenseless.app.domain.CardBreakdown
import com.expenseless.app.domain.CardRewardsSummary
import com.expenseless.app.domain.CashFlowForecastSummary
import com.expenseless.app.domain.CategoryBreakdown
import com.expenseless.app.domain.DashboardSummary
import com.expenseless.app.domain.InstallmentHubSummary
import com.expenseless.app.domain.LoanHubSummary
import com.expenseless.app.domain.NdfLedgerSummary
import com.expenseless.app.domain.NetWorthSummary
import com.expenseless.app.domain.SetupChecklistItemKey
import com.expenseless.app.domain.SetupChecklistSummary
import com.expenseless.app.domain.SubscriptionHubSummary
import com.expenseless.app.domain.TripHubSummary
import com.expenseless.app.ui.components.LocalPrivacyBlurEnabled
import com.expenseless.app.ui.components.PrivacyEyeToggleButton
import com.expenseless.app.ui.components.formatMaskedAmount
import com.expenseless.app.ui.theme.CurrencyFormatConfig
import kotlinx.coroutines.launch
import com.expenseless.app.ui.theme.LocalCurrencySymbol
import com.expenseless.app.ui.theme.LocalIsDarkTheme
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmAmber
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo
import com.expenseless.app.ui.theme.WarmTeal
import com.expenseless.app.ui.theme.WarmViolet
import com.expenseless.app.ui.theme.cardBrandColor
import com.expenseless.app.ui.theme.categoryAccentColor
import com.expenseless.app.ui.theme.categoryIconVector
import com.expenseless.app.ui.theme.categorySquircleBackground
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun DashboardScreen(
    summary: DashboardSummary,
    installmentHubSummary: InstallmentHubSummary,
    ndfLedgerSummary: NdfLedgerSummary,
    subscriptionHubSummary: SubscriptionHubSummary,
    loanHubSummary: LoanHubSummary,
    tripHubSummary: TripHubSummary = TripHubSummary(),
    forecastSummary: CashFlowForecastSummary = CashFlowForecastSummary(),
    netWorthSummary: NetWorthSummary = NetWorthSummary(),
    cycleOffset: Int,
    onPreviousCycle: () -> Unit,
    onNextCycle: () -> Unit,
    onResetCycle: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInstallmentHub: () -> Unit,
    onOpenNdfHub: () -> Unit,
    onOpenSubscriptionHub: () -> Unit,
    onOpenLoanHub: () -> Unit,
    onOpenTripHub: () -> Unit = {},
    onOpenCashFlow: () -> Unit = {},
    onOpenDailySummary: () -> Unit = {},
    onOpenGeminiAdvisor: () -> Unit = {},
    onDrillDownToCategory: (String) -> Unit = {},
    onTogglePrivacyBlur: () -> Unit = {},
    cardRewardsSummary: CardRewardsSummary = CardRewardsSummary(),
    onOptimizeSubscription: (SubscriptionEntity, CardEntity) -> Unit = { _, _ -> },
    setupChecklistSummary: SetupChecklistSummary = SetupChecklistSummary(),
    isSetupChecklistDismissed: Boolean = true,
    onDismissSetupChecklist: () -> Unit = {},
    onSetupChecklistItemClick: (SetupChecklistItemKey) -> Unit = {}
) {
    val isDark = LocalIsDarkTheme.current
    val isNothing = LocalIsNothingTheme.current
    @Suppress("UNUSED_VARIABLE")
    val activeCurrency = LocalCurrencySymbol.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "cycle_selector") {
            Spacer(modifier = Modifier.height(4.dp))
            CycleSelectorBar(
                summary = summary,
                cycleOffset = cycleOffset,
                onPrevious = onPreviousCycle,
                onNext = onNextCycle,
                onReset = onResetCycle,
                onOpenSettings = onOpenSettings,
                onTogglePrivacyBlur = onTogglePrivacyBlur
            )
        }

        item(key = "budget_hero") {
            BudgetHeroCard(summary = summary)
        }

        item(key = "cycle_highlights") {
            CycleHighlightsStrip(summary = summary)
        }

        item(key = "budgeting_intelligence_row") {
            var showEnvelopes by remember { mutableStateOf(false) }
            var showWhatIf by remember { mutableStateOf(false) }
            var showImpulseLocker by remember { mutableStateOf(false) }

            val context = androidx.compose.ui.platform.LocalContext.current
            val db = remember(context) { com.expenseless.app.data.AppDatabase.getInstance(context) }
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            var envelopeStatuses by remember { mutableStateOf<List<com.expenseless.app.domain.EnvelopeStatus>>(emptyList()) }
            var allCategoryNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
            var impulseSummary by remember {
                mutableStateOf(
                    com.expenseless.app.domain.ImpulseLockerCalculator.summarize(
                        items = emptyList(),
                        todayEpochDay = java.time.LocalDate.now().toEpochDay()
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(if (isNothing) 10.dp else 14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            showEnvelopes = true
                            scope.launch {
                                val today = java.time.LocalDate.now().toEpochDay()
                                val cats = db.expenseDao().getAllCategoriesOnce()
                                allCategoryNames = cats.associate { it.id to it.name }
                                val envs = db.envelopeDao().getAllOnce()
                                val spendByCat = summary.categoryBreakdowns.associate { it.categoryId to it.amount }
                                envelopeStatuses = envs.map {
                                    com.expenseless.app.domain.CategoryEnvelopeCalculator.computeStatus(
                                        envelope = it,
                                        spentInCycle = spendByCat[it.categoryId] ?: 0.0,
                                        todayEpochDay = today
                                    )
                                }
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isNothing) "ENVELOPES" else "Envelopes",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "Rollover caps",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(if (isNothing) 10.dp else 14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showWhatIf = true }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isNothing) "WHAT-IF" else "What-If",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "Simulate buy",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(if (isNothing) 10.dp else 14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            showImpulseLocker = true
                            scope.launch {
                                val items = db.impulseDao().getAllOnce()
                                impulseSummary = com.expenseless.app.domain.ImpulseLockerCalculator.summarize(
                                    items = items,
                                    todayEpochDay = java.time.LocalDate.now().toEpochDay()
                                )
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isNothing) "LOCKER" else "Cool-Off",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "Impulse guard",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            if (showEnvelopes) {
                com.expenseless.app.ui.sheets.EnvelopeManagerSheet(
                    statuses = envelopeStatuses,
                    categoryNames = allCategoryNames.ifEmpty {
                        summary.categoryBreakdowns.associate { it.categoryId to it.categoryName }
                    },
                    onUpsertEnvelope = { env ->
                        scope.launch {
                            db.envelopeDao().upsert(env)
                            val today = java.time.LocalDate.now().toEpochDay()
                            val spendByCat = summary.categoryBreakdowns.associate { it.categoryId to it.amount }
                            envelopeStatuses = db.envelopeDao().getAllOnce().map {
                                com.expenseless.app.domain.CategoryEnvelopeCalculator.computeStatus(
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
                            val today = java.time.LocalDate.now().toEpochDay()
                            val spendByCat = summary.categoryBreakdowns.associate { it.categoryId to it.amount }
                            envelopeStatuses = db.envelopeDao().getAllOnce().map {
                                com.expenseless.app.domain.CategoryEnvelopeCalculator.computeStatus(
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
                    com.expenseless.app.domain.BurnTrajectoryCalculator.computeTrajectory(
                        cycleStartEpochDay = summary.cycleWindow.startEpochDay,
                        cycleEndEpochDay = summary.cycleWindow.endEpochDay,
                        todayEpochDay = java.time.LocalDate.now().toEpochDay(),
                        monthlyBudget = summary.monthlyBudget,
                        dailyActualSpend = emptyMap(),
                        rollingDiscretionaryDailyAvg = summary.netSpend / summary.cycleWindow.daysElapsed.coerceAtLeast(1).toDouble()
                    )
                }
                com.expenseless.app.ui.sheets.WhatIfSimulatorSheet(
                    monthlyBudget = summary.monthlyBudget,
                    currentNetSpend = summary.netSpend,
                    daysRemaining = summary.cycleWindow.daysRemaining,
                    baseTrajectory = baseTrajectory,
                    onBuyAndLog = { showWhatIf = false },
                    onSendToLocker = { amount ->
                        val today = java.time.LocalDate.now().toEpochDay()
                        scope.launch {
                            db.impulseDao().upsert(
                                com.expenseless.app.data.ImpulseItemEntity(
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
                com.expenseless.app.ui.sheets.ImpulseLockerSheet(
                    summary = impulseSummary,
                    onResist = { status ->
                        scope.launch {
                            db.impulseDao().update(
                                status.item.copy(
                                    status = "RESISTED",
                                    resolvedAtEpochDay = java.time.LocalDate.now().toEpochDay()
                                )
                            )
                            impulseSummary = com.expenseless.app.domain.ImpulseLockerCalculator.summarize(
                                items = db.impulseDao().getAllOnce(),
                                todayEpochDay = java.time.LocalDate.now().toEpochDay()
                            )
                        }
                    },
                    onExtend7Days = { status ->
                        scope.launch {
                            db.impulseDao().update(
                                status.item.copy(unlockAtEpochDay = status.item.unlockAtEpochDay + 7)
                            )
                            impulseSummary = com.expenseless.app.domain.ImpulseLockerCalculator.summarize(
                                items = db.impulseDao().getAllOnce(),
                                todayEpochDay = java.time.LocalDate.now().toEpochDay()
                            )
                        }
                    },
                    onDismiss = { showImpulseLocker = false }
                )
            }
        }

        item(key = "ndf_travel_row") {
            var showMileage by remember { mutableStateOf(false) }
            var showFxTool by remember { mutableStateOf(false) }
            val context = androidx.compose.ui.platform.LocalContext.current
            val db = remember(context) { com.expenseless.app.data.AppDatabase.getInstance(context) }
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            var mileageEntries by remember { mutableStateOf<List<com.expenseless.app.data.MileageEntryEntity>>(emptyList()) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(if (isNothing) 10.dp else 14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            showMileage = true
                            scope.launch { mileageEntries = db.mileageDao().getAllOnce() }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isNothing) "MILEAGE" else "Mileage",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "Barème FR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(if (isNothing) 10.dp else 14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showFxTool = true }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isNothing) "TRAVEL FX" else "Travel FX",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "Fee compare",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            if (showMileage) {
                com.expenseless.app.ui.sheets.MileageSheet(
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
                com.expenseless.app.ui.sheets.FxRateToolSheet(
                    onDismiss = { showFxTool = false }
                )
            }
        }

        item(key = "splits_wrapped_row") {
            var showSplits by remember { mutableStateOf(false) }
            var showWrapped by remember { mutableStateOf(false) }
            val context = androidx.compose.ui.platform.LocalContext.current
            val db = remember(context) { com.expenseless.app.data.AppDatabase.getInstance(context) }
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            var groups by remember { mutableStateOf<List<com.expenseless.app.data.SplitGroupEntity>>(emptyList()) }
            var wrappedCards by remember { mutableStateOf<List<com.expenseless.app.domain.WrappedCard>>(emptyList()) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(if (isNothing) 10.dp else 14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            showSplits = true
                            scope.launch { groups = db.splitLedgerDao().getGroupsOnce() }
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isNothing) "SPLITS" else "Splits",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "Shared groups",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(if (isNothing) 10.dp else 14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            showWrapped = true
                            scope.launch {
                                val top = summary.categoryBreakdowns.maxByOrNull { it.amount }
                                val resisted = db.impulseDao().getAllOnce()
                                    .filter { it.status == "RESISTED" }
                                    .sumOf { it.estimatedAmount }
                                wrappedCards = com.expenseless.app.domain.CycleWrappedCalculator.buildCards(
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
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isNothing) "WRAPPED" else "Wrapped",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "Cycle story",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            if (showSplits) {
                com.expenseless.app.ui.sheets.SplitLedgerHubSheet(
                    groups = groups,
                    onCreateGroup = { name ->
                        scope.launch {
                            db.splitLedgerDao().upsertGroup(
                                com.expenseless.app.data.SplitGroupEntity(name = name)
                            )
                            groups = db.splitLedgerDao().getGroupsOnce()
                        }
                    },
                    onExportGroupPayload = { group ->
                        val dao = db.splitLedgerDao()
                        val bundle = com.expenseless.app.domain.SplitLedgerBundle(
                            group = dao.getGroupByIdIncludingDeleted(group.id) ?: group,
                            participants = dao.getParticipantsForGroupIncludingDeleted(group.id),
                            entries = dao.getEntriesForGroupIncludingDeleted(group.id)
                        )
                        com.expenseless.app.domain.SplitLedgerSyncCodec.encode(bundle)
                    },
                    onImportPayload = { raw ->
                        val decoded = com.expenseless.app.domain.SplitLedgerSyncCodec.decode(raw)
                        decoded.map { remote ->
                            val dao = db.splitLedgerDao()
                            val localGroup = dao.getGroupByIdIncludingDeleted(remote.group.id)
                            val local = localGroup?.let {
                                com.expenseless.app.domain.SplitLedgerBundle(
                                    group = it,
                                    participants = dao.getParticipantsForGroupIncludingDeleted(it.id),
                                    entries = dao.getEntriesForGroupIncludingDeleted(it.id)
                                )
                            }
                            val merged = com.expenseless.app.domain.SplitLedgerSyncCodec.merge(local, remote)
                            dao.upsertGroup(merged.group)
                            merged.participants.forEach { dao.upsertParticipant(it) }
                            merged.entries.forEach { dao.upsertEntry(it) }
                            groups = dao.getGroupsOnce()
                            "Merged \"${merged.group.name}\" (+${merged.addedEntries} entries, +${merged.addedParticipants} members)"
                        }
                    },
                    onDismiss = { showSplits = false }
                )
            }

            if (showWrapped) {
                com.expenseless.app.ui.sheets.CycleWrappedSheet(
                    cards = wrappedCards,
                    onDismiss = { showWrapped = false }
                )
            }
        }

        item(key = "ai_daily_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(if (isNothing) 10.dp else 16.dp),
                    color = if (isNothing) MaterialTheme.colorScheme.surface else WarmViolet.copy(alpha = 0.12f),
                    border = BorderStroke(
                        1.dp,
                        if (isNothing) NothingRed.copy(alpha = 0.7f) else WarmViolet.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .weight(1.15f)
                        .clickable { onOpenGeminiAdvisor() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Ask Gemini",
                            tint = if (isNothing) NothingRed else WarmViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = if (isNothing) "ASK GEMINI" else "✨ Ask Gemini",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isNothing) MaterialTheme.colorScheme.onSurface else WarmViolet
                            )
                            Text(
                                text = if (isNothing) "3.8 FLASH COACH" else "Budget & upcoming bills",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(if (isNothing) 10.dp else 16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(0.95f)
                        .clickable { onOpenDailySummary() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Daily Summary",
                            tint = if (isNothing) NothingRed else WarmCoral,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = if (isNothing) "DAILY BRIEF" else "Daily Summary",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isNothing) {
                                    "${formatMaskedAmount(summary.recommendedDailyAllowance)}/DAY PACE"
                                } else {
                                    "${formatMaskedAmount(summary.recommendedDailyAllowance)}/day pace"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (!isSetupChecklistDismissed && setupChecklistSummary.items.isNotEmpty()) {
            item(key = "setup_checklist_card") {
                SetupChecklistCard(
                    summary = setupChecklistSummary,
                    isNothing = isNothing,
                    onDismiss = onDismissSetupChecklist,
                    onItemClick = onSetupChecklistItemClick
                )
            }
        }

        if (forecastSummary.accountSummaries.isNotEmpty()) {
            item(key = "free_cash_card") {
                val freeCashPositive = forecastSummary.totalTrueFreeCash >= 0.0
                val freeCashColor = if (freeCashPositive) Color(0xFF10B981) else WarmCoral
                Surface(
                    shape = RoundedCornerShape(if (isNothing) 10.dp else 16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCashFlow() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isNothing) "TRUE FREE CASH TODAY" else "True Free Cash Today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatMaskedAmount(forecastSummary.totalTrueFreeCash),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = freeCashColor
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (forecastSummary.totalUnsettledDeferred > 0.0) {
                                    "Deferred -${formatMaskedAmount(forecastSummary.totalUnsettledDeferred)}"
                                } else {
                                    "Net Worth ${formatMaskedAmount(netWorthSummary.netWorth)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (forecastSummary.totalUnsettledDeferred > 0.0) {
                                    WarmCoral
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = if (forecastSummary.totalUnsettledDeferred > 0.0) {
                                    "Net Worth ${formatMaskedAmount(netWorthSummary.netWorth)}"
                                } else {
                                    "Cash Flow ->"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item(key = "category_donut") {
            CategoryDonutSection(
                categoryBreakdowns = summary.categoryBreakdowns,
                isDark = isDark,
                onDrillDownToCategory = onDrillDownToCategory
            )
        }

        if (cardRewardsSummary.rewardCards.isNotEmpty() || cardRewardsSummary.optimizationCandidates.isNotEmpty()) {
            item(key = "card_rewards") {
                CardRewardsDashboardCard(
                    cardRewardsSummary = cardRewardsSummary,
                    currencySymbol = LocalCurrencySymbol.current,
                    isNothing = isNothing,
                    cardCorner = if (isNothing) 14.dp else 22.dp,
                    titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif,
                    onOptimizeSubscription = onOptimizeSubscription
                )
            }
        }

        item(key = "quick_hub_row") {
            Phase3QuickHubRow(
                installmentHubSummary = installmentHubSummary,
                ndfLedgerSummary = ndfLedgerSummary,
                subscriptionHubSummary = subscriptionHubSummary,
                loanHubSummary = loanHubSummary,
                tripHubSummary = tripHubSummary,
                onOpenInstallmentHub = onOpenInstallmentHub,
                onOpenNdfHub = onOpenNdfHub,
                onOpenSubscriptionHub = onOpenSubscriptionHub,
                onOpenLoanHub = onOpenLoanHub,
                onOpenTripHub = onOpenTripHub
            )
        }

        item(key = "card_spend") {
            CardSpendSection(
                cardBreakdowns = summary.cardBreakdowns,
                isDark = isDark
            )
        }

        item(key = "installments_summary") {
            InstallmentsSummaryCard(
                hubSummary = installmentHubSummary,
                onClick = onOpenInstallmentHub
            )
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.navigationBarsPadding().height(164.dp))
        }
    }
}

@Composable
private fun CycleSelectorBar(
    summary: DashboardSummary,
    cycleOffset: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onReset: () -> Unit,
    onOpenSettings: () -> Unit,
    onTogglePrivacyBlur: () -> Unit = {}
) {
    val isNothing = LocalIsNothingTheme.current
    val window = summary.cycleWindow
    val currentYear = LocalDate.now().year
    val warmFormatter = remember(window.startDate.year, window.endDate.year, currentYear) {
        if (window.startDate.year != currentYear || window.endDate.year != currentYear) {
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
        } else {
            DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
        }
    }
    val displayLabel = if (isNothing) {
        window.label
    } else {
        "${window.startDate.format(warmFormatter)} – ${window.endDate.format(warmFormatter)}"
    }

    Card(
        shape = RoundedCornerShape(if (isNothing) 14.dp else 22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onPrevious) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Cycle")
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenSettings() }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isNothing) NothingRed else WarmCoral)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isNothing) {
                            "CYCLE // DAY ${window.startDaySetting}"
                        } else {
                            "Payday cycle • ${window.daysRemaining} days left"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = displayLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (cycleOffset != 0) {
                    IconButton(onClick = onReset) {
                        Icon(Icons.Default.Today, contentDescription = "Current Cycle")
                    }
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next Cycle")
                }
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
}

@Composable
private fun BudgetHeroCard(summary: DashboardSummary) {
    val isNothing = LocalIsNothingTheme.current
    val isDark = LocalIsDarkTheme.current

    val dailyRhythm = summary.dailyRhythm
    val defaultDayIdx = remember(dailyRhythm) {
        val elapsedWithIndex = dailyRhythm.withIndex().filter { !it.value.isFuture }
        elapsedWithIndex.maxByOrNull { it.value.amount }?.index
            ?: elapsedWithIndex.lastOrNull()?.index
            ?: 0
    }
    var selectedDayIdx by remember(dailyRhythm) { mutableIntStateOf(defaultDayIdx) }
    val safeSelectedIdx = selectedDayIdx.coerceIn(0, (dailyRhythm.size - 1).coerceAtLeast(0))
    val activeDayPoint = dailyRhythm.getOrNull(safeSelectedIdx)

    val usedPctText = String.format(Locale.US, "%.1f%%", summary.budgetProgress * 100f)
    val elapsedPctText = String.format(Locale.US, "%.1f%%", summary.cycleProgress * 100f)
    val paceFraction = summary.cycleProgress.coerceIn(0.03f, 0.97f)
    val budgetFillFraction = summary.budgetProgress.coerceIn(0f, 1f)

    if (!isNothing) {
        val gradientColors = if (isDark) {
            listOf(Color(0xFFE85D75), Color(0xFFF4845F), Color(0xFFF7B267))
        } else {
            listOf(Color(0xFFFF6B6B), Color(0xFFFF8E53), Color(0xFFFFB347))
        }
        val badgeBg = if (isDark) Color(0x521A1625) else Color.White.copy(alpha = 0.22f)
        val trackBg = if (isDark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.28f)
        val pacePinColor = Color(0xFF1F1A24)

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(colors = gradientColors))
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Spent this cycle",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatMaskedAmount(summary.netSpend),
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = badgeBg
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = if (summary.remainingBudget >= 0) {
                                        "Left of ${formatMaskedAmount(summary.monthlyBudget)}"
                                    } else {
                                        "Over ${formatMaskedAmount(summary.monthlyBudget)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                                Text(
                                    text = formatMaskedAmount(summary.remainingBudget),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Progress Bar + Today Pace Marker
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val pinBias = (paceFraction * 2f - 1f).coerceIn(-0.82f, 0.82f)
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = pacePinColor,
                                        shadowElevation = 2.dp,
                                        modifier = Modifier.align(BiasAlignment(pinBias, 0f))
                                    ) {
                                        Text(
                                            text = "Today (Day ${summary.cycleWindow.daysElapsed})",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(16.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(12.dp)
                                            .clip(CircleShape)
                                            .background(trackBg)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(budgetFillFraction)
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(
                                                    if (summary.budgetProgress > 1f) Color(0xFFFFE4E6) else Color.White
                                                )
                                        )
                                    }

                                    // Vertical Pace Line
                                    Box(
                                        modifier = Modifier
                                            .align(BiasAlignment((paceFraction * 2f - 1f).coerceIn(-0.96f, 0.96f), 0f))
                                            .width(2.5.dp)
                                            .height(16.dp)
                                            .clip(CircleShape)
                                            .background(pacePinColor)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$usedPctText budget used",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                            Text(
                                text = "$elapsedPctText of cycle elapsed",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }

                    if (summary.scheduledInstallmentsSpend > 0.0) {
                        Text(
                            text = "Upcoming scheduled: +${formatMaskedAmount(summary.scheduledInstallmentsSpend)} (Projected ${formatMaskedAmount(summary.projectedCycleSpend)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Daily Spending Rhythm Interactive Sparkline
                    if (dailyRhythm.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Daily spending rhythm (tap a bar)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (activeDayPoint != null) {
                                    Surface(
                                        shape = CircleShape,
                                        color = badgeBg
                                    ) {
                                        Text(
                                            text = "${activeDayPoint.label}: ${formatMaskedAmount(activeDayPoint.amount)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                dailyRhythm.forEachIndexed { idx, point ->
                                    if (point.isFuture) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color.White.copy(alpha = 0.20f))
                                        )
                                    } else {
                                        val isSelected = idx == safeSelectedIdx
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .clickable { selectedDayIdx = idx },
                                            contentAlignment = Alignment.BottomCenter
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .fillMaxHeight(point.heightFraction.coerceAtLeast(0.12f))
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(
                                                        if (isSelected) Color.White else Color.White.copy(alpha = 0.45f)
                                                    )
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
        return
    }

    // Classic Nothing OS Terminal Hero Card
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0A0A)),
        border = BorderStroke(1.dp, Color(0xFF292929))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NET CYCLE SPEND",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF8E8E93)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = formatMaskedAmount(summary.netSpend),
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF171717),
                    border = BorderStroke(1.dp, Color(0xFF2E2E2E))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "REMAINING",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8E8E93)
                        )
                        Text(
                            text = formatMaskedAmount(summary.remainingBudget),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (summary.remainingBudget >= 0) Color.White else NothingRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Nothing Progress Bar + Today Pace Marker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val pinBias = (paceFraction * 2f - 1f).coerceIn(-0.82f, 0.82f)
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = NothingRed,
                        modifier = Modifier.align(BiasAlignment(pinBias, 0f))
                    ) {
                        Text(
                            text = "TODAY ${(summary.cycleProgress * 100f).toInt()}%",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF262626))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(budgetFillFraction)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (summary.budgetProgress > 0.9f) NothingRed else Color.White)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(BiasAlignment((paceFraction * 2f - 1f).coerceIn(-0.96f, 0.96f), 0f))
                            .width(2.dp)
                            .height(14.dp)
                            .background(Color.White)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${usedPctText.uppercase(Locale.ROOT)} USED",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF8E8E93)
                    )
                    Text(
                        text = "${elapsedPctText.uppercase(Locale.ROOT)} ELAPSED",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF8E8E93)
                    )
                }
            }

            if (summary.scheduledInstallmentsSpend > 0.0) {
                Text(
                    text = "SCHEDULED BNPL: +${formatMaskedAmount(summary.scheduledInstallmentsSpend)} (PROJ: ${formatMaskedAmount(summary.projectedCycleSpend)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = NothingRed,
                    fontWeight = FontWeight.Bold
                )
            }

            if (dailyRhythm.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = Color(0xFF262626))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DAILY RHYTHM",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8E8E93)
                        )
                        if (activeDayPoint != null) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFF171717),
                                border = BorderStroke(1.dp, Color(0xFF2E2E2E))
                            ) {
                                Text(
                                    text = "${activeDayPoint.label.uppercase(Locale.ROOT)}: ${formatMaskedAmount(activeDayPoint.amount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        dailyRhythm.forEachIndexed { idx, point ->
                            if (point.isFuture) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(2.dp)
                                        .background(Color(0xFF292929))
                                )
                            } else {
                                val isSelected = idx == safeSelectedIdx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { selectedDayIdx = idx },
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(point.heightFraction.coerceAtLeast(0.12f))
                                            .background(if (isSelected) NothingRed else Color(0xFF52525B))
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

@Composable
private fun CycleHighlightsStrip(summary: DashboardSummary) {
    val isNothing = LocalIsNothingTheme.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HighlightKpiCard(
            title = if (isNothing) "TX COUNT" else "🧾 Transactions",
            primaryValue = if (isNothing) "${summary.totalTransactionCount}" else "${summary.totalTransactionCount} total",
            secondaryValue = if (isNothing) "${summary.dayToDayTransactionCount} DAY" else "${summary.dayToDayTransactionCount} day-to-day",
            isNothing = isNothing,
            modifier = Modifier.weight(1f)
        )
        HighlightKpiCard(
            title = if (isNothing) "AVG TICKET" else "🎯 Avg Ticket",
            primaryValue = formatMaskedAmount(summary.dayToDayAverageTicket),
            secondaryValue = if (isNothing) {
                "ALL ${formatMaskedAmount(summary.overallAverageTicket)}"
            } else {
                "${formatMaskedAmount(summary.overallAverageTicket)} overall"
            },
            isNothing = isNothing,
            modifier = Modifier.weight(1f)
        )
        HighlightKpiCard(
            title = if (isNothing) "TOP SPOT" else "🏆 Top Spot",
            primaryValue = summary.topMerchantName,
            secondaryValue = if (summary.topMerchantVisits > 0) {
                if (isNothing) {
                    "${summary.topMerchantVisits} VISITS"
                } else {
                    "${summary.topMerchantVisits} ${if (summary.topMerchantVisits == 1) "visit" else "visits"}"
                }
            } else {
                if (isNothing) "NO DATA" else "No visits yet"
            },
            isNothing = isNothing,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HighlightKpiCard(
    title: String,
    primaryValue: String,
    secondaryValue: String,
    isNothing: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(if (isNothing) 10.dp else 16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = secondaryValue,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class DonutSliceModel(
    val id: String,
    val name: String,
    val amount: Double,
    val count: Int,
    val percentage: Float,
    val averageTicket: Double,
    val color: Color
)

@Composable
private fun CategoryDonutSection(
    categoryBreakdowns: List<CategoryBreakdown>,
    isDark: Boolean,
    onDrillDownToCategory: (String) -> Unit
) {
    val isNothing = LocalIsNothingTheme.current

    var categoryScope by remember { mutableStateOf("DAY_TO_DAY") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var showAllCategories by remember { mutableStateOf(false) }

    val positiveCategories = remember(categoryBreakdowns) {
        categoryBreakdowns.filter { it.amount > 0.0 }.sortedByDescending { it.amount }
    }
    val scopedCats = remember(positiveCategories, categoryScope) {
        when (categoryScope) {
            "DAY_TO_DAY" -> positiveCategories.filter { !it.isFixed }
            "FIXED" -> positiveCategories.filter { it.isFixed }
            else -> positiveCategories
        }
    }

    val scopeTotal = remember(scopedCats) { scopedCats.sumOf { it.amount } }
    val safeScopeTotal = scopeTotal.coerceAtLeast(0.01)
    val topMax = scopedCats.firstOrNull()?.amount?.coerceAtLeast(0.01) ?: 1.0

    val topFive = remember(scopedCats) { scopedCats.take(5) }
    val tailCats = remember(scopedCats) { scopedCats.drop(5) }
    val tailIds = remember(tailCats) { tailCats.map { it.categoryId }.toSet() }

    val donutSlices = remember(topFive, tailCats, safeScopeTotal, isNothing, isDark) {
        val list = topFive.mapIndexed { idx, cat ->
            DonutSliceModel(
                id = cat.categoryId,
                name = cat.categoryName,
                amount = cat.amount,
                count = cat.transactionCount,
                percentage = ((cat.amount / safeScopeTotal) * 100.0).toFloat(),
                averageTicket = cat.averageTicket,
                color = categoryAccentColor(cat.categoryName, idx, isNothing, isDark)
            )
        }.toMutableList()

        if (tailCats.isNotEmpty()) {
            val tailSum = tailCats.sumOf { it.amount }
            val tailCount = tailCats.sumOf { it.transactionCount }
            list.add(
                DonutSliceModel(
                    id = "OTHER",
                    name = "Other (${tailCats.size} cats)",
                    amount = tailSum,
                    count = tailCount,
                    percentage = ((tailSum / safeScopeTotal) * 100.0).toFloat(),
                    averageTicket = if (tailCount > 0) tailSum / tailCount else 0.0,
                    color = categoryAccentColor("other", 5, isNothing, isDark)
                )
            )
        }
        list
    }

    // Resolve active inspected item (either exact category row or "OTHER" grouped slice)
    val activeCategoryRow = selectedCategoryId?.let { id ->
        scopedCats.find { it.categoryId == id }
    }
    val activeDonutSlice = selectedCategoryId?.let { id ->
        donutSlices.find { it.id == id }
    }

    val centerIcon: ImageVector? = when {
        activeCategoryRow != null -> categoryIconVector(activeCategoryRow.categoryName)
        activeDonutSlice != null -> categoryIconVector(activeDonutSlice.name)
        else -> null
    }
    val centerTitle = when {
        activeCategoryRow != null -> if (isNothing) activeCategoryRow.categoryName.uppercase(Locale.ROOT) else activeCategoryRow.categoryName
        activeDonutSlice != null -> if (isNothing) activeDonutSlice.name.uppercase(Locale.ROOT) else activeDonutSlice.name
        categoryScope == "DAY_TO_DAY" -> if (isNothing) "DAY-TO-DAY" else "Day-to-Day"
        categoryScope == "FIXED" -> if (isNothing) "FIXED BILLS" else "Fixed Bills"
        else -> if (isNothing) "ALL SPEND" else "All Spending"
    }
    val centerAmount = when {
        activeCategoryRow != null -> formatMaskedAmount(activeCategoryRow.amount)
        activeDonutSlice != null -> formatMaskedAmount(activeDonutSlice.amount)
        else -> formatMaskedAmount(scopeTotal)
    }
    val centerSub = when {
        activeCategoryRow != null -> {
            val pct = (activeCategoryRow.amount / safeScopeTotal) * 100.0
            "${String.format(Locale.US, "%.1f", pct)}% • avg ${formatMaskedAmount(activeCategoryRow.averageTicket)}"
        }
        activeDonutSlice != null -> {
            "${String.format(Locale.US, "%.1f", activeDonutSlice.percentage)}% • avg ${formatMaskedAmount(activeDonutSlice.averageTicket)}"
        }
        else -> {
            val totalCount = scopedCats.sumOf { it.transactionCount }
            if (isNothing) "$totalCount TX" else "$totalCount purchases"
        }
    }

    Card(
        shape = RoundedCornerShape(if (isNothing) 16.dp else 22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header & Segmented Scope Filter
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isNothing) "BY CATEGORY" else "Where your money went",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = formatMaskedAmount(scopeTotal),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(if (isNothing) 8.dp else 14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val tabs = listOf(
                            "DAY_TO_DAY" to if (isNothing) "DAY-TO-DAY" else "🌱 Day-to-Day",
                            "ALL" to if (isNothing) "ALL SPEND" else "📊 All Spend",
                            "FIXED" to if (isNothing) "FIXED" else "🏠 Fixed Bills"
                        )
                        tabs.forEach { (scopeKey, label) ->
                            val isActive = categoryScope == scopeKey
                            Surface(
                                shape = RoundedCornerShape(if (isNothing) 6.dp else 11.dp),
                                color = if (isActive) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (isActive && !isNothing) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        categoryScope = scopeKey
                                        selectedCategoryId = null
                                        showAllCategories = false
                                    }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isActive) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (scopedCats.isEmpty()) {
                Text(
                    text = if (isNothing) {
                        "NO SPEND IN THIS SCOPE."
                    } else {
                        "No spend in this view yet — try switching scope above."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                // Centered 180.dp Interactive Donut Chart
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp)
                                .pointerInput(donutSlices, tailIds) {
                                    detectTapGestures { offset ->
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val dx = offset.x - cx
                                        val dy = offset.y - cy
                                        val dist = hypot(dx, dy)
                                        val ringRadius = size.width.coerceAtMost(size.height) / 2f
                                        if (dist in (ringRadius * 0.45f)..(ringRadius * 1.35f)) {
                                            var tapAngle = Math.toDegrees(
                                                atan2(dy.toDouble(), dx.toDouble())
                                            ).toFloat() + 90f
                                            if (tapAngle < 0f) tapAngle += 360f

                                            var accum = 0f
                                            for (slice in donutSlices) {
                                                val sweep = (slice.percentage / 100f) * 360f
                                                if (tapAngle >= accum && tapAngle <= accum + sweep) {
                                                    selectedCategoryId = if (selectedCategoryId == slice.id) {
                                                        null
                                                    } else {
                                                        slice.id
                                                    }
                                                    break
                                                }
                                                accum += sweep
                                            }
                                        }
                                    }
                                }
                        ) {
                            var startAngle = -90f
                            val cap = if (isNothing) StrokeCap.Butt else StrokeCap.Round
                            donutSlices.forEach { slice ->
                                val sweep = (slice.percentage / 100f) * 360f
                                val isSliceSelected = selectedCategoryId == slice.id ||
                                    (slice.id == "OTHER" && selectedCategoryId in tailIds)
                                val isDimmed = selectedCategoryId != null && !isSliceSelected
                                val strokePx = if (isSliceSelected) 22.dp.toPx() else 16.dp.toPx()
                                drawArc(
                                    color = slice.color.copy(alpha = if (isDimmed) 0.35f else 1f),
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 5f).coerceAtLeast(2f),
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = cap)
                                )
                                startAngle += sweep
                            }
                        }

                        // Center Readout
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 32.dp)
                        ) {
                            if (!isNothing && centerIcon != null) {
                                val iconTint = when {
                                    activeCategoryRow != null -> categoryAccentColor(
                                        activeCategoryRow.categoryName,
                                        0,
                                        isNothing,
                                        isDark
                                    )
                                    activeDonutSlice != null -> activeDonutSlice.color
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                Icon(
                                    imageVector = centerIcon,
                                    contentDescription = centerTitle,
                                    tint = iconTint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                            Text(
                                text = centerTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = centerAmount,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                            Text(
                                text = centerSub,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    if (activeCategoryRow != null && selectedCategoryId != null && selectedCategoryId != "OTHER") {
                        Surface(
                            shape = RoundedCornerShape(if (isNothing) 6.dp else 50.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier.clickable {
                                onDrillDownToCategory(activeCategoryRow.categoryId)
                            }
                        ) {
                            Text(
                                text = if (isNothing) {
                                    "VIEW ${activeCategoryRow.transactionCount} ${activeCategoryRow.categoryName.uppercase(Locale.ROOT)} TX ->"
                                } else {
                                    "🔍 See ${activeCategoryRow.transactionCount} ${activeCategoryRow.categoryName} transactions →"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    } else {
                        Text(
                            text = if (isNothing) {
                                "TAP SLICE OR ROW TO INSPECT"
                            } else {
                                "Tap any slice or row below to inspect"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // Full-Width Ranked Category Rows (Top 5 + Expand All)
                val visibleRows = if (showAllCategories) scopedCats else scopedCats.take(5)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visibleRows.forEachIndexed { idx, cat ->
                        val catColor = categoryAccentColor(cat.categoryName, idx, isNothing, isDark)
                        val squircleBg = categorySquircleBackground(catColor, isNothing, isDark)
                        val isSelected = selectedCategoryId == cat.categoryId
                        val scopePct = ((cat.amount / safeScopeTotal) * 100.0).toFloat()
                        val relFraction = (cat.amount / topMax).toFloat().coerceIn(0.03f, 1f)

                        Surface(
                            shape = RoundedCornerShape(if (isNothing) 10.dp else 16.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
                            border = if (isSelected) BorderStroke(1.dp, catColor) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedCategoryId = if (isSelected) null else cat.categoryId
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(if (isNothing) 8.dp else 13.dp))
                                                .background(squircleBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isNothing) {
                                                Text(
                                                    text = cat.categoryName.take(2).uppercase(Locale.ROOT),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = catColor,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = categoryIconVector(cat.categoryName),
                                                    contentDescription = cat.categoryName,
                                                    tint = catColor,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isNothing) cat.categoryName.uppercase(Locale.ROOT) else cat.categoryName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${cat.transactionCount} ${if (cat.transactionCount == 1) "purchase" else "purchases"} • avg ${formatMaskedAmount(cat.averageTicket)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatMaskedAmount(cat.amount),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(if (isNothing) 4.dp else 50.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = String.format(Locale.US, "%.1f%%", scopePct),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isNothing) MaterialTheme.colorScheme.onSurface else catColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                LinearProgressIndicator(
                                    progress = { relFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(if (isNothing) 2.dp else 50.dp)),
                                    color = catColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = if (isNothing) StrokeCap.Butt else StrokeCap.Round
                                )
                            }
                        }
                    }

                    if (scopedCats.size > 5) {
                        Surface(
                            shape = RoundedCornerShape(if (isNothing) 8.dp else 14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAllCategories = !showAllCategories }
                        ) {
                            Text(
                                text = when {
                                    showAllCategories && isNothing -> "SHOW TOP 5 ONLY ▴"
                                    showAllCategories -> "Show top 5 only ▴"
                                    isNothing -> "SHOW ALL ${scopedCats.size} CATEGORIES ▾"
                                    else -> "Show all ${scopedCats.size} categories ▾"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Phase3QuickHubRow(
    installmentHubSummary: InstallmentHubSummary,
    ndfLedgerSummary: NdfLedgerSummary,
    subscriptionHubSummary: SubscriptionHubSummary,
    loanHubSummary: LoanHubSummary,
    tripHubSummary: TripHubSummary,
    onOpenInstallmentHub: () -> Unit,
    onOpenNdfHub: () -> Unit,
    onOpenSubscriptionHub: () -> Unit,
    onOpenLoanHub: () -> Unit,
    onOpenTripHub: () -> Unit
) {
    val isNothing = LocalIsNothingTheme.current

    if (!isNothing) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlayfulQuickHubTile(
                    title = "Work Expenses",
                    subtitle = "${ndfLedgerSummary.openReceiptsCount} open",
                    value = formatMaskedAmount(ndfLedgerSummary.netCompanyOwesYou),
                    accentColor = WarmTeal,
                    icon = Icons.Default.Work,
                    onClick = onOpenNdfHub,
                    modifier = Modifier.weight(1f)
                )
                val hasDue = installmentHubSummary.dueToConfirmTransactions.isNotEmpty()
                PlayfulQuickHubTile(
                    title = "Pay in X (30d)",
                    subtitle = if (hasDue) "${installmentHubSummary.dueToConfirmTransactions.size} due" else "${installmentHubSummary.activePlans.size} plans",
                    value = formatMaskedAmount(installmentHubSummary.totalOutstandingLiability),
                    accentColor = WarmAmber,
                    icon = Icons.Default.CalendarMonth,
                    onClick = onOpenInstallmentHub,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlayfulQuickHubTile(
                    title = "Subscriptions",
                    subtitle = "${subscriptionHubSummary.activeCount} active",
                    value = "${formatMaskedAmount(subscriptionHubSummary.activeMonthlyCommitment)}/mo",
                    accentColor = WarmViolet,
                    icon = Icons.Default.Autorenew,
                    onClick = onOpenSubscriptionHub,
                    modifier = Modifier.weight(1f)
                )
                PlayfulQuickHubTile(
                    title = "Loans",
                    subtitle = "${loanHubSummary.activeLoanCount} active",
                    value = formatMaskedAmount(loanHubSummary.totalRemainingDebt),
                    accentColor = WarmIndigo,
                    icon = Icons.Default.AccountBalance,
                    onClick = onOpenLoanHub,
                    modifier = Modifier.weight(1f)
                )
            }
            val tripSubtitle = if (tripHubSummary.activeTripCount == 0) {
                "Tag #WeekendTrip or #Tokyo27 to group travel costs"
            } else {
                val previewTags = tripHubSummary.availableTags.take(2).joinToString(" • ")
                "${tripHubSummary.activeTripCount} trips • $previewTags"
            }
            PlayfulQuickHubTile(
                title = "Trips & Getaways",
                subtitle = tripSubtitle,
                value = formatMaskedAmount(tripHubSummary.totalTripSpend),
                accentColor = WarmAmber,
                icon = Icons.Default.Flight,
                onClick = onOpenTripHub,
                modifier = Modifier.fillMaxWidth()
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NothingQuickHubTile(
                title = "NDF OWED",
                badge = "${ndfLedgerSummary.openReceiptsCount} OPEN",
                value = formatMaskedAmount(ndfLedgerSummary.netCompanyOwesYou),
                highlight = ndfLedgerSummary.netCompanyOwesYou > 0.0,
                onClick = onOpenNdfHub,
                modifier = Modifier.weight(1f)
            )
            val hasDue = installmentHubSummary.dueToConfirmTransactions.isNotEmpty()
            NothingQuickHubTile(
                title = "BNPL (30D)",
                badge = if (hasDue) "${installmentHubSummary.dueToConfirmTransactions.size} DUE" else "${installmentHubSummary.activePlans.size} PLANS",
                value = formatMaskedAmount(installmentHubSummary.totalOutstandingLiability),
                highlight = hasDue,
                onClick = onOpenInstallmentHub,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NothingQuickHubTile(
                title = "SUBSCRIPTIONS",
                badge = "${subscriptionHubSummary.activeCount} ACTIVE",
                value = "${formatMaskedAmount(subscriptionHubSummary.activeMonthlyCommitment)}/mo",
                highlight = subscriptionHubSummary.activeCount > 0,
                onClick = onOpenSubscriptionHub,
                modifier = Modifier.weight(1f)
            )
            NothingQuickHubTile(
                title = "LOANS",
                badge = "${loanHubSummary.activeLoanCount} ACTIVE",
                value = formatMaskedAmount(loanHubSummary.totalRemainingDebt),
                highlight = loanHubSummary.activeLoanCount > 0,
                onClick = onOpenLoanHub,
                modifier = Modifier.weight(1f)
            )
        }
        val tripBadge = if (tripHubSummary.activeTripCount == 0) {
            "NO CLUSTERS"
        } else {
            val previewTags = tripHubSummary.availableTags.take(2).joinToString(" • ").uppercase(Locale.ROOT)
            "${tripHubSummary.activeTripCount} TRIPS • $previewTags"
        }
        NothingQuickHubTile(
            title = "TRIPS & GETAWAYS",
            badge = tripBadge,
            value = formatMaskedAmount(tripHubSummary.totalTripSpend),
            highlight = tripHubSummary.activeTripCount > 0,
            onClick = onOpenTripHub,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun NothingQuickHubTile(
    title: String,
    badge: String,
    value: String,
    highlight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlight) NothingRed else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (highlight) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PlayfulQuickHubTile(
    title: String,
    subtitle: String,
    value: String,
    accentColor: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CardSpendSection(
    cardBreakdowns: List<CardBreakdown>,
    isDark: Boolean
) {
    val isNothing = LocalIsNothingTheme.current

    Card(
        shape = RoundedCornerShape(if (isNothing) 16.dp else 22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isNothing) "BY PAYMENT CARD" else "Spending by card",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (cardBreakdowns.isEmpty()) {
                Text(
                    text = if (isNothing) "NO CARD TRANSACTIONS IN THIS CYCLE." else "No card transactions in this cycle yet.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                cardBreakdowns.forEachIndexed { index, card ->
                    val barColor = cardBrandColor(
                        cardNameOrId = card.cardName,
                        index = index,
                        isNothingTheme = isNothing,
                        isDark = isDark
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(if (isNothing) 4.dp else 50.dp),
                                    color = barColor
                                ) {
                                    Text(
                                        text = if (isNothing) card.cardName.uppercase(Locale.ROOT) else card.cardName,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isNothing && index == 1) Color.Black else Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isNothing) "[${card.transactionCount}]" else "${card.transactionCount} transactions",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatMaskedAmount(card.netAmount),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (card.percentage / 100f).coerceIn(0.03f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isNothing) 5.dp else 7.dp)
                                .clip(RoundedCornerShape(if (isNothing) 2.dp else 50.dp)),
                            color = barColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = if (isNothing) StrokeCap.Butt else StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstallmentsSummaryCard(
    hubSummary: InstallmentHubSummary,
    onClick: () -> Unit
) {
    val isNothing = LocalIsNothingTheme.current
    val accent = if (isNothing) NothingRed else WarmAmber

    Card(
        shape = RoundedCornerShape(if (isNothing) 16.dp else 22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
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
                Text(
                    text = if (isNothing) "INSTALLMENTS // PAY X4" else "Split payments (Pay in X)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isNothing) "OPEN HUB ->" else "Open hub",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }

            if (hubSummary.activePlans.isEmpty()) {
                Text(
                    text = if (isNothing) "NO ACTIVE BNPL PLANS. TAP TO SCHEDULE ONE." else "No active split plans. Tap to schedule one.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                hubSummary.activePlans.take(3).forEach { model ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isNothing) {
                                    "${model.plan.title.uppercase(Locale.ROOT)} (${model.paidInstallmentsCount}/${model.totalInstallments})"
                                } else {
                                    "${model.plan.title} (${model.paidInstallmentsCount}/${model.totalInstallments})"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isNothing) "LEFT ${formatMaskedAmount(model.remainingAmount)}" else "${formatMaskedAmount(model.remainingAmount)} left",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { model.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isNothing) 4.dp else 6.dp)
                                .clip(RoundedCornerShape(if (isNothing) 2.dp else 50.dp)),
                            color = accent,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = if (isNothing) StrokeCap.Butt else StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupChecklistCard(
    summary: SetupChecklistSummary,
    isNothing: Boolean,
    onDismiss: () -> Unit,
    onItemClick: (SetupChecklistItemKey) -> Unit
) {
    val cardCorner = if (isNothing) 10.dp else 18.dp
    val accent = if (isNothing) NothingRed else WarmIndigo
    val progress = if (summary.totalCount > 0) {
        summary.completedCount.toFloat() / summary.totalCount.toFloat()
    } else {
        0f
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (summary.isAllCompleted) WarmEmerald.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (summary.isAllCompleted) {
                            if (isNothing) "SETUP COMPLETE (${summary.completedCount}/${summary.totalCount})"
                            else "Setup Complete (${summary.completedCount}/${summary.totalCount})"
                        } else {
                            if (isNothing) "COMPLETE SETUP (${summary.completedCount}/${summary.totalCount})"
                            else "Complete Setup (${summary.completedCount}/${summary.totalCount})"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (summary.isAllCompleted) WarmEmerald else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (summary.isAllCompleted) {
                            "Everything is wired up. Dismiss this card anytime."
                        } else {
                            "Tap any item to jump straight to that Setup Hub step."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss setup checklist",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isNothing) 4.dp else 6.dp)
                    .clip(RoundedCornerShape(if (isNothing) 2.dp else 50.dp)),
                color = if (summary.isAllCompleted) WarmEmerald else accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = if (isNothing) StrokeCap.Butt else StrokeCap.Round
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                summary.items.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(if (isNothing) 6.dp else 12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (item.isCompleted) 0.35f else 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onItemClick(item.key) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (item.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (item.isCompleted) WarmEmerald else accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (item.isCompleted) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                if (!item.isCompleted) {
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (!item.isCompleted) {
                                Surface(
                                    shape = RoundedCornerShape(if (isNothing) 4.dp else 999.dp),
                                    color = accent.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = item.ctaLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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

internal fun formatEuro(amount: Double): String {
    return CurrencyFormatConfig.format(amount)
}
