package com.expenseless.app

import android.Manifest
import android.accounts.AccountManager
import android.app.Activity
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.expenseless.app.ui.components.FloatingBottomNavBar
import com.expenseless.app.ui.components.LocalPrivacyBlurEnabled
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CsvTransferManager
import com.expenseless.app.data.GoogleDriveSyncManager
import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.PreferencesKeys
import com.expenseless.app.data.TrackedStockEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.DeferredCardStatementSummary
import com.expenseless.app.domain.SetupChecklistItemKey
import com.expenseless.app.domain.SetupHubSection
import com.expenseless.app.receiver.QuickLogReceiver
import com.expenseless.app.service.DailySummaryScheduler
import com.expenseless.app.ui.ExpenselessViewModel
import com.expenseless.app.ui.screens.AddIncomeEntryDialog
import com.expenseless.app.ui.screens.AddStockSheet
import com.expenseless.app.ui.screens.AddTransactionSheet
import com.expenseless.app.ui.screens.CardSettlementConfigDialog
import com.expenseless.app.ui.screens.CashFlowScreen
import com.expenseless.app.ui.screens.CsvImportGuideDialog
import com.expenseless.app.ui.screens.DailySummarySheet
import com.expenseless.app.ui.screens.DashboardScreen
import com.expenseless.app.ui.screens.EditExpectedIncomeDialog
import com.expenseless.app.ui.screens.EditHoldingDialog
import com.expenseless.app.ui.screens.GeminiAdvisorSheet
import com.expenseless.app.ui.screens.HubsToolsScreen
import com.expenseless.app.ui.screens.InstallmentHubSheet
import com.expenseless.app.ui.screens.InternalTransferSheet
import com.expenseless.app.ui.screens.InvestmentAdvisorSheet
import com.expenseless.app.ui.screens.InvestmentsScreen
import com.expenseless.app.ui.screens.LoanHubSheet
import com.expenseless.app.ui.screens.ManageAccountSheet
import com.expenseless.app.ui.screens.MarkIncomeReceivedDialog
import com.expenseless.app.ui.screens.NdfReimbursementSheet
import com.expenseless.app.ui.screens.OnboardingWizardSheet
import com.expenseless.app.ui.screens.ReconcileAccountDialog
import com.expenseless.app.ui.screens.RentalPropertyHubSheet
import com.expenseless.app.ui.screens.SettleCardStatementDialog
import com.expenseless.app.ui.screens.SettingsSheet
import com.expenseless.app.ui.screens.SubscriptionHubSheet
import com.expenseless.app.ui.navigation.ExpenselessSheetHost
import com.expenseless.app.ui.navigation.SheetRoute
import com.expenseless.app.ui.navigation.rememberSheetCoordinator
import com.expenseless.app.ui.screens.TransactionListScreen
import com.expenseless.app.ui.screens.TripHubSheet
import com.expenseless.app.ui.sheets.IncomeHubSheet
import com.expenseless.app.ui.sheets.PaydayRoutineSheet
import com.expenseless.app.ui.sheets.ReceiptVaultSheet
import com.expenseless.app.ui.theme.AppThemeStyle
import com.expenseless.app.ui.theme.ExpenselessTheme
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmCoral
import com.expenseless.app.widget.ExpenselessWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.abs

class MainActivity : ComponentActivity() {

    private val viewModel: ExpenselessViewModel by viewModels {
        val app = application as ExpenselessApplication
        ExpenselessViewModel.Factory(app, app.container.expenseDao)
    }

    private var prefillAmount by mutableStateOf<Double?>(null)
    private var prefillPlace by mutableStateOf("")
    private var prefillCardId by mutableStateOf<String?>(null)
    private var prefillCategoryId by mutableStateOf<String?>(null)
    private var prefillComments by mutableStateOf("")
    private var prefillTripTag by mutableStateOf("")
    private var externalQuickAddTrigger by mutableStateOf(false)
    private var externalDailySummaryTrigger by mutableStateOf(false)
    private var isSessionUnlocked by mutableStateOf(true)
    private var skipNextStopLock = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appPrefs = (application as ExpenselessApplication).container.preferences
        val lockEnabledPref = appPrefs.getBoolean(PreferencesKeys.APP_LOCK_ENABLED, false)
        val initialSecureRecents = appPrefs.getBoolean(PreferencesKeys.SECURE_RECENTS_SCREEN, false)
        applySecureWindowFlag(initialSecureRecents)
        isSessionUnlocked = savedInstanceState?.getBoolean(STATE_SESSION_UNLOCKED, !lockEnabledPref)
            ?: !lockEnabledPref

        handleIncomingIntent(intent)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            var isSecureRecentsEnabled by remember { mutableStateOf(initialSecureRecents) }
            val sheetCoordinator = rememberSheetCoordinator()
            CompositionLocalProvider(LocalPrivacyBlurEnabled provides uiState.isPrivacyBlurEnabled) {
            ExpenselessTheme(
                themeStyle = AppThemeStyle.fromPref(uiState.appThemeStyle),
                currencySymbol = uiState.currencySymbol
            ) {
                val context = LocalContext.current
                val coroutineScope = rememberCoroutineScope()
                val snackbarHostState = remember { SnackbarHostState() }

                val pagerState = rememberPagerState(initialPage = 0, pageCount = { 5 })
                var pageScrollJob by remember { mutableStateOf<Job?>(null) }
                fun navigateToPage(targetPage: Int) {
                    val safeTarget = targetPage.coerceIn(0, 4)
                    pageScrollJob?.cancel()
                    pageScrollJob = coroutineScope.launch {
                        if (abs(safeTarget - pagerState.currentPage) > 1) {
                            pagerState.scrollToPage(safeTarget)
                        } else {
                            pagerState.animateScrollToPage(
                                page = safeTarget,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                    }
                }
                var showAddSheet by remember { mutableStateOf(false) }
                var showSettingsSheet by remember { mutableStateOf(false) }
                var settingsInitialSection by remember { mutableStateOf(SetupHubSection.NONE) }
                var showCsvGuideDialog by remember { mutableStateOf(false) }
                var showDailySummarySheet by remember { mutableStateOf(false) }
                var showGeminiAdvisorSheet by remember { mutableStateOf(false) }
                var geminiDraftPrompt by remember { mutableStateOf("") }
                var showAddStockSheet by remember { mutableStateOf(false) }
                var showInvestmentAdvisorSheet by remember { mutableStateOf(false) }
                var investmentAdvisorDraftPrompt by remember { mutableStateOf("") }
                var showManageAccountSheet by remember { mutableStateOf(false) }
                var editingAccount by remember { mutableStateOf<AccountEntity?>(null) }
                var reconcilingAccount by remember { mutableStateOf<AccountEntity?>(null) }
                var editingCardLink by remember { mutableStateOf<CardEntity?>(null) }
                var showTransferSheet by remember { mutableStateOf(false) }
                var showRentalHubSheet by remember { mutableStateOf(false) }
                var settlingStatement by remember { mutableStateOf<DeferredCardStatementSummary?>(null) }
                var showAddIncomeEntryDialog by remember { mutableStateOf(false) }
                var markingIncomeEntry by remember { mutableStateOf<IncomeEntryEntity?>(null) }
                var editingExpectedIncomeEntry by remember { mutableStateOf<IncomeEntryEntity?>(null) }
                var editingHoldingStock by remember { mutableStateOf<TrackedStockEntity?>(null) }
                var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
                var startAddInInstallmentMode by remember { mutableStateOf(false) }
                var autoStartAddVoice by remember { mutableStateOf(false) }
                var isDeepLinkPrefill by remember { mutableStateOf(false) }
                var showReceiptCaptureSheet by remember { mutableStateOf(false) }
                var lockStatusMessage by remember { mutableStateOf<String?>(null) }
                var autoPromptedThisLockCycle by remember { mutableStateOf(false) }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { isGranted ->
                    if (isGranted && uiState.isOngoingNotificationEnabled) {
                        viewModel.toggleOngoingNotification(true)
                    }
                }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        (uiState.isOngoingNotificationEnabled ||
                            uiState.isAutoDetectNotificationsEnabled ||
                            uiState.isDailySummaryEnabled)
                    ) {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!hasPerm) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                LaunchedEffect(externalQuickAddTrigger) {
                    if (externalQuickAddTrigger) {
                        editingTransaction = null
                        startAddInInstallmentMode = false
                        isDeepLinkPrefill = prefillAmount != null || prefillPlace.isNotBlank() || prefillComments.isNotBlank()
                        showAddSheet = true
                        externalQuickAddTrigger = false
                    }
                }

                LaunchedEffect(externalDailySummaryTrigger) {
                    if (externalDailySummaryTrigger) {
                        showDailySummarySheet = true
                        externalDailySummaryTrigger = false
                    }
                }

                // CSV File Picker Launcher
                val csvImportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri ->
                    if (uri != null) {
                        val content = context.contentResolver.openInputStream(uri)
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                        if (!content.isNullOrBlank()) {
                            viewModel.importCsvContent(content, replaceExisting = false)
                        }
                    }
                }

                // CSV File Exporter Launcher
                val csvExportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("text/csv")
                ) { uri ->
                    if (uri != null) {
                        val csvText = CsvTransferManager.exportToCsv(uiState.cycleTransactions)
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csvText.toByteArray(Charsets.UTF_8))
                        }
                    }
                }

                // NDF Corporate Expense Report CSV Exporter Launcher
                val ndfCsvExportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("text/csv")
                ) { uri ->
                    if (uri != null) {
                        val csvText = CsvTransferManager.exportNdfReportToCsv(uiState.allNdfTransactions)
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csvText.toByteArray(Charsets.UTF_8))
                        }
                    }
                }

                // Sample CSV Template Downloader Launcher
                val csvTemplateLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("text/csv")
                ) { uri ->
                    if (uri != null) {
                        val templateText = CsvTransferManager.generateSampleTemplateCsv()
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(templateText.toByteArray(Charsets.UTF_8))
                        }
                    }
                }

                // Full JSON Backup Exporter Launcher
                val jsonExportLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.CreateDocument("application/json")
                ) { uri ->
                    if (uri != null) {
                        coroutineScope.launch {
                            try {
                                val jsonPayload = withContext(Dispatchers.IO) {
                                    viewModel.exportFullBackupJson()
                                }
                                withContext(Dispatchers.IO) {
                                    context.contentResolver.openOutputStream(uri)?.use { out ->
                                        out.write(jsonPayload.toByteArray(Charsets.UTF_8))
                                    }
                                }
                                viewModel.reportStatusMessage("Full JSON backup exported")
                            } catch (e: Exception) {
                                viewModel.reportStatusMessage("JSON export failed: ${e.message ?: "Error"}")
                            }
                        }
                    }
                }

                // Full JSON Backup Restore Launcher
                val jsonRestoreLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        coroutineScope.launch {
                            val jsonText = withContext(Dispatchers.IO) {
                                context.contentResolver.openInputStream(uri)
                                    ?.bufferedReader(Charsets.UTF_8)
                                    ?.use { it.readText() }
                            }
                            if (!jsonText.isNullOrBlank()) {
                                viewModel.importFullBackupJson(jsonText)
                            } else {
                                viewModel.reportStatusMessage("Selected backup file was empty")
                            }
                        }
                    }
                }

                // Google Drive SAF Create New Brief Launcher
                val driveCreateFileLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    skipNextStopLock = false
                    val uri = if (result.resultCode == Activity.RESULT_OK) result.data?.data else null
                    if (uri != null) {
                        viewModel.onDriveSafFileLinked(uri)
                    }
                }

                // Google Drive SAF Link Existing Brief Launcher
                val driveOpenFileLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    skipNextStopLock = false
                    val uri = if (result.resultCode == Activity.RESULT_OK) result.data?.data else null
                    if (uri != null) {
                        viewModel.onDriveSafFileLinked(uri)
                    }
                }

                // Google Account Picker Launcher (associates Google account email)
                val googleAccountPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    skipNextStopLock = false
                    if (result.resultCode == Activity.RESULT_OK) {
                        val accountEmail = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
                        if (!accountEmail.isNullOrBlank()) {
                            viewModel.onGoogleAccountSelected(accountEmail)
                        }
                    }
                }

                // Device Credential / Biometric Unlock Launcher
                val deviceUnlockLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    skipNextStopLock = false
                    if (result.resultCode == Activity.RESULT_OK) {
                        isSessionUnlocked = true
                        lockStatusMessage = null
                        autoPromptedThisLockCycle = false
                    } else {
                        lockStatusMessage = "Authentication cancelled. Tap unlock to try again."
                    }
                }

                val keyguardManager = remember(context) {
                    context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                }
                val isDeviceSecure = keyguardManager?.isDeviceSecure == true

                fun triggerDeviceUnlock() {
                    if (keyguardManager != null && keyguardManager.isDeviceSecure) {
                        @Suppress("DEPRECATION")
                        val confirmIntent = keyguardManager.createConfirmDeviceCredentialIntent(
                            "Unlock Expenseless",
                            "Verify identity with PIN, pattern, or biometrics"
                        )
                        if (confirmIntent != null) {
                            skipNextStopLock = true
                            deviceUnlockLauncher.launch(confirmIntent)
                        } else {
                            isSessionUnlocked = true
                        }
                    } else {
                        lockStatusMessage = "No device PIN or biometric lock configured in Android Settings."
                        isSessionUnlocked = true
                    }
                }

                val isLocked = uiState.isAppLockEnabled && !isSessionUnlocked
                LaunchedEffect(isLocked) {
                    if (!isLocked) {
                        autoPromptedThisLockCycle = false
                        lockStatusMessage = null
                    } else if (!autoPromptedThisLockCycle && isDeviceSecure) {
                        autoPromptedThisLockCycle = true
                        triggerDeviceUnlock()
                    }
                }

                if (isLocked) {
                    AppLockScreen(
                        isDeviceSecure = isDeviceSecure,
                        statusMessage = lockStatusMessage,
                        onUnlockClick = { triggerDeviceUnlock() }
                    )
                } else {
                    LaunchedEffect(uiState.statusBannerMessage) {
                    val msg = uiState.statusBannerMessage
                    if (msg != null) {
                        snackbarHostState.showSnackbar(msg)
                        viewModel.dismissStatusBanner()
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    val backgroundColor = MaterialTheme.colorScheme.background
                    val bottomScrimBrush = remember(backgroundColor) {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                backgroundColor.copy(alpha = 0.90f)
                            )
                        )
                    }
                    val fabRimBrush = remember {
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.52f),
                                Color.White.copy(alpha = 0.14f)
                            )
                        )
                    }
                    val fabShape = RoundedCornerShape(30.dp)

                    Box(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 1,
                            key = { page -> page },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = innerPadding.calculateTopPadding())
                        ) { page ->
                            when (page) {
                                0 -> DashboardScreen(
                                    summary = uiState.dashboardSummary,
                                    installmentHubSummary = uiState.installmentHubSummary,
                                    ndfLedgerSummary = uiState.ndfLedgerSummary,
                                    subscriptionHubSummary = uiState.subscriptionHubSummary,
                                    loanHubSummary = uiState.loanHubSummary,
                                    tripHubSummary = uiState.tripHubSummary,
                                    forecastSummary = uiState.cashFlowForecastSummary,
                                    netWorthSummary = uiState.netWorthSummary,
                                    cycleOffset = uiState.cycleOffset,
                                    onPreviousCycle = viewModel::previousCycle,
                                    onNextCycle = viewModel::nextCycle,
                                    onResetCycle = viewModel::resetToCurrentCycle,
                                    onOpenSettings = {
                                        settingsInitialSection = SetupHubSection.NONE
                                        showSettingsSheet = true
                                    },
                                    onOpenInstallmentHub = { sheetCoordinator.open(SheetRoute.InstallmentHub) },
                                    onOpenNdfHub = { sheetCoordinator.open(SheetRoute.NdfHub) },
                                    onOpenSubscriptionHub = { sheetCoordinator.open(SheetRoute.SubscriptionHub) },
                                    onOpenLoanHub = { sheetCoordinator.open(SheetRoute.LoanHub) },
                                    onOpenTripHub = { sheetCoordinator.open(SheetRoute.TripHub) },
                                    onOpenHubs = { navigateToPage(4) },
                                    onOpenCashFlow = { navigateToPage(2) },
                                    onOpenDailySummary = { showDailySummarySheet = true },
                                    onOpenGeminiAdvisor = {
                                        geminiDraftPrompt = ""
                                        showGeminiAdvisorSheet = true
                                    },
                                    onDrillDownToCategory = { catId ->
                                        viewModel.drillDownToCategory(catId)
                                        navigateToPage(1)
                                    },
                                    onTogglePrivacyBlur = viewModel::togglePrivacyBlur,
                                    cardRewardsSummary = uiState.cardRewardsSummary,
                                    onOptimizeSubscription = viewModel::optimizeSubscriptionCard,
                                    setupChecklistSummary = uiState.setupChecklistSummary,
                                    isSetupChecklistDismissed = uiState.isSetupChecklistDismissed,
                                    onDismissSetupChecklist = viewModel::dismissSetupChecklist,
                                    onSetupChecklistItemClick = { itemKey ->
                                        settingsInitialSection = when (itemKey) {
                                            SetupChecklistItemKey.PAY_CYCLE_BUDGET -> SetupHubSection.CYCLE_BUDGET
                                            SetupChecklistItemKey.PRIMARY_CHECKING -> SetupHubSection.ACCOUNTS
                                            SetupChecklistItemKey.LINKED_CARD -> SetupHubSection.CARDS
                                            SetupChecklistItemKey.FIRST_INCOME -> SetupHubSection.INCOMES
                                            SetupChecklistItemKey.SAVINGS_OR_SECURITY -> SetupHubSection.AUTOMATION_SECURITY
                                        }
                                        showSettingsSheet = true
                                    },
                                    anomalyAlerts = uiState.anomalyAlerts,
                                    onDismissAnomaly = viewModel::dismissAnomaly,
                                    onAnomalyAction = { alert ->
                                        when (alert.targetAction) {
                                            "CASH_FLOW" -> navigateToPage(2)
                                            "ASK_AI" -> {
                                                geminiDraftPrompt = alert.suggestedPrompt
                                                showGeminiAdvisorSheet = true
                                            }
                                            else -> navigateToPage(1)
                                        }
                                    }
                                )

                                1 -> TransactionListScreen(
                                    cycleLabel = uiState.dashboardSummary.cycleWindow.label,
                                    transactions = uiState.filteredTransactions,
                                    cards = uiState.cards,
                                    categories = uiState.categories,
                                    searchQuery = viewModel.activitySearchQuery,
                                    selectedCardFilterId = uiState.selectedCardFilterId,
                                    selectedCategoryFilterId = uiState.selectedCategoryFilterId,
                                    selectedTripFilterTag = uiState.selectedTripFilterTag,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onToggleCardFilter = viewModel::toggleCardFilter,
                                    onToggleCategoryFilter = viewModel::toggleCategoryFilter,
                                    onToggleTripFilter = { tag ->
                                        if (tag == null || tag == uiState.selectedTripFilterTag) {
                                            viewModel.clearTripFilter()
                                        } else {
                                            viewModel.drillDownToTripTag(tag)
                                        }
                                    },
                                    onConfirmScheduledTransaction = viewModel::confirmScheduledInstallment,
                                    onEditTransaction = { tx ->
                                        clearPrefillState()
                                        editingTransaction = tx
                                        startAddInInstallmentMode = false
                                        showAddSheet = true
                                    },
                                    onDeleteTransaction = viewModel::deleteTransaction,
                                    onImportCsvClick = { showCsvGuideDialog = true },
                                    onExportCsvClick = {
                                        skipNextStopLock = true
                                        csvExportLauncher.launch("expenseless_export.csv")
                                    },
                                    onOpenSettings = {
                                        settingsInitialSection = SetupHubSection.NONE
                                        showSettingsSheet = true
                                    },
                                    onTogglePrivacyBlur = viewModel::togglePrivacyBlur
                                )

                                2 -> CashFlowScreen(
                                    forecastSummary = uiState.cashFlowForecastSummary,
                                    accounts = uiState.accounts,
                                    cards = uiState.cards,
                                    transfers = uiState.accountTransfers,
                                    incomeEntries = uiState.incomeEntries,
                                    incomeSources = uiState.incomeSources,
                                    currencySymbol = uiState.currencySymbol,
                                    onAddAccountClick = {
                                        editingAccount = null
                                        showManageAccountSheet = true
                                    },
                                    onEditAccountClick = { acc ->
                                        editingAccount = acc
                                        showManageAccountSheet = true
                                    },
                                    onReconcileAccountClick = { acc -> reconcilingAccount = acc },
                                    onEditCardLinkClick = { card -> editingCardLink = card },
                                    onOpenTransferClick = { showTransferSheet = true },
                                    onDeleteTransferClick = viewModel::deleteAccountTransfer,
                                    onSettleStatementClick = { stmt -> settlingStatement = stmt },
                                    onOpenManageIncomeSources = { sheetCoordinator.open(SheetRoute.IncomeHub) },
                                    onOpenPaydayRoutineClick = { sheetCoordinator.open(SheetRoute.PaydayRoutine) },
                                    onAddOneOffIncomeClick = { showAddIncomeEntryDialog = true },
                                    onEditExpectedIncomeClick = { entry -> editingExpectedIncomeEntry = entry },
                                    onMarkIncomeReceivedClick = { entry -> markingIncomeEntry = entry },
                                    onRevertIncomeClick = viewModel::revertIncomeEntryToExpected,
                                    onSkipIncomeClick = viewModel::skipIncomeEntry,
                                    onOpenSettings = {
                                        settingsInitialSection = SetupHubSection.NONE
                                        showSettingsSheet = true
                                    },
                                    driveSyncState = uiState.driveSyncState,
                                    onSyncDriveNow = { viewModel.syncFinancialSnapshotToDrive(isManual = true) },
                                    savingsInterestSummaries = uiState.savingsInterestSummaries,
                                    onTogglePrivacyBlur = viewModel::togglePrivacyBlur,
                                    rentalHubSummary = uiState.rentalHubSummary,
                                    onOpenRentalHub = { showRentalHubSheet = true },
                                    quinzaineReport = uiState.quinzaineReport,
                                    wealthAssetBreakdown = uiState.wealthAssetBreakdown
                                )

                                3 -> {
                                    val isInvestmentsActive by remember(pagerState) {
                                        derivedStateOf { pagerState.settledPage == 3 }
                                    }
                                    InvestmentsScreen(
                                        surplusSummary = uiState.cashFlowSurplusSummary,
                                        forecastSummary = uiState.cashFlowForecastSummary,
                                        portfolioSummary = uiState.portfolioSummary,
                                        netWorthSummary = uiState.netWorthSummary,
                                        includeVouchersInNetWorth = uiState.includeVouchersInNetWorth,
                                        onToggleIncludeVouchers = viewModel::toggleIncludeVouchersInNetWorth,
                                        trackedStocks = uiState.trackedStocks,
                                        riskProfile = uiState.investmentRiskProfile,
                                        accountType = uiState.investmentAccountType,
                                        currencySymbol = uiState.currencySymbol,
                                        isRefreshingStocks = uiState.isRefreshingStocks,
                                        stockRefreshError = uiState.stockRefreshError,
                                        isActivePage = isInvestmentsActive,
                                        onRefreshStocks = viewModel::refreshTrackedStocks,
                                        onOpenManageIncome = { sheetCoordinator.open(SheetRoute.IncomeHub) },
                                        onOpenCashFlow = { navigateToPage(2) },
                                        onOpenAddStock = {
                                            viewModel.clearStockSearch()
                                            showAddStockSheet = true
                                        },
                                        onEditHolding = { stock -> editingHoldingStock = stock },
                                        onRemoveStock = viewModel::removeTrackedStock,
                                        onSelectRiskProfile = viewModel::setInvestmentRiskProfile,
                                        onSelectAccountType = viewModel::setInvestmentAccountType,
                                        onOpenInvestmentAdvisor = { prompt ->
                                            if (prompt.isNotBlank() && uiState.geminiApiKey.isNotBlank()) {
                                                investmentAdvisorDraftPrompt = ""
                                                showInvestmentAdvisorSheet = true
                                                viewModel.askInvestmentGemini(prompt)
                                            } else {
                                                investmentAdvisorDraftPrompt = prompt
                                                showInvestmentAdvisorSheet = true
                                            }
                                        },
                                        onOpenSettings = {
                                        settingsInitialSection = SetupHubSection.NONE
                                        showSettingsSheet = true
                                    },
                                        portfolioAllocationSummary = uiState.portfolioAllocationSummary,
                                        accounts = uiState.accounts,
                                        onExecuteDcaContribution = { fromAccId, toAccId, symbol, amt, execPrice ->
                                            viewModel.executeDcaContribution(
                                                fromAccountId = fromAccId,
                                                toAccountId = toAccId,
                                                symbol = symbol,
                                                amount = amt,
                                                executionPrice = execPrice
                                            )
                                        },
                                        onTogglePrivacyBlur = viewModel::togglePrivacyBlur,
                                        netWorthSnapshots = uiState.netWorthSnapshots,
                                        frenchTaxRadarSummary = uiState.frenchTaxRadarSummary,
                                        onCaptureNetWorthSnapshotNow = viewModel::captureNetWorthSnapshotNow,
                                        onAddTaxMilestone = { title, dueDate, cat, amt, annual ->
                                            viewModel.upsertTaxMilestone(title, dueDate, cat, amt, annual)
                                        },
                                        onToggleTaxMilestoneCompleted = viewModel::toggleTaxMilestoneCompleted,
                                        onDeleteTaxMilestone = viewModel::deleteTaxMilestone,
                                        dividendCalendarSummary = uiState.dividendCalendarSummary,
                                        wealthAssetBreakdown = uiState.wealthAssetBreakdown,
                                        includeHomeEquityInNetWorth = uiState.includeHomeEquityInNetWorth,
                                        onToggleIncludeHomeEquity = viewModel::toggleIncludeHomeEquityInNetWorth,
                                        onOpenDividendCalendar = { sheetCoordinator.open(SheetRoute.DividendCalendar) },
                                        quinzaineReport = uiState.quinzaineReport
                                    )
                                }

                                4 -> HubsToolsScreen(
                                    summary = uiState.dashboardSummary,
                                    installmentHubSummary = uiState.installmentHubSummary,
                                    ndfLedgerSummary = uiState.ndfLedgerSummary,
                                    subscriptionHubSummary = uiState.subscriptionHubSummary,
                                    loanHubSummary = uiState.loanHubSummary,
                                    tripHubSummary = uiState.tripHubSummary,
                                    onOpenInstallmentHub = { sheetCoordinator.open(SheetRoute.InstallmentHub) },
                                    onOpenNdfHub = { sheetCoordinator.open(SheetRoute.NdfHub) },
                                    onOpenSubscriptionHub = { sheetCoordinator.open(SheetRoute.SubscriptionHub) },
                                    onOpenLoanHub = { sheetCoordinator.open(SheetRoute.LoanHub) },
                                    onOpenTripHub = { sheetCoordinator.open(SheetRoute.TripHub) },
                                    onOpenSettings = {
                                        settingsInitialSection = SetupHubSection.NONE
                                        showSettingsSheet = true
                                    },
                                    onOpenIncomeHub = { sheetCoordinator.open(SheetRoute.IncomeHub) },
                                    onOpenPaydayRoutine = { sheetCoordinator.open(SheetRoute.PaydayRoutine) },
                                    onOpenReceiptVault = { sheetCoordinator.open(SheetRoute.ReceiptVault) },
                                    onOpenDividendCalendar = { sheetCoordinator.open(SheetRoute.DividendCalendar) },
                                    onOpenDebtPayoffSimulator = { sheetCoordinator.open(SheetRoute.DebtPayoffSimulator) },
                                    onOpenWifiCompanion = { sheetCoordinator.open(SheetRoute.WifiCompanion) },
                                    onOpenNfcQuickLog = { sheetCoordinator.open(SheetRoute.NfcQuickLog) },
                                    onTogglePrivacyBlur = viewModel::togglePrivacyBlur
                                )
                            }
                        }

                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(start = 16.dp, end = 16.dp, bottom = 94.dp)
                        )

                        // Lightweight bottom edge fade scrim behind floating dock
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .height(100.dp)
                                .background(bottomScrimBrush)
                        )

                        FloatingBottomNavBar(
                            currentPageProvider = { pagerState.currentPage },
                            offsetFractionProvider = { pagerState.currentPageOffsetFraction },
                            onSelectPage = ::navigateToPage,
                            onAddExpense = {
                                editingTransaction = null
                                startAddInInstallmentMode = false
                                autoStartAddVoice = false
                                isDeepLinkPrefill = false
                                showAddSheet = true
                            },
                            onAddExpenseByVoice = {
                                editingTransaction = null
                                startAddInInstallmentMode = false
                                autoStartAddVoice = true
                                isDeepLinkPrefill = false
                                showAddSheet = true
                            },
                            onAddExpenseByCamera = {
                                showReceiptCaptureSheet = true
                            },
                            onOpenTransfer = { showTransferSheet = true },
                            onAddStock = {
                                viewModel.clearStockSearch()
                                showAddStockSheet = true
                            },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }

                if (showReceiptCaptureSheet) {
                    com.expenseless.app.ui.sheets.ReceiptCaptureSheet(
                        onDismiss = { showReceiptCaptureSheet = false },
                        onApplyDraft = { draft, _ ->
                            clearPrefillState()
                            prefillAmount = draft.totalAmount
                            prefillPlace = draft.merchant.orEmpty()
                            prefillComments = draft.totalVatAmount?.let { vat ->
                                "TVA: ${String.format(java.util.Locale.US, "%.2f €", vat)}"
                            }.orEmpty()
                            showReceiptCaptureSheet = false
                            editingTransaction = null
                            startAddInInstallmentMode = false
                            autoStartAddVoice = false
                            isDeepLinkPrefill = false
                            showAddSheet = true
                        }
                    )
                }

                if (showAddSheet) {
                    AddTransactionSheet(
                        cards = uiState.cards,
                        categories = uiState.categories,
                        accounts = uiState.accounts,
                        rentalProperties = uiState.rentalProperties,
                        merchantSuggestions = uiState.merchantSuggestions,
                        existingTripTags = uiState.tripHubSummary.availableTags,
                        editingTransaction = editingTransaction,
                        initialPlace = prefillPlace,
                        initialAmount = prefillAmount,
                        initialCardId = prefillCardId,
                        initialCategoryId = prefillCategoryId,
                        initialComments = prefillComments,
                        initialTripTag = prefillTripTag.ifEmpty { uiState.selectedTripFilterTag.orEmpty() },
                        initialStartInInstallmentMode = startAddInInstallmentMode,
                        autoStartVoice = autoStartAddVoice,
                        isDeepLinkPrefill = isDeepLinkPrefill,
                        onDismiss = {
                            showAddSheet = false
                            editingTransaction = null
                            startAddInInstallmentMode = false
                            autoStartAddVoice = false
                            isDeepLinkPrefill = false
                            clearPrefillState()
                        },
                        onSave = { date, place, comments, amount, cardId, categoryId, isInstallment, installmentCount, isAmountTotal, autoScheduleFuture, tripTag, propertyId ->
                            if (isInstallment) {
                                viewModel.addInstallmentTransaction(
                                    date = date,
                                    place = place,
                                    comments = comments,
                                    enteredAmount = amount,
                                    isAmountTotal = isAmountTotal,
                                    installmentCount = installmentCount,
                                    autoScheduleFuture = autoScheduleFuture,
                                    cardId = cardId,
                                    categoryId = categoryId,
                                    tripTag = tripTag
                                )
                            } else {
                                viewModel.addTransaction(
                                    date = date,
                                    place = place,
                                    comments = comments,
                                    amount = amount,
                                    cardId = cardId,
                                    categoryId = categoryId,
                                    tripTag = tripTag,
                                    propertyId = propertyId
                                )
                            }
                            showAddSheet = false
                            editingTransaction = null
                            startAddInInstallmentMode = false
                            clearPrefillState()
                        },
                        onUpdateExisting = { original, date, place, comments, amount, cardId, categoryId, status, tripTag, propertyId ->
                            viewModel.updateExistingTransaction(
                                original = original,
                                date = date,
                                place = place,
                                comments = comments,
                                amount = amount,
                                cardId = cardId,
                                categoryId = categoryId,
                                transactionStatus = status,
                                tripTag = tripTag,
                                propertyId = propertyId
                            )
                            showAddSheet = false
                            editingTransaction = null
                            startAddInInstallmentMode = false
                            clearPrefillState()
                        }
                    )
                }

                if (showRentalHubSheet) {
                    RentalPropertyHubSheet(
                        rentalHubSummary = uiState.rentalHubSummary,
                        incomeSources = uiState.incomeSources,
                        loans = uiState.loanHubSummary.loans.map { it.loan },
                        currencySymbol = uiState.currencySymbol,
                        onSaveProperty = viewModel::addOrUpdateRentalProperty,
                        onDeleteProperty = viewModel::deleteRentalProperty,
                        onReportStatus = viewModel::reportStatusMessage,
                        onDismiss = { showRentalHubSheet = false }
                    )
                }

                if (showSettingsSheet) {
                    SettingsSheet(
                        initialStartDay = uiState.dashboardSummary.cycleWindow.startDaySetting,
                        initialBudget = uiState.dashboardSummary.monthlyBudget,
                        cards = uiState.cards,
                        categories = uiState.categories,
                        isOngoingNotificationEnabled = uiState.isOngoingNotificationEnabled,
                        isAutoDetectNotificationsEnabled = uiState.isAutoDetectNotificationsEnabled,
                        notificationAllowedPackages = uiState.notificationAllowedPackages,
                        onToggleNotificationAllowedPackage = viewModel::toggleNotificationAllowedPackage,
                        onResetNotificationAllowedPackages = viewModel::resetNotificationAllowedPackagesToDefault,
                        isAppLockEnabled = uiState.isAppLockEnabled,
                        isNothingTheme = uiState.isNothingTheme,
                        appThemeStyle = uiState.appThemeStyle,
                        currencySymbol = uiState.currencySymbol,
                        onSelectCurrencySymbol = viewModel::setCurrencySymbol,
                        onReplayOnboarding = {
                            showSettingsSheet = false
                            viewModel.reopenOnboarding()
                        },
                        onToggleAppLock = viewModel::toggleAppLockEnabled,
                        isPrivacyBlurAutoOnLaunch = uiState.isPrivacyBlurAutoOnLaunch,
                        onTogglePrivacyBlurAutoOnLaunch = viewModel::setPrivacyBlurAutoOnLaunch,
                        isSecureRecentsEnabled = isSecureRecentsEnabled,
                        onToggleSecureRecents = { enabled ->
                            isSecureRecentsEnabled = enabled
                            appPrefs.edit().putBoolean(PreferencesKeys.SECURE_RECENTS_SCREEN, enabled).apply()
                            applySecureWindowFlag(enabled)
                        },
                        cardRewardsSummary = uiState.cardRewardsSummary,
                        onOptimizeSubscription = viewModel::optimizeSubscriptionCard,
                        isDailySummaryEnabled = uiState.isDailySummaryEnabled,
                        dailySummaryHour = uiState.dailySummaryHour,
                        dailySummaryMinute = uiState.dailySummaryMinute,
                        isDailySummaryExcludeFixed = uiState.isDailySummaryExcludeFixed,
                        onToggleDailySummary = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!hasPerm) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            viewModel.toggleDailySummaryEnabled(enabled)
                        },
                        onChangeDailySummaryTime = viewModel::setDailySummaryTime,
                        onToggleDailySummaryExcludeFixed = viewModel::toggleDailySummaryExcludeFixed,
                        onSendTestDailySummary = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!hasPerm) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            viewModel.sendTestDailySummaryNotification()
                            showSettingsSheet = false
                            showDailySummarySheet = true
                        },
                        geminiApiKey = uiState.geminiApiKey,
                        geminiModelId = uiState.geminiModelId,
                        geminiThinkingLevel = uiState.geminiThinkingLevel,
                        onSaveGeminiConfig = viewModel::saveGeminiConfig,
                        finnhubApiKey = uiState.finnhubApiKey,
                        onSaveFinnhubApiKey = viewModel::saveFinnhubApiKey,
                        onToggleNothingTheme = viewModel::toggleNothingTheme,
                        onSelectAppThemeStyle = viewModel::setAppThemeStyle,
                        onToggleOngoingNotification = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!hasPerm) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            viewModel.toggleOngoingNotification(enabled)
                        },
                        onToggleAutoDetectNotifications = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!hasPerm) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            viewModel.toggleAutoDetectNotifications(enabled)
                        },
                        onDismiss = {
                            showSettingsSheet = false
                            settingsInitialSection = SetupHubSection.NONE
                        },
                        initialSection = settingsInitialSection,
                        incomeSources = uiState.incomeSources,
                        onRenameAccount = { acc, newName -> viewModel.renameAccount(acc.id, newName) },
                        onOpenManageAccount = { acc ->
                            editingAccount = acc
                            showSettingsSheet = false
                            showManageAccountSheet = true
                        },
                        onOpenAddIncome = {
                            showSettingsSheet = false
                            sheetCoordinator.open(SheetRoute.IncomeHub)
                        },
                        onReplayFeatureTour = {
                            showSettingsSheet = false
                            viewModel.replayFeatureTour()
                        },
                        onImportCsv = {
                            showSettingsSheet = false
                            showCsvGuideDialog = true
                        },
                        onExportCsv = {
                            showSettingsSheet = false
                            skipNextStopLock = true
                            csvExportLauncher.launch("expenseless_export.csv")
                        },
                        onSaveCycleSettings = viewModel::updateCycleSettings,
                        accounts = uiState.accounts,
                        onAddCard = viewModel::addCard,
                        onAddCardConfigured = viewModel::addCard,
                        onUpdateCard = viewModel::updateCardConfig,
                        onDeleteCard = viewModel::deleteCard,
                        onAddCategory = viewModel::addCategory,
                        onDeleteCategory = viewModel::deleteCategory,
                        onExportFullBackup = {
                            skipNextStopLock = true
                            jsonExportLauncher.launch("expenseless_backup_${LocalDate.now()}.json")
                        },
                        onRestoreFullBackup = {
                            skipNextStopLock = true
                            jsonRestoreLauncher.launch(arrayOf("application/json", "text/plain"))
                        },
                        onRestoreSampleData = viewModel::restoreSampleTransactions,
                        onClearAllData = viewModel::clearAllTransactions,
                        driveSyncState = uiState.driveSyncState,
                        onLinkDriveNewFile = {
                            skipNextStopLock = true
                            driveCreateFileLauncher.launch(GoogleDriveSyncManager.createNewDriveFileIntent())
                        },
                        onLinkDriveExistingFile = {
                            skipNextStopLock = true
                            driveOpenFileLauncher.launch(GoogleDriveSyncManager.openExistingDriveFileIntent())
                        },
                        onPickGoogleAccount = {
                            skipNextStopLock = true
                            googleAccountPickerLauncher.launch(GoogleDriveSyncManager.createGoogleAccountPickerIntent())
                        },
                        onStartGoogleDriveOAuth = { clientId ->
                            viewModel.prepareDriveOAuthSignInIntent(clientId)?.let { authIntent ->
                                skipNextStopLock = true
                                context.startActivity(authIntent)
                            }
                        },
                        onSyncDriveNow = { viewModel.syncFinancialSnapshotToDrive(isManual = true) },
                        onToggleDriveAutoSync = viewModel::toggleDriveAutoSync,
                        onDisconnectDrive = viewModel::disconnectGoogleDrive,
                        onCopyGeminiGemPrompt = {
                            val promptText = viewModel.buildGeminiGemPrompt()
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(
                                ClipData.newPlainText("Expenseless Gemini Gem Prompt", promptText)
                            )
                            viewModel.reportStatusMessage("Gemini Gem prompt copied to clipboard")
                        },
                        onGenerateSnapshotPreview = {
                            viewModel.generateCurrentFinancialSnapshot().markdown
                        }
                    )
                }

                if (showCsvGuideDialog) {
                    CsvImportGuideDialog(
                        onDismiss = { showCsvGuideDialog = false },
                        onDownloadTemplate = {
                            skipNextStopLock = true
                            csvTemplateLauncher.launch("expenseless_template.csv")
                        },
                        onSelectCsvFile = {
                            skipNextStopLock = true
                            csvImportLauncher.launch("text/*")
                        }
                    )
                }

                if (showDailySummarySheet) {
                    DailySummarySheet(
                        report = uiState.dailySummaryReport,
                        onAskGeminiClick = { prompt ->
                            showDailySummarySheet = false
                            geminiDraftPrompt = prompt
                            showGeminiAdvisorSheet = true
                        },
                        onDismiss = { showDailySummarySheet = false }
                    )
                }

                ExpenselessSheetHost(coordinator = sheetCoordinator) { route, onDismissRoute ->
                    when (route) {
                        is SheetRoute.IncomeHub -> {
                            IncomeHubSheet(
                                incomeSources = uiState.incomeSources,
                                accounts = uiState.accounts,
                                cards = uiState.cards,
                                initialSafetyBuffer = uiState.investmentSafetyBuffer,
                                currencySymbol = uiState.currencySymbol,
                                onSaveSafetyBuffer = viewModel::setInvestmentSafetyBuffer,
                                onSyncSalaryToIncome = viewModel::syncSalaryProfileToIncome,
                                onAddIncomeSource = { title, monthlyAmount, payDay, targetAccountId, incomeKind ->
                                    viewModel.addOrUpdateIncomeSource(
                                        title = title,
                                        monthlyAmount = monthlyAmount,
                                        payDayOfMonth = payDay,
                                        targetAccountId = targetAccountId,
                                        incomeKind = incomeKind
                                    )
                                },
                                onToggleIncomeActive = viewModel::toggleIncomeSourceActive,
                                onDeleteIncomeSource = viewModel::deleteIncomeSource,
                                onProfileSaved = viewModel::reportStatusMessage,
                                onDismiss = onDismissRoute
                            )
                        }
                        is SheetRoute.PaydayRoutine -> {
                            PaydayRoutineSheet(
                                forecastSummary = uiState.cashFlowForecastSummary,
                                surplusSummary = uiState.cashFlowSurplusSummary,
                                accounts = uiState.accounts,
                                currencySymbol = uiState.currencySymbol,
                                onJumpToTab = { tab -> navigateToPage(tab) },
                                onDismiss = onDismissRoute
                            )
                        }
                        is SheetRoute.ReceiptVault -> {
                            ReceiptVaultSheet(
                                currencySymbol = uiState.currencySymbol,
                                onDismiss = onDismissRoute
                            )
                        }
                        is SheetRoute.DividendCalendar -> {
                            com.expenseless.app.ui.sheets.DividendCalendarSheet(
                                dividends = uiState.dividendEntries,
                                trackedStocks = uiState.trackedStocks,
                                portfolioSummary = uiState.portfolioSummary,
                                accounts = uiState.accounts,
                                fxRatesToBase = uiState.fxRatesToBase,
                                onSaveDividend = viewModel::saveDividend,
                                onDeleteDividend = viewModel::deleteDividend,
                                onMarkReceived = viewModel::markDividendReceived,
                                onDismiss = onDismissRoute
                            )
                        }
                        is SheetRoute.DebtPayoffSimulator -> {
                            com.expenseless.app.ui.sheets.DebtPayoffSimulatorSheet(
                                debtInputs = uiState.debtInputs,
                                freeSurplusMonthly = uiState.cashFlowForecastSummary.waterfall.deployableSurplus,
                                onDismiss = onDismissRoute
                            )
                        }
                        is SheetRoute.WifiCompanion -> {
                            com.expenseless.app.ui.sheets.WifiCompanionSheet(
                                snapshotProvider = viewModel::buildCompanionSnapshot,
                                onDismiss = onDismissRoute
                            )
                        }
                        is SheetRoute.NfcQuickLog -> {
                            com.expenseless.app.ui.sheets.NfcQuickLogSheet(
                                onDismiss = onDismissRoute
                            )
                        }
                        is SheetRoute.InstallmentHub -> {
                            InstallmentHubSheet(
                                hubSummary = uiState.installmentHubSummary,
                                cards = uiState.cards,
                                categories = uiState.categories,
                                existingTripTags = uiState.tripHubSummary.availableTags,
                                onDismiss = onDismissRoute,
                                onNewPlanClick = {
                                    clearPrefillState()
                                    editingTransaction = null
                                    startAddInInstallmentMode = true
                                    showAddSheet = true
                                },
                                onConfirmScheduled = viewModel::confirmScheduledInstallment,
                                onDeletePlan = viewModel::deleteInstallmentPlan,
                                onCreateInstallmentPlan = { date, title, comments, enteredAmount, isAmountTotal, installmentCount, autoScheduleFuture, cardId, categoryId, tripTag ->
                                    viewModel.addInstallmentTransaction(
                                        date = date,
                                        place = title,
                                        comments = comments,
                                        enteredAmount = enteredAmount,
                                        isAmountTotal = isAmountTotal,
                                        installmentCount = installmentCount,
                                        autoScheduleFuture = autoScheduleFuture,
                                        cardId = cardId,
                                        categoryId = categoryId,
                                        tripTag = tripTag
                                    )
                                },
                                onPaySliceNow = viewModel::payInstallmentSliceNow,
                                onUpdateSlice = viewModel::updateInstallmentSlice,
                                onUpdateInstallmentPlan = { planId, date, title, comments, enteredAmount, isAmountTotal, installmentCount, autoScheduleFuture, cardId, categoryId, tripTag ->
                                    viewModel.updateInstallmentPlan(
                                        planId = planId,
                                        title = title,
                                        comments = comments,
                                        enteredAmount = enteredAmount,
                                        isAmountTotal = isAmountTotal,
                                        installmentCount = installmentCount,
                                        startDate = date,
                                        autoScheduleFuture = autoScheduleFuture,
                                        cardId = cardId,
                                        categoryId = categoryId,
                                        tripTag = tripTag
                                    )
                                },
                                onOpenDebtPayoffSimulator = {
                                    sheetCoordinator.open(SheetRoute.DebtPayoffSimulator)
                                }
                            )
                        }
                        is SheetRoute.NdfHub -> {
                            NdfReimbursementSheet(
                                ledgerSummary = uiState.ndfLedgerSummary,
                                onDismiss = onDismissRoute,
                                onAddNdfReceiptClick = {
                                    clearPrefillState()
                                    editingTransaction = null
                                    prefillCategoryId = uiState.categories
                                        .firstOrNull { it.name.equals("NDF", ignoreCase = true) }
                                        ?.id
                                    startAddInInstallmentMode = false
                                    showAddSheet = true
                                },
                                onExportNdfCsvClick = {
                                    ndfCsvExportLauncher.launch("expenseless_ndf_report.csv")
                                },
                                onSettleReceipts = viewModel::reconcileNdfReceipts,
                                onUpdateReceiptsStatus = viewModel::markNdfReceiptsStatus
                            )
                        }
                        is SheetRoute.SubscriptionHub -> {
                            SubscriptionHubSheet(
                                summary = uiState.subscriptionHubSummary,
                                cards = uiState.cards,
                                categories = uiState.categories,
                                onAddSubscription = { title, amount, day, start, end, cardId, catId, period ->
                                    viewModel.addSubscription(
                                        title = title,
                                        amount = amount,
                                        billingDayOfMonth = day,
                                        startDate = start,
                                        endDate = end,
                                        cardId = cardId,
                                        categoryId = catId,
                                        billingPeriod = period
                                    )
                                },
                                onUpdateEndDate = viewModel::updateSubscriptionEndDate,
                                onUpdateAmount = viewModel::updateSubscriptionAmount,
                                onDeleteSubscription = viewModel::deleteSubscription,
                                onDismiss = onDismissRoute
                            )
                        }
                        is SheetRoute.LoanHub -> {
                            LoanHubSheet(
                                summary = uiState.loanHubSummary,
                                cards = uiState.cards,
                                categories = uiState.categories,
                                onAddLoan = viewModel::addLoan,
                                onAddLoanWithApr = { title, startDate, dur, payDay, monthly, cardId, catId, apr, principalOvrd ->
                                    viewModel.addLoan(
                                        title = title,
                                        startDate = startDate,
                                        durationMonths = dur,
                                        paymentDayOfMonth = payDay,
                                        monthlyInstallment = monthly,
                                        cardId = cardId,
                                        categoryId = catId,
                                        annualInterestRatePercent = apr,
                                        remainingPrincipalOverride = principalOvrd
                                    )
                                },
                                onOpenDebtPayoffSimulator = {
                                    sheetCoordinator.open(SheetRoute.DebtPayoffSimulator)
                                },
                                onDeleteLoan = viewModel::deleteLoan,
                                onDismiss = onDismissRoute
                            )
                        }
                        is SheetRoute.TripHub -> {
                            TripHubSheet(
                                summary = uiState.tripHubSummary,
                                onInspectTripTransactions = { tag ->
                                    onDismissRoute()
                                    viewModel.drillDownToTripTag(tag)
                                    navigateToPage(1)
                                },
                                onAddTripTransaction = { tag ->
                                    onDismissRoute()
                                    clearPrefillState()
                                    editingTransaction = null
                                    prefillTripTag = tag
                                    prefillCategoryId = uiState.categories
                                        .firstOrNull { it.id == "cat_trip" || it.name.equals("Trip", ignoreCase = true) }
                                        ?.id
                                    startAddInInstallmentMode = false
                                    showAddSheet = true
                                },
                                onDismiss = onDismissRoute
                            )
                        }
                        else -> Unit
                    }
                }

                if (showGeminiAdvisorSheet) {
                    GeminiAdvisorSheet(
                        apiKey = uiState.geminiApiKey,
                        modelId = uiState.geminiModelId,
                        thinkingLevel = uiState.geminiThinkingLevel,
                        currencySymbol = uiState.currencySymbol,
                        messages = uiState.geminiMessages,
                        isLoading = uiState.isGeminiLoading,
                        loadingStatus = uiState.geminiLoadingStatus,
                        errorMessage = uiState.geminiError,
                        initialDraftPrompt = geminiDraftPrompt,
                        onSaveConfig = viewModel::saveGeminiConfig,
                        onSendPrompt = viewModel::askGemini,
                        onRetryLastPrompt = viewModel::retryLastGeminiPrompt,
                        onClearChat = viewModel::clearGeminiChat,
                        onDismiss = {
                            showGeminiAdvisorSheet = false
                            geminiDraftPrompt = ""
                        },
                        onRunLocalLedgerTool = viewModel::runLocalLedgerTool
                    )
                }

                if (showAddStockSheet) {
                    AddStockSheet(
                        existingSymbols = uiState.trackedStocks.map { it.symbol }.toSet(),
                        searchResults = uiState.stockSearchResults,
                        isSearching = uiState.isSearchingStocks,
                        onQueryChanged = viewModel::searchStocks,
                        onAddStock = viewModel::addTrackedStock,
                        onDismiss = {
                            showAddStockSheet = false
                            viewModel.clearStockSearch()
                        }
                    )
                }

                if (showManageAccountSheet) {
                    ManageAccountSheet(
                        editingAccount = editingAccount,
                        cards = uiState.cards,
                        accounts = uiState.accounts,
                        loans = uiState.loanHubSummary.loans.map { it.loan },
                        onSave = { name, type, balance, buffer, targetBalance, apyPercent, colorHex, existingId, linkedCardIds, regulatedCap, ytdSeed, openedEpoch ->
                            viewModel.addOrUpdateAccount(
                                name = name,
                                type = type,
                                balance = balance,
                                minimumBuffer = buffer,
                                targetBalance = targetBalance,
                                apyPercent = apyPercent,
                                colorHex = colorHex,
                                existingId = existingId,
                                linkedCardIds = linkedCardIds,
                                regulatedCapAmount = regulatedCap,
                                ytdInterestSeed = ytdSeed,
                                openedDateEpochDay = openedEpoch
                            )
                        },
                        onSaveExtended = { name, type, balance, buffer, targetBalance, apyPercent, colorHex, existingId, linkedCardIds, regulatedCap, ytdSeed, openedEpoch, assetClass, currency, linkedLoanId, valuationEpoch, notes ->
                            viewModel.addOrUpdateAccount(
                                name = name,
                                type = type,
                                balance = balance,
                                minimumBuffer = buffer,
                                targetBalance = targetBalance,
                                apyPercent = apyPercent,
                                colorHex = colorHex,
                                existingId = existingId,
                                linkedCardIds = linkedCardIds,
                                regulatedCapAmount = regulatedCap,
                                ytdInterestSeed = ytdSeed,
                                openedDateEpochDay = openedEpoch,
                                assetClass = assetClass,
                                currency = currency,
                                linkedLoanId = linkedLoanId,
                                valuationDateEpochDay = valuationEpoch,
                                notes = notes
                            )
                        },
                        onDelete = viewModel::deleteAccount,
                        onDismiss = {
                            showManageAccountSheet = false
                            editingAccount = null
                        }
                    )
                }

                editingCardLink?.let { cardToEdit ->
                    CardSettlementConfigDialog(
                        card = cardToEdit,
                        accounts = uiState.accounts,
                        onSave = { updated ->
                            viewModel.updateCardConfig(updated)
                            editingCardLink = null
                        },
                        onDismiss = { editingCardLink = null }
                    )
                }

                reconcilingAccount?.let { acc ->
                    com.expenseless.app.ui.sheets.AccountReconciliationSheet(
                        account = acc,
                        onReconciled = { msg ->
                            coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                        },
                        onDismiss = { reconcilingAccount = null }
                    )
                }

                if (showTransferSheet && uiState.accounts.size >= 2) {
                    InternalTransferSheet(
                        accounts = uiState.accounts,
                        currencySymbol = uiState.currencySymbol,
                        onExecuteTransfer = viewModel::recordInternalTransfer,
                        onDismiss = { showTransferSheet = false }
                    )
                }

                settlingStatement?.let { stmt ->
                    val linkedName = uiState.accounts.firstOrNull { it.id == stmt.linkedAccountId }?.name ?: "Checking"
                    SettleCardStatementDialog(
                        statement = stmt,
                        linkedAccountName = linkedName,
                        currencySymbol = uiState.currencySymbol,
                        onConfirm = { customAmount ->
                            viewModel.settleDeferredCardStatement(stmt, customAmount = customAmount)
                        },
                        onDismiss = { settlingStatement = null }
                    )
                }

                if (showAddIncomeEntryDialog) {
                    AddIncomeEntryDialog(
                        accounts = uiState.accounts,
                        cards = uiState.cards,
                        currencySymbol = uiState.currencySymbol,
                        onConfirm = viewModel::addAdHocIncomeEntry,
                        onDismiss = { showAddIncomeEntryDialog = false }
                    )
                }

                markingIncomeEntry?.let { entry ->
                    val targetName = uiState.accounts.firstOrNull { it.id == entry.targetAccountId }?.name ?: "Account"
                    MarkIncomeReceivedDialog(
                        entry = entry,
                        targetAccountName = targetName,
                        currencySymbol = uiState.currencySymbol,
                        onConfirm = { actualAmount, receivedDate ->
                            viewModel.markIncomeEntryReceived(entry, actualAmount, receivedDate)
                        },
                        onDismiss = { markingIncomeEntry = null }
                    )
                }

                editingExpectedIncomeEntry?.let { entry ->
                    EditExpectedIncomeDialog(
                        entry = entry,
                        accounts = uiState.accounts,
                        cards = uiState.cards,
                        currencySymbol = uiState.currencySymbol,
                        onConfirm = { title, expectedAmount, expectedDate, targetAccountId, notes, updateSourceDefault ->
                            viewModel.updateExpectedIncomeEntry(
                                entry = entry,
                                title = title,
                                expectedAmount = expectedAmount,
                                expectedDate = expectedDate,
                                targetAccountId = targetAccountId,
                                notes = notes,
                                updateSourceDefault = updateSourceDefault
                            )
                        },
                        onDelete = viewModel::deleteIncomeEntry,
                        onDismiss = { editingExpectedIncomeEntry = null }
                    )
                }

                editingHoldingStock?.let { stock ->
                    EditHoldingDialog(
                        stock = stock,
                        accounts = uiState.accounts,
                        currencySymbol = uiState.currencySymbol,
                        onConfirm = { shares, pru, holdingAccountId ->
                            viewModel.updateTrackedStockHolding(
                                symbol = stock.symbol,
                                sharesOwned = shares,
                                averageBuyPrice = pru,
                                holdingAccountId = holdingAccountId
                            )
                        },
                        onTargetAllocationChange = { pct ->
                            viewModel.updateTrackedStockTargetAllocation(stock.symbol, pct)
                        },
                        onDismiss = { editingHoldingStock = null }
                    )
                }

                if (showInvestmentAdvisorSheet) {
                    InvestmentAdvisorSheet(
                        apiKey = uiState.geminiApiKey,
                        modelId = uiState.geminiModelId,
                        thinkingLevel = uiState.geminiThinkingLevel,
                        messages = uiState.investmentGeminiMessages,
                        isLoading = uiState.isInvestmentGeminiLoading,
                        loadingStatus = uiState.investmentGeminiLoadingStatus,
                        errorMessage = uiState.investmentGeminiError,
                        initialDraftPrompt = investmentAdvisorDraftPrompt,
                        onSaveConfig = viewModel::saveGeminiConfig,
                        onSendPrompt = viewModel::askInvestmentGemini,
                        onRetryLastPrompt = viewModel::retryLastInvestmentGeminiPrompt,
                        onClearChat = viewModel::clearInvestmentGeminiChat,
                        onDismiss = {
                            showInvestmentAdvisorSheet = false
                            investmentAdvisorDraftPrompt = ""
                        }
                    )
                }

                if (!uiState.isOnboardingCompleted) {
                    OnboardingWizardSheet(
                        initialCurrency = uiState.currencySymbol,
                        initialStartDay = uiState.dashboardSummary.cycleWindow.startDaySetting,
                        initialBudget = uiState.dashboardSummary.monthlyBudget,
                        currentThemeStyle = uiState.appThemeStyle,
                        tourOnlyMode = uiState.isTutorialReplayOnly,
                        onPreviewThemeStyle = viewModel::setAppThemeStyle,
                        onSkip = viewModel::skipOnboardingWithDefaults,
                        onTourReplayFinish = viewModel::completeFeatureTourOnly,
                        onComplete = { currency, startDay, budget, templateId, checkingName, checkingBal, savingsName, savingsBal, cardDrafts, incomeTitle, incomeAmt, incomeDay, loadSampleData, themeStyle ->
                            viewModel.completeOnboarding(
                                currencySymbol = currency,
                                startDay = startDay,
                                monthlyBudget = budget,
                                starterTemplateId = templateId,
                                primaryCheckingName = checkingName,
                                primaryCheckingBalance = checkingBal,
                                optionalSavingsName = savingsName,
                                optionalSavingsBalance = savingsBal,
                                cardDrafts = cardDrafts,
                                firstIncomeTitle = incomeTitle,
                                firstIncomeAmount = incomeAmt,
                                firstIncomeDay = incomeDay,
                                loadSampleData = loadSampleData,
                                themeStyle = themeStyle
                            )
                        }
                    )
                }
                }
            }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_SESSION_UNLOCKED, isSessionUnlocked)
    }

    override fun onStop() {
        super.onStop()
        val lockEnabled = getSharedPreferences("expenseless_preferences", Context.MODE_PRIVATE)
            .getBoolean("pref_app_lock_enabled", false)
        if (lockEnabled && !isChangingConfigurations && !skipNextStopLock) {
            isSessionUnlocked = false
        }
    }

    override fun onResume() {
        super.onResume()
        skipNextStopLock = false
    }

    private fun applySecureWindowFlag(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun clearPrefillState() {
        prefillPlace = ""
        prefillAmount = null
        prefillCardId = null
        prefillCategoryId = null
        prefillComments = ""
        prefillTripTag = ""
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        // If launched from a bank detection notification's "Edit" action, dismiss the notification
        val notificationId = intent.getIntExtra(QuickLogReceiver.EXTRA_NOTIFICATION_ID, -1)
        if (notificationId != -1) {
            val notificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(notificationId)
        }

        if (intent.action == ExpenselessWidgetProvider.ACTION_QUICK_ADD) {
            val amount = intent.getDoubleExtra(EXTRA_PREFILL_AMOUNT, 0.0)
            prefillAmount = if (amount > 0.0) amount else null
            prefillPlace = intent.getStringExtra(EXTRA_PREFILL_PLACE).orEmpty()
            prefillCardId = intent.getStringExtra(EXTRA_PREFILL_CARD_ID)
            prefillCategoryId = intent.getStringExtra(EXTRA_PREFILL_CATEGORY_ID)
            prefillComments = intent.getStringExtra(EXTRA_PREFILL_COMMENTS).orEmpty()
            externalQuickAddTrigger = true
        } else if (intent.action == DailySummaryScheduler.ACTION_OPEN_DAILY_SUMMARY) {
            externalDailySummaryTrigger = true
        } else if (intent.action == ACTION_SCAN_RECEIPT) {
            externalQuickAddTrigger = true
        } else if (
            (intent.action == Intent.ACTION_VIEW || intent.action == android.nfc.NfcAdapter.ACTION_NDEF_DISCOVERED) &&
            intent.data?.scheme == "com.expenseless.app"
        ) {
            intent.data?.let { uri ->
                val parsedRoute = com.expenseless.app.domain.IntentRouter.parseUri(uri.toString())
                when (parsedRoute) {
                    is com.expenseless.app.domain.IntentRouter.Route.QuickLog -> {
                        prefillAmount = parsedRoute.amount?.takeIf { it > 0.0 }
                        prefillPlace = parsedRoute.place.orEmpty()
                        prefillTripTag = parsedRoute.trip.orEmpty()
                        externalQuickAddTrigger = true
                    }
                    is com.expenseless.app.domain.IntentRouter.Route.ScanReceipt,
                    is com.expenseless.app.domain.IntentRouter.Route.VoiceEntry -> {
                        externalQuickAddTrigger = true
                    }
                    else -> {
                        when (uri.host?.lowercase()) {
                            "quick-add" -> {
                                val amountParam = uri.getQueryParameter("amount")?.replace(',', '.')?.toDoubleOrNull()
                                prefillAmount = if (amountParam != null && amountParam > 0.0) amountParam else null
                                prefillPlace = uri.getQueryParameter("place").orEmpty()
                                prefillTripTag = uri.getQueryParameter("trip").orEmpty()
                                externalQuickAddTrigger = true
                            }
                            "daily-summary" -> externalDailySummaryTrigger = true
                            "feature" -> {
                                val feature = uri.getQueryParameter("feature").orEmpty().lowercase()
                                when {
                                    feature.contains("summary") || feature.contains("budget") || feature.contains("spend") ->
                                        externalDailySummaryTrigger = true
                                    else -> externalQuickAddTrigger = true
                                }
                            }
                            "splits" -> Unit
                            else -> viewModel.handleDriveOAuthRedirect(uri)
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val STATE_SESSION_UNLOCKED = "state_session_unlocked"
        const val ACTION_SCAN_RECEIPT = "com.expenseless.app.ACTION_SCAN_RECEIPT"
        const val EXTRA_PREFILL_AMOUNT = "extra_prefill_amount"
        const val EXTRA_PREFILL_PLACE = "extra_prefill_place"
        const val EXTRA_PREFILL_CARD_ID = "extra_prefill_card_id"
        const val EXTRA_PREFILL_CATEGORY_ID = "extra_prefill_category_id"
        const val EXTRA_PREFILL_COMMENTS = "extra_prefill_comments"
    }
}

@Composable
private fun ContextualFabOverlay(
    currentPageProvider: () -> Int,
    isNothingTheme: Boolean,
    fabShape: RoundedCornerShape,
    fabRimBrush: Brush,
    onAddExpense: () -> Unit,
    onOpenTransfer: () -> Unit,
    onAddStock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activePage by remember(currentPageProvider) {
        derivedStateOf { currentPageProvider() }
    }
    Box(modifier = modifier) {
        when (activePage) {
            2 -> {
                ExtendedFloatingActionButton(
                    onClick = onOpenTransfer,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    shape = fabShape,
                    modifier = Modifier.border(1.dp, fabRimBrush, fabShape),
                    icon = {
                        Icon(
                            Icons.AutoMirrored.Filled.CompareArrows,
                            contentDescription = "Internal Transfer"
                        )
                    },
                    text = {
                        Text(
                            text = if (isNothingTheme) "TRANSFER" else "Transfer",
                            fontFamily = if (isNothingTheme) FontFamily.Monospace else FontFamily.Default,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            }

            3 -> {
                ExtendedFloatingActionButton(
                    onClick = onAddStock,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    shape = fabShape,
                    modifier = Modifier.border(1.dp, fabRimBrush, fabShape),
                    icon = { Icon(Icons.Default.Add, contentDescription = "Track Stock") },
                    text = {
                        Text(
                            text = if (isNothingTheme) "TRACK STOCK" else "Track Stock",
                            fontFamily = if (isNothingTheme) FontFamily.Monospace else FontFamily.Default,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            }

            else -> {
                ExtendedFloatingActionButton(
                    onClick = onAddExpense,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    shape = fabShape,
                    modifier = Modifier.border(1.dp, fabRimBrush, fabShape),
                    icon = { Icon(Icons.Default.Add, contentDescription = "Create Transaction") },
                    text = {
                        Text(
                            text = if (isNothingTheme) "CREATE" else "Add Expense",
                            fontFamily = if (isNothingTheme) FontFamily.Monospace else FontFamily.Default,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun AppLockScreen(
    isDeviceSecure: Boolean,
    statusMessage: String?,
    onUnlockClick: () -> Unit
) {
    val isNothing = LocalIsNothingTheme.current
    val accent = if (isNothing) NothingRed else WarmCoral

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Locked",
                        tint = accent,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = if (isNothing) "EXPENSELESS // LOCKED" else "Expenseless is Locked",
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (isDeviceSecure) {
                        "Verify with your device PIN, pattern, or biometrics to view balances and transactions."
                    } else {
                        "No device screen lock is configured in Android Settings. Tap unlock to continue."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (statusMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = statusMessage,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Button(
                    onClick = onUnlockClick,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(if (isNothing) 8.dp else 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isNothing) "UNLOCK WITH DEVICE CREDENTIAL" else "Unlock Expenseless",
                        fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
