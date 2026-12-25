package com.expenseless.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.expenseless.app.data.AccountBalanceCoordinator
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.AccountTransferEntity
import com.expenseless.app.data.AppBackupManager
import com.expenseless.app.data.AppBackupSnapshot
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.CsvTransferManager
import com.expenseless.app.data.CycleSettingEntity
import com.expenseless.app.data.DividendEntryEntity
import com.expenseless.app.data.ExpenseDao
import com.expenseless.app.data.FxRateCacheEntity
import com.expenseless.app.data.PreferencesKeys
import com.expenseless.app.data.GeminiAdvisorResult
import com.expenseless.app.data.GeminiAdvisorService
import com.expenseless.app.data.GeminiChatMessage
import com.expenseless.app.data.GoogleDriveSyncManager
import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.data.InstallmentPlanEntity
import com.expenseless.app.data.InstallmentSliceEntity
import com.expenseless.app.data.LoanEntity
import com.expenseless.app.data.MerchantSuggestion
import com.expenseless.app.data.NetWorthSnapshotEntity
import com.expenseless.app.data.RentalPropertyEntity
import com.expenseless.app.data.SeedData
import com.expenseless.app.data.StockMarketService
import com.expenseless.app.data.SubscriptionEntity
import com.expenseless.app.data.TaxMilestoneEntity
import com.expenseless.app.data.TrackedStockEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.data.TransactionWithDetails
import com.expenseless.app.data.repository.CashFlowRepository
import com.expenseless.app.data.repository.NdfRepository
import com.expenseless.app.data.repository.PortfolioRepository
import com.expenseless.app.data.repository.SyncRepository
import com.expenseless.app.domain.AccountResolutionHelper
import com.expenseless.app.domain.BankNotificationParser
import com.expenseless.app.domain.BillingCycleCalculator
import com.expenseless.app.domain.CardRewardsCalculator
import com.expenseless.app.domain.CardRewardsSummary
import com.expenseless.app.domain.CashFlowForecastEngine
import com.expenseless.app.domain.CashFlowForecastSummary
import com.expenseless.app.domain.CashFlowSurplusCalculator
import com.expenseless.app.domain.CashFlowSurplusSummary
import com.expenseless.app.domain.OnboardingCardDraft
import com.expenseless.app.domain.SetupChecklistCalculator
import com.expenseless.app.domain.SetupChecklistSummary
import com.expenseless.app.domain.DailySummaryCalculator
import com.expenseless.app.domain.DailySummaryReport
import com.expenseless.app.domain.DashboardAnalytics
import com.expenseless.app.domain.DashboardSummary
import com.expenseless.app.domain.DebtAccountInput
import com.expenseless.app.domain.DebtPayoffSimulator
import com.expenseless.app.domain.DeferredCardStatementSummary
import com.expenseless.app.domain.DividendCalendarSummary
import com.expenseless.app.domain.DividendIncomeCalculator
import com.expenseless.app.domain.DriveSyncState
import com.expenseless.app.domain.FinancialSnapshotGenerator
import com.expenseless.app.domain.FinancialSnapshotResult
import com.expenseless.app.domain.FrenchTaxRadarCalculator
import com.expenseless.app.domain.FrenchTaxRadarSummary
import com.expenseless.app.domain.GeminiContextPayload
import com.expenseless.app.domain.GeminiFinancialContextBuilder
import com.expenseless.app.domain.InstallmentHubSummary
import com.expenseless.app.domain.InstallmentMutationPlan
import com.expenseless.app.domain.InstallmentPlanManager
import com.expenseless.app.domain.InvestmentContextBuilder
import com.expenseless.app.domain.InvestmentContextPayload
import com.expenseless.app.domain.LoanHubSummary
import com.expenseless.app.domain.NdfLedgerCalculator
import com.expenseless.app.domain.NdfLedgerSummary
import com.expenseless.app.domain.NetWorthSummary
import com.expenseless.app.domain.PortfolioAllocationSummary
import com.expenseless.app.domain.PortfolioAnalyticsCalculator
import com.expenseless.app.domain.PortfolioSummary
import com.expenseless.app.domain.QuinzaineOptimizationReport
import com.expenseless.app.domain.QuinzaineOptimizerCalculator
import com.expenseless.app.domain.RentalHubSummary
import com.expenseless.app.domain.RentalPropertyCalculator
import com.expenseless.app.domain.SavingsInterestCalculator
import com.expenseless.app.domain.SavingsInterestSummary
import com.expenseless.app.domain.StockMarketParser
import com.expenseless.app.domain.StockSearchResult
import com.expenseless.app.domain.SubscriptionAndLoanManager
import com.expenseless.app.domain.SubscriptionHubSummary
import com.expenseless.app.domain.TripClusterCalculator
import com.expenseless.app.domain.TripHubSummary
import com.expenseless.app.domain.WealthAssetBreakdown
import com.expenseless.app.domain.WealthAssetBreakdownCalculator
import com.expenseless.app.service.DailySummaryScheduler
import com.expenseless.app.service.QuickNotificationManager
import com.expenseless.app.ui.theme.CurrencyFormatConfig
import com.expenseless.app.widget.ExpenselessWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.UUID

data class ExpenselessUiState(
    val cards: List<CardEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val cycleTransactions: List<TransactionWithDetails> = emptyList(),
    val filteredTransactions: List<TransactionWithDetails> = emptyList(),
    val merchantSuggestions: List<MerchantSuggestion> = emptyList(),
    val dashboardSummary: DashboardSummary = DashboardAnalytics.computeSummary(
        cycleWindow = BillingCycleCalculator.calculateCycle(),
        monthlyBudget = 2200.0,
        cycleTransactions = emptyList()
    ),
    val installmentHubSummary: InstallmentHubSummary = InstallmentHubSummary(),
    val ndfLedgerSummary: NdfLedgerSummary = NdfLedgerSummary(),
    val subscriptionHubSummary: SubscriptionHubSummary = SubscriptionHubSummary(),
    val loanHubSummary: LoanHubSummary = LoanHubSummary(),
    val tripHubSummary: TripHubSummary = TripHubSummary(),
    val allNdfTransactions: List<TransactionWithDetails> = emptyList(),
    val cycleOffset: Int = 0,
    val searchQuery: String = "",
    val selectedCardFilterId: String? = null,
    val selectedCategoryFilterId: String? = null,
    val selectedTripFilterTag: String? = null,
    val statusBannerMessage: String? = null,
    val isOngoingNotificationEnabled: Boolean = false,
    val isAutoDetectNotificationsEnabled: Boolean = true,
    val notificationAllowedPackages: Set<String> = BankNotificationParser.DEFAULT_ALLOWED_PACKAGES,
    val isAppLockEnabled: Boolean = false,
    val appThemeStyle: String = "WARM_LIGHT",
    val isNothingTheme: Boolean = false,
    val currencySymbol: String = "€",
    val isOnboardingCompleted: Boolean = true,
    val isTutorialReplayOnly: Boolean = false,
    val isSetupChecklistDismissed: Boolean = false,
    val setupChecklistSummary: SetupChecklistSummary = SetupChecklistSummary(),
    val dailySummaryReport: DailySummaryReport = DailySummaryCalculator.compute(
        today = LocalDate.now(),
        cycleWindow = BillingCycleCalculator.calculateCycle(),
        monthlyBudget = 2000.0,
        cycleTransactions = emptyList()
    ),
    val isDailySummaryEnabled: Boolean = true,
    val dailySummaryHour: Int = 21,
    val dailySummaryMinute: Int = 0,
    val isDailySummaryExcludeFixed: Boolean = true,
    val geminiApiKey: String = "",
    val geminiModelId: String = GeminiAdvisorService.DEFAULT_MODEL_ID,
    val geminiThinkingLevel: String = GeminiAdvisorService.DEFAULT_THINKING_LEVEL,
    val geminiContextPayload: GeminiContextPayload = GeminiContextPayload(
        systemInstruction = "",
        transparencySummary = "",
        scheduledCount = 0,
        recentCount = 0
    ),
    val geminiMessages: List<GeminiChatMessage> = emptyList(),
    val isGeminiLoading: Boolean = false,
    val geminiLoadingStatus: String? = null,
    val geminiError: String? = null,
    // Phase 6: Investments, Cash-Flow Surplus & Market-Grounded Co-Pilot
    val incomeSources: List<IncomeSourceEntity> = emptyList(),
    val trackedStocks: List<TrackedStockEntity> = emptyList(),
    val cashFlowSurplusSummary: CashFlowSurplusSummary = CashFlowSurplusSummary(),
    val investmentRiskProfile: String = StockMarketService.DEFAULT_RISK_PROFILE,
    val investmentSafetyBuffer: Double = StockMarketService.DEFAULT_SAFETY_BUFFER,
    val investmentAccountType: String = StockMarketService.DEFAULT_ACCOUNT_TYPE,
    val finnhubApiKey: String = "",
    val isRefreshingStocks: Boolean = false,
    val stockRefreshError: String? = null,
    val stockSearchResults: List<StockSearchResult> = emptyList(),
    val isSearchingStocks: Boolean = false,
    val investmentContextPayload: InvestmentContextPayload = InvestmentContextPayload(
        systemInstruction = "",
        transparencySummary = "",
        trackedStockCount = 0,
        hasIncome = false
    ),
    val investmentGeminiMessages: List<GeminiChatMessage> = emptyList(),
    val isInvestmentGeminiLoading: Boolean = false,
    val investmentGeminiLoadingStatus: String? = null,
    val investmentGeminiError: String? = null,
    // v2.4.0 Phase 1 Wealth: Accounts, Deferred Card Timing & Income Tracking
    val accounts: List<AccountEntity> = emptyList(),
    val accountTransfers: List<AccountTransferEntity> = emptyList(),
    val incomeEntries: List<IncomeEntryEntity> = emptyList(),
    val cashFlowForecastSummary: CashFlowForecastSummary = CashFlowForecastSummary(),
    // v2.5.0 Phase 2 Wealth: Portfolio Holdings & Net Worth Cockpit
    val portfolioSummary: PortfolioSummary = PortfolioSummary(),
    val netWorthSummary: NetWorthSummary = NetWorthSummary(),
    val includeVouchersInNetWorth: Boolean = false,
    // v2.6.0 Google Drive Financial Snapshot Sync
    val driveSyncState: DriveSyncState = DriveSyncState(),
    // v2.9.0 Portfolio Depth, Smart DCA & Privacy Mode
    val portfolioAllocationSummary: PortfolioAllocationSummary = PortfolioAllocationSummary(),
    val savingsInterestSummaries: Map<String, SavingsInterestSummary> = emptyMap(),
    val isPrivacyBlurEnabled: Boolean = false,
    val isPrivacyBlurAutoOnLaunch: Boolean = false,
    // v2.10.0 Wealth Phase 3: Net Worth History, Compound Projector & French Tax Radar
    val netWorthSnapshots: List<NetWorthSnapshotEntity> = emptyList(),
    val taxMilestones: List<TaxMilestoneEntity> = emptyList(),
    val frenchTaxRadarSummary: FrenchTaxRadarSummary = FrenchTaxRadarSummary(),
    // v2.11.0 Income & Cards Pro: Rental Property, Card Rewards & Subscription Guard
    val rentalProperties: List<RentalPropertyEntity> = emptyList(),
    val rentalHubSummary: RentalHubSummary = RentalHubSummary(),
    val cardRewardsSummary: CardRewardsSummary = CardRewardsSummary(),
    // v5.3.0 Wealth Depth, Quinzaine Optimizer & Debt Planner
    val dividendEntries: List<DividendEntryEntity> = emptyList(),
    val fxRatesToBase: Map<String, Double> = emptyMap(),
    val quinzaineReport: QuinzaineOptimizationReport = QuinzaineOptimizerCalculator.computeReport(emptyList(), emptyList()),
    val dividendCalendarSummary: DividendCalendarSummary = DividendCalendarSummary(year = LocalDate.now().year),
    val wealthAssetBreakdown: WealthAssetBreakdown = WealthAssetBreakdown(),
    val debtInputs: List<DebtAccountInput> = emptyList(),
    val includeHomeEquityInNetWorth: Boolean = true,
    // v5.4.0 Proactive Anomaly Alerts
    val anomalyAlerts: List<com.expenseless.app.domain.LedgerAnomalyAlert> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class ExpenselessViewModel(
    application: Application,
    private val dao: ExpenseDao
) : AndroidViewModel(application) {

    private val cycleOffsetFlow = MutableStateFlow(0)
    var activitySearchQuery by mutableStateOf("")
        private set
    private val searchQueryFlow = MutableStateFlow("")
    @OptIn(FlowPreview::class)
    private val debouncedSearchQueryFlow = searchQueryFlow
        .debounce { if (it.isBlank()) 0L else 150L }
        .distinctUntilChanged()
    private val selectedCardFilterFlow = MutableStateFlow<String?>(null)
    private val selectedCategoryFilterFlow = MutableStateFlow<String?>(null)
    private val selectedTripFilterFlow = MutableStateFlow<String?>(null)
    private val statusMessageFlow = MutableStateFlow<String?>(null)

    private val cycleSettingFlow = dao.observeCycleSettings()

    private val currentCycleWindowFlow = combine(
        cycleSettingFlow,
        cycleOffsetFlow
    ) { setting, offset ->
        val startDay = setting?.startDay ?: 26
        val budget = setting?.monthlyBudget ?: 2200.0
        val window = BillingCycleCalculator.calculateCycle(
            referenceDate = LocalDate.now(),
            startDay = startDay,
            cycleOffset = offset
        )
        Pair(window, budget)
    }

    private val cycleTransactionsFlow = currentCycleWindowFlow.flatMapLatest { (window, _) ->
        dao.observeTransactionsInRange(window.startEpochDay, window.endEpochDay)
    }

    private data class CoreDataBundle(
        val cards: List<CardEntity>,
        val categories: List<CategoryEntity>,
        val cycleWindowAndBudget: Pair<com.expenseless.app.domain.BillingCycleWindow, Double>,
        val cycleTransactions: List<TransactionWithDetails>
    )

    private val coreDataFlow = combine(
        dao.observeCards(),
        dao.observeCategories(),
        currentCycleWindowFlow,
        cycleTransactionsFlow
    ) { cards, categories, cycleWindowAndBudget, cycleTransactions ->
        CoreDataBundle(cards, categories, cycleWindowAndBudget, cycleTransactions)
    }

    private data class Phase3DataBundle(
        val plans: List<InstallmentPlanEntity>,
        val installmentSlices: List<InstallmentSliceEntity>,
        val installmentTransactions: List<TransactionWithDetails>,
        val ndfTransactions: List<TransactionWithDetails>,
        val allTransactions: List<TransactionWithDetails>
    )

    private val phase3DataFlow = combine(
        dao.observeInstallmentPlans(),
        dao.observeAllInstallmentSlices(),
        dao.observeAllInstallmentTransactions(),
        dao.observeAllNdfTransactions(),
        dao.observeAllTransactions()
    ) { plans, installmentSlices, installmentTransactions, ndfTransactions, allTransactions ->
        Phase3DataBundle(plans, installmentSlices, installmentTransactions, ndfTransactions, allTransactions)
    }

    private data class FilterBundle(
        val offset: Int,
        val searchQuery: String,
        val cardFilterId: String?,
        val categoryFilterId: String?,
        val tripFilterTag: String?,
        val statusMsg: String?
    )

    private val activeEntityFiltersFlow = combine(
        selectedCardFilterFlow,
        selectedCategoryFilterFlow,
        selectedTripFilterFlow
    ) { cardId, categoryId, tripTag ->
        Triple(cardId, categoryId, tripTag)
    }

    private val filterFlow = combine(
        cycleOffsetFlow,
        debouncedSearchQueryFlow,
        activeEntityFiltersFlow,
        statusMessageFlow
    ) { offset, query, entityFilters, statusMsg ->
        FilterBundle(
            offset = offset,
            searchQuery = query,
            cardFilterId = entityFilters.first,
            categoryFilterId = entityFilters.second,
            tripFilterTag = entityFilters.third,
            statusMsg = statusMsg
        )
    }

    private val prefs = application.getSharedPreferences("expenseless_preferences", Context.MODE_PRIVATE)
    private val ongoingNotificationFlow = MutableStateFlow(
        prefs.getBoolean("pref_ongoing_quick_add", false)
    )
    private val autoDetectFlow = MutableStateFlow(
        prefs.getBoolean(PreferencesKeys.AUTO_DETECT_BANK_NOTIFICATIONS, true)
    )
    private val notificationAllowedPackagesFlow = MutableStateFlow(
        BankNotificationParser.parseAllowedPackagesCsv(
            prefs.getString(PreferencesKeys.NOTIFICATION_ALLOWED_PACKAGES_CSV, null)
        )
    )
    private val appLockEnabledFlow = MutableStateFlow(
        prefs.getBoolean("pref_app_lock_enabled", false)
    )
    private val initialThemeStyle: String = prefs.getString("pref_app_theme_style", null)
        ?: if (prefs.getBoolean("pref_nothing_theme", false)) "NOTHING" else "WARM_LIGHT"
    private val appThemeStyleFlow = MutableStateFlow(initialThemeStyle)
    private val initialCurrencySymbol: String = (prefs.getString("pref_currency_symbol", "€") ?: "€").also {
        CurrencyFormatConfig.currentSymbol = it
    }
    private val currencySymbolFlow = MutableStateFlow(initialCurrencySymbol)
    private val onboardingCompletedFlow = MutableStateFlow(true)
    private val isTutorialReplayOnlyFlow = MutableStateFlow(false)
    private val setupChecklistDismissedFlow = MutableStateFlow(
        prefs.getBoolean("pref_setup_checklist_dismissed", false)
    )
    private val setupCycleReviewedFlow = MutableStateFlow(
        prefs.getBoolean("pref_setup_cycle_reviewed", false)
    )
    private val setupCardsReviewedFlow = MutableStateFlow(
        prefs.getBoolean("pref_setup_cards_reviewed", false)
    )
    private val privacyBlurAutoOnLaunchFlow = MutableStateFlow(
        prefs.getBoolean("pref_privacy_blur_auto_on_launch", false)
    )
    private val privacyBlurEnabledFlow = MutableStateFlow(
        if (prefs.getBoolean("pref_privacy_blur_auto_on_launch", false)) {
            true
        } else {
            prefs.getBoolean("pref_privacy_blur_enabled", false)
        }
    )

    private val dailySummaryEnabledFlow = MutableStateFlow(
        prefs.getBoolean(DailySummaryScheduler.PREF_DAILY_SUMMARY_ENABLED, true)
    )
    private val dailySummaryHourFlow = MutableStateFlow(
        prefs.getInt(DailySummaryScheduler.PREF_DAILY_SUMMARY_HOUR, 21).coerceIn(0, 23)
    )
    private val dailySummaryMinuteFlow = MutableStateFlow(
        prefs.getInt(DailySummaryScheduler.PREF_DAILY_SUMMARY_MINUTE, 0).coerceIn(0, 59)
    )
    private val dailySummaryExcludeFixedFlow = MutableStateFlow(
        prefs.getBoolean(DailySummaryScheduler.PREF_DAILY_SUMMARY_EXCLUDE_FIXED, true)
    )

    private val geminiApiKeyFlow = MutableStateFlow(
        com.expenseless.app.data.SecurePrefsHelper.getGeminiApiKey(application.applicationContext)
    )
    private val dismissedAnomalyIdsFlow = MutableStateFlow(
        prefs.getString(PreferencesKeys.DISMISSED_ANOMALY_IDS_CSV, "")
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    )
    private val geminiModelIdFlow = MutableStateFlow(
        run {
            val rawSavedModel = prefs.getString(GeminiAdvisorService.PREF_GEMINI_MODEL_ID, null)
            val resolvedModel = GeminiAdvisorService.resolveSavedModelId(rawSavedModel)
            if (GeminiAdvisorService.isLegacyDefaultModelId(rawSavedModel)) {
                prefs.edit()
                    .putString(GeminiAdvisorService.PREF_GEMINI_MODEL_ID, GeminiAdvisorService.DEFAULT_MODEL_ID)
                    .apply()
            }
            resolvedModel
        }
    )
    private val geminiThinkingLevelFlow = MutableStateFlow(
        prefs.getString(
            GeminiAdvisorService.PREF_GEMINI_THINKING_LEVEL,
            GeminiAdvisorService.DEFAULT_THINKING_LEVEL
        ).orEmpty().ifBlank { GeminiAdvisorService.DEFAULT_THINKING_LEVEL }
    )
    private val geminiMessagesFlow = MutableStateFlow<List<GeminiChatMessage>>(emptyList())
    private val geminiLoadingFlow = MutableStateFlow(false)
    private val geminiLoadingStatusFlow = MutableStateFlow<String?>(null)
    private val geminiErrorFlow = MutableStateFlow<String?>(null)
    private val includeVouchersNetWorthFlow = MutableStateFlow(
        prefs.getBoolean("pref_include_vouchers_net_worth", false)
    )
    private val includeHomeEquityNetWorthFlow = MutableStateFlow(
        prefs.getBoolean(PreferencesKeys.INCLUDE_HOME_EQUITY_IN_NET_WORTH, true)
    )
    private val driveSyncManager = GoogleDriveSyncManager(application.applicationContext)
    private val salaryProfileDao = (application as? com.expenseless.app.ExpenselessApplication)?.container?.salaryProfileDao
    private val dividendDao = (application as? com.expenseless.app.ExpenselessApplication)?.container?.dividendDao
    private val fxRateDao = (application as? com.expenseless.app.ExpenselessApplication)?.container?.fxRateDao
    private val portfolioRepository = PortfolioRepository(dao)
    private val cashFlowRepository = CashFlowRepository(dao)
    private val ndfRepository = NdfRepository(dao)
    private val syncRepository = SyncRepository(dao, driveSyncManager, salaryProfileDao, dividendDao)
    private val driveSyncStateFlow = MutableStateFlow(driveSyncManager.loadState())
    private var autoSyncJob: Job? = null
    private var autoSyncPendingHash: String? = null
    private var lastAutoSyncAttemptedHash: String? = null
    private var hasCheckedAutoSnapshotThisSession = false

    private data class SnapshotInputs(
        val dashboardSummary: DashboardSummary,
        val dailySummaryReport: DailySummaryReport,
        val forecastSummary: CashFlowForecastSummary,
        val portfolioSummary: PortfolioSummary,
        val netWorthSummary: NetWorthSummary,
        val installmentHubSummary: InstallmentHubSummary,
        val subscriptionHubSummary: SubscriptionHubSummary,
        val loanHubSummary: LoanHubSummary,
        val ndfLedgerSummary: NdfLedgerSummary,
        val accounts: List<AccountEntity>,
        val cards: List<CardEntity>,
        val incomeSources: List<IncomeSourceEntity>,
        val incomeEntries: List<IncomeEntryEntity>,
        val cycleTransactions: List<TransactionWithDetails>,
        val allTransactions: List<TransactionWithDetails>,
        val currencySymbol: String,
        val today: LocalDate,
        val allocationSummary: PortfolioAllocationSummary,
        val savingsInterestSummaries: Map<String, SavingsInterestSummary>,
        val netWorthSnapshots: List<NetWorthSnapshotEntity>,
        val frenchTaxRadarSummary: FrenchTaxRadarSummary,
        val rentalHubSummary: RentalHubSummary,
        val cardRewardsSummary: CardRewardsSummary
    )

    @Volatile
    private var latestSnapshotInputs: SnapshotInputs? = null

    private val investmentRiskProfileFlow = MutableStateFlow(
        prefs.getString(
            StockMarketService.PREF_INVESTMENT_RISK_PROFILE,
            StockMarketService.DEFAULT_RISK_PROFILE
        ).orEmpty().ifBlank { StockMarketService.DEFAULT_RISK_PROFILE }
    )
    private val investmentSafetyBufferFlow = MutableStateFlow(
        prefs.getFloat(
            StockMarketService.PREF_INVESTMENT_SAFETY_BUFFER,
            StockMarketService.DEFAULT_SAFETY_BUFFER.toFloat()
        ).toDouble().coerceAtLeast(0.0)
    )
    private val investmentAccountTypeFlow = MutableStateFlow(
        prefs.getString(
            StockMarketService.PREF_INVESTMENT_ACCOUNT_TYPE,
            StockMarketService.DEFAULT_ACCOUNT_TYPE
        ).orEmpty().ifBlank { StockMarketService.DEFAULT_ACCOUNT_TYPE }
    )
    private val finnhubApiKeyFlow = MutableStateFlow(
        prefs.getString(StockMarketService.PREF_FINNHUB_API_KEY, "").orEmpty()
    )
    private val isRefreshingStocksFlow = MutableStateFlow(false)
    private val stockRefreshErrorFlow = MutableStateFlow<String?>(null)
    private val stockSearchResultsFlow = MutableStateFlow<List<StockSearchResult>>(emptyList())
    private val isSearchingStocksFlow = MutableStateFlow(false)
    private val investmentGeminiMessagesFlow = MutableStateFlow<List<GeminiChatMessage>>(emptyList())
    private val isInvestmentGeminiLoadingFlow = MutableStateFlow(false)
    private val investmentGeminiLoadingStatusFlow = MutableStateFlow<String?>(null)
    private val investmentGeminiErrorFlow = MutableStateFlow<String?>(null)
    private var searchStocksJob: Job? = null

    private data class DailySummaryPrefsBundle(
        val enabled: Boolean,
        val hour: Int,
        val minute: Int,
        val excludeFixed: Boolean
    )

    private val dailySummaryPrefsFlow = combine(
        dailySummaryEnabledFlow,
        dailySummaryHourFlow,
        dailySummaryMinuteFlow,
        dailySummaryExcludeFixedFlow
    ) { enabled, hour, minute, excludeFixed ->
        DailySummaryPrefsBundle(enabled, hour, minute, excludeFixed)
    }

    private data class GeminiConfigBundle(
        val apiKey: String,
        val modelId: String,
        val thinkingLevel: String
    )

    private val geminiConfigFlow = combine(
        geminiApiKeyFlow,
        geminiModelIdFlow,
        geminiThinkingLevelFlow
    ) { apiKey, modelId, thinkingLevel ->
        GeminiConfigBundle(apiKey, modelId, thinkingLevel)
    }

    private data class GeminiStateBundle(
        val apiKey: String,
        val modelId: String,
        val thinkingLevel: String,
        val messages: List<GeminiChatMessage>,
        val isLoading: Boolean,
        val loadingStatus: String?,
        val error: String?
    )

    private val geminiStateFlow = combine(
        geminiConfigFlow,
        geminiMessagesFlow,
        geminiLoadingFlow,
        geminiLoadingStatusFlow,
        geminiErrorFlow
    ) { config, messages, isLoading, loadingStatus, error ->
        GeminiStateBundle(
            apiKey = config.apiKey,
            modelId = config.modelId,
            thinkingLevel = config.thinkingLevel,
            messages = messages,
            isLoading = isLoading,
            loadingStatus = loadingStatus,
            error = error
        )
    }

    private data class InvestmentPrefsBundle(
        val riskProfile: String,
        val safetyBuffer: Double,
        val accountType: String,
        val finnhubApiKey: String
    )

    private val investmentPrefsFlow = combine(
        investmentRiskProfileFlow,
        investmentSafetyBufferFlow,
        investmentAccountTypeFlow,
        finnhubApiKeyFlow
    ) { risk, buffer, accountType, finnhubKey ->
        InvestmentPrefsBundle(risk, buffer, accountType, finnhubKey)
    }

    private data class InvestmentMarketUiBundle(
        val isRefreshing: Boolean,
        val refreshError: String?,
        val searchResults: List<StockSearchResult>,
        val isSearching: Boolean
    )

    private val investmentMarketUiFlow = combine(
        isRefreshingStocksFlow,
        stockRefreshErrorFlow,
        stockSearchResultsFlow,
        isSearchingStocksFlow
    ) { isRefreshing, refreshError, searchResults, isSearching ->
        InvestmentMarketUiBundle(isRefreshing, refreshError, searchResults, isSearching)
    }

    private data class InvestmentGeminiBundle(
        val messages: List<GeminiChatMessage>,
        val isLoading: Boolean,
        val loadingStatus: String?,
        val error: String?
    )

    private val investmentGeminiStateFlow = combine(
        investmentGeminiMessagesFlow,
        isInvestmentGeminiLoadingFlow,
        investmentGeminiLoadingStatusFlow,
        investmentGeminiErrorFlow
    ) { messages, isLoading, loadingStatus, error ->
        InvestmentGeminiBundle(messages, isLoading, loadingStatus, error)
    }

    private data class Phase6DataBundle(
        val incomeSources: List<IncomeSourceEntity>,
        val trackedStocks: List<TrackedStockEntity>,
        val prefsBundle: InvestmentPrefsBundle,
        val marketUi: InvestmentMarketUiBundle,
        val geminiBundle: InvestmentGeminiBundle
    )

    private val phase6DataFlow = combine(
        dao.observeIncomeSources(),
        dao.observeTrackedStocks(),
        investmentPrefsFlow,
        investmentMarketUiFlow,
        investmentGeminiStateFlow
    ) { incomeSources, trackedStocks, invPrefs, marketUi, invGemini ->
        Phase6DataBundle(incomeSources, trackedStocks, invPrefs, marketUi, invGemini)
    }

    private val dividendEntriesFlow = dividendDao?.observeAllDividends()
        ?: kotlinx.coroutines.flow.flowOf(emptyList<DividendEntryEntity>())

    private val fxRatesFlow = fxRateDao?.observeAll()
        ?: kotlinx.coroutines.flow.flowOf(emptyList<FxRateCacheEntity>())

    private val wealthPhase3Flow = combine(
        dao.observeNetWorthSnapshots(),
        dao.observeTaxMilestones(),
        dao.observeRentalProperties()
    ) { snapshots, milestones, rentalProperties ->
        Triple(snapshots, milestones, rentalProperties)
    }

    private data class WealthV53Bundle(
        val dividends: List<DividendEntryEntity>,
        val fxRates: Map<String, Double>,
        val includeHomeEquity: Boolean,
        val dismissedAnomalyIds: Set<String>
    )

    private val wealthV53Flow = combine(
        dividendEntriesFlow,
        fxRatesFlow,
        includeHomeEquityNetWorthFlow,
        dismissedAnomalyIdsFlow
    ) { dividends, fxRows, includeHome, dismissedAnomalies ->
        WealthV53Bundle(
            dividends = dividends,
            fxRates = fxRows.associate { it.pairKey to it.rate },
            includeHomeEquity = includeHome,
            dismissedAnomalyIds = dismissedAnomalies
        )
    }

    private data class WealthPrefsBundle(
        val includeVouchers: Boolean,
        val driveSyncState: DriveSyncState,
        val netWorthSnapshots: List<NetWorthSnapshotEntity>,
        val taxMilestones: List<TaxMilestoneEntity>,
        val rentalProperties: List<RentalPropertyEntity>,
        val dividends: List<DividendEntryEntity>,
        val fxRates: Map<String, Double>,
        val includeHomeEquity: Boolean,
        val dismissedAnomalyIds: Set<String>
    )

    private val wealthPrefsFlow = combine(
        includeVouchersNetWorthFlow,
        driveSyncStateFlow,
        wealthPhase3Flow,
        wealthV53Flow
    ) { includeVouchers, driveSyncState, phase3Triple, v53 ->
        WealthPrefsBundle(
            includeVouchers = includeVouchers,
            driveSyncState = driveSyncState,
            netWorthSnapshots = phase3Triple.first,
            taxMilestones = phase3Triple.second,
            rentalProperties = phase3Triple.third,
            dividends = v53.dividends,
            fxRates = v53.fxRates,
            includeHomeEquity = v53.includeHomeEquity,
            dismissedAnomalyIds = v53.dismissedAnomalyIds
        )
    }

    private data class WealthDataBundle(
        val accounts: List<AccountEntity>,
        val transfers: List<AccountTransferEntity>,
        val incomeEntries: List<IncomeEntryEntity>,
        val includeVouchersInNetWorth: Boolean,
        val driveSyncState: DriveSyncState,
        val netWorthSnapshots: List<NetWorthSnapshotEntity>,
        val taxMilestones: List<TaxMilestoneEntity>,
        val rentalProperties: List<RentalPropertyEntity>,
        val dividends: List<DividendEntryEntity>,
        val fxRates: Map<String, Double>,
        val includeHomeEquity: Boolean,
        val dismissedAnomalyIds: Set<String>
    )

    private val wealthDataFlow = combine(
        dao.observeAccounts(),
        dao.observeAccountTransfers(),
        dao.observeIncomeEntries(),
        wealthPrefsFlow
    ) { accounts, transfers, incomeEntries, prefsBundle ->
        WealthDataBundle(
            accounts = accounts,
            transfers = transfers,
            incomeEntries = incomeEntries,
            includeVouchersInNetWorth = prefsBundle.includeVouchers,
            driveSyncState = prefsBundle.driveSyncState,
            netWorthSnapshots = prefsBundle.netWorthSnapshots,
            taxMilestones = prefsBundle.taxMilestones,
            rentalProperties = prefsBundle.rentalProperties,
            dividends = prefsBundle.dividends,
            fxRates = prefsBundle.fxRates,
            includeHomeEquity = prefsBundle.includeHomeEquity,
            dismissedAnomalyIds = prefsBundle.dismissedAnomalyIds
        )
    }

    private data class Phase5And6Bundle(
        val dailyPrefs: DailySummaryPrefsBundle,
        val geminiState: GeminiStateBundle,
        val phase6: Phase6DataBundle,
        val wealth: WealthDataBundle
    )

    private val phase5And6Flow = combine(
        dailySummaryPrefsFlow,
        geminiStateFlow,
        phase6DataFlow,
        wealthDataFlow
    ) { dailyPrefs, geminiState, phase6, wealth ->
        Phase5And6Bundle(dailyPrefs, geminiState, phase6, wealth)
    }

    private val filterWithPhase5Flow = combine(
        filterFlow,
        phase5And6Flow
    ) { filters, phase5And6 ->
        Pair(filters, phase5And6)
    }

    private data class OnboardingMetaBundle(
        val isOnboardingCompleted: Boolean,
        val isTutorialReplayOnly: Boolean,
        val isSetupChecklistDismissed: Boolean,
        val setupCycleReviewed: Boolean,
        val setupCardsReviewed: Boolean
    )

    private val onboardingMetaFlow = combine(
        onboardingCompletedFlow,
        isTutorialReplayOnlyFlow,
        setupChecklistDismissedFlow,
        setupCycleReviewedFlow,
        setupCardsReviewedFlow
    ) { completed, replayOnly, dismissed, cycleReviewed, cardsReviewed ->
        OnboardingMetaBundle(completed, replayOnly, dismissed, cycleReviewed, cardsReviewed)
    }

    private data class AppearanceBundle(
        val themeStyle: String,
        val currencySymbol: String,
        val onboardingMeta: OnboardingMetaBundle,
        val isPrivacyBlurEnabled: Boolean,
        val isPrivacyBlurAutoOnLaunch: Boolean
    )

    private data class PrefsAndSuggestions(
        val isOngoing: Boolean,
        val isAutoDetect: Boolean,
        val notificationAllowedPackages: Set<String>,
        val isAppLockEnabled: Boolean,
        val appThemeStyle: String,
        val currencySymbol: String,
        val onboardingMeta: OnboardingMetaBundle,
        val isPrivacyBlurEnabled: Boolean,
        val isPrivacyBlurAutoOnLaunch: Boolean,
        val suggestions: List<MerchantSuggestion>
    )

    private val privacyPairFlow = combine(
        privacyBlurEnabledFlow,
        privacyBlurAutoOnLaunchFlow
    ) { blur, auto -> Pair(blur, auto) }

    private val appearanceAndOnboardingFlow = combine(
        appThemeStyleFlow,
        currencySymbolFlow,
        onboardingMetaFlow,
        privacyPairFlow
    ) { themeStyle, currencySymbol, onboardingMeta, privacyPair ->
        AppearanceBundle(
            themeStyle = themeStyle,
            currencySymbol = currencySymbol,
            onboardingMeta = onboardingMeta,
            isPrivacyBlurEnabled = privacyPair.first,
            isPrivacyBlurAutoOnLaunch = privacyPair.second
        )
    }

    private val autoDetectPrefsPairFlow = combine(
        autoDetectFlow,
        notificationAllowedPackagesFlow
    ) { isAutoDetect, allowedPackages ->
        Pair(isAutoDetect, allowedPackages)
    }

    private val notificationPrefsFlow = combine(
        ongoingNotificationFlow,
        autoDetectPrefsPairFlow,
        appLockEnabledFlow,
        appearanceAndOnboardingFlow,
        dao.observeMerchantSuggestions()
    ) { isOngoing, autoDetectPair, isAppLockEnabled, appearanceBundle, suggestions ->
        PrefsAndSuggestions(
            isOngoing = isOngoing,
            isAutoDetect = autoDetectPair.first,
            notificationAllowedPackages = autoDetectPair.second,
            isAppLockEnabled = isAppLockEnabled,
            appThemeStyle = appearanceBundle.themeStyle,
            currencySymbol = appearanceBundle.currencySymbol,
            onboardingMeta = appearanceBundle.onboardingMeta,
            isPrivacyBlurEnabled = appearanceBundle.isPrivacyBlurEnabled,
            isPrivacyBlurAutoOnLaunch = appearanceBundle.isPrivacyBlurAutoOnLaunch,
            suggestions = suggestions
        )
    }

    private data class SubscriptionAndLoanDataBundle(
        val subscriptions: List<SubscriptionEntity>,
        val subscriptionTransactions: List<TransactionEntity>,
        val loans: List<LoanEntity>,
        val loanTransactions: List<TransactionEntity>
    )

    private val subscriptionAndLoanDataFlow = combine(
        dao.observeSubscriptions(),
        dao.observeAllSubscriptionTransactions(),
        dao.observeLoans(),
        dao.observeAllLoanTransactions()
    ) { subscriptions, subscriptionTransactions, loans, loanTransactions ->
        SubscriptionAndLoanDataBundle(subscriptions, subscriptionTransactions, loans, loanTransactions)
    }

    private suspend fun ensureEssentialDefaultsIfMissing() {
        if (dao.getAccountCount() == 0) {
            dao.insertAccounts(SeedData.defaultAccounts)
        }
        if (dao.getCategoryCount() == 0) {
            dao.insertCategories(SeedData.defaultCategories)
        }
        if (dao.getCardCount() == 0) {
            dao.insertCards(SeedData.defaultCards)
        }
        if (dao.getCycleSettingOnce() == null) {
            dao.upsertCycleSetting(SeedData.defaultCycleSetting)
        }
    }

    private suspend fun resolveInitialOnboardingState() {
        if (prefs.getBoolean("pref_onboarding_completed", false)) {
            onboardingCompletedFlow.value = true
            return
        }
        val hasExistingData = dao.getTransactionCount() > 0
        if (hasExistingData) {
            prefs.edit().putBoolean("pref_onboarding_completed", true).apply()
            onboardingCompletedFlow.value = true
        } else {
            onboardingCompletedFlow.value = false
        }
    }

    private suspend fun ensureDefaultTripCategoryIfMissing() {
        if (!prefs.getBoolean("pref_v140_trip_cat_seeded", false)) {
            val existingCategories = dao.getAllCategoriesOnce()
            if (existingCategories.none { it.id == "cat_trip" || it.name.equals("Trip", ignoreCase = true) }) {
                SeedData.defaultCategories.firstOrNull { it.id == "cat_trip" }?.let { tripCat ->
                    dao.insertCategory(tripCat)
                }
            }
            prefs.edit().putBoolean("pref_v140_trip_cat_seeded", true).apply()
        }
    }

    private fun notifyDataChanged() {
        val ctx = getApplication<Application>().applicationContext
        ExpenselessWidgetProvider.updateAllWidgets(ctx)
        QuickNotificationManager.updateOngoingNotification(ctx, ongoingNotificationFlow.value)
    }

    val uiState: StateFlow<ExpenselessUiState> = combine(
        coreDataFlow,
        phase3DataFlow,
        subscriptionAndLoanDataFlow,
        filterWithPhase5Flow,
        notificationPrefsFlow
    ) { core, phase3, subLoan, filterPair, notifBundle ->
        val (filters, phase5And6) = filterPair
        val (dailyPrefs, geminiState, phase6, wealth) = phase5And6
        val (isOngoing, isAutoDetect, notificationAllowedPackages, isAppLockEnabled, themeStyle, currencySymbol, onboardingMeta, isPrivacyBlurEnabled, isPrivacyBlurAutoOnLaunch, suggestions) = notifBundle
        val isOnboardingCompleted = onboardingMeta.isOnboardingCompleted
        val (window, budget) = core.cycleWindowAndBudget
        val today = LocalDate.now()

        val summary = DashboardAnalytics.computeSummary(
            cycleWindow = window,
            monthlyBudget = budget,
            cycleTransactions = core.cycleTransactions
        )

        val installmentHubSummary = InstallmentPlanManager.computeHubSummary(
            plans = phase3.plans,
            installmentTransactions = phase3.installmentTransactions,
            cards = core.cards,
            cycleStartDay = window.startDaySetting,
            referenceDate = today,
            slices = phase3.installmentSlices,
            categories = core.categories
        )

        val ndfLedgerSummary = NdfLedgerCalculator.computeLedger(phase3.ndfTransactions)

        val subscriptionHubSummary = SubscriptionAndLoanManager.computeSubscriptionHubSummary(
            subscriptions = subLoan.subscriptions,
            subscriptionTransactions = subLoan.subscriptionTransactions,
            cards = core.cards,
            categories = core.categories,
            today = today
        )

        val loanHubSummary = SubscriptionAndLoanManager.computeLoanHubSummary(
            loans = subLoan.loans,
            loanTransactions = subLoan.loanTransactions,
            cards = core.cards,
            categories = core.categories
        )

        val tripHubSummary = TripClusterCalculator.computeSummary(
            transactions = phase3.allTransactions.map { it.transaction },
            categories = core.categories,
            cards = core.cards
        )

        val currentTodayCycleWindow = if (filters.offset == 0) {
            window
        } else {
            BillingCycleCalculator.calculateCycle(
                referenceDate = today,
                startDay = window.startDaySetting,
                cycleOffset = 0
            )
        }
        val currentTodayCycleTransactions = if (filters.offset == 0) {
            core.cycleTransactions
        } else {
            phase3.allTransactions.filter {
                it.transaction.dateEpochDay in currentTodayCycleWindow.startEpochDay..currentTodayCycleWindow.endEpochDay
            }
        }
        val currentTodayDashboardSummary = if (filters.offset == 0) {
            summary
        } else {
            DashboardAnalytics.computeSummary(
                cycleWindow = currentTodayCycleWindow,
                monthlyBudget = budget,
                cycleTransactions = currentTodayCycleTransactions
            )
        }

        val dailySummaryReport = DailySummaryCalculator.compute(
            today = today,
            cycleWindow = currentTodayCycleWindow,
            monthlyBudget = budget,
            cycleTransactions = currentTodayCycleTransactions,
            currencySymbol = currencySymbol,
            excludeFixedBillsFromLimit = dailyPrefs.excludeFixed
        )

        val cashFlowForecastSummary = CashFlowForecastEngine.compute(
            accounts = wealth.accounts,
            cards = core.cards,
            allTransactions = phase3.allTransactions,
            transfers = wealth.transfers,
            incomeEntries = wealth.incomeEntries,
            cycleWindow = currentTodayCycleWindow,
            ndfLedgerSummary = ndfLedgerSummary,
            today = today
        )

        val portfolioSummary = PortfolioAnalyticsCalculator.computePortfolio(
            trackedStocks = phase6.trackedStocks,
            accounts = wealth.accounts
        )

        val portfolioAllocationSummary = PortfolioAnalyticsCalculator.computeAllocationAndDcaSplit(
            portfolioSummary = portfolioSummary,
            deployableSurplus = cashFlowForecastSummary.waterfall.deployableSurplus
        )

        val savingsInterestSummaries = SavingsInterestCalculator.computeAll(
            accounts = wealth.accounts,
            transfers = wealth.transfers,
            today = today
        )

        val quinzaineReport = QuinzaineOptimizerCalculator.computeReport(
            accounts = wealth.accounts,
            transfers = wealth.transfers,
            today = today
        )

        val wealthAssetBreakdown = WealthAssetBreakdownCalculator.computeBreakdown(
            accounts = wealth.accounts,
            portfolioSummary = portfolioSummary,
            loanModels = loanHubSummary.loans,
            fxRatesToBase = wealth.fxRates
        )

        val dividendCalendarSummary = DividendIncomeCalculator.buildCalendarSummary(
            year = today.year,
            entries = wealth.dividends,
            trackedStocks = phase6.trackedStocks,
            portfolioSummary = portfolioSummary,
            accounts = wealth.accounts,
            fxRatesToBase = wealth.fxRates,
            today = today
        )

        val debtInputs = DebtPayoffSimulator.buildInputsFromLoansAndBnpl(
            loanModels = loanHubSummary.loans,
            installmentPlans = installmentHubSummary.activePlans
        )

        val anomalyAlerts = com.expenseless.app.domain.SpendingAnomalyDetector.detect(
            transactions = phase3.allTransactions.map { it.transaction },
            categories = core.categories,
            forecastSummary = cashFlowForecastSummary,
            cycleStartEpochDay = currentTodayCycleWindow.startEpochDay,
            cycleEndEpochDay = currentTodayCycleWindow.endEpochDay,
            todayEpochDay = today.toEpochDay(),
            lowBalanceWarningEur = prefs.getFloat(
                PreferencesKeys.LOW_BALANCE_WARNING_EUR,
                PreferencesKeys.DEFAULT_LOW_BALANCE_WARNING_EUR.toFloat()
            ).toDouble(),
            dismissedIds = wealth.dismissedAnomalyIds,
            currencySymbol = currencySymbol
        )

        val netWorthSummary = PortfolioAnalyticsCalculator.computeNetWorth(
            forecastSummary = cashFlowForecastSummary,
            portfolioSummary = portfolioSummary,
            loanHubSummary = loanHubSummary,
            installmentHubSummary = installmentHubSummary,
            accounts = wealth.accounts,
            includeVouchers = wealth.includeVouchersInNetWorth,
            realEstateTotal = wealthAssetBreakdown.realEstateGrossTotal,
            scpiTotal = wealthAssetBreakdown.scpiTotal,
            retirementTotal = wealthAssetBreakdown.retirementTotal,
            cryptoTotal = wealthAssetBreakdown.cryptoTotal,
            includeHomeEquityInNetWorth = wealth.includeHomeEquity
        )

        val frenchTaxRadarSummary = FrenchTaxRadarCalculator.computeRadar(
            accounts = wealth.accounts,
            milestones = wealth.taxMilestones,
            today = today
        )

        val rentalHubSummary = RentalPropertyCalculator.computeSummary(
            properties = wealth.rentalProperties,
            incomeSources = phase6.incomeSources,
            incomeEntries = wealth.incomeEntries,
            loans = subLoan.loans,
            transactions = phase3.allTransactions.map { it.transaction },
            currencySymbol = currencySymbol,
            today = today
        )

        val cardRewardsSummary = CardRewardsCalculator.computeRewards(
            cards = core.cards,
            transactions = phase3.allTransactions.map { it.transaction },
            subscriptions = subLoan.subscriptions,
            today = today
        )

        val geminiContextPayload = GeminiFinancialContextBuilder.build(
            dashboardSummary = currentTodayDashboardSummary,
            dailySummaryReport = dailySummaryReport,
            installmentHubSummary = installmentHubSummary,
            subscriptionHubSummary = subscriptionHubSummary,
            loanHubSummary = loanHubSummary,
            ndfLedgerSummary = ndfLedgerSummary,
            tripHubSummary = tripHubSummary,
            cycleTransactions = currentTodayCycleTransactions,
            allTransactions = phase3.allTransactions,
            currencySymbol = currencySymbol,
            today = today,
            accounts = wealth.accounts,
            incomeSources = phase6.incomeSources,
            incomeEntries = wealth.incomeEntries,
            forecastSummary = cashFlowForecastSummary,
            portfolioSummary = portfolioSummary,
            netWorthSummary = netWorthSummary,
            netWorthSnapshots = wealth.netWorthSnapshots,
            frenchTaxRadarSummary = frenchTaxRadarSummary,
            rentalHubSummary = rentalHubSummary,
            cardRewardsSummary = cardRewardsSummary
        )

        val cashFlowSurplusSummary = CashFlowSurplusCalculator.compute(
            incomeSources = phase6.incomeSources,
            subscriptionHubSummary = subscriptionHubSummary,
            loanHubSummary = loanHubSummary,
            cycleTransactions = currentTodayCycleTransactions,
            safetyBuffer = phase6.prefsBundle.safetyBuffer,
            accounts = wealth.accounts,
            cards = core.cards,
            forecastSummary = cashFlowForecastSummary
        )

        val investmentContextPayload = InvestmentContextBuilder.build(
            surplusSummary = cashFlowSurplusSummary,
            trackedStocks = phase6.trackedStocks,
            installmentHubSummary = installmentHubSummary,
            subscriptionHubSummary = subscriptionHubSummary,
            loanHubSummary = loanHubSummary,
            ndfLedgerSummary = ndfLedgerSummary,
            riskProfile = phase6.prefsBundle.riskProfile,
            accountType = phase6.prefsBundle.accountType,
            currencySymbol = currencySymbol,
            today = today,
            forecastSummary = cashFlowForecastSummary,
            incomeSources = phase6.incomeSources,
            incomeEntries = wealth.incomeEntries,
            portfolioSummary = portfolioSummary,
            netWorthSummary = netWorthSummary,
            allocationSummary = portfolioAllocationSummary,
            savingsInterestSummaries = savingsInterestSummaries,
            netWorthSnapshots = wealth.netWorthSnapshots,
            frenchTaxRadarSummary = frenchTaxRadarSummary
        )

        val activeTripTag = filters.tripFilterTag
        val baseTransactions = if (activeTripTag != null) {
            phase3.allTransactions
        } else {
            core.cycleTransactions
        }

        val queryLower = filters.searchQuery.trim().lowercase(Locale.ROOT)
        val filtered = baseTransactions.filter { item ->
            val matchesQuery = if (queryLower.isEmpty()) {
                true
            } else {
                item.transaction.place.lowercase(Locale.ROOT).contains(queryLower) ||
                    item.transaction.comments.lowercase(Locale.ROOT).contains(queryLower) ||
                    (item.transaction.tripTag?.lowercase(Locale.ROOT)?.contains(queryLower) == true) ||
                    (item.category?.name?.lowercase(Locale.ROOT)?.contains(queryLower) == true) ||
                    (item.card?.name?.lowercase(Locale.ROOT)?.contains(queryLower) == true)
            }
            val matchesCard = filters.cardFilterId == null || item.transaction.cardId == filters.cardFilterId
            val matchesCategory = filters.categoryFilterId == null ||
                (filters.categoryFilterId == "uncategorized" && item.transaction.categoryId == null) ||
                item.transaction.categoryId == filters.categoryFilterId
            val matchesTrip = TripClusterCalculator.matchesTripTag(item.transaction, activeTripTag)
            matchesQuery && matchesCard && matchesCategory && matchesTrip
        }

        latestSnapshotInputs = SnapshotInputs(
            dashboardSummary = currentTodayDashboardSummary,
            dailySummaryReport = dailySummaryReport,
            forecastSummary = cashFlowForecastSummary,
            portfolioSummary = portfolioSummary,
            netWorthSummary = netWorthSummary,
            installmentHubSummary = installmentHubSummary,
            subscriptionHubSummary = subscriptionHubSummary,
            loanHubSummary = loanHubSummary,
            ndfLedgerSummary = ndfLedgerSummary,
            accounts = wealth.accounts,
            cards = core.cards,
            incomeSources = phase6.incomeSources,
            incomeEntries = wealth.incomeEntries,
            cycleTransactions = currentTodayCycleTransactions,
            allTransactions = phase3.allTransactions,
            currencySymbol = currencySymbol,
            today = today,
            allocationSummary = portfolioAllocationSummary,
            savingsInterestSummaries = savingsInterestSummaries,
            netWorthSnapshots = wealth.netWorthSnapshots,
            frenchTaxRadarSummary = frenchTaxRadarSummary,
            rentalHubSummary = rentalHubSummary,
            cardRewardsSummary = cardRewardsSummary
        )

        val setupChecklistSummary = SetupChecklistCalculator.compute(
            accounts = wealth.accounts,
            cards = core.cards,
            incomeSources = phase6.incomeSources,
            transactionCount = phase3.allTransactions.size,
            cycleReviewed = onboardingMeta.setupCycleReviewed,
            cardsReviewed = onboardingMeta.setupCardsReviewed,
            isAppLockEnabled = isAppLockEnabled,
            isPrivacyBlurEnabled = isPrivacyBlurEnabled
        )

        ExpenselessUiState(
            cards = core.cards,
            categories = core.categories,
            cycleTransactions = core.cycleTransactions,
            filteredTransactions = filtered,
            merchantSuggestions = suggestions,
            dashboardSummary = summary,
            installmentHubSummary = installmentHubSummary,
            ndfLedgerSummary = ndfLedgerSummary,
            subscriptionHubSummary = subscriptionHubSummary,
            loanHubSummary = loanHubSummary,
            tripHubSummary = tripHubSummary,
            allNdfTransactions = phase3.ndfTransactions,
            cycleOffset = filters.offset,
            searchQuery = filters.searchQuery,
            selectedCardFilterId = filters.cardFilterId,
            selectedCategoryFilterId = filters.categoryFilterId,
            selectedTripFilterTag = activeTripTag,
            statusBannerMessage = filters.statusMsg,
            isOngoingNotificationEnabled = isOngoing,
            isAutoDetectNotificationsEnabled = isAutoDetect,
            notificationAllowedPackages = notificationAllowedPackages,
            isAppLockEnabled = isAppLockEnabled,
            appThemeStyle = themeStyle,
            isNothingTheme = themeStyle == "NOTHING",
            currencySymbol = currencySymbol,
            isOnboardingCompleted = isOnboardingCompleted,
            isTutorialReplayOnly = onboardingMeta.isTutorialReplayOnly,
            isSetupChecklistDismissed = onboardingMeta.isSetupChecklistDismissed,
            setupChecklistSummary = setupChecklistSummary,
            dailySummaryReport = dailySummaryReport,
            isDailySummaryEnabled = dailyPrefs.enabled,
            dailySummaryHour = dailyPrefs.hour,
            dailySummaryMinute = dailyPrefs.minute,
            isDailySummaryExcludeFixed = dailyPrefs.excludeFixed,
            geminiApiKey = geminiState.apiKey,
            geminiModelId = geminiState.modelId,
            geminiThinkingLevel = geminiState.thinkingLevel,
            geminiContextPayload = geminiContextPayload,
            geminiMessages = geminiState.messages,
            isGeminiLoading = geminiState.isLoading,
            geminiLoadingStatus = geminiState.loadingStatus,
            geminiError = geminiState.error,
            incomeSources = phase6.incomeSources,
            trackedStocks = phase6.trackedStocks,
            cashFlowSurplusSummary = cashFlowSurplusSummary,
            investmentRiskProfile = phase6.prefsBundle.riskProfile,
            investmentSafetyBuffer = phase6.prefsBundle.safetyBuffer,
            investmentAccountType = phase6.prefsBundle.accountType,
            finnhubApiKey = phase6.prefsBundle.finnhubApiKey,
            isRefreshingStocks = phase6.marketUi.isRefreshing,
            stockRefreshError = phase6.marketUi.refreshError,
            stockSearchResults = phase6.marketUi.searchResults,
            isSearchingStocks = phase6.marketUi.isSearching,
            investmentContextPayload = investmentContextPayload,
            investmentGeminiMessages = phase6.geminiBundle.messages,
            isInvestmentGeminiLoading = phase6.geminiBundle.isLoading,
            investmentGeminiLoadingStatus = phase6.geminiBundle.loadingStatus,
            investmentGeminiError = phase6.geminiBundle.error,
            accounts = wealth.accounts,
            accountTransfers = wealth.transfers,
            incomeEntries = wealth.incomeEntries,
            cashFlowForecastSummary = cashFlowForecastSummary,
            portfolioSummary = portfolioSummary,
            netWorthSummary = netWorthSummary,
            includeVouchersInNetWorth = wealth.includeVouchersInNetWorth,
            driveSyncState = wealth.driveSyncState,
            portfolioAllocationSummary = portfolioAllocationSummary,
            savingsInterestSummaries = savingsInterestSummaries,
            isPrivacyBlurEnabled = isPrivacyBlurEnabled,
            isPrivacyBlurAutoOnLaunch = isPrivacyBlurAutoOnLaunch,
            netWorthSnapshots = wealth.netWorthSnapshots,
            taxMilestones = wealth.taxMilestones,
            frenchTaxRadarSummary = frenchTaxRadarSummary,
            rentalProperties = wealth.rentalProperties,
            rentalHubSummary = rentalHubSummary,
            cardRewardsSummary = cardRewardsSummary,
            dividendEntries = wealth.dividends,
            fxRatesToBase = wealth.fxRates,
            quinzaineReport = quinzaineReport,
            dividendCalendarSummary = dividendCalendarSummary,
            wealthAssetBreakdown = wealthAssetBreakdown,
            debtInputs = debtInputs,
            includeHomeEquityInNetWorth = wealth.includeHomeEquity,
            anomalyAlerts = anomalyAlerts
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ExpenselessUiState()
    )

    init {
        viewModelScope.launch {
            ensureEssentialDefaultsIfMissing()
            resolveInitialOnboardingState()
            ensureDefaultTripCategoryIfMissing()
            syncActiveSubscriptionsHorizon()
            syncIncomeEntriesHorizon()
            syncDeferredCardAutoSettlement()
            QuickNotificationManager.postUpcomingSubscriptionRenewalAlerts(getApplication())
        }
        viewModelScope.launch {
            uiState.collect { state ->
                if (!hasCheckedAutoSnapshotThisSession && (state.accounts.isNotEmpty() || state.trackedStocks.isNotEmpty())) {
                    hasCheckedAutoSnapshotThisSession = true
                    val today = LocalDate.now()
                    val currentWindow = BillingCycleCalculator.calculateCycle(
                        referenceDate = today,
                        startDay = state.dashboardSummary.cycleWindow.startDaySetting,
                        cycleOffset = 0
                    )
                    portfolioRepository.captureAutoCycleSnapshotIfNeeded(
                        cycleLabel = currentWindow.label,
                        snapshotDate = currentWindow.startDate,
                        summary = state.netWorthSummary
                    )
                }
                val drive = state.driveSyncState
                if (!drive.isConnected || !drive.autoSyncEnabled) {
                    autoSyncJob?.cancel()
                    autoSyncPendingHash = null
                    return@collect
                }
                if (drive.isSyncing) {
                    return@collect
                }
                val snapshot = withContext(Dispatchers.Default) {
                    generateCurrentFinancialSnapshot()
                }
                val syncedHash = driveSyncManager.getLastSyncedContentHash()
                if (snapshot.contentFingerprint == syncedHash) {
                    autoSyncJob?.cancel()
                    autoSyncPendingHash = null
                    return@collect
                }
                if (snapshot.contentFingerprint == lastAutoSyncAttemptedHash) {
                    return@collect
                }
                if (autoSyncPendingHash == snapshot.contentFingerprint && autoSyncJob?.isActive == true) {
                    return@collect
                }
                autoSyncPendingHash = snapshot.contentFingerprint
                autoSyncJob?.cancel()
                autoSyncJob = viewModelScope.launch {
                    delay(3_500L)
                    val latest = uiState.value.driveSyncState
                    if (latest.isConnected && latest.autoSyncEnabled && !latest.isSyncing) {
                        lastAutoSyncAttemptedHash = snapshot.contentFingerprint
                        syncFinancialSnapshotToDrive(isManual = false)
                    }
                }
            }
        }
    }

    fun toggleOngoingNotification(enabled: Boolean) {
        prefs.edit().putBoolean("pref_ongoing_quick_add", enabled).apply()
        ongoingNotificationFlow.value = enabled
        QuickNotificationManager.updateOngoingNotification(
            getApplication<Application>().applicationContext,
            enabled
        )
    }

    fun toggleAutoDetectNotifications(enabled: Boolean) {
        prefs.edit().putBoolean(PreferencesKeys.AUTO_DETECT_BANK_NOTIFICATIONS, enabled).apply()
        autoDetectFlow.value = enabled
    }

    fun setNotificationAllowedPackages(packages: Set<String>) {
        val csv = BankNotificationParser.formatAllowedPackagesCsv(packages)
        val normalized = BankNotificationParser.parseAllowedPackagesCsv(csv)
        prefs.edit().putString(PreferencesKeys.NOTIFICATION_ALLOWED_PACKAGES_CSV, csv).apply()
        notificationAllowedPackagesFlow.value = normalized
    }

    fun toggleNotificationAllowedPackage(packageName: String, enabled: Boolean) {
        val normalizedPkg = BankNotificationParser.normalizePackageName(packageName)
        if (normalizedPkg.isBlank()) return
        val updated = notificationAllowedPackagesFlow.value.toMutableSet().apply {
            if (enabled) add(normalizedPkg) else remove(normalizedPkg)
        }
        setNotificationAllowedPackages(updated)
    }

    fun resetNotificationAllowedPackagesToDefault() {
        setNotificationAllowedPackages(BankNotificationParser.DEFAULT_ALLOWED_PACKAGES)
    }

    fun toggleAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("pref_app_lock_enabled", enabled).apply()
        appLockEnabledFlow.value = enabled
        statusMessageFlow.value = if (enabled) {
            "App privacy lock enabled"
        } else {
            "App privacy lock disabled"
        }
    }

    fun toggleDailySummaryEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(DailySummaryScheduler.PREF_DAILY_SUMMARY_ENABLED, enabled).apply()
        dailySummaryEnabledFlow.value = enabled
        val ctx = getApplication<Application>().applicationContext
        if (enabled) {
            DailySummaryScheduler.scheduleNext(ctx)
            statusMessageFlow.value = "Daily spending summary enabled"
        } else {
            DailySummaryScheduler.cancel(ctx)
            statusMessageFlow.value = "Daily spending summary paused"
        }
    }

    fun setDailySummaryTime(hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        prefs.edit()
            .putInt(DailySummaryScheduler.PREF_DAILY_SUMMARY_HOUR, safeHour)
            .putInt(DailySummaryScheduler.PREF_DAILY_SUMMARY_MINUTE, safeMinute)
            .apply()
        dailySummaryHourFlow.value = safeHour
        dailySummaryMinuteFlow.value = safeMinute
        DailySummaryScheduler.scheduleNext(getApplication<Application>().applicationContext)
        statusMessageFlow.value = String.format(
            Locale.US,
            "Daily summary scheduled for %02d:%02d",
            safeHour,
            safeMinute
        )
    }

    fun toggleDailySummaryExcludeFixed(excludeFixed: Boolean) {
        prefs.edit().putBoolean(DailySummaryScheduler.PREF_DAILY_SUMMARY_EXCLUDE_FIXED, excludeFixed).apply()
        dailySummaryExcludeFixedFlow.value = excludeFixed
        statusMessageFlow.value = if (excludeFixed) {
            "Fixed bills excluded from daily limit check"
        } else {
            "All confirmed spend counted in daily limit check"
        }
    }

    fun sendTestDailySummaryNotification() {
        val ctx = getApplication<Application>().applicationContext
        QuickNotificationManager.sendDailySummaryNow(ctx)
        statusMessageFlow.value = "Daily summary notification sent"
    }

    fun saveGeminiConfig(apiKey: String, modelId: String, thinkingLevel: String) {
        val cleanKey = apiKey.trim()
        val cleanModel = modelId.trim().ifEmpty { GeminiAdvisorService.DEFAULT_MODEL_ID }
        val cleanThinking = when (thinkingLevel.lowercase(Locale.ROOT)) {
            "low", "medium", "high" -> thinkingLevel.lowercase(Locale.ROOT)
            else -> GeminiAdvisorService.DEFAULT_THINKING_LEVEL
        }
        com.expenseless.app.data.SecurePrefsHelper.setGeminiApiKey(getApplication(), cleanKey)
        prefs.edit()
            .putString(GeminiAdvisorService.PREF_GEMINI_MODEL_ID, cleanModel)
            .putString(GeminiAdvisorService.PREF_GEMINI_THINKING_LEVEL, cleanThinking)
            .apply()
        geminiApiKeyFlow.value = cleanKey
        geminiModelIdFlow.value = cleanModel
        geminiThinkingLevelFlow.value = cleanThinking
        geminiErrorFlow.value = null
        statusMessageFlow.value = if (cleanKey.isNotEmpty()) {
            "Gemini config saved ($cleanModel)"
        } else {
            "Gemini API key cleared"
        }
    }

    fun clearGeminiChat() {
        geminiMessagesFlow.value = emptyList()
        geminiLoadingStatusFlow.value = null
        geminiErrorFlow.value = null
    }

    fun askGemini(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() || geminiLoadingFlow.value) return

        val currentMessages = geminiMessagesFlow.value
        val lastMessage = currentMessages.lastOrNull()
        val updatedHistory = if (lastMessage != null && lastMessage.role == "user" && lastMessage.text == cleanPrompt) {
            currentMessages
        } else {
            currentMessages + GeminiChatMessage(role = "user", text = cleanPrompt)
        }
        geminiMessagesFlow.value = updatedHistory
        executeGeminiTurn(updatedHistory)
    }

    fun retryLastGeminiPrompt() {
        if (geminiLoadingFlow.value) return
        val currentMessages = geminiMessagesFlow.value
        if (currentMessages.lastOrNull()?.role == "user") {
            executeGeminiTurn(currentMessages)
        }
    }

    private fun executeGeminiTurn(historyToSend: List<GeminiChatMessage>) {
        val apiKey = geminiApiKeyFlow.value
        val modelId = geminiModelIdFlow.value
        val thinkingLevel = geminiThinkingLevelFlow.value
        val systemInstruction = uiState.value.geminiContextPayload.systemInstruction

        geminiLoadingFlow.value = true
        geminiLoadingStatusFlow.value = "$modelId is thinking..."
        geminiErrorFlow.value = null

        viewModelScope.launch {
            try {
                when (
                    val result = GeminiAdvisorService.sendMessage(
                        apiKey = apiKey,
                        modelId = modelId,
                        thinkingLevel = thinkingLevel,
                        systemPrompt = systemInstruction,
                        history = historyToSend,
                        onStatusUpdate = { status ->
                            geminiLoadingStatusFlow.value = status
                        }
                    )
                ) {
                    is GeminiAdvisorResult.Success -> {
                        geminiMessagesFlow.value = geminiMessagesFlow.value + GeminiChatMessage(
                            role = "model",
                            text = result.replyText,
                            modelUsed = result.modelUsed
                        )
                    }

                    is GeminiAdvisorResult.Error -> {
                        geminiErrorFlow.value = result.userMessage
                    }
                }
            } finally {
                geminiLoadingFlow.value = false
                geminiLoadingStatusFlow.value = null
            }
        }
    }

    // --- Phase 6: Investments, Cash-Flow Surplus, Market Quotes & Search-Grounded Co-Pilot ---

    fun addOrUpdateIncomeSource(
        title: String,
        monthlyAmount: Double,
        payDayOfMonth: Int = 1,
        existingId: String? = null,
        targetAccountId: String? = null,
        targetCardId: String? = null,
        incomeKind: String = "FIXED"
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || monthlyAmount <= 0.0) return
        val explicitTargetAccountId = targetAccountId?.takeIf { it.isNotBlank() }
        val resolvedKind = if (incomeKind == "VARIABLE_RECURRING") "VARIABLE_RECURRING" else "FIXED"
        viewModelScope.launch {
            val resolvedTargetAccountId = explicitTargetAccountId
                ?: AccountResolutionHelper.resolveDefaultCheckingAccountId(dao.getAllAccountsOnce())
            val entity = IncomeSourceEntity(
                id = existingId ?: UUID.randomUUID().toString(),
                title = cleanTitle,
                monthlyAmount = monthlyAmount,
                payDayOfMonth = payDayOfMonth.coerceIn(1, 28),
                isActive = true,
                targetAccountId = resolvedTargetAccountId,
                targetCardId = targetCardId?.takeIf { it.isNotBlank() },
                incomeKind = resolvedKind
            )
            dao.insertIncomeSource(entity)
            if (existingId != null) {
                dao.deleteExpectedEntriesBySourceId(existingId)
            }
            syncIncomeEntriesHorizon()
            statusMessageFlow.value = "Saved income source \"$cleanTitle\""
        }
    }

    fun toggleIncomeSourceActive(source: IncomeSourceEntity) {
        viewModelScope.launch {
            val nextActive = !source.isActive
            dao.updateIncomeSource(source.copy(isActive = nextActive))
            if (!nextActive) {
                dao.deleteExpectedEntriesBySourceId(source.id)
            } else {
                syncIncomeEntriesHorizon()
            }
        }
    }

    fun deleteIncomeSource(source: IncomeSourceEntity) {
        viewModelScope.launch {
            dao.deleteExpectedEntriesBySourceId(source.id)
            dao.deleteIncomeSource(source)
            statusMessageFlow.value = "Removed income source \"${source.title}\""
        }
    }

    /**
     * Syncs the computed or simple monthly net salary from IncomeHubSheet
     * into the user's primary salary [IncomeSourceEntity] and refreshes upcoming entries.
     */
    fun syncSalaryProfileToIncome(
        netMonthly: Double,
        payDayOfMonth: Int,
        targetAccountId: String? = null
    ) {
        if (netMonthly <= 0.0) return
        val safeDay = payDayOfMonth.coerceIn(1, 28)
        viewModelScope.launch {
            val allSources = dao.getAllIncomeSourcesOnce()
            val profile = salaryProfileDao?.getProfileOnce()
            val existingSalary = profile?.linkedIncomeSourceId?.let { linkedId ->
                allSources.firstOrNull { it.id == linkedId }
            } ?: allSources.firstOrNull {
                it.title.contains("salary", ignoreCase = true) ||
                    it.title.contains("salaire", ignoreCase = true)
            }
            val resolvedAccountId = targetAccountId?.takeIf { it.isNotBlank() }
                ?: existingSalary?.targetAccountId
                ?: AccountResolutionHelper.resolveDefaultCheckingAccountId(dao.getAllAccountsOnce())
            val sourceId = existingSalary?.id ?: UUID.randomUUID().toString()
            val updated = IncomeSourceEntity(
                id = sourceId,
                title = existingSalary?.title ?: "Salary",
                monthlyAmount = netMonthly,
                payDayOfMonth = safeDay,
                isActive = true,
                targetAccountId = resolvedAccountId,
                targetCardId = existingSalary?.targetCardId,
                incomeKind = "FIXED"
            )
            dao.insertIncomeSource(updated)
            dao.deleteExpectedEntriesBySourceId(sourceId)
            syncIncomeEntriesHorizon()
            if (profile != null) {
                salaryProfileDao?.upsertProfile(
                    profile.copy(
                        linkedIncomeSourceId = sourceId,
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
            statusMessageFlow.value = "Salary synced to Cash Flow: ${String.format(Locale.US, "%.2f", netMonthly)}/mo"
        }
    }

    // --- v2.4.0 Phase 1 Wealth: Accounts, Transfers, Deferred Cards & Income Entries ---

    fun addOrUpdateAccount(
        name: String,
        type: String,
        balance: Double,
        minimumBuffer: Double,
        targetBalance: Double?,
        apyPercent: Double?,
        colorHex: String,
        existingId: String? = null,
        linkedCardIds: Set<String>? = null,
        regulatedCapAmount: Double? = null,
        ytdInterestSeed: Double = 0.0,
        openedDateEpochDay: Long? = null,
        assetClass: String = "STANDARD",
        currency: String = "EUR",
        linkedLoanId: String? = null,
        valuationDateEpochDay: Long? = null,
        notes: String = ""
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val validType = when (type) {
            "CHECKING", "SAVINGS", "VOUCHER", "INVESTMENT" -> type
            else -> "CHECKING"
        }
        val cleanColor = colorHex.trim().ifEmpty { "#1E293B" }
        val resolvedAccountId = existingId ?: ("acc_" + UUID.randomUUID().toString().take(8))
        val account = AccountEntity(
            id = resolvedAccountId,
            name = cleanName,
            type = validType,
            colorHex = cleanColor,
            balance = balance,
            minimumBuffer = minimumBuffer.coerceAtLeast(0.0),
            targetBalance = targetBalance?.takeIf { it > 0.0 },
            apyPercent = apyPercent?.takeIf { it >= 0.0 },
            lastReconciledEpochMs = System.currentTimeMillis(),
            isArchived = false,
            regulatedCapAmount = regulatedCapAmount?.takeIf { it > 0.0 },
            ytdInterestSeed = ytdInterestSeed.coerceAtLeast(0.0),
            openedDateEpochDay = openedDateEpochDay,
            assetClass = assetClass.ifBlank { "STANDARD" },
            currency = currency.ifBlank { "EUR" }.uppercase(Locale.ROOT),
            linkedLoanId = linkedLoanId?.takeIf { it.isNotBlank() },
            valuationDateEpochDay = valuationDateEpochDay,
            notes = notes.trim()
        )
        viewModelScope.launch {
            cashFlowRepository.upsertAccount(account)
            if (linkedCardIds != null) {
                val plan = CashFlowForecastEngine.applyAccountCardLinks(
                    accountId = resolvedAccountId,
                    selectedCardIds = linkedCardIds,
                    allCards = dao.getAllCardsOnce()
                )
                plan.updatedCards.forEach { dao.updateCard(it) }
                statusMessageFlow.value = if (plan.reassignedCardNames.isNotEmpty()) {
                    "Saved $cleanName · Relinked ${plan.reassignedCardNames.joinToString(", ")} going forward (reconcile balances if needed)"
                } else {
                    "Saved account: $cleanName"
                }
            } else {
                statusMessageFlow.value = "Saved account: $cleanName"
            }
            notifyDataChanged()
        }
    }

    fun renameAccount(accountId: String, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val existing = dao.getAccountByIdOnce(accountId) ?: return@launch
            dao.updateAccount(existing.copy(name = cleanName))
            statusMessageFlow.value = "Renamed account to $cleanName"
            notifyDataChanged()
        }
    }

    fun reconcileAccountBalance(accountId: String, newBalance: Double) {
        viewModelScope.launch {
            val acc = dao.getAccountByIdOnce(accountId) ?: return@launch
            dao.reconcileAccountBalance(
                accountId = accountId,
                newBalance = newBalance,
                reconciledEpochMs = System.currentTimeMillis()
            )
            statusMessageFlow.value = "Reconciled ${acc.name} -> ${CurrencyFormatConfig.format(newBalance)}"
        }
    }

    fun deleteAccount(account: AccountEntity) {
        viewModelScope.launch {
            dao.deleteAccountSafely(account)
            statusMessageFlow.value = "Removed ${account.name} & unlinked associated cards/incomes"
            notifyDataChanged()
        }
    }

    fun recordInternalTransfer(
        fromAccountId: String,
        toAccountId: String,
        amount: Double,
        date: LocalDate,
        note: String,
        kind: String = "TRANSFER"
    ) {
        if (amount <= 0.0 || fromAccountId.isBlank() || toAccountId.isBlank() || fromAccountId == toAccountId) return
        viewModelScope.launch {
            val created = AccountBalanceCoordinator.executeInternalTransfer(
                dao = dao,
                fromAccountId = fromAccountId,
                toAccountId = toAccountId,
                amount = amount,
                dateEpochDay = date.toEpochDay(),
                note = note.ifBlank { "Internal transfer" },
                kind = kind
            )
            if (created != null) {
                statusMessageFlow.value = "Transferred ${CurrencyFormatConfig.format(amount)}"
                notifyDataChanged()
            }
        }
    }

    fun deleteAccountTransfer(transfer: AccountTransferEntity) {
        viewModelScope.launch {
            AccountBalanceCoordinator.deleteTransferWithReversal(dao, transfer)
            statusMessageFlow.value = "Reversed transfer (${CurrencyFormatConfig.format(transfer.amount)})"
            notifyDataChanged()
        }
    }

    fun settleDeferredCardStatement(
        statement: DeferredCardStatementSummary,
        customAmount: Double? = null,
        settlementDate: LocalDate = LocalDate.now()
    ) {
        val explicitAccountId = statement.linkedAccountId?.takeIf { it.isNotBlank() }
        val settleAmount = (customAmount ?: statement.unsettledAmount).coerceAtLeast(0.0)
        if (settleAmount <= 0.0) return
        viewModelScope.launch {
            val fromAccountId = explicitAccountId
                ?: AccountResolutionHelper.resolveDefaultCheckingAccountId(dao.getAllAccountsOnce())
                ?: return@launch
            val settled = AccountBalanceCoordinator.settleDeferredCardStatement(
                dao = dao,
                cardId = statement.card.id,
                fromAccountId = fromAccountId,
                statementEndEpochDay = statement.statementEndEpochDay,
                amount = settleAmount,
                settlementDateEpochDay = settlementDate.toEpochDay(),
                note = "${statement.card.name} statement (${statement.windowLabel})"
            )
            statusMessageFlow.value = if (settled) {
                "Settled ${statement.card.name} (${CurrencyFormatConfig.format(settleAmount)})"
            } else {
                "${statement.card.name} statement already settled"
            }
            notifyDataChanged()
        }
    }

    fun addAdHocIncomeEntry(
        title: String,
        expectedAmount: Double,
        expectedDate: LocalDate,
        targetAccountId: String?,
        notes: String = "",
        markReceivedImmediately: Boolean = false
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || expectedAmount <= 0.0) return
        viewModelScope.launch {
            val resolvedAccountId = targetAccountId?.takeIf { it.isNotBlank() }
            val entry = IncomeEntryEntity(
                id = "inc_entry_" + UUID.randomUUID().toString().take(8),
                sourceId = null,
                title = cleanTitle,
                targetAccountId = resolvedAccountId,
                targetCardId = null,
                expectedDateEpochDay = expectedDate.toEpochDay(),
                expectedAmount = expectedAmount,
                actualAmount = if (markReceivedImmediately) expectedAmount else null,
                receivedDateEpochDay = if (markReceivedImmediately) expectedDate.toEpochDay() else null,
                status = if (markReceivedImmediately) "RECEIVED" else "EXPECTED",
                notes = notes.trim()
            )
            dao.insertIncomeEntry(entry)
            if (markReceivedImmediately && resolvedAccountId != null) {
                dao.adjustAccountBalance(resolvedAccountId, expectedAmount)
            }
            statusMessageFlow.value = if (markReceivedImmediately) {
                "Logged received income: $cleanTitle (${CurrencyFormatConfig.format(expectedAmount)})"
            } else {
                "Scheduled expected income: $cleanTitle (${CurrencyFormatConfig.format(expectedAmount)})"
            }
            notifyDataChanged()
        }
    }

    fun markIncomeEntryReceived(
        entry: IncomeEntryEntity,
        actualAmount: Double = entry.expectedAmount,
        receivedDate: LocalDate = LocalDate.now()
    ) {
        if (actualAmount < 0.0) return
        viewModelScope.launch {
            AccountBalanceCoordinator.markIncomeEntryReceived(
                dao = dao,
                entry = entry,
                actualAmount = actualAmount,
                receivedDateEpochDay = receivedDate.toEpochDay()
            )
            statusMessageFlow.value = "Marked \"${entry.title}\" received (${CurrencyFormatConfig.format(actualAmount)})"
            notifyDataChanged()
        }
    }

    fun updateExpectedIncomeEntry(
        entry: IncomeEntryEntity,
        title: String,
        expectedAmount: Double,
        expectedDate: LocalDate,
        targetAccountId: String?,
        notes: String,
        updateSourceDefault: Boolean = false
    ) {
        val cleanTitle = title.trim()
        if (entry.status != "EXPECTED" || cleanTitle.isEmpty() || expectedAmount <= 0.0) return
        viewModelScope.launch {
            val current = dao.getIncomeEntryByIdOnce(entry.id) ?: return@launch
            if (current.status != "EXPECTED") return@launch
            val resolvedAccountId = targetAccountId?.takeIf { it.isNotBlank() }
            val updated = current.copy(
                title = cleanTitle,
                expectedAmount = expectedAmount,
                expectedDateEpochDay = expectedDate.toEpochDay(),
                targetAccountId = resolvedAccountId,
                notes = notes.trim()
            )
            dao.updateIncomeEntry(updated)
            if (updateSourceDefault && current.sourceId != null) {
                dao.getAllIncomeSourcesOnce()
                    .firstOrNull { it.id == current.sourceId }
                    ?.let { source ->
                        dao.updateIncomeSource(source.copy(monthlyAmount = expectedAmount))
                    }
            }
            statusMessageFlow.value = "Updated expected \"$cleanTitle\" (${CurrencyFormatConfig.format(expectedAmount)})"
            notifyDataChanged()
        }
    }

    fun revertIncomeEntryToExpected(entry: IncomeEntryEntity) {
        viewModelScope.launch {
            AccountBalanceCoordinator.revertIncomeEntryToExpected(dao, entry)
            statusMessageFlow.value = "Reverted \"${entry.title}\" to expected"
            notifyDataChanged()
        }
    }

    fun skipIncomeEntry(entry: IncomeEntryEntity) {
        viewModelScope.launch {
            if (entry.status == "RECEIVED") {
                AccountBalanceCoordinator.revertIncomeEntryToExpected(dao, entry)
            }
            dao.updateIncomeEntry(entry.copy(status = "SKIPPED", actualAmount = null, receivedDateEpochDay = null))
            statusMessageFlow.value = "Skipped \"${entry.title}\""
        }
    }

    fun deleteIncomeEntry(entry: IncomeEntryEntity) {
        viewModelScope.launch {
            if (entry.status == "RECEIVED") {
                AccountBalanceCoordinator.revertIncomeEntryToExpected(dao, entry)
            }
            dao.deleteIncomeEntry(entry)
            statusMessageFlow.value = "Removed income entry \"${entry.title}\""
        }
    }

    private suspend fun syncIncomeEntriesHorizon() {
        val sources = dao.getAllIncomeSourcesOnce()
        if (sources.isEmpty()) return
        val existing = dao.getAllIncomeEntriesOnce()
        val missing = CashFlowForecastEngine.generateRecurringIncomeEntries(
            sources = sources,
            existingEntries = existing,
            today = LocalDate.now(),
            horizonMonths = 9
        )
        if (missing.isNotEmpty()) {
            dao.insertIncomeEntries(missing)
        }
    }

    private suspend fun syncDeferredCardAutoSettlement() {
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val accounts = dao.getAllAccountsOnce()
        val cards = dao.getAllCardsOnce()
        val transactions = dao.getAllTransactionEntitiesOnce().map { tx ->
            TransactionWithDetails(transaction = tx, card = null, category = null)
        }
        val transfers = dao.getAllAccountTransfersOnce()
        val incomeEntries = dao.getAllIncomeEntriesOnce()
        val cycleSetting = dao.getCycleSettingOnce() ?: SeedData.defaultCycleSetting
        val cycleWindow = BillingCycleCalculator.calculateCycle(today, cycleSetting.startDay, 0)
        val forecast = CashFlowForecastEngine.compute(
            accounts = accounts,
            cards = cards,
            allTransactions = transactions,
            transfers = transfers,
            incomeEntries = incomeEntries,
            cycleWindow = cycleWindow,
            ndfLedgerSummary = NdfLedgerSummary(),
            today = today
        )
        val accountMap = accounts.associateBy { it.id }
        forecast.deferredStatements
            .filter { it.isClosedStatement && !it.isSettled && it.unsettledAmount > 0.01 }
            .forEach { stmt ->
                val debitDate = LocalDate.ofEpochDay(stmt.debitDateEpochDay)
                val linkedAcc = stmt.linkedAccountId?.let { accountMap[it] } ?: return@forEach
                val recDate = Instant.ofEpochMilli(linkedAcc.lastReconciledEpochMs).atZone(zone).toLocalDate()
                if (!today.isBefore(debitDate) && debitDate >= today.minusDays(5) && recDate.isBefore(debitDate)) {
                    AccountBalanceCoordinator.settleDeferredCardStatement(
                        dao = dao,
                        cardId = stmt.card.id,
                        fromAccountId = linkedAcc.id,
                        statementEndEpochDay = stmt.statementEndEpochDay,
                        amount = stmt.unsettledAmount,
                        settlementDateEpochDay = stmt.debitDateEpochDay,
                        note = "Auto-settled ${stmt.card.name} (${stmt.windowLabel})"
                    )
                }
            }
    }

    fun setInvestmentSafetyBuffer(buffer: Double) {
        val cleanBuffer = buffer.coerceAtLeast(0.0)
        prefs.edit()
            .putFloat(StockMarketService.PREF_INVESTMENT_SAFETY_BUFFER, cleanBuffer.toFloat())
            .apply()
        investmentSafetyBufferFlow.value = cleanBuffer
        statusMessageFlow.value = "Monthly safety buffer updated"
    }

    fun setInvestmentRiskProfile(profile: String) {
        val resolved = when (profile.trim().uppercase(Locale.ROOT)) {
            "CONSERVATIVE", "BALANCED", "GROWTH" -> profile.trim().uppercase(Locale.ROOT)
            else -> StockMarketService.DEFAULT_RISK_PROFILE
        }
        prefs.edit().putString(StockMarketService.PREF_INVESTMENT_RISK_PROFILE, resolved).apply()
        investmentRiskProfileFlow.value = resolved
    }

    fun setInvestmentAccountType(accountType: String) {
        val resolved = when (accountType.trim()) {
            "PEA / ETF", "CTO / Stocks", "Mixed" -> accountType.trim()
            else -> StockMarketService.DEFAULT_ACCOUNT_TYPE
        }
        prefs.edit().putString(StockMarketService.PREF_INVESTMENT_ACCOUNT_TYPE, resolved).apply()
        investmentAccountTypeFlow.value = resolved
    }

    fun saveFinnhubApiKey(apiKey: String) {
        val cleanKey = apiKey.trim()
        prefs.edit().putString(StockMarketService.PREF_FINNHUB_API_KEY, cleanKey).apply()
        finnhubApiKeyFlow.value = cleanKey
        statusMessageFlow.value = if (cleanKey.isNotEmpty()) {
            "Finnhub fallback key saved"
        } else {
            "Finnhub key cleared"
        }
    }

    fun searchStocks(query: String) {
        searchStocksJob?.cancel()
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) {
            stockSearchResultsFlow.value = emptyList()
            isSearchingStocksFlow.value = false
            return
        }
        searchStocksJob = viewModelScope.launch {
            isSearchingStocksFlow.value = true
            delay(320L)
            try {
                stockSearchResultsFlow.value = StockMarketService.searchSymbols(cleanQuery)
            } finally {
                isSearchingStocksFlow.value = false
            }
        }
    }

    fun clearStockSearch() {
        searchStocksJob?.cancel()
        stockSearchResultsFlow.value = emptyList()
        isSearchingStocksFlow.value = false
    }

    fun addTrackedStock(
        symbol: String,
        displayName: String = "",
        exchange: String = "",
        currency: String = "",
        assetType: String = "STOCK"
    ) {
        val cleanSymbol = symbol.trim().uppercase(Locale.ROOT)
        if (cleanSymbol.isEmpty()) return

        val resolvedCurrency = currency.trim().uppercase(Locale.ROOT)
            .ifBlank { StockMarketParser.inferCurrencyForSymbol(cleanSymbol) }
        val resolvedName = displayName.trim().ifBlank { cleanSymbol }

        viewModelScope.launch {
            val existing = dao.getTrackedStockBySymbolOnce(cleanSymbol)
            val baseEntity = existing ?: TrackedStockEntity(
                symbol = cleanSymbol,
                displayName = resolvedName,
                exchange = exchange.trim(),
                currency = resolvedCurrency,
                assetType = assetType.trim().ifBlank { "STOCK" },
                addedAtEpochMs = System.currentTimeMillis()
            )
            dao.insertTrackedStock(baseEntity)
            statusMessageFlow.value = "Tracking $cleanSymbol..."
            isRefreshingStocksFlow.value = true
            stockRefreshErrorFlow.value = null
            try {
                val snapshot = StockMarketService.fetchQuote(baseEntity, finnhubApiKeyFlow.value)
                if (snapshot != null) {
                    val updated = StockMarketParser.applyQuoteSnapshot(baseEntity, snapshot)
                    dao.insertTrackedStock(updated)
                } else {
                    stockRefreshErrorFlow.value = "Added $cleanSymbol — live quote unavailable right now (will retry)."
                }
            } finally {
                isRefreshingStocksFlow.value = false
            }
        }
    }

    fun updateTrackedStockHolding(
        symbol: String,
        sharesOwned: Double,
        averageBuyPrice: Double,
        holdingAccountId: String?
    ) {
        val cleanShares = sharesOwned.coerceAtLeast(0.0)
        val cleanPru = averageBuyPrice.coerceAtLeast(0.0)
        val resolvedAccount = holdingAccountId?.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            portfolioRepository.updateHolding(
                symbol = symbol,
                sharesOwned = cleanShares,
                averageBuyPrice = cleanPru,
                holdingAccountId = resolvedAccount
            )
            statusMessageFlow.value = if (cleanShares > 0.0) {
                "Updated holding for $symbol"
            } else {
                "Cleared holding position for $symbol"
            }
            notifyDataChanged()
        }
    }

    fun updateTrackedStockTargetAllocation(
        symbol: String,
        targetAllocationPercent: Double?
    ) {
        viewModelScope.launch {
            portfolioRepository.updateTargetAllocation(symbol, targetAllocationPercent)
            statusMessageFlow.value = if (targetAllocationPercent != null) {
                "Set target allocation for $symbol to ${String.format(Locale.US, "%.1f%%", targetAllocationPercent.coerceIn(0.0, 100.0))}"
            } else {
                "Cleared target allocation for $symbol"
            }
            notifyDataChanged()
        }
    }

    fun executeDcaContribution(
        fromAccountId: String,
        toAccountId: String,
        symbol: String,
        amount: Double,
        executionPrice: Double,
        date: LocalDate = LocalDate.now(),
        note: String = ""
    ) {
        viewModelScope.launch {
            val result = portfolioRepository.executeDcaContribution(
                fromAccountId = fromAccountId,
                toAccountId = toAccountId,
                symbol = symbol,
                amount = amount,
                executionPrice = executionPrice,
                date = date,
                note = note
            )
            if (result.isSuccess) {
                statusMessageFlow.value = "Executed DCA: ${CurrencyFormatConfig.format(amount)} -> $symbol"
                notifyDataChanged()
            } else {
                statusMessageFlow.value = result.exceptionOrNull()?.message ?: "DCA execution failed"
            }
        }
    }

    fun toggleIncludeVouchersInNetWorth(include: Boolean) {
        prefs.edit().putBoolean("pref_include_vouchers_net_worth", include).apply()
        includeVouchersNetWorthFlow.value = include
    }

    fun captureNetWorthSnapshotNow() {
        viewModelScope.launch {
            val state = uiState.value
            val today = LocalDate.now()
            val window = BillingCycleCalculator.calculateCycle(
                referenceDate = today,
                startDay = state.dashboardSummary.cycleWindow.startDaySetting,
                cycleOffset = 0
            )
            portfolioRepository.captureManualSnapshot(
                cycleLabel = window.label,
                snapshotDate = today,
                summary = state.netWorthSummary
            )
            statusMessageFlow.value = "Saved Net Worth snapshot (${CurrencyFormatConfig.format(state.netWorthSummary.netWorth)})"
        }
    }

    fun deleteNetWorthSnapshot(snapshot: NetWorthSnapshotEntity) {
        viewModelScope.launch {
            portfolioRepository.deleteNetWorthSnapshot(snapshot)
            statusMessageFlow.value = "Removed snapshot (${snapshot.cycleLabel})"
        }
    }

    fun upsertTaxMilestone(
        title: String,
        dueDate: LocalDate,
        category: String,
        estimatedAmount: Double?,
        isRecurringAnnual: Boolean,
        existingId: String? = null,
        isCompleted: Boolean = false
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            val milestone = TaxMilestoneEntity(
                id = existingId ?: ("tax_" + UUID.randomUUID().toString().take(8)),
                title = cleanTitle,
                dueDateEpochDay = dueDate.toEpochDay(),
                category = category,
                estimatedAmount = estimatedAmount?.takeIf { it > 0.0 },
                isRecurringAnnual = isRecurringAnnual,
                isCompleted = isCompleted
            )
            portfolioRepository.upsertTaxMilestone(milestone)
            statusMessageFlow.value = "Saved tax milestone: $cleanTitle"
        }
    }

    fun toggleTaxMilestoneCompleted(milestone: TaxMilestoneEntity) {
        viewModelScope.launch {
            val updated = milestone.copy(isCompleted = !milestone.isCompleted)
            portfolioRepository.upsertTaxMilestone(updated)
        }
    }

    fun deleteTaxMilestone(milestone: TaxMilestoneEntity) {
        viewModelScope.launch {
            portfolioRepository.deleteTaxMilestone(milestone)
            statusMessageFlow.value = "Deleted milestone: ${milestone.title}"
        }
    }

    // --- v2.11.0 Income & Cards Pro: Rental Properties, Card Rewards & Subscription Guard ---

    fun addOrUpdateRentalProperty(
        name: String,
        addressNote: String,
        purchasePrice: Double,
        linkedIncomeSourceId: String?,
        linkedLoanId: String?,
        monthlyCondoFees: Double,
        annualPropertyTax: Double,
        annualInsurance: Double,
        isActive: Boolean = true,
        existingId: String? = null
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val entity = RentalPropertyEntity(
                id = existingId ?: ("prop_" + UUID.randomUUID().toString().take(8)),
                name = cleanName,
                addressNote = addressNote.trim(),
                purchasePrice = purchasePrice.coerceAtLeast(0.0),
                linkedIncomeSourceId = linkedIncomeSourceId?.takeIf { it.isNotBlank() },
                linkedLoanId = linkedLoanId?.takeIf { it.isNotBlank() },
                monthlyCondoFees = monthlyCondoFees.coerceAtLeast(0.0),
                annualPropertyTax = annualPropertyTax.coerceAtLeast(0.0),
                annualInsurance = annualInsurance.coerceAtLeast(0.0),
                isActive = isActive
            )
            cashFlowRepository.upsertRentalProperty(entity)
            statusMessageFlow.value = "Saved rental property: $cleanName"
            notifyDataChanged()
        }
    }

    fun deleteRentalProperty(property: RentalPropertyEntity) {
        viewModelScope.launch {
            cashFlowRepository.deleteRentalProperty(property)
            statusMessageFlow.value = "Removed rental property: ${property.name}"
            notifyDataChanged()
        }
    }

    fun updateSubscriptionAmount(subscription: SubscriptionEntity, newAmount: Double) {
        if (newAmount <= 0.0) return
        viewModelScope.launch {
            val prev = if (newAmount > subscription.amount + 0.01) subscription.amount else subscription.previousAmount
            val updated = subscription.copy(
                amount = newAmount,
                previousAmount = prev
            )
            dao.updateSubscription(updated)
            val todayEpoch = LocalDate.now().toEpochDay()
            dao.getTransactionsBySubscriptionIdOnce(subscription.id)
                .filter { it.transactionStatus == "SCHEDULED" && it.dateEpochDay >= todayEpoch }
                .forEach { tx ->
                    dao.updateTransaction(tx.copy(amount = newAmount))
                }
            statusMessageFlow.value = if (newAmount > subscription.amount + 0.01) {
                "Price hike logged for ${subscription.title}: ${CurrencyFormatConfig.format(subscription.amount)} -> ${CurrencyFormatConfig.format(newAmount)}"
            } else {
                "Updated ${subscription.title} -> ${CurrencyFormatConfig.format(newAmount)}"
            }
            notifyDataChanged()
        }
    }

    fun optimizeSubscriptionCard(subscription: SubscriptionEntity, targetCard: CardEntity) {
        viewModelScope.launch {
            val updated = subscription.copy(cardId = targetCard.id)
            dao.updateSubscription(updated)
            val todayEpoch = LocalDate.now().toEpochDay()
            dao.getTransactionsBySubscriptionIdOnce(subscription.id)
                .filter { it.transactionStatus == "SCHEDULED" && it.dateEpochDay >= todayEpoch }
                .forEach { tx ->
                    dao.updateTransaction(tx.copy(cardId = targetCard.id))
                }
            statusMessageFlow.value = "Moved ${subscription.title} -> ${targetCard.name} for future billing"
            notifyDataChanged()
        }
    }

    fun removeTrackedStock(stock: TrackedStockEntity) {
        viewModelScope.launch {
            dao.deleteTrackedStockBySymbol(stock.symbol)
            statusMessageFlow.value = "Removed ${stock.symbol} from watchlist"
        }
    }

    fun refreshTrackedStocks(silent: Boolean = false) {
        if (isRefreshingStocksFlow.value) return
        viewModelScope.launch {
            val currentStocks = dao.getAllTrackedStocksOnce()
            if (currentStocks.isEmpty()) {
                stockRefreshErrorFlow.value = null
                return@launch
            }
            isRefreshingStocksFlow.value = true
            stockRefreshErrorFlow.value = null
            try {
                val (updatedList, successCount) = StockMarketService.refreshWatchlist(
                    stocks = currentStocks,
                    finnhubApiKey = finnhubApiKeyFlow.value
                )
                if (successCount > 0) {
                    dao.insertTrackedStocks(updatedList)
                    if (!silent) {
                        statusMessageFlow.value = "Updated $successCount/${currentStocks.size} stock quotes"
                    }
                } else {
                    stockRefreshErrorFlow.value = "Offline or market feed unavailable — showing cached prices."
                }
            } finally {
                isRefreshingStocksFlow.value = false
            }
        }
    }

    fun clearInvestmentGeminiChat() {
        investmentGeminiMessagesFlow.value = emptyList()
        investmentGeminiLoadingStatusFlow.value = null
        investmentGeminiErrorFlow.value = null
    }

    fun askInvestmentGemini(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() || isInvestmentGeminiLoadingFlow.value) return

        val currentMessages = investmentGeminiMessagesFlow.value
        val lastMessage = currentMessages.lastOrNull()
        val updatedHistory = if (lastMessage != null && lastMessage.role == "user" && lastMessage.text == cleanPrompt) {
            currentMessages
        } else {
            currentMessages + GeminiChatMessage(role = "user", text = cleanPrompt)
        }
        investmentGeminiMessagesFlow.value = updatedHistory
        executeInvestmentGeminiTurn(updatedHistory)
    }

    fun retryLastInvestmentGeminiPrompt() {
        if (isInvestmentGeminiLoadingFlow.value) return
        val currentMessages = investmentGeminiMessagesFlow.value
        if (currentMessages.lastOrNull()?.role == "user") {
            executeInvestmentGeminiTurn(currentMessages)
        }
    }

    private fun executeInvestmentGeminiTurn(historyToSend: List<GeminiChatMessage>) {
        val apiKey = geminiApiKeyFlow.value
        val modelId = geminiModelIdFlow.value
        val thinkingLevel = geminiThinkingLevelFlow.value
        val systemInstruction = uiState.value.investmentContextPayload.systemInstruction

        isInvestmentGeminiLoadingFlow.value = true
        investmentGeminiLoadingStatusFlow.value = "$modelId is searching live market context..."
        investmentGeminiErrorFlow.value = null

        viewModelScope.launch {
            try {
                when (
                    val result = GeminiAdvisorService.sendMessage(
                        apiKey = apiKey,
                        modelId = modelId,
                        thinkingLevel = thinkingLevel,
                        systemPrompt = systemInstruction,
                        history = historyToSend,
                        enableGoogleSearchGrounding = true,
                        onStatusUpdate = { status ->
                            investmentGeminiLoadingStatusFlow.value = status
                        }
                    )
                ) {
                    is GeminiAdvisorResult.Success -> {
                        investmentGeminiMessagesFlow.value = investmentGeminiMessagesFlow.value + GeminiChatMessage(
                            role = "model",
                            text = result.replyText,
                            modelUsed = result.modelUsed,
                            groundingSources = result.groundingSources
                        )
                    }

                    is GeminiAdvisorResult.Error -> {
                        investmentGeminiErrorFlow.value = result.userMessage
                    }
                }
            } finally {
                isInvestmentGeminiLoadingFlow.value = false
                investmentGeminiLoadingStatusFlow.value = null
            }
        }
    }

    fun setAppThemeStyle(style: String) {
        val validStyle = when (style) {
            "WARM_LIGHT", "WARM_DARK", "NOTHING" -> style
            else -> "WARM_LIGHT"
        }
        prefs.edit()
            .putString("pref_app_theme_style", validStyle)
            .putBoolean("pref_nothing_theme", validStyle == "NOTHING")
            .apply()
        appThemeStyleFlow.value = validStyle
        ExpenselessWidgetProvider.updateAllWidgets(getApplication<Application>().applicationContext)
    }

    fun toggleNothingTheme(enabled: Boolean) {
        setAppThemeStyle(if (enabled) "NOTHING" else "WARM_LIGHT")
    }

    fun togglePrivacyBlur() {
        val next = !privacyBlurEnabledFlow.value
        prefs.edit().putBoolean("pref_privacy_blur_enabled", next).apply()
        privacyBlurEnabledFlow.value = next
        ExpenselessWidgetProvider.updateAllWidgets(getApplication())
    }

    fun setPrivacyBlurAutoOnLaunch(enabled: Boolean) {
        prefs.edit().putBoolean("pref_privacy_blur_auto_on_launch", enabled).apply()
        privacyBlurAutoOnLaunchFlow.value = enabled
        if (enabled && !privacyBlurEnabledFlow.value) {
            prefs.edit().putBoolean("pref_privacy_blur_enabled", true).apply()
            privacyBlurEnabledFlow.value = true
        }
    }

    fun setCurrencySymbol(symbol: String) {
        val validSymbol = if (symbol in CurrencyFormatConfig.supportedCurrencies) symbol else "€"
        prefs.edit().putString("pref_currency_symbol", validSymbol).apply()
        CurrencyFormatConfig.currentSymbol = validSymbol
        currencySymbolFlow.value = validSymbol
        statusMessageFlow.value = "Currency updated to $validSymbol"
        notifyDataChanged()
    }

    fun dismissSetupChecklist() {
        prefs.edit().putBoolean("pref_setup_checklist_dismissed", true).apply()
        setupChecklistDismissedFlow.value = true
    }

    fun replayFeatureTour() {
        isTutorialReplayOnlyFlow.value = true
        onboardingCompletedFlow.value = false
    }

    fun completeFeatureTourOnly() {
        isTutorialReplayOnlyFlow.value = false
        onboardingCompletedFlow.value = true
    }

    fun reopenOnboarding() {
        isTutorialReplayOnlyFlow.value = false
        onboardingCompletedFlow.value = false
    }

    fun skipOnboardingWithDefaults() {
        prefs.edit().putBoolean("pref_onboarding_completed", true).apply()
        isTutorialReplayOnlyFlow.value = false
        onboardingCompletedFlow.value = true
        viewModelScope.launch {
            ensureEssentialDefaultsIfMissing()
            notifyDataChanged()
            statusMessageFlow.value = "Default setup applied • Ready to track expenses"
        }
    }

    fun completeOnboarding(
        currencySymbol: String,
        startDay: Int,
        monthlyBudget: Double,
        starterTemplateId: String = "neutral",
        primaryCheckingName: String = "Main Checking",
        primaryCheckingBalance: Double = 0.0,
        optionalSavingsName: String = "",
        optionalSavingsBalance: Double = 0.0,
        cardDrafts: List<OnboardingCardDraft> = emptyList(),
        firstIncomeTitle: String = "",
        firstIncomeAmount: Double = 0.0,
        firstIncomeDay: Int = startDay,
        loadSampleData: Boolean = false,
        themeStyle: String = "WARM_LIGHT"
    ) {
        val validCurrency = if (currencySymbol in CurrencyFormatConfig.supportedCurrencies) currencySymbol else "€"
        val validThemeStyle = when (themeStyle) {
            "WARM_LIGHT", "WARM_DARK", "NOTHING" -> themeStyle
            else -> "WARM_LIGHT"
        }
        prefs.edit()
            .putString("pref_currency_symbol", validCurrency)
            .putString("pref_app_theme_style", validThemeStyle)
            .putBoolean("pref_nothing_theme", validThemeStyle == "NOTHING")
            .putBoolean("pref_onboarding_completed", true)
            .putBoolean("pref_setup_cycle_reviewed", true)
            .putBoolean("pref_setup_cards_reviewed", true)
            .apply()

        CurrencyFormatConfig.currentSymbol = validCurrency
        currencySymbolFlow.value = validCurrency
        appThemeStyleFlow.value = validThemeStyle
        isTutorialReplayOnlyFlow.value = false
        onboardingCompletedFlow.value = true
        setupCycleReviewedFlow.value = true
        setupCardsReviewedFlow.value = true

        viewModelScope.launch {
            ensureEssentialDefaultsIfMissing()
            val cleanCheckingName = primaryCheckingName.trim().ifBlank {
                if (starterTemplateId == "french_pack") "SG Checking" else "Main Checking"
            }
            val cleanCheckingBalance = primaryCheckingBalance.coerceAtLeast(0.0)
            val cleanSavingsName = optionalSavingsName.trim()
            val cleanSavingsBalance = optionalSavingsBalance.coerceAtLeast(0.0)

            dao.upsertCycleSetting(
                CycleSettingEntity(
                    id = 1,
                    startDay = startDay.coerceIn(1, 28),
                    monthlyBudget = monthlyBudget.coerceAtLeast(100.0)
                )
            )

            val existingTransactionsCount = dao.getTransactionCount()
            val existingCards = dao.getAllCardsOnce()
            val existingCardNamesLower = existingCards.map { it.name.lowercase(Locale.ROOT) }.toSet()

            if (loadSampleData) {
                if (existingTransactionsCount == 0) {
                    dao.deleteAllAccounts()
                    dao.deleteAllCards()
                    dao.insertAccounts(SeedData.sampleAccounts())
                    dao.insertCards(SeedData.demoCards())
                } else {
                    dao.insertAccounts(SeedData.sampleAccounts())
                    dao.insertCards(SeedData.demoCards())
                }
                dao.insertCategories(SeedData.defaultCategories)
                dao.insertInstallmentPlans(SeedData.defaultInstallmentPlans())
                dao.insertInstallmentSlices(SeedData.defaultInstallmentSlices())
                dao.insertSubscriptions(SeedData.defaultSubscriptions())
                dao.insertLoans(SeedData.defaultLoans())
                dao.insertTransactions(SeedData.sampleTransactions())
                dao.insertIncomeSources(SeedData.sampleIncomeSources())
                dao.insertAccountTransfers(SeedData.sampleAccountTransfers())
                syncIncomeEntriesHorizon()

                val demoCardNamesLower = SeedData.demoCards().map { it.name.lowercase(Locale.ROOT) }.toSet()
                val customCards = cardDrafts
                    .filter { draft ->
                        val lower = draft.name.trim().lowercase(Locale.ROOT)
                        lower.isNotEmpty() && lower !in demoCardNamesLower && lower !in existingCardNamesLower
                    }
                    .distinctBy { it.name.trim().lowercase(Locale.ROOT) }
                    .map { draft ->
                        CardEntity(
                            id = "card_" + UUID.randomUUID().toString().take(8),
                            name = draft.name.trim(),
                            colorHex = draft.colorHex,
                            type = draft.type,
                            billingCutoffDay = draft.billingCutoffDay.coerceIn(1, 31),
                            settlementMode = draft.settlementMode,
                            debitDayOfMonth = draft.debitDayOfMonth.coerceIn(1, 28),
                            linkedAccountId = "acc_main_checking"
                        )
                    }
                if (customCards.isNotEmpty()) {
                    dao.insertCards(customCards)
                }
            } else if (existingTransactionsCount == 0) {
                val existingAccounts = dao.getAllAccountsOnce()
                val isUntouchedStarter = existingAccounts.isEmpty() ||
                    (existingAccounts.size == 1 && existingAccounts.first().id == "acc_main_checking" && existingAccounts.first().balance == 0.0)

                val primaryCheckingId: String
                val primaryVoucherId: String?
                var presetCardsFallback: List<CardEntity> = SeedData.defaultCards

                if (starterTemplateId == "french_pack" && isUntouchedStarter) {
                    val preset = SeedData.frenchEcosystemPreset()
                    val presetAccounts = preset.accounts.map { acc ->
                        when (acc.type) {
                            "CHECKING" -> acc.copy(name = cleanCheckingName, balance = cleanCheckingBalance)
                            "SAVINGS" -> if (cleanSavingsName.isNotEmpty() || cleanSavingsBalance > 0.0) {
                                acc.copy(
                                    name = cleanSavingsName.ifBlank { acc.name },
                                    balance = cleanSavingsBalance
                                )
                            } else {
                                acc
                            }
                            else -> acc
                        }
                    }
                    dao.deleteAllAccounts()
                    dao.insertAccounts(presetAccounts)
                    primaryCheckingId = AccountResolutionHelper.resolveDefaultCheckingAccountId(presetAccounts) ?: "acc_sg"
                    primaryVoucherId = AccountResolutionHelper.resolveDefaultVoucherAccountId(presetAccounts)
                    presetCardsFallback = preset.cards
                } else {
                    if (isUntouchedStarter) {
                        val starterChecking = AccountEntity(
                            id = "acc_main_checking",
                            name = cleanCheckingName,
                            type = "CHECKING",
                            colorHex = "#1E293B",
                            balance = cleanCheckingBalance,
                            minimumBuffer = 0.0,
                            lastReconciledEpochMs = System.currentTimeMillis()
                        )
                        val accountsToInsert = buildList {
                            add(starterChecking)
                            if (cleanSavingsName.isNotEmpty() || cleanSavingsBalance > 0.0) {
                                add(
                                    AccountEntity(
                                        id = "acc_savings_" + UUID.randomUUID().toString().take(6),
                                        name = cleanSavingsName.ifBlank { "Savings" },
                                        type = "SAVINGS",
                                        colorHex = "#10B981",
                                        balance = cleanSavingsBalance,
                                        minimumBuffer = 0.0,
                                        lastReconciledEpochMs = System.currentTimeMillis()
                                    )
                                )
                            }
                        }
                        dao.deleteAllAccounts()
                        dao.insertAccounts(accountsToInsert)
                        primaryCheckingId = starterChecking.id
                        primaryVoucherId = null
                    } else {
                        primaryCheckingId = AccountResolutionHelper.resolveDefaultCheckingAccountId(existingAccounts) ?: "acc_main_checking"
                        primaryVoucherId = AccountResolutionHelper.resolveDefaultVoucherAccountId(existingAccounts)
                    }
                }

                val resolvedCards = if (cardDrafts.isEmpty()) {
                    presetCardsFallback.map { card ->
                        if (card.settlementMode == "RINGFENCED") {
                            card.copy(linkedAccountId = primaryVoucherId ?: primaryCheckingId)
                        } else if (card.linkedAccountId != null) {
                            card.copy(linkedAccountId = primaryCheckingId)
                        } else {
                            card
                        }
                    }
                } else {
                    cardDrafts
                        .filter { it.name.trim().isNotEmpty() }
                        .distinctBy { it.name.trim().lowercase(Locale.ROOT) }
                        .map { draft ->
                            val draftName = draft.name.trim()
                            val matchedPreset = presetCardsFallback.firstOrNull {
                                it.name.equals(draftName, ignoreCase = true)
                            }
                            if (matchedPreset != null) {
                                matchedPreset.copy(
                                    linkedAccountId = if (matchedPreset.settlementMode == "RINGFENCED") {
                                        primaryVoucherId ?: primaryCheckingId
                                    } else if (matchedPreset.linkedAccountId != null) {
                                        primaryCheckingId
                                    } else {
                                        null
                                    }
                                )
                            } else {
                                val resolvedLinked = if (draft.settlementMode == "RINGFENCED") {
                                    primaryVoucherId ?: primaryCheckingId
                                } else {
                                    primaryCheckingId
                                }
                                CardEntity(
                                    id = "card_" + draftName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "custom" } + "_" + UUID.randomUUID().toString().take(4),
                                    name = draftName,
                                    colorHex = draft.colorHex,
                                    type = draft.type,
                                    billingCutoffDay = draft.billingCutoffDay.coerceIn(1, 31),
                                    settlementMode = draft.settlementMode,
                                    debitDayOfMonth = draft.debitDayOfMonth.coerceIn(1, 28),
                                    linkedAccountId = resolvedLinked
                                )
                            }
                        }
                }

                dao.deleteAllCards()
                dao.insertCards(resolvedCards.ifEmpty { SeedData.defaultCards })

                if (firstIncomeTitle.trim().isNotEmpty() && firstIncomeAmount > 0.0) {
                    dao.insertIncomeSource(
                        IncomeSourceEntity(
                            id = "inc_" + UUID.randomUUID().toString().take(8),
                            title = firstIncomeTitle.trim(),
                            monthlyAmount = firstIncomeAmount,
                            payDayOfMonth = firstIncomeDay.coerceIn(1, 28),
                            isActive = true,
                            targetAccountId = primaryCheckingId,
                            targetCardId = null,
                            incomeKind = "FIXED"
                        )
                    )
                    syncIncomeEntriesHorizon()
                }
            }

            notifyDataChanged()
            statusMessageFlow.value = if (loadSampleData) {
                "Setup complete • Generic demo data loaded"
            } else {
                "Welcome to Expenseless • Your setup is ready"
            }
        }
    }

    private fun setSearchQueryInternal(query: String) {
        activitySearchQuery = query
        searchQueryFlow.value = query
    }

    fun drillDownToCategory(categoryId: String?) {
        selectedCategoryFilterFlow.value = categoryId
        selectedCardFilterFlow.value = null
        selectedTripFilterFlow.value = null
        setSearchQueryInternal("")
    }

    fun drillDownToTripTag(tag: String?) {
        selectedTripFilterFlow.value = TripClusterCalculator.normalizeTripTag(tag)
        selectedCardFilterFlow.value = null
        selectedCategoryFilterFlow.value = null
        setSearchQueryInternal("")
    }

    fun clearTripFilter() {
        selectedTripFilterFlow.value = null
    }

    fun previousCycle() {
        cycleOffsetFlow.value -= 1
    }

    fun nextCycle() {
        cycleOffsetFlow.value += 1
    }

    fun resetToCurrentCycle() {
        cycleOffsetFlow.value = 0
    }

    fun updateSearchQuery(query: String) {
        setSearchQueryInternal(query)
    }

    fun toggleCardFilter(cardId: String?) {
        selectedCardFilterFlow.value = if (selectedCardFilterFlow.value == cardId) null else cardId
    }

    fun toggleCategoryFilter(categoryId: String?) {
        selectedCategoryFilterFlow.value = if (selectedCategoryFilterFlow.value == categoryId) null else categoryId
    }

    fun dismissStatusBanner() {
        statusMessageFlow.value = null
    }

    fun updateCycleSettings(startDay: Int, monthlyBudget: Double) {
        prefs.edit().putBoolean("pref_setup_cycle_reviewed", true).apply()
        setupCycleReviewedFlow.value = true
        viewModelScope.launch {
            dao.upsertCycleSetting(
                CycleSettingEntity(
                    id = 1,
                    startDay = startDay.coerceIn(1, 28),
                    monthlyBudget = monthlyBudget.coerceAtLeast(100.0)
                )
            )
            statusMessageFlow.value = "Pay cycle updated to day ${startDay.coerceIn(1, 28)}"
            notifyDataChanged()
        }
    }

    fun addCard(
        name: String,
        settlementMode: String? = null,
        billingCutoffDay: Int = 25,
        debitDayOfMonth: Int = 2,
        linkedAccountId: String? = null,
        createMatchingAccount: Boolean = false
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val lower = cleanName.lowercase(Locale.ROOT)
        val resolvedMode = settlementMode ?: when {
            lower.contains("amex") || lower.contains("american express") -> "DEFERRED_MONTHLY"
            lower.contains("edenred") || lower.contains("swile") || lower.contains("ticket") -> "RINGFENCED"
            else -> "IMMEDIATE"
        }
        val cardType = when (resolvedMode) {
            "DEFERRED_MONTHLY" -> "CREDIT"
            "RINGFENCED" -> "MEAL_VOUCHER"
            else -> "DEBIT"
        }
        val explicitLinkedAccountId = if (settlementMode != null) {
            linkedAccountId?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        prefs.edit().putBoolean("pref_setup_cards_reviewed", true).apply()
        setupCardsReviewedFlow.value = true
        viewModelScope.launch {
            val allAccounts = dao.getAllAccountsOnce()
            var finalLinkedAccountId = explicitLinkedAccountId ?: when {
                resolvedMode == "RINGFENCED" -> AccountResolutionHelper.resolveDefaultVoucherAccountId(allAccounts)
                lower.contains("revolut") -> null
                else -> AccountResolutionHelper.resolveDefaultCheckingAccountId(allAccounts)
            }
            if (createMatchingAccount) {
                val createdAccId = "acc_" + UUID.randomUUID().toString().take(8)
                val createdAccType = if (resolvedMode == "RINGFENCED") "VOUCHER" else "CHECKING"
                dao.insertAccount(
                    AccountEntity(
                        id = createdAccId,
                        name = cleanName,
                        type = createdAccType,
                        colorHex = if (createdAccType == "VOUCHER") "#FF5A5F" else "#1E293B",
                        balance = 0.0,
                        minimumBuffer = 0.0
                    )
                )
                finalLinkedAccountId = createdAccId
            }
            val id = "card_" + UUID.randomUUID().toString().take(8)
            dao.insertCard(
                CardEntity(
                    id = id,
                    name = cleanName,
                    colorHex = "#FFFFFF",
                    type = cardType,
                    billingCutoffDay = billingCutoffDay.coerceIn(1, 31),
                    settlementMode = resolvedMode,
                    debitDayOfMonth = debitDayOfMonth.coerceIn(1, 28),
                    linkedAccountId = finalLinkedAccountId
                )
            )
            statusMessageFlow.value = if (createMatchingAccount) {
                "Added $cleanName card & matching account"
            } else {
                "Added card: $cleanName"
            }
            notifyDataChanged()
        }
    }

    fun updateCardConfig(card: CardEntity) {
        viewModelScope.launch {
            val previous = dao.getCardByIdOnce(card.id)
            dao.updateCard(card)
            val linkChanged = previous != null && previous.linkedAccountId != card.linkedAccountId
            statusMessageFlow.value = if (linkChanged) {
                "Updated ${card.name} going forward · Reconcile affected account balances if needed"
            } else {
                "Updated card settings: ${card.name}"
            }
            notifyDataChanged()
        }
    }

    fun deleteCard(card: CardEntity) {
        viewModelScope.launch {
            dao.deleteCard(card)
            if (selectedCardFilterFlow.value == card.id) {
                selectedCardFilterFlow.value = null
            }
            statusMessageFlow.value = "Removed card: ${card.name}"
        }
    }

    fun addCategory(name: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val id = "cat_" + UUID.randomUUID().toString().take(8)
            dao.insertCategory(
                CategoryEntity(
                    id = id,
                    name = cleanName,
                    iconName = "Category",
                    colorHex = "#FFFFFF"
                )
            )
            statusMessageFlow.value = "Added category: $cleanName"
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            dao.deleteCategory(category)
            if (selectedCategoryFilterFlow.value == category.id) {
                selectedCategoryFilterFlow.value = null
            }
            statusMessageFlow.value = "Removed category: ${category.name}"
        }
    }

    fun addTransaction(
        date: LocalDate,
        place: String,
        comments: String,
        amount: Double,
        cardId: String?,
        categoryId: String?,
        tripTag: String? = null,
        propertyId: String? = null
    ) {
        viewModelScope.launch {
            val cleanPlace = place.trim().ifEmpty { "Expense" }
            val safeCardId = cardId?.takeIf { it.isNotBlank() }
            val safeCategoryId = categoryId?.takeIf { it.isNotBlank() }
            val safePropertyId = propertyId?.takeIf { it.isNotBlank() }
            val normalizedTripTag = TripClusterCalculator.normalizeTripTag(tripTag)
            val categories = dao.getAllCategoriesOnce()
            val selectedCategory = categories.firstOrNull { it.id == safeCategoryId }
            val isNdf = amount < 0.0 || selectedCategory?.name.equals("NDF", ignoreCase = true)
            val ndfStatus = when {
                !isNdf -> "NONE"
                amount < 0.0 -> "REFUND"
                else -> "OPEN"
            }

            val tx = TransactionEntity(
                dateEpochDay = date.toEpochDay(),
                place = cleanPlace,
                comments = comments.trim(),
                amount = amount,
                cardId = safeCardId,
                categoryId = safeCategoryId,
                isNdf = isNdf,
                tripTag = normalizedTripTag,
                ndfStatus = ndfStatus,
                propertyId = safePropertyId
            )
            dao.insertTransaction(tx)
            AccountBalanceCoordinator.applyTransactionBalanceDelta(dao, tx, multiplier = 1.0)
            statusMessageFlow.value = "Added $cleanPlace (${CurrencyFormatConfig.format(amount)})"
            notifyDataChanged()
        }
    }

    fun addInstallmentTransaction(
        date: LocalDate,
        place: String,
        comments: String,
        enteredAmount: Double,
        isAmountTotal: Boolean,
        installmentCount: Int,
        autoScheduleFuture: Boolean,
        cardId: String?,
        categoryId: String?,
        tripTag: String? = null
    ) {
        viewModelScope.launch {
            val safeCardId = cardId?.takeIf { it.isNotBlank() }
            val safeCategoryId = categoryId?.takeIf { it.isNotBlank() }
            val creation = InstallmentPlanManager.createPlanAndTransactions(
                title = place,
                comments = comments,
                enteredAmount = enteredAmount,
                isEnteredAmountTotal = isAmountTotal,
                installmentCount = installmentCount,
                startDate = date,
                cardId = safeCardId,
                categoryId = safeCategoryId,
                autoScheduleFuture = autoScheduleFuture,
                referenceDate = LocalDate.now(),
                tripTag = tripTag
            )
            dao.insertInstallmentPlan(creation.plan)
            dao.insertTransactions(creation.transactions)
            if (creation.slices.isNotEmpty()) {
                dao.insertInstallmentSlices(creation.slices)
            }
            creation.transactions.forEach { tx ->
                AccountBalanceCoordinator.applyTransactionBalanceDelta(dao, tx, multiplier = 1.0)
            }
            statusMessageFlow.value =
                "Created ${creation.plan.totalInstallments}x plan: ${creation.plan.title} (${CurrencyFormatConfig.format(creation.plan.totalAmount)})"
            notifyDataChanged()
        }
    }

    private suspend fun executeInstallmentMutation(mutation: InstallmentMutationPlan) {
        mutation.balanceDeltaReversedTxs.forEach { tx ->
            AccountBalanceCoordinator.applyTransactionBalanceDelta(dao, tx, multiplier = -1.0)
        }
        mutation.transactionsToDelete.forEach { tx ->
            dao.deleteTransaction(tx)
        }
        mutation.slicesToDelete.forEach { slice ->
            dao.deleteInstallmentSlice(slice)
        }
        dao.insertInstallmentPlan(mutation.updatedPlan)
        if (mutation.transactionsToUpsert.isNotEmpty()) {
            dao.insertTransactions(mutation.transactionsToUpsert)
        }
        if (mutation.slicesToUpsert.isNotEmpty()) {
            dao.insertInstallmentSlices(mutation.slicesToUpsert)
        }
        mutation.balanceDeltaAppliedTxs.forEach { tx ->
            AccountBalanceCoordinator.applyTransactionBalanceDelta(dao, tx, multiplier = 1.0)
        }
    }

    fun payInstallmentSliceNow(
        planId: String,
        sliceId: String,
        paidDate: LocalDate = LocalDate.now()
    ) {
        viewModelScope.launch {
            val plan = dao.getInstallmentPlanByIdOnce(planId) ?: return@launch
            val existingSlices = dao.getSlicesByPlanIdOnce(planId).ifEmpty {
                val synthesized = InstallmentPlanManager.synthesizeSlicesForPlan(
                    plan = plan,
                    planTransactions = dao.getTransactionsByPlanIdOnce(planId)
                )
                dao.insertInstallmentSlices(synthesized)
                synthesized
            }
            val targetSlice = existingSlices.firstOrNull { it.id == sliceId } ?: return@launch
            val existingTx = targetSlice.transactionId?.let { dao.getTransactionByIdOnce(it) }
                ?: dao.getTransactionsByPlanIdOnce(planId).firstOrNull {
                    it.installmentIndex == targetSlice.installmentIndex
                }
            val mutation = InstallmentPlanManager.planPaySliceNow(
                plan = plan,
                allPlanSlices = existingSlices,
                targetSlice = targetSlice,
                existingTx = existingTx,
                paidDate = paidDate
            )
            executeInstallmentMutation(mutation)
            statusMessageFlow.value =
                "Paid slice ${targetSlice.installmentIndex}/${mutation.updatedPlan.totalInstallments}: ${plan.title} (${CurrencyFormatConfig.format(targetSlice.amount)})"
            notifyDataChanged()
        }
    }

    fun updateInstallmentSlice(
        planId: String,
        sliceId: String,
        dueDate: LocalDate,
        paidDate: LocalDate?,
        status: String,
        amount: Double
    ) {
        viewModelScope.launch {
            val plan = dao.getInstallmentPlanByIdOnce(planId) ?: return@launch
            val existingSlices = dao.getSlicesByPlanIdOnce(planId).ifEmpty {
                val synthesized = InstallmentPlanManager.synthesizeSlicesForPlan(
                    plan = plan,
                    planTransactions = dao.getTransactionsByPlanIdOnce(planId)
                )
                dao.insertInstallmentSlices(synthesized)
                synthesized
            }
            val targetSlice = existingSlices.firstOrNull { it.id == sliceId } ?: return@launch
            val existingTx = targetSlice.transactionId?.let { dao.getTransactionByIdOnce(it) }
                ?: dao.getTransactionsByPlanIdOnce(planId).firstOrNull {
                    it.installmentIndex == targetSlice.installmentIndex
                }
            val mutation = InstallmentPlanManager.planUpdateSlice(
                plan = plan,
                allPlanSlices = existingSlices,
                targetSlice = targetSlice,
                existingTx = existingTx,
                newDueDate = dueDate,
                newPaidDate = paidDate,
                newStatus = status,
                newAmount = amount
            )
            executeInstallmentMutation(mutation)
            val label = if (status.equals("PAID", ignoreCase = true)) "Paid" else "Not Paid"
            statusMessageFlow.value =
                "Updated slice ${targetSlice.installmentIndex}/${mutation.updatedPlan.totalInstallments} ($label)"
            notifyDataChanged()
        }
    }

    fun updateInstallmentPlan(
        planId: String,
        title: String,
        comments: String,
        enteredAmount: Double,
        isAmountTotal: Boolean,
        installmentCount: Int,
        startDate: LocalDate,
        autoScheduleFuture: Boolean,
        cardId: String?,
        categoryId: String?,
        tripTag: String?
    ) {
        viewModelScope.launch {
            val plan = dao.getInstallmentPlanByIdOnce(planId) ?: return@launch
            val existingTxs = dao.getTransactionsByPlanIdOnce(planId)
            val existingSlices = dao.getSlicesByPlanIdOnce(planId).ifEmpty {
                InstallmentPlanManager.synthesizeSlicesForPlan(plan, existingTxs)
            }
            val mutation = InstallmentPlanManager.planEditPlan(
                plan = plan,
                existingSlices = existingSlices,
                existingTransactions = existingTxs,
                newTitle = title,
                newComments = comments,
                newEnteredAmount = enteredAmount,
                isEnteredAmountTotal = isAmountTotal,
                newInstallmentCount = installmentCount,
                newStartDate = startDate,
                newCardId = cardId?.takeIf { it.isNotBlank() },
                newCategoryId = categoryId?.takeIf { it.isNotBlank() },
                newTripTag = tripTag,
                newAutoScheduleFuture = autoScheduleFuture,
                referenceDate = LocalDate.now()
            )
            executeInstallmentMutation(mutation)
            statusMessageFlow.value =
                "Updated plan: ${mutation.updatedPlan.title} (${CurrencyFormatConfig.format(mutation.updatedPlan.totalAmount)})"
            notifyDataChanged()
        }
    }

    fun updateExistingTransaction(
        original: TransactionEntity,
        date: LocalDate,
        place: String,
        comments: String,
        amount: Double,
        cardId: String?,
        categoryId: String?,
        transactionStatus: String,
        tripTag: String? = original.tripTag,
        propertyId: String? = original.propertyId
    ) {
        viewModelScope.launch {
            val cleanPlace = place.trim().ifEmpty { "Expense" }
            val normalizedTripTag = TripClusterCalculator.normalizeTripTag(tripTag)
            val safePropertyId = propertyId?.takeIf { it.isNotBlank() }
            val categories = dao.getAllCategoriesOnce()
            val selectedCategory = categories.firstOrNull { it.id == categoryId }
            val isNdf = amount < 0.0 || selectedCategory?.name.equals("NDF", ignoreCase = true)
            val updatedNdfStatus = when {
                !isNdf -> "NONE"
                amount < 0.0 -> if (original.ndfStatus == "SETTLED") "SETTLED" else "REFUND"
                original.ndfStatus == "NONE" || original.ndfStatus == "REFUND" -> "OPEN"
                else -> original.ndfStatus
            }

            val updated = original.copy(
                dateEpochDay = date.toEpochDay(),
                place = cleanPlace,
                comments = comments.trim(),
                amount = amount,
                cardId = cardId,
                categoryId = categoryId,
                isNdf = isNdf,
                tripTag = normalizedTripTag,
                ndfStatus = updatedNdfStatus,
                transactionStatus = transactionStatus,
                propertyId = safePropertyId
            )
            dao.updateTransaction(updated)
            AccountBalanceCoordinator.applyTransactionBalanceDelta(dao, original, multiplier = -1.0)
            AccountBalanceCoordinator.applyTransactionBalanceDelta(dao, updated, multiplier = 1.0)

            original.installmentPlanId?.let { planId ->
                val slice = dao.getSliceByTransactionIdOnce(original.id)
                    ?: dao.getSlicesByPlanIdOnce(planId).firstOrNull {
                        it.installmentIndex == original.installmentIndex
                    }
                if (slice != null) {
                    val isPaidNow = transactionStatus != "SCHEDULED"
                    dao.updateInstallmentSlice(
                        slice.copy(
                            status = if (isPaidNow) "PAID" else "UNPAID",
                            paidDateEpochDay = if (isPaidNow) date.toEpochDay() else null,
                            dueDateEpochDay = if (!isPaidNow) date.toEpochDay() else slice.dueDateEpochDay,
                            amount = kotlin.math.abs(amount),
                            transactionId = updated.id
                        )
                    )
                }
                syncInstallmentPlanCompletionStatus(planId)
            }
            original.loanId?.let { syncLoanCompletionStatus(it) }

            statusMessageFlow.value =
                "Updated $cleanPlace (${CurrencyFormatConfig.format(amount)})"
            notifyDataChanged()
        }
    }

    private suspend fun syncInstallmentPlanCompletionStatus(planId: String) {
        val plan = dao.getInstallmentPlanByIdOnce(planId) ?: return
        val slices = dao.getSlicesByPlanIdOnce(planId)
        if (slices.isNotEmpty()) {
            val paidCount = slices.count { it.status == "PAID" }
            val totalAmt = kotlin.math.round(slices.sumOf { it.amount } * 100.0) / 100.0
            val perSlice = kotlin.math.round((totalAmt / slices.size.coerceAtLeast(1)) * 100.0) / 100.0
            dao.updateInstallmentPlan(
                plan.copy(
                    totalAmount = totalAmt,
                    installmentAmount = perSlice,
                    totalInstallments = slices.size,
                    paidInstallments = paidCount,
                    status = if (paidCount >= slices.size) "COMPLETED" else "ACTIVE"
                )
            )
            return
        }
        val linked = dao.getTransactionsByPlanIdOnce(planId)
        val confirmedCount = linked.count { it.transactionStatus != "SCHEDULED" }
        dao.updateInstallmentPlan(
            plan.copy(
                paidInstallments = confirmedCount,
                status = if (confirmedCount >= plan.totalInstallments) "COMPLETED" else "ACTIVE"
            )
        )
    }

    private suspend fun syncLoanCompletionStatus(loanId: String) {
        val loan = dao.getLoanByIdOnce(loanId) ?: return
        val linked = dao.getTransactionsByLoanIdOnce(loanId)
        val confirmedCount = linked.count { it.transactionStatus != "SCHEDULED" }
        val newStatus = if (linked.isNotEmpty() && confirmedCount >= linked.size) "COMPLETED" else "ACTIVE"
        if (loan.status != newStatus) {
            dao.updateLoan(loan.copy(status = newStatus))
        }
    }

    private suspend fun syncActiveSubscriptionsHorizon() {
        val today = LocalDate.now()
        val subs = dao.getAllSubscriptionsOnce()
        subs.filter { it.status == "ACTIVE" }.forEach { sub ->
            val endDate = sub.endDateEpochDay?.let { LocalDate.ofEpochDay(it) }
            if (endDate != null && endDate.isBefore(today)) {
                dao.updateSubscription(sub.copy(status = "STOPPED"))
            } else {
                val existing = dao.getTransactionsBySubscriptionIdOnce(sub.id)
                val missing = SubscriptionAndLoanManager.generateSubscriptionTransactions(
                    subscription = sub,
                    today = today,
                    existingTransactions = existing
                )
                if (missing.isNotEmpty()) {
                    dao.insertTransactions(missing)
                }
            }
        }
    }

    fun confirmScheduledInstallment(transaction: TransactionEntity) {
        viewModelScope.launch {
            val planId = transaction.installmentPlanId
            if (planId != null) {
                val plan = dao.getInstallmentPlanByIdOnce(planId)
                if (plan != null) {
                    val existingTxs = dao.getTransactionsByPlanIdOnce(planId)
                    val allSlices = dao.getSlicesByPlanIdOnce(planId).ifEmpty {
                        val synthesized = InstallmentPlanManager.synthesizeSlicesForPlan(plan, existingTxs)
                        dao.insertInstallmentSlices(synthesized)
                        synthesized
                    }
                    val targetSlice = allSlices.firstOrNull { it.transactionId == transaction.id }
                        ?: transaction.installmentIndex?.let { idx -> allSlices.firstOrNull { it.installmentIndex == idx } }
                        ?: allSlices.firstOrNull { it.status != "PAID" }
                    if (targetSlice != null) {
                        val existingTx = targetSlice.transactionId?.let { dao.getTransactionByIdOnce(it) }
                            ?: existingTxs.firstOrNull { it.id == transaction.id }
                        val mutation = InstallmentPlanManager.planPaySliceNow(
                            plan = plan,
                            allPlanSlices = allSlices,
                            targetSlice = targetSlice,
                            existingTx = existingTx,
                            paidDate = LocalDate.now()
                        )
                        executeInstallmentMutation(mutation)
                        statusMessageFlow.value =
                            "Confirmed ${transaction.place} (${CurrencyFormatConfig.format(targetSlice.amount)})"
                        notifyDataChanged()
                        return@launch
                    }
                }
            }

            val wasScheduled = transaction.transactionStatus == "SCHEDULED"
            val confirmedTx = transaction.copy(transactionStatus = "CONFIRMED")
            dao.updateTransaction(confirmedTx)
            if (wasScheduled) {
                AccountBalanceCoordinator.applyTransactionBalanceDelta(
                    dao = dao,
                    transaction = confirmedTx,
                    multiplier = 1.0
                )
            }
            transaction.loanId?.let { syncLoanCompletionStatus(it) }
            statusMessageFlow.value =
                "Confirmed ${transaction.place} (${CurrencyFormatConfig.format(transaction.amount)})"
            notifyDataChanged()
        }
    }

    fun addSubscription(
        title: String,
        amount: Double,
        billingDayOfMonth: Int,
        startDate: LocalDate,
        endDate: LocalDate?,
        cardId: String,
        categoryId: String,
        billingPeriod: String = "MONTHLY",
        renewalReminderDays: Int = 7
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || amount <= 0.0) return
        val resolvedPeriod = if (billingPeriod == "YEARLY") "YEARLY" else "MONTHLY"
        viewModelScope.launch {
            ensureEssentialDefaultsIfMissing()
            val resolvedCardId = cardId.trim().ifEmpty { dao.getAllCardsOnce().first().id }
            val resolvedCategoryId = categoryId.trim().ifEmpty { dao.getAllCategoriesOnce().first().id }
            val today = LocalDate.now()
            val sub = SubscriptionEntity(
                id = "sub_" + UUID.randomUUID().toString().take(8),
                title = cleanTitle,
                amount = amount,
                billingDayOfMonth = billingDayOfMonth.coerceIn(1, 31),
                startDateEpochDay = startDate.toEpochDay(),
                endDateEpochDay = endDate?.toEpochDay(),
                cardId = resolvedCardId,
                categoryId = resolvedCategoryId,
                status = if (endDate != null && endDate.isBefore(today)) "STOPPED" else "ACTIVE",
                billingPeriod = resolvedPeriod,
                renewalReminderDays = renewalReminderDays.coerceIn(1, 60)
            )
            dao.insertSubscription(sub)
            val generated = SubscriptionAndLoanManager.generateSubscriptionTransactions(
                subscription = sub,
                today = today
            )
            if (generated.isNotEmpty()) {
                dao.insertTransactions(generated)
                generated.forEach { tx ->
                    AccountBalanceCoordinator.applyTransactionBalanceDelta(dao, tx, multiplier = 1.0)
                }
            }
            val suffix = if (resolvedPeriod == "YEARLY") "yr" else "mo"
            statusMessageFlow.value =
                "Added subscription: $cleanTitle (${CurrencyFormatConfig.format(amount)}/$suffix · ${generated.size} scheduled)"
            notifyDataChanged()
        }
    }

    fun updateSubscriptionEndDate(subscription: SubscriptionEntity, endDate: LocalDate?) {
        viewModelScope.launch {
            val today = LocalDate.now()
            val newStatus = if (endDate != null && endDate.isBefore(today)) "STOPPED" else "ACTIVE"
            val updated = subscription.copy(
                endDateEpochDay = endDate?.toEpochDay(),
                status = newStatus
            )
            dao.updateSubscription(updated)

            if (endDate != null) {
                dao.deleteScheduledSubscriptionTransactionsAfter(updated.id, endDate.toEpochDay())
            }
            val remaining = dao.getTransactionsBySubscriptionIdOnce(updated.id)
            val regenerated = SubscriptionAndLoanManager.generateSubscriptionTransactions(
                subscription = updated,
                today = today,
                existingTransactions = remaining
            )
            if (regenerated.isNotEmpty()) {
                dao.insertTransactions(regenerated)
            }

            statusMessageFlow.value = if (endDate != null) {
                "Set end date for ${updated.title}: $endDate"
            } else {
                "Removed end date for ${updated.title} (auto-renew active)"
            }
            notifyDataChanged()
        }
    }

    fun deleteSubscription(subscription: SubscriptionEntity) {
        viewModelScope.launch {
            dao.deleteAllTransactionsBySubscriptionId(subscription.id)
            dao.deleteSubscription(subscription)
            statusMessageFlow.value = "Deleted subscription: ${subscription.title}"
            notifyDataChanged()
        }
    }

    fun dismissAnomaly(anomalyId: String) {
        val cleanId = anomalyId.trim()
        if (cleanId.isEmpty()) return
        val updated = (dismissedAnomalyIdsFlow.value + cleanId).toList().takeLast(100).toSet()
        dismissedAnomalyIdsFlow.value = updated
        prefs.edit().putString(PreferencesKeys.DISMISSED_ANOMALY_IDS_CSV, updated.joinToString(",")).apply()
    }

    fun runLocalLedgerTool(label: String): com.expenseless.app.domain.LedgerToolResult {
        val state = uiState.value
        val win = state.dashboardSummary.cycleWindow
        val txs = state.cycleTransactions.map { it.transaction }
        val len = (win.endEpochDay - win.startEpochDay + 1).coerceAtLeast(1L)
        val tool = when (label.lowercase(Locale.ROOT)) {
            "top merchants" -> com.expenseless.app.domain.LedgerTool.TopMerchants(win.startEpochDay, win.endEpochDay, 5)
            "compare category" -> com.expenseless.app.domain.LedgerTool.CompareCategory(
                "", win.startEpochDay, win.endEpochDay, win.startEpochDay - len, win.startEpochDay - 1
            )
            "largest spends" -> com.expenseless.app.domain.LedgerTool.LargestTransactions(win.startEpochDay, win.endEpochDay, 5)
            else -> com.expenseless.app.domain.LedgerTool.SpendingVelocity(
                win.startEpochDay, win.endEpochDay, state.dashboardSummary.monthlyBudget, LocalDate.now().toEpochDay()
            )
        }
        return com.expenseless.app.domain.LedgerQueryEngine.executeTool(
            tool = tool,
            transactions = txs,
            categories = state.categories,
            currencySymbol = state.currencySymbol
        )
    }

    fun buildCompanionSnapshot(): com.expenseless.app.domain.CompanionDashboardSnapshot {
        val state = uiState.value
        val summary = state.dashboardSummary
        val cats = summary.categoryBreakdowns.map {
            com.expenseless.app.domain.CompanionCategoryRow(
                name = it.categoryName,
                amount = it.amount,
                sharePercent = if (summary.netSpend > 0.0) (it.amount / summary.netSpend) * 100.0 else 0.0
            )
        }
        val txs = state.cycleTransactions.take(50).map { d ->
            com.expenseless.app.domain.CompanionTxRow(
                dateIso = d.transaction.localDate.toString(),
                place = d.transaction.place,
                categoryName = d.category?.name ?: "Other",
                cardName = d.card?.name ?: "Card",
                amount = d.transaction.amount
            )
        }
        return com.expenseless.app.domain.CompanionDashboardSnapshot(
            cycleLabel = summary.cycleWindow.label,
            currencySymbol = state.currencySymbol,
            spentInCycle = summary.netSpend,
            monthlyBudget = summary.monthlyBudget,
            safeDailyAllowance = summary.recommendedDailyAllowance,
            daysRemaining = summary.cycleWindow.daysRemaining,
            netWorth = state.netWorthSummary.netWorth,
            categories = cats,
            recentTransactions = txs
        )
    }

    fun toggleIncludeHomeEquityInNetWorth(include: Boolean) {
        includeHomeEquityNetWorthFlow.value = include
        prefs.edit().putBoolean(PreferencesKeys.INCLUDE_HOME_EQUITY_IN_NET_WORTH, include).apply()
    }

    fun saveDividend(entry: DividendEntryEntity) {
        viewModelScope.launch {
            dividendDao?.insertDividend(entry)
            statusMessageFlow.value = "Saved dividend: ${entry.symbol}"
            notifyDataChanged()
        }
    }

    fun deleteDividend(entry: DividendEntryEntity) {
        viewModelScope.launch {
            dividendDao?.deleteDividend(entry)
            statusMessageFlow.value = "Deleted dividend: ${entry.symbol}"
            notifyDataChanged()
        }
    }

    fun markDividendReceived(entry: DividendEntryEntity) {
        viewModelScope.launch {
            dividendDao?.updateDividend(entry.copy(status = "RECEIVED"))
            statusMessageFlow.value = "Marked ${entry.symbol} dividend as received"
            notifyDataChanged()
        }
    }

    fun addLoan(
        title: String,
        startDate: LocalDate,
        durationMonths: Int,
        paymentDayOfMonth: Int,
        monthlyInstallment: Double,
        cardId: String,
        categoryId: String,
        annualInterestRatePercent: Double = 0.0,
        remainingPrincipalOverride: Double? = null
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || monthlyInstallment <= 0.0 || durationMonths <= 0) return
        viewModelScope.launch {
            ensureEssentialDefaultsIfMissing()
            val resolvedCardId = cardId.trim().ifEmpty { dao.getAllCardsOnce().first().id }
            val resolvedCategoryId = categoryId.trim().ifEmpty { dao.getAllCategoriesOnce().first().id }
            val result = SubscriptionAndLoanManager.createLoanAndTransactions(
                title = cleanTitle,
                startDate = startDate,
                durationMonths = durationMonths,
                paymentDayOfMonth = paymentDayOfMonth,
                monthlyInstallment = monthlyInstallment,
                cardId = resolvedCardId,
                categoryId = resolvedCategoryId,
                today = LocalDate.now()
            )
            val loanWithApr = result.loan.copy(
                annualInterestRatePercent = annualInterestRatePercent.coerceAtLeast(0.0),
                remainingPrincipalOverride = remainingPrincipalOverride?.takeIf { it > 0.0 }
            )
            dao.insertLoan(loanWithApr)
            dao.insertTransactions(result.transactions)
            result.transactions.forEach { tx ->
                AccountBalanceCoordinator.applyTransactionBalanceDelta(dao, tx, multiplier = 1.0)
            }
            statusMessageFlow.value =
                "Added loan: ${loanWithApr.title} (${loanWithApr.durationMonths}x ${CurrencyFormatConfig.format(loanWithApr.monthlyInstallment)})"
            notifyDataChanged()
        }
    }

    fun deleteLoan(loan: LoanEntity) {
        viewModelScope.launch {
            dao.deleteTransactionsByLoanId(loan.id)
            dao.deleteLoan(loan)
            statusMessageFlow.value = "Deleted loan: ${loan.title}"
            notifyDataChanged()
        }
    }

    fun deleteInstallmentPlan(plan: InstallmentPlanEntity) {
        viewModelScope.launch {
            val existingSlices = dao.getSlicesByPlanIdOnce(plan.id)
            val existingTxs = dao.getTransactionsByPlanIdOnce(plan.id)
            val mutation = InstallmentPlanManager.planDeletePlan(
                plan = plan,
                existingSlices = existingSlices,
                existingTransactions = existingTxs
            )
            mutation.balanceDeltaReversedTxs.forEach { tx ->
                AccountBalanceCoordinator.applyTransactionBalanceDelta(dao, tx, multiplier = -1.0)
            }
            dao.deleteTransactionsByPlanId(plan.id)
            dao.deleteSlicesByPlanId(plan.id)
            dao.deleteInstallmentPlan(plan)
            statusMessageFlow.value = "Deleted installment plan: ${plan.title}"
            notifyDataChanged()
        }
    }

    fun reconcileNdfReceipts(receiptIds: List<String>, refundTransactionId: String?) {
        if (receiptIds.isEmpty()) return
        viewModelScope.launch {
            val count = ndfRepository.reconcileReceipts(receiptIds, refundTransactionId)
            statusMessageFlow.value = "Settled $count NDF receipt(s)"
        }
    }

    fun markNdfReceiptsStatus(receiptIds: List<String>, status: String) {
        if (receiptIds.isEmpty()) return
        viewModelScope.launch {
            val count = ndfRepository.markReceiptsStatus(receiptIds, status)
            statusMessageFlow.value = "Updated $count NDF item(s) -> $status"
        }
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            dao.deleteTransaction(transaction)
            AccountBalanceCoordinator.applyTransactionBalanceDelta(dao, transaction, multiplier = -1.0)
            transaction.installmentPlanId?.let { planId ->
                val plan = dao.getInstallmentPlanByIdOnce(planId)
                if (plan != null) {
                    val linkedSlice = dao.getSliceByTransactionIdOnce(transaction.id)
                        ?: transaction.installmentIndex?.let { idx ->
                            dao.getSlicesByPlanIdOnce(planId).firstOrNull { it.installmentIndex == idx }
                        }
                    if (linkedSlice != null) {
                        dao.updateInstallmentSlice(
                            linkedSlice.copy(
                                status = "UNPAID",
                                paidDateEpochDay = null,
                                transactionId = null
                            )
                        )
                    }
                    val remainingSlices = dao.getSlicesByPlanIdOnce(planId)
                    val remainingLinked = dao.getTransactionsByPlanIdOnce(planId)
                    if (remainingSlices.isEmpty() && remainingLinked.isEmpty()) {
                        dao.deleteInstallmentPlan(plan)
                    } else {
                        syncInstallmentPlanCompletionStatus(planId)
                    }
                }
            }
            transaction.loanId?.let { syncLoanCompletionStatus(it) }
            statusMessageFlow.value = "Deleted ${transaction.place}"
            notifyDataChanged()
        }
    }

    fun importCsvContent(csvContent: String, replaceExisting: Boolean = false) {
        viewModelScope.launch {
            val cards = dao.getAllCardsOnce()
            val categories = dao.getAllCategoriesOnce()
            val result = CsvTransferManager.parseCsv(
                csvContent = csvContent,
                existingCards = cards,
                existingCategories = categories
            )

            if (result.importedTransactions.isEmpty()) {
                statusMessageFlow.value = "No valid rows found in CSV (${result.skippedRows} skipped)"
                return@launch
            }

            if (replaceExisting) {
                dao.deleteAllInstallmentSlices()
                dao.deleteAllInstallmentPlans()
                dao.deleteAllSubscriptions()
                dao.deleteAllLoans()
                dao.deleteAllTransactions()
            }
            if (result.newCards.isNotEmpty()) {
                dao.insertCards(result.newCards)
            }
            if (result.newCategories.isNotEmpty()) {
                dao.insertCategories(result.newCategories)
            }
            dao.insertTransactions(result.importedTransactions)
            statusMessageFlow.value =
                "Imported ${result.importedTransactions.size} transactions"
            notifyDataChanged()
        }
    }

    fun clearAllTransactions() {
        viewModelScope.launch {
            dao.deleteAllInstallmentSlices()
            dao.deleteAllInstallmentPlans()
            dao.deleteAllSubscriptions()
            dao.deleteAllLoans()
            dao.deleteAllTransactions()
            dao.deleteAllAccountTransfers()
            dao.deleteAllIncomeEntries()
            val nowMs = System.currentTimeMillis()
            dao.getAllAccountsOnce().forEach { acc ->
                dao.reconcileAccountBalance(acc.id, 0.0, nowMs)
            }
            statusMessageFlow.value = "All transactions and entries cleared"
            notifyDataChanged()
        }
    }

    suspend fun exportFullBackupJson(): String {
        return syncRepository.exportFullBackupJson(appVersion = "5.4.2")
    }

    fun importFullBackupJson(jsonContent: String) {
        viewModelScope.launch {
            try {
                val snapshot = syncRepository.importFullBackupJson(jsonContent)
                val accountsCount = snapshot.accounts.ifEmpty { SeedData.defaultAccounts }.size
                syncIncomeEntriesHorizon()
                cycleOffsetFlow.value = 0
                selectedCardFilterFlow.value = null
                selectedCategoryFilterFlow.value = null
                selectedTripFilterFlow.value = null
                setSearchQueryInternal("")
                statusMessageFlow.value =
                    "Backup restored: ${snapshot.transactions.size} transactions, $accountsCount accounts"
                notifyDataChanged()
            } catch (e: Exception) {
                statusMessageFlow.value = "Backup restore failed: ${e.message ?: "Invalid JSON"}"
            }
        }
    }

    fun generateCurrentFinancialSnapshot(): FinancialSnapshotResult {
        val cached = latestSnapshotInputs
        val fallbackState = uiState.value
        return if (cached != null) {
            FinancialSnapshotGenerator.generate(
                dashboardSummary = cached.dashboardSummary,
                dailySummaryReport = cached.dailySummaryReport,
                forecastSummary = cached.forecastSummary,
                portfolioSummary = cached.portfolioSummary,
                netWorthSummary = cached.netWorthSummary,
                installmentHubSummary = cached.installmentHubSummary,
                subscriptionHubSummary = cached.subscriptionHubSummary,
                loanHubSummary = cached.loanHubSummary,
                ndfLedgerSummary = cached.ndfLedgerSummary,
                accounts = cached.accounts,
                cards = cached.cards,
                incomeSources = cached.incomeSources,
                incomeEntries = cached.incomeEntries,
                cycleTransactions = cached.cycleTransactions,
                allTransactions = cached.allTransactions,
                currencySymbol = cached.currencySymbol,
                today = cached.today,
                allocationSummary = cached.allocationSummary,
                savingsInterestSummaries = cached.savingsInterestSummaries,
                netWorthSnapshots = cached.netWorthSnapshots,
                frenchTaxRadarSummary = cached.frenchTaxRadarSummary,
                rentalHubSummary = cached.rentalHubSummary,
                cardRewardsSummary = cached.cardRewardsSummary
            )
        } else {
            FinancialSnapshotGenerator.generate(
                dashboardSummary = fallbackState.dashboardSummary,
                dailySummaryReport = fallbackState.dailySummaryReport,
                forecastSummary = fallbackState.cashFlowForecastSummary,
                portfolioSummary = fallbackState.portfolioSummary,
                netWorthSummary = fallbackState.netWorthSummary,
                installmentHubSummary = fallbackState.installmentHubSummary,
                subscriptionHubSummary = fallbackState.subscriptionHubSummary,
                loanHubSummary = fallbackState.loanHubSummary,
                ndfLedgerSummary = fallbackState.ndfLedgerSummary,
                accounts = fallbackState.accounts,
                cards = fallbackState.cards,
                incomeSources = fallbackState.incomeSources,
                incomeEntries = fallbackState.incomeEntries,
                cycleTransactions = fallbackState.cycleTransactions,
                allTransactions = fallbackState.cycleTransactions,
                currencySymbol = fallbackState.currencySymbol,
                today = LocalDate.now(),
                allocationSummary = fallbackState.portfolioAllocationSummary,
                savingsInterestSummaries = fallbackState.savingsInterestSummaries,
                netWorthSnapshots = fallbackState.netWorthSnapshots,
                frenchTaxRadarSummary = fallbackState.frenchTaxRadarSummary,
                rentalHubSummary = fallbackState.rentalHubSummary,
                cardRewardsSummary = fallbackState.cardRewardsSummary
            )
        }
    }

    fun buildGeminiGemPrompt(): String {
        val state = uiState.value
        return FinancialSnapshotGenerator.buildGeminiGemPrompt(
            currencySymbol = state.currencySymbol,
            accounts = state.accounts,
            cards = state.cards
        )
    }

    fun onDriveSafFileLinked(uri: Uri) {
        val updated = driveSyncManager.linkSafDocument(uri)
        driveSyncStateFlow.value = updated
        lastAutoSyncAttemptedHash = null
        syncFinancialSnapshotToDrive(isManual = true)
    }

    fun onGoogleAccountSelected(email: String) {
        if (email.isBlank()) return
        val updated = driveSyncManager.saveSelectedGoogleAccount(email)
        driveSyncStateFlow.value = updated
        statusMessageFlow.value = "Google account set: $email"
    }

    fun saveDriveOAuthClientId(clientId: String) {
        driveSyncStateFlow.value = driveSyncManager.saveOAuthClientId(clientId)
        statusMessageFlow.value = "Google OAuth Client ID saved"
    }

    fun prepareDriveOAuthSignInIntent(clientId: String): Intent? {
        val result = driveSyncManager.createOAuthSignInIntent(clientId)
        driveSyncStateFlow.value = driveSyncManager.loadState()
        return result.getOrElse { error ->
            val msg = error.message ?: "Unable to start Google Sign-In"
            driveSyncStateFlow.value = driveSyncStateFlow.value.copy(lastError = msg)
            statusMessageFlow.value = msg
            null
        }
    }

    fun handleDriveOAuthRedirect(uri: Uri) {
        viewModelScope.launch {
            driveSyncStateFlow.value = driveSyncStateFlow.value.copy(isSyncing = true, lastError = null)
            val authResult = driveSyncManager.completeOAuthRedirect(uri)
            if (authResult.isSuccess) {
                val connected = authResult.getOrThrow()
                driveSyncStateFlow.value = connected.copy(isSyncing = false)
                lastAutoSyncAttemptedHash = null
                statusMessageFlow.value = "Signed in as ${connected.accountEmail ?: "Google Account"}"
                syncFinancialSnapshotToDrive(isManual = true)
            } else {
                val err = authResult.exceptionOrNull()?.message ?: "Google Sign-In failed"
                driveSyncStateFlow.value = driveSyncManager.loadState().copy(isSyncing = false, lastError = err)
                statusMessageFlow.value = err
            }
        }
    }

    fun toggleDriveAutoSync(enabled: Boolean) {
        val updated = driveSyncManager.setAutoSyncEnabled(enabled)
        driveSyncStateFlow.value = updated
        lastAutoSyncAttemptedHash = null
        statusMessageFlow.value = if (enabled) {
            "Google Drive auto-sync enabled"
        } else {
            "Google Drive auto-sync paused"
        }
        if (enabled && updated.isConnected) {
            val currentHash = generateCurrentFinancialSnapshot().contentFingerprint
            if (currentHash != driveSyncManager.getLastSyncedContentHash()) {
                syncFinancialSnapshotToDrive(isManual = false)
            }
        }
    }

    fun syncFinancialSnapshotToDrive(isManual: Boolean = true) {
        if (driveSyncStateFlow.value.isSyncing) return
        viewModelScope.launch {
            if (isManual) {
                lastAutoSyncAttemptedHash = null
            }
            val current = driveSyncManager.loadState()
            if (!current.isConnected) {
                if (isManual) {
                    statusMessageFlow.value = "Link a Google Drive file or sign in first"
                }
                return@launch
            }
            driveSyncStateFlow.value = current.copy(isSyncing = true, lastError = null)
            val snapshot = generateCurrentFinancialSnapshot()
            val result = driveSyncManager.syncSnapshot(snapshot)
            if (result.isSuccess) {
                val syncedState = result.getOrThrow()
                driveSyncStateFlow.value = syncedState
                lastAutoSyncAttemptedHash = snapshot.contentFingerprint
                autoSyncPendingHash = null
                if (isManual) {
                    val target = syncedState.linkedFileName ?: FinancialSnapshotGenerator.SNAPSHOT_FILE_NAME
                    statusMessageFlow.value = "Synced $target to Google Drive"
                }
            } else {
                val err = result.exceptionOrNull()?.message ?: "Google Drive sync failed"
                driveSyncStateFlow.value = driveSyncManager.loadState().copy(isSyncing = false, lastError = err)
                statusMessageFlow.value = err
            }
        }
    }

    fun disconnectGoogleDrive() {
        autoSyncJob?.cancel()
        autoSyncPendingHash = null
        lastAutoSyncAttemptedHash = null
        driveSyncStateFlow.value = driveSyncManager.disconnect()
        statusMessageFlow.value = "Google Drive disconnected"
    }

    fun reportStatusMessage(message: String) {
        statusMessageFlow.value = message
    }

    fun restoreSampleTransactions() {
        viewModelScope.launch {
            dao.insertAccounts(SeedData.sampleAccounts())
            dao.insertCards(SeedData.demoCards())
            dao.insertCategories(SeedData.defaultCategories)
            dao.insertInstallmentPlans(SeedData.defaultInstallmentPlans())
            dao.insertInstallmentSlices(SeedData.defaultInstallmentSlices())
            dao.insertSubscriptions(SeedData.defaultSubscriptions())
            dao.insertLoans(SeedData.defaultLoans())
            dao.insertTransactions(SeedData.sampleTransactions())
            dao.insertIncomeSources(SeedData.sampleIncomeSources())
            dao.insertAccountTransfers(SeedData.sampleAccountTransfers())
            syncIncomeEntriesHorizon()
            statusMessageFlow.value = "Generic demo data restored"
            notifyDataChanged()
        }
    }

    class Factory(
        private val application: Application,
        private val dao: ExpenseDao
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ExpenselessViewModel(application, dao) as T
        }
    }
}
