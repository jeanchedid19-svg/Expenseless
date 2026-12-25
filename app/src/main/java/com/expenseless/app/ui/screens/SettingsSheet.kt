package com.expenseless.app.ui.screens

import android.app.TimePickerDialog
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.room.withTransaction
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.GeminiAdvisorService
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.data.SubscriptionEntity
import com.expenseless.app.domain.BankNotificationParser
import com.expenseless.app.domain.CardRewardsSummary
import com.expenseless.app.domain.DriveConnectionMode
import com.expenseless.app.domain.DriveSyncState
import com.expenseless.app.domain.SetupHubSection
import com.expenseless.app.ui.components.formatMaskedAmount
import com.expenseless.app.ui.sheets.NotificationAppsPickerSheet
import com.expenseless.app.ui.theme.CurrencyFormatConfig
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import com.expenseless.app.ui.theme.NothingRed
import com.expenseless.app.ui.theme.WarmEmerald
import com.expenseless.app.ui.theme.WarmIndigo
import com.expenseless.app.ui.theme.WarmViolet
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    initialStartDay: Int,
    initialBudget: Double,
    cards: List<CardEntity>,
    categories: List<CategoryEntity>,
    isOngoingNotificationEnabled: Boolean,
    isAutoDetectNotificationsEnabled: Boolean,
    isAppLockEnabled: Boolean = false,
    isNothingTheme: Boolean = false,
    appThemeStyle: String = if (isNothingTheme) "NOTHING" else "WARM_LIGHT",
    currencySymbol: String = "€",
    onSelectCurrencySymbol: (String) -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    onToggleOngoingNotification: (Boolean) -> Unit,
    onToggleAutoDetectNotifications: (Boolean) -> Unit,
    notificationAllowedPackages: Set<String> = BankNotificationParser.DEFAULT_ALLOWED_PACKAGES,
    onToggleNotificationAllowedPackage: (String, Boolean) -> Unit = { _, _ -> },
    onResetNotificationAllowedPackages: () -> Unit = {},
    onToggleAppLock: (Boolean) -> Unit = {},
    isPrivacyBlurAutoOnLaunch: Boolean = false,
    onTogglePrivacyBlurAutoOnLaunch: (Boolean) -> Unit = {},
    isSecureRecentsEnabled: Boolean = false,
    onToggleSecureRecents: (Boolean) -> Unit = {},
    cardRewardsSummary: CardRewardsSummary = CardRewardsSummary(),
    onOptimizeSubscription: (SubscriptionEntity, CardEntity) -> Unit = { _, _ -> },
    isDailySummaryEnabled: Boolean = true,
    dailySummaryHour: Int = 21,
    dailySummaryMinute: Int = 0,
    isDailySummaryExcludeFixed: Boolean = true,
    onToggleDailySummary: (Boolean) -> Unit = {},
    onChangeDailySummaryTime: (Int, Int) -> Unit = { _, _ -> },
    onToggleDailySummaryExcludeFixed: (Boolean) -> Unit = {},
    onSendTestDailySummary: () -> Unit = {},
    geminiApiKey: String = "",
    geminiModelId: String = GeminiAdvisorService.DEFAULT_MODEL_ID,
    geminiThinkingLevel: String = GeminiAdvisorService.DEFAULT_THINKING_LEVEL,
    onSaveGeminiConfig: (String, String, String) -> Unit = { _, _, _ -> },
    finnhubApiKey: String = "",
    onSaveFinnhubApiKey: (String) -> Unit = {},
    onToggleNothingTheme: (Boolean) -> Unit = {},
    onSelectAppThemeStyle: (String) -> Unit = { style -> onToggleNothingTheme(style == "NOTHING") },
    onDismiss: () -> Unit,
    onSaveCycleSettings: (Int, Double) -> Unit,
    accounts: List<AccountEntity> = emptyList(),
    onAddCard: (String) -> Unit,
    onAddCardConfigured: ((
        name: String,
        settlementMode: String,
        cutoffDay: Int,
        debitDay: Int,
        linkedAccountId: String?,
        createMatchingAccount: Boolean
    ) -> Unit)? = null,
    onUpdateCard: (CardEntity) -> Unit = {},
    onDeleteCard: (CardEntity) -> Unit,
    onAddCategory: (String) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onExportFullBackup: () -> Unit = {},
    onRestoreFullBackup: () -> Unit = {},
    onRestoreSampleData: () -> Unit,
    onClearAllData: () -> Unit,
    driveSyncState: DriveSyncState = DriveSyncState(),
    onLinkDriveNewFile: () -> Unit = {},
    onLinkDriveExistingFile: () -> Unit = {},
    onPickGoogleAccount: () -> Unit = {},
    onStartGoogleDriveOAuth: (String) -> Unit = {},
    onSyncDriveNow: () -> Unit = {},
    onToggleDriveAutoSync: (Boolean) -> Unit = {},
    onDisconnectDrive: () -> Unit = {},
    onCopyGeminiGemPrompt: () -> Unit = {},
    onGenerateSnapshotPreview: () -> String = { "" },
    initialSection: SetupHubSection = SetupHubSection.NONE,
    incomeSources: List<IncomeSourceEntity> = emptyList(),
    onRenameAccount: (AccountEntity, String) -> Unit = { _, _ -> },
    onOpenManageAccount: (AccountEntity?) -> Unit = {},
    onOpenAddIncome: () -> Unit = {},
    onReplayFeatureTour: () -> Unit = {},
    onImportCsv: () -> Unit = {},
    onExportCsv: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val sectionOffsets = remember { mutableStateMapOf<SetupHubSection, Int>() }
    val isNothing = isNothingTheme || LocalIsNothingTheme.current || appThemeStyle == "NOTHING"
    val primaryAccent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val sheetCorner = if (isNothing) 20.dp else 28.dp
    val cardCorner = if (isNothing) 10.dp else 18.dp
    val buttonCorner = if (isNothing) 8.dp else 14.dp
    val buttonFont = if (isNothing) FontFamily.Monospace else FontFamily.Default

    var startDayText by remember { mutableStateOf(initialStartDay.toString()) }
    var budgetText by remember { mutableStateOf(initialBudget.toInt().toString()) }
    var newCardName by remember { mutableStateOf("") }
    var editingCard by remember { mutableStateOf<CardEntity?>(null) }
    var showAddCardDialog by remember { mutableStateOf(false) }
    var renamingAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var renameAccountDraft by remember { mutableStateOf("") }
    var newCategoryName by remember { mutableStateOf("") }
    var showRestoreBackupConfirm by remember { mutableStateOf(false) }
    var showNotificationAppsPicker by remember { mutableStateOf(false) }

    var geminiKeyDraft by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var geminiModelDraft by remember(geminiModelId) { mutableStateOf(geminiModelId) }
    var geminiThinkingDraft by remember(geminiThinkingLevel) { mutableStateOf(geminiThinkingLevel) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var finnhubKeyDraft by remember(finnhubApiKey) { mutableStateOf(finnhubApiKey) }
    var showFinnhubKey by remember { mutableStateOf(false) }
    var driveOAuthClientDraft by remember(driveSyncState.oauthClientId) {
        mutableStateOf(driveSyncState.oauthClientId)
    }
    var showDriveOAuthPanel by remember { mutableStateOf(false) }
    var previewSnapshotMarkdown by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialSection) {
        if (initialSection != SetupHubSection.NONE) {
            kotlinx.coroutines.delay(140)
            sectionOffsets[initialSection]?.let { targetY ->
                scrollState.animateScrollTo(targetY.coerceAtLeast(0))
            }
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
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothing) "SETUP HUB // v2.12.0" else "Setup & Settings Hub",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "v2.12.0 (DB v10) • Local-first configuration",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            // Quick jump pills for the 4 Setup Hub groups
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    SetupHubSection.APPEARANCE to "1. Core Setup",
                    SetupHubSection.ACCOUNTS to "Accounts (${accounts.size})",
                    SetupHubSection.AUTOMATION_SECURITY to "2. Security",
                    SetupHubSection.AI_SYNC to "3. AI & Sync",
                    SetupHubSection.DATA_HELP to "4. Data & Tour"
                ).forEach { (sec, label) ->
                    FilterChip(
                        selected = initialSection == sec,
                        onClick = {
                            sectionOffsets[sec]?.let { y ->
                                coroutineScope.launch { scrollState.animateScrollTo(y.coerceAtLeast(0)) }
                            }
                        },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    )
                }
            }

            // GROUP 1: CORE MONEY SETUP
            SetupHubGroupBanner(
                stepLabel = if (isNothing) "GROUP 01 // CORE MONEY SETUP" else "Group 1 • Core Money Setup",
                subtitle = "Theme, currency, pay cycle, accounts, cards, categories & incomes",
                accent = primaryAccent,
                isNothing = isNothing
            )

            // Appearance & Theme Selector
            Text(
                text = if (isNothing) "01A / APPEARANCE & THEME" else "Appearance & Theme",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsets[SetupHubSection.APPEARANCE] = coords.positionInParent().y.toInt()
                }
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeOptionCard(
                    emoji = "☀️",
                    title = "Warm & Playful (Light)",
                    subtitle = "Soft cream, coral accents & colorful icons",
                    badgeText = "DEFAULT",
                    badgeColor = WarmEmerald,
                    swatchColors = listOf(Color(0xFFFF6B6B), Color(0xFFFFB347)),
                    swatchBorderColor = null,
                    isSelected = appThemeStyle == "WARM_LIGHT",
                    isNothingTheme = isNothing,
                    onClick = { onSelectAppThemeStyle("WARM_LIGHT") }
                )
                ThemeOptionCard(
                    emoji = "🌙",
                    title = "Warm & Playful (Cozy Dark)",
                    subtitle = "Deep plum slate with warm sunset tones",
                    badgeText = null,
                    badgeColor = WarmEmerald,
                    swatchColors = listOf(Color(0xFF2D2640), Color(0xFFE85D75)),
                    swatchBorderColor = null,
                    isSelected = appThemeStyle == "WARM_DARK",
                    isNothingTheme = isNothing,
                    onClick = { onSelectAppThemeStyle("WARM_DARK") }
                )
                ThemeOptionCard(
                    emoji = "🤖",
                    title = "Nothing OS (Terminal)",
                    subtitle = "Pure black, monospace & high-contrast red",
                    badgeText = "CLASSIC",
                    badgeColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    swatchColors = listOf(Color(0xFF000000), Color(0xFF171717)),
                    swatchBorderColor = Color(0xFF3F3F46),
                    isSelected = appThemeStyle == "NOTHING",
                    isNothingTheme = isNothing,
                    onClick = { onSelectAppThemeStyle("NOTHING") }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // 1. Billing Cycle, Currency & Budget
            Text(
                text = if (isNothing) "01B / PAY CYCLE, CURRENCY & BUDGET" else "Pay Cycle, Currency & Budget",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsets[SetupHubSection.CYCLE_BUDGET] = coords.positionInParent().y.toInt()
                }
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CurrencyFormatConfig.supportedCurrencies.forEach { symbol ->
                    val isSelected = currencySymbol == symbol
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectCurrencySymbol(symbol) },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            null
                        },
                        label = {
                            Text(
                                text = symbol,
                                fontFamily = buttonFont,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryAccent,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = startDayText,
                    onValueChange = { startDayText = it },
                    label = { Text(if (isNothing) "START DAY (1-28)" else "Start day (1–28)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it },
                    label = { Text(if (isNothing) "BUDGET ($currencySymbol)" else "Budget ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }

            Button(
                onClick = {
                    val day = startDayText.toIntOrNull() ?: initialStartDay
                    val budget = budgetText.replace(",", ".").toDoubleOrNull() ?: initialBudget
                    onSaveCycleSettings(day, budget)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = primaryAccent,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isNothing) "UPDATE CYCLE & BUDGET" else "Update cycle & budget",
                    fontFamily = buttonFont,
                    fontWeight = FontWeight.Bold
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Accounts & Vaults Management inside Setup Hub
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        sectionOffsets[SetupHubSection.ACCOUNTS] = coords.positionInParent().y.toInt()
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothing) "01C / ACCOUNTS & VAULTS (${accounts.size})" else "Accounts & Vaults (${accounts.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Rename checking, savings, voucher, or investment accounts anytime.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { onOpenManageAccount(null) }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isNothing) "NEW VAULT" else "Add Vault")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.filter { !it.isArchived }.forEach { account ->
                    val linkedCount = cards.count { it.linkedAccountId == account.id }
                    Surface(
                        shape = RoundedCornerShape(buttonCorner),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenManageAccount(account) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = account.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${account.type} • ${formatMaskedAmount(account.balance, currencySymbol)} • $linkedCount linked card${if (linkedCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    renamingAccount = account
                                    renameAccountDraft = account.name
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Rename ${account.name}",
                                    modifier = Modifier.size(16.dp),
                                    tint = primaryAccent
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // 2. Payment Cards Management
            Text(
                text = if (isNothing) "01D / PAYMENT CARDS (${cards.size})" else "Payment Cards (${cards.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsets[SetupHubSection.CARDS] = coords.positionInParent().y.toInt()
                }
            )
            Text(
                text = "Tap any card to configure Immediate vs Deferred Monthly debit timing & linked account.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            CardRewardsDashboardCard(
                cardRewardsSummary = cardRewardsSummary,
                currencySymbol = currencySymbol,
                isNothing = isNothing,
                cardCorner = buttonCorner,
                titleFont = buttonFont,
                onOptimizeSubscription = onOptimizeSubscription
            )

            val accountNameById = remember(accounts) { accounts.associate { it.id to it.name } }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cards.forEach { card ->
                    val modeTag = when (card.settlementMode) {
                        "DEFERRED_MONTHLY" -> "DEFERRED • Cutoff ${card.billingCutoffDay} -> Debit ${card.debitDayOfMonth}"
                        "RINGFENCED" -> "RING-FENCED VOUCHER"
                        else -> "IMMEDIATE"
                    }
                    val linkedName = card.linkedAccountId?.let { accountNameById[it] } ?: "Unlinked"
                    Surface(
                        shape = RoundedCornerShape(buttonCorner),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingCard = card }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = card.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$modeTag • $linkedName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeleteCard(card) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Delete ${card.name}",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newCardName,
                    onValueChange = { newCardName = it },
                    placeholder = { Text("New card (e.g. BoursoBank)") },
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(
                    onClick = { showAddCardDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(buttonCorner)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Card", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isNothing) "ADD" else "Add",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // 3. Categories Management
            Text(
                text = if (isNothing) "01E / CATEGORIES (${categories.size})" else "Categories (${categories.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsets[SetupHubSection.CATEGORIES] = coords.positionInParent().y.toInt()
                }
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    RemovableNothingPill(
                        label = cat.name,
                        isNothingTheme = isNothing,
                        onRemove = { onDeleteCategory(cat) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { newCategoryName = it },
                    placeholder = { Text("New category (e.g. Health, NDF)") },
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(
                    onClick = {
                        if (newCategoryName.isNotBlank()) {
                            onAddCategory(newCategoryName)
                            newCategoryName = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(buttonCorner)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Category", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isNothing) "ADD" else "Add",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Recurring Incomes quick access inside Group 1
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        sectionOffsets[SetupHubSection.INCOMES] = coords.positionInParent().y.toInt()
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothing) "01F / RECURRING INCOMES (${incomeSources.size})" else "Recurring Incomes (${incomeSources.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Paychecks and recurring deposits drive your Safe-to-Spend forecast.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onOpenAddIncome) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isNothing) "ADD PAY" else "Add Income")
                }
            }
            if (incomeSources.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    incomeSources.forEach { src ->
                        Surface(
                            shape = RoundedCornerShape(buttonCorner),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = "${src.title} • ${formatMaskedAmount(src.monthlyAmount, currencySymbol)} (Day ${src.payDayOfMonth})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // GROUP 2: AUTOMATION & SECURITY
            SetupHubGroupBanner(
                stepLabel = if (isNothing) "GROUP 02 // AUTOMATION & SECURITY" else "Group 2 • Automation & Security",
                subtitle = "Quick-add widget, payment alerts, daily digest & biometric lock",
                accent = WarmIndigo,
                isNothing = isNothing,
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsets[SetupHubSection.AUTOMATION_SECURITY] = coords.positionInParent().y.toInt()
                }
            )

            Surface(
                shape = RoundedCornerShape(cardCorner),
                color = if (isNothing) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Row 1: Ongoing Quick Add
                    val qPrefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences(
                        com.expenseless.app.data.PreferencesKeys.PREFS_NAME,
                        android.content.Context.MODE_PRIVATE
                    )
                    var quinzaineNudgesEnabled by remember {
                        mutableStateOf(
                            qPrefs.getBoolean(com.expenseless.app.data.PreferencesKeys.QUINZAINE_NUDGES_ENABLED, true)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Quinzaine Deposit Nudges (14th & 29th)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Alert before Livret A / LDDS / LEP cutoff dates",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = quinzaineNudgesEnabled,
                            onCheckedChange = { enabled ->
                                quinzaineNudgesEnabled = enabled
                                qPrefs.edit().putBoolean(
                                    com.expenseless.app.data.PreferencesKeys.QUINZAINE_NUDGES_ENABLED,
                                    enabled
                                ).apply()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = primaryAccent,
                                checkedTrackColor = primaryAccent.copy(alpha = 0.4f)
                            )
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notification Shade Quick Add",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Persistent notification widget to log with 1-tap",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isOngoingNotificationEnabled,
                            onCheckedChange = onToggleOngoingNotification,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = primaryAccent,
                                checkedTrackColor = primaryAccent.copy(alpha = 0.4f)
                            )
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                    // Row 2: Auto-detect payment notifications
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Detect Payment Notifications",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Default: Google Wallet only. Only selected apps are read; all others are ignored before reading content.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isAutoDetectNotificationsEnabled,
                            onCheckedChange = onToggleAutoDetectNotifications,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = primaryAccent,
                                checkedTrackColor = primaryAccent.copy(alpha = 0.4f)
                            )
                        )
                    }

                    // Row 2b: Notification Source Apps picker trigger
                    val normalizedAllowed = remember(notificationAllowedPackages) {
                        notificationAllowedPackages
                            .map(BankNotificationParser::normalizePackageName)
                            .filter(String::isNotBlank)
                            .toSet()
                    }
                    val sourceAppsBadgeText = when {
                        normalizedAllowed.isEmpty() -> "No apps selected"
                        normalizedAllowed == BankNotificationParser.DEFAULT_ALLOWED_PACKAGES -> "Google Wallet"
                        normalizedAllowed.size == 1 -> "1 app selected"
                        else -> "${normalizedAllowed.size} apps selected"
                    }
                    val sourceAppsBadgeColor = if (normalizedAllowed.isEmpty()) {
                        NothingRed
                    } else {
                        primaryAccent
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (isAutoDetectNotificationsEnabled) 1f else 0.55f)
                            .clip(RoundedCornerShape(buttonCorner))
                            .clickable { showNotificationAppsPicker = true }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notification Source Apps",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Surface(
                                shape = RoundedCornerShape(if (isNothing) 4.dp else 8.dp),
                                color = sourceAppsBadgeColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, sourceAppsBadgeColor.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = if (isNothing) sourceAppsBadgeText.uppercase() else sourceAppsBadgeText,
                                    fontFamily = buttonFont,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isNothing && normalizedAllowed.isNotEmpty()) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        sourceAppsBadgeColor
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showNotificationAppsPicker = true },
                            shape = RoundedCornerShape(buttonCorner),
                            border = BorderStroke(
                                1.dp,
                                if (isNothing) MaterialTheme.colorScheme.outline else primaryAccent.copy(alpha = 0.45f)
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (isNothing) MaterialTheme.colorScheme.onSurface else primaryAccent
                            )
                        ) {
                            Text(
                                text = if (isNothing) "CHOOSE APPS ›" else "Choose Apps ›",
                                fontFamily = buttonFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (isNothing) 11.sp else 12.sp
                            )
                        }
                    }

                    val context = LocalContext.current
                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        },
                        shape = RoundedCornerShape(buttonCorner),
                        border = BorderStroke(
                            1.dp,
                            if (isNothing) MaterialTheme.colorScheme.outline else primaryAccent.copy(alpha = 0.45f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isNothing) MaterialTheme.colorScheme.onSurface else primaryAccent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isNothing) {
                                "GRANT NOTIFICATION ACCESS PERMISSION"
                            } else {
                                "Grant notification access permission"
                            },
                            fontFamily = buttonFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (isNothing) 11.sp else 12.sp
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                    // Row 3: App Lock on Launch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "App Lock on Launch",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Require device PIN, pattern, or biometrics when opening or resuming Expenseless",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isAppLockEnabled,
                            onCheckedChange = onToggleAppLock,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = primaryAccent,
                                checkedTrackColor = primaryAccent.copy(alpha = 0.4f)
                            )
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                    // Row 3b: Discreet Privacy Blur on Launch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Hide Amounts on Launch",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Start Expenseless with monetary values masked until you tap the eye icon",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isPrivacyBlurAutoOnLaunch,
                            onCheckedChange = onTogglePrivacyBlurAutoOnLaunch,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = primaryAccent,
                                checkedTrackColor = primaryAccent.copy(alpha = 0.4f)
                            )
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                    // Row 3c: Hide App Preview in Recents Switcher (FLAG_SECURE)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hide App in Recents Switcher",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Block screenshots and blank app preview in Android's recent apps switcher",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isSecureRecentsEnabled,
                            onCheckedChange = onToggleSecureRecents,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = primaryAccent,
                                checkedTrackColor = primaryAccent.copy(alpha = 0.4f)
                            )
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                    // Row 4: Daily Spending Summary Notification
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Spending Summary Notification",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Evening recap of today's merchants, limit check & new daily pace",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isDailySummaryEnabled,
                            onCheckedChange = onToggleDailySummary,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = primaryAccent,
                                checkedTrackColor = primaryAccent.copy(alpha = 0.4f)
                            )
                        )
                    }

                    val timeFormatted = String.format(
                        Locale.US,
                        "%02d:%02d",
                        dailySummaryHour,
                        dailySummaryMinute
                    )
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, selectedHour, selectedMinute ->
                                    onChangeDailySummaryTime(selectedHour, selectedMinute)
                                },
                                dailySummaryHour,
                                dailySummaryMinute,
                                true
                            ).show()
                        },
                        enabled = isDailySummaryEnabled,
                        shape = RoundedCornerShape(buttonCorner),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isNothing) {
                                "SUMMARY TIME: $timeFormatted"
                            } else {
                                "Summary time: $timeFormatted (tap to change)"
                            },
                            fontFamily = buttonFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (isNothing) 11.sp else 12.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Exclude Fixed Bills (Rent/Loans) from Daily Limit Alert",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Lists fixed bills in today's recap without triggering over-limit warnings",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isDailySummaryExcludeFixed,
                            onCheckedChange = onToggleDailySummaryExcludeFixed,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = primaryAccent,
                                checkedTrackColor = primaryAccent.copy(alpha = 0.4f)
                            )
                        )
                    }

                    OutlinedButton(
                        onClick = onSendTestDailySummary,
                        shape = RoundedCornerShape(buttonCorner),
                        border = BorderStroke(
                            1.dp,
                            if (isNothing) MaterialTheme.colorScheme.outline else primaryAccent.copy(alpha = 0.45f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isNothing) MaterialTheme.colorScheme.onSurface else primaryAccent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isNothing) {
                                "PREVIEW / SEND TEST SUMMARY"
                            } else {
                                "Preview / Send test summary"
                            },
                            fontFamily = buttonFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (isNothing) 11.sp else 12.sp
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // GROUP 3: OPTIONAL AI & CLOUD SYNC
            SetupHubGroupBanner(
                stepLabel = if (isNothing) "GROUP 03 // OPTIONAL AI & CLOUD SYNC" else "Group 3 • Optional AI & Cloud Sync",
                subtitle = "Bring-your-own Gemini key, Google Drive brief & optional Finnhub quotes",
                accent = WarmViolet,
                isNothing = isNothing,
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsets[SetupHubSection.AI_SYNC] = coords.positionInParent().y.toInt()
                }
            )

            // 6. Gemini AI Advisor (Opt-In BYOK — Gemini Helium)
            val geminiAccent = if (isNothing) NothingRed else WarmViolet
            var isTestingGemini by remember { mutableStateOf(false) }
            var geminiTestResult by remember { mutableStateOf<com.expenseless.app.data.ConnectionTestResult?>(null) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = geminiAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isNothing) "06 / GEMINI AI ADVISOR" else "Gemini AI Advisor (Helium · Optional BYOK)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(cardCorner),
                color = if (isNothing) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Enter your Google AI Studio API key to enable Ask Gemini coaching, streaming replies, Year-in-Review briefs, and fast voice/receipt extraction.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = geminiKeyDraft,
                        onValueChange = {
                            geminiKeyDraft = it
                            geminiTestResult = null
                        },
                        label = { Text(if (isNothing) "GEMINI API KEY" else "Gemini API key") },
                        placeholder = { Text("AIza...") },
                        singleLine = true,
                        visualTransformation = if (showGeminiKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                                Icon(
                                    imageVector = if (showGeminiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle API key visibility"
                                )
                            }
                        },
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = geminiModelDraft,
                        onValueChange = {
                            geminiModelDraft = it
                            geminiTestResult = null
                        },
                        label = { Text(if (isNothing) "MODEL ID" else "Model ID") },
                        placeholder = { Text(GeminiAdvisorService.DEFAULT_MODEL_ID) },
                        singleLine = true,
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = if (isNothing) "FREE + PAID TIER" else "Free + Paid tier",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GeminiAdvisorService.FALLBACK_MODEL_IDS.forEach { preset ->
                            val isSelected = geminiModelDraft.trim().equals(preset, ignoreCase = true)
                            val labelText = when (preset) {
                                "gemini-helium" -> "$preset · Default"
                                "gemini-3.5-flash-lite" -> "$preset · Fast"
                                else -> preset
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    geminiModelDraft = preset
                                    geminiTestResult = null
                                },
                                label = {
                                    Text(
                                        text = labelText,
                                        fontFamily = buttonFont,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = geminiAccent,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Text(
                        text = if (isNothing) "PAID TIER PRESETS" else "Paid tier presets",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GeminiAdvisorService.PAID_TIER_PRESET_MODEL_IDS.forEach { preset ->
                            val isSelected = geminiModelDraft.trim().equals(preset, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    geminiModelDraft = preset
                                    geminiTestResult = null
                                },
                                label = {
                                    Text(
                                        text = "$preset · PAID",
                                        fontFamily = buttonFont,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = geminiAccent,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    // 1-Tap API Key & Tier Tester
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                isTestingGemini = true
                                geminiTestResult = null
                                coroutineScope.launch {
                                    geminiTestResult = GeminiAdvisorService.testConnection(
                                        apiKey = geminiKeyDraft,
                                        modelId = geminiModelDraft.ifBlank { GeminiAdvisorService.DEFAULT_MODEL_ID }
                                    )
                                    isTestingGemini = false
                                }
                            },
                            enabled = !isTestingGemini && geminiKeyDraft.isNotBlank(),
                            shape = RoundedCornerShape(buttonCorner)
                        ) {
                            Text(
                                text = if (isTestingGemini) "Testing…" else "Test Key & Tier",
                                fontFamily = buttonFont,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        geminiTestResult?.let { res ->
                            Text(
                                text = if (res.ok) {
                                    "✓ ${res.modelId} · ${res.latencyMs} ms"
                                } else {
                                    res.errorMessage ?: "Test failed"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (res.ok) {
                                    if (isNothing) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text(
                        text = "Task-aware routing: uses gemini-helium with minimal thinking for fast voice & receipt extraction (fallback: gemini-4-hydrogen → gemini-3.8-flash → gemini-3.5-flash-lite).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val settingsContext = androidx.compose.ui.platform.LocalContext.current
                    val settingsPrefs = remember(settingsContext) {
                        settingsContext.getSharedPreferences(com.expenseless.app.data.PreferencesKeys.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                    }
                    var geminiVoiceOptIn by remember {
                        mutableStateOf(
                            settingsPrefs.getBoolean(com.expenseless.app.data.PreferencesKeys.GEMINI_VOICE_ENABLED, true)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isNothing) "GEMINI NATIVE AUDIO VOICE" else "Gemini Native Audio Voice Entry",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Short audio clips are sent to Google AI Studio and deleted immediately after parsing. Off = Android speech fallback.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = geminiVoiceOptIn,
                            onCheckedChange = { enabled ->
                                geminiVoiceOptIn = enabled
                                settingsPrefs.edit().putBoolean(com.expenseless.app.data.PreferencesKeys.GEMINI_VOICE_ENABLED, enabled).apply()
                            }
                        )
                    }

                    Text(
                        text = if (isNothing) "THINKING LEVEL" else "Thinking level",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("minimal", "low", "medium", "high", "xhigh").forEach { level ->
                            val isSelected = geminiThinkingDraft.equals(level, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { geminiThinkingDraft = level },
                                label = {
                                    Text(
                                        text = if (isNothing) level.uppercase(Locale.ROOT) else level.replaceFirstChar { it.uppercase() },
                                        fontFamily = buttonFont,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = geminiAccent,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (geminiApiKey.isNotBlank() || geminiKeyDraft.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    geminiKeyDraft = ""
                                    onSaveGeminiConfig("", geminiModelDraft, geminiThinkingDraft)
                                },
                                shape = RoundedCornerShape(buttonCorner),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (isNothing) "CLEAR KEY" else "Clear key",
                                    fontFamily = buttonFont,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Button(
                            onClick = {
                                onSaveGeminiConfig(geminiKeyDraft, geminiModelDraft, geminiThinkingDraft)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = geminiAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(buttonCorner),
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Text(
                                text = if (isNothing) "SAVE GEMINI CONFIG" else "Save Gemini config",
                                fontFamily = buttonFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // 7. Google Drive & Gemini App Integration
            val driveAccent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
            val isDriveConnected = driveSyncState.isConnected
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isDriveConnected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = if (isDriveConnected) WarmEmerald else driveAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isNothing) {
                        "07 / GOOGLE DRIVE & GEMINI APP SYNC"
                    } else {
                        "Google Drive & Gemini Integration"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(cardCorner),
                color = if (isNothing) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isDriveConnected) WarmEmerald.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val lastSyncedLabel = remember(driveSyncState.lastSyncedEpochMs) {
                        driveSyncState.lastSyncedEpochMs?.let { ts ->
                            DateTimeFormatter.ofPattern("dd MMM, HH:mm", Locale.getDefault())
                                .withZone(ZoneId.systemDefault())
                                .format(Instant.ofEpochMilli(ts))
                        } ?: "Never synced yet"
                    }
                    val statusHeadline = when {
                        driveSyncState.mode == DriveConnectionMode.GOOGLE_DRIVE_API -> {
                            "Connected: ${driveSyncState.accountEmail ?: "Google Account"}"
                        }
                        driveSyncState.mode == DriveConnectionMode.SAF_DRIVE_FILE -> {
                            val who = driveSyncState.accountEmail?.let { " ($it)" }.orEmpty()
                            "Linked: ${driveSyncState.linkedFileName ?: "Expenseless_Finance_Brief.md"}$who"
                        }
                        else -> "Not Connected"
                    }
                    val modeLabel = when (driveSyncState.mode) {
                        DriveConnectionMode.GOOGLE_DRIVE_API -> "DRIVE API • drive.file"
                        DriveConnectionMode.SAF_DRIVE_FILE -> "GOOGLE DRIVE PICKER"
                        DriveConnectionMode.NONE -> "OFFLINE ONLY"
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = statusHeadline,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isDriveConnected) WarmEmerald else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isDriveConnected) {
                                    "Last synced: $lastSyncedLabel"
                                } else {
                                    "Sync Expenseless_Finance_Brief.md to Google Drive for a Custom \"My CFO\" Gem."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isDriveConnected) {
                                WarmEmerald.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = modeLabel,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDriveConnected) WarmEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!driveSyncState.lastError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = NothingRed.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, NothingRed.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = driveSyncState.lastError,
                                style = MaterialTheme.typography.labelSmall,
                                color = NothingRed,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (!isDriveConnected) {
                        Button(
                            onClick = onLinkDriveNewFile,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = driveAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(buttonCorner),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isNothing) {
                                    "SIGN IN / LINK GOOGLE DRIVE"
                                } else {
                                    "Sign In / Link Google Drive File"
                                },
                                fontFamily = buttonFont,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onLinkDriveExistingFile,
                                shape = RoundedCornerShape(buttonCorner),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (isNothing) "EXISTING FILE" else "Existing file",
                                    fontFamily = buttonFont,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = onPickGoogleAccount,
                                shape = RoundedCornerShape(buttonCorner),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = driveSyncState.accountEmail?.substringBefore('@')
                                        ?: if (isNothing) "ACCOUNT" else "Google account",
                                    fontFamily = buttonFont,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }

                        TextButton(
                            onClick = { showDriveOAuthPanel = !showDriveOAuthPanel },
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Text(
                                text = if (showDriveOAuthPanel) {
                                    "Hide Direct OAuth (drive.file) Sign-In"
                                } else {
                                    "Advanced: Direct Google OAuth Sign-In (drive.file)"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        if (showDriveOAuthPanel) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Optional: enter an Android Google Cloud OAuth Client ID (redirect URI: com.expenseless.app:/oauth2redirect) for direct silent drive.file sync without Android picker prompts.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = driveOAuthClientDraft,
                                    onValueChange = { driveOAuthClientDraft = it },
                                    label = { Text("OAuth Android Client ID") },
                                    placeholder = { Text("123456-abc.apps.googleusercontent.com") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(buttonCorner),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = { onStartGoogleDriveOAuth(driveOAuthClientDraft) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = WarmEmerald,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(buttonCorner),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (isNothing) "SIGN IN WITH GOOGLE" else "Sign In with Google (drive.file)",
                                        fontFamily = buttonFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onSyncDriveNow,
                                enabled = !driveSyncState.isSyncing,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WarmEmerald,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(buttonCorner),
                                modifier = Modifier.weight(1.4f)
                            ) {
                                if (driveSyncState.isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isNothing) "SYNCING..." else "Syncing...",
                                        fontFamily = buttonFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else {
                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isNothing) "SYNC NOW" else "Sync now",
                                        fontFamily = buttonFont,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onPickGoogleAccount,
                                shape = RoundedCornerShape(buttonCorner),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = driveSyncState.accountEmail?.substringBefore('@')
                                        ?: if (isNothing) "ACCOUNT" else "Account",
                                    fontFamily = buttonFont,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isNothing) "AUTO-SYNC ON CHANGES" else "Auto-Sync on Changes",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Automatically updates Expenseless_Finance_Brief.md ~3.5s after expenses, accounts, or portfolio updates.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = driveSyncState.autoSyncEnabled,
                                onCheckedChange = onToggleDriveAutoSync,
                                colors = SwitchDefaults.colors(checkedTrackColor = WarmEmerald)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onLinkDriveNewFile,
                                shape = RoundedCornerShape(buttonCorner),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (isNothing) "RELINK FILE" else "Change file",
                                    fontFamily = buttonFont,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = onDisconnectDrive,
                                shape = RoundedCornerShape(buttonCorner),
                                border = BorderStroke(1.dp, NothingRed.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = NothingRed),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isNothing) "DISCONNECT" else "Disconnect",
                                    fontFamily = buttonFont,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCopyGeminiGemPrompt,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = geminiAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(buttonCorner),
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isNothing) "COPY GEM PROMPT" else "Copy Gemini Gem Prompt",
                                fontFamily = buttonFont,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = { previewSnapshotMarkdown = onGenerateSnapshotPreview() },
                            shape = RoundedCornerShape(buttonCorner),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Text(
                                text = if (isNothing) "PREVIEW .MD" else "Preview Brief",
                                fontFamily = buttonFont,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }

                    Text(
                        text = "Setup in Gemini App (30s): 1) Link & Sync Expenseless_Finance_Brief.md above -> 2) Tap Copy Gemini Gem Prompt -> 3) In Gemini > Explore Gems > New Gem, paste the prompt & attach the Drive file.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // 8. Market Data Fallback (Optional Finnhub Key)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = null,
                    tint = WarmEmerald,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isNothing) "08 / MARKET DATA (FINNHUB)" else "Market Data (Optional Finnhub Key)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(cardCorner),
                color = if (isNothing) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Live watchlist quotes work keyless via Yahoo Finance. Optionally add a free Finnhub key as a secondary quote backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = finnhubKeyDraft,
                        onValueChange = { finnhubKeyDraft = it },
                        label = { Text(if (isNothing) "FINNHUB API KEY" else "Finnhub API key (optional)") },
                        placeholder = { Text("c...") },
                        singleLine = true,
                        visualTransformation = if (showFinnhubKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { showFinnhubKey = !showFinnhubKey }) {
                                Icon(
                                    imageVector = if (showFinnhubKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle Finnhub key visibility"
                                )
                            }
                        },
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (finnhubApiKey.isNotBlank() || finnhubKeyDraft.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    finnhubKeyDraft = ""
                                    onSaveFinnhubApiKey("")
                                },
                                shape = RoundedCornerShape(buttonCorner),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (isNothing) "CLEAR KEY" else "Clear key",
                                    fontFamily = buttonFont,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Button(
                            onClick = { onSaveFinnhubApiKey(finnhubKeyDraft) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WarmEmerald,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(buttonCorner),
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Text(
                                text = if (isNothing) "SAVE FINNHUB KEY" else "Save Finnhub key",
                                fontFamily = buttonFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // GROUP 4: DATA & HELP
            SetupHubGroupBanner(
                stepLabel = if (isNothing) "GROUP 04 // DATA, BACKUPS & HELP" else "Group 4 • Data, Backups & Help",
                subtitle = "Replay visual tour, import/export CSV, JSON backup & generic demo data",
                accent = WarmEmerald,
                isNothing = isNothing,
                modifier = Modifier.onGloballyPositioned { coords ->
                    sectionOffsets[SetupHubSection.DATA_HELP] = coords.positionInParent().y.toInt()
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onReplayFeatureTour,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(buttonCorner),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isNothing) "APP TOUR" else "Replay Tutorial",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        fontSize = 12.sp
                    )
                }
                OutlinedButton(
                    onClick = onReplayOnboarding,
                    shape = RoundedCornerShape(buttonCorner),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isNothing) "SETUP WIZARD" else "Setup Wizard",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        fontSize = 12.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onImportCsv,
                    shape = RoundedCornerShape(buttonCorner),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isNothing) "IMPORT CSV" else "Import CSV",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    shape = RoundedCornerShape(buttonCorner),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isNothing) "EXPORT CSV" else "Export CSV",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExportFullBackup,
                    shape = RoundedCornerShape(buttonCorner),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isNothing) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isNothing) "EXPORT JSON" else "Export JSON",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { showRestoreBackupConfirm = true },
                    shape = RoundedCornerShape(buttonCorner),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isNothing) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isNothing) "RESTORE JSON" else "Restore JSON",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            // v4.6.1: Encrypted ZIP (.exbak) Backup Bundle, Merchant Rules & Widgets/Automation Hub
            SettingsV461ExtrasCard(
                isNothing = isNothing,
                buttonCorner = buttonCorner,
                buttonFont = buttonFont
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRestoreSampleData,
                    shape = RoundedCornerShape(buttonCorner),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isNothing) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isNothing) "DEMO DATA" else "Load Demo Data",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = onClearAllData,
                    shape = RoundedCornerShape(buttonCorner),
                    border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isNothing) Color.Transparent else primaryAccent.copy(alpha = 0.08f),
                        contentColor = primaryAccent
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (isNothing) "CLEAR ALL" else "Clear all",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(cardCorner),
                color = WarmEmerald.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, WarmEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(WarmEmerald.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = WarmEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = WarmEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isNothing) {
                                    "LOCAL-FIRST & PRIVATE BY DEFAULT"
                                } else {
                                    "Local-First & Private by Default"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = WarmEmerald
                            )
                        }
                        Text(
                            text = "Your Room ledger, daily summary schedule & backups stay 100% on-device with zero telemetry. Internet is used only for live stock quotes, when you ask Gemini, or when you explicitly sync Expenseless_Finance_Brief.md to your personal Google Drive (drive.file).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showNotificationAppsPicker) {
        NotificationAppsPickerSheet(
            selectedPackages = notificationAllowedPackages,
            onTogglePackage = onToggleNotificationAllowedPackage,
            onResetToDefault = onResetNotificationAllowedPackages,
            onDismiss = { showNotificationAppsPicker = false }
        )
    }

    if (previewSnapshotMarkdown != null) {
        AlertDialog(
            onDismissRequest = { previewSnapshotMarkdown = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isNothing) "EXPENSELESS_FINANCE_BRIEF.MD" else "Snapshot Preview (Expenseless_Finance_Brief.md)",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = previewSnapshotMarkdown.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .height(340.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        previewSnapshotMarkdown = null
                        onSyncDriveNow()
                    },
                    enabled = driveSyncState.isConnected && !driveSyncState.isSyncing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmEmerald,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(buttonCorner)
                ) {
                    Text(
                        text = if (isNothing) "SYNC NOW" else "Sync Now",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { previewSnapshotMarkdown = null }) {
                    Text(
                        text = if (isNothing) "CLOSE" else "Close",
                        fontFamily = buttonFont
                    )
                }
            }
        )
    }

    if (showRestoreBackupConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreBackupConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isNothing) "RESTORE JSON BACKUP?" else "Restore JSON Backup?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Restoring from a JSON backup replaces your current transactions, cards, categories, accounts, internal transfers, income sources & entries, BNPL plans, subscriptions, loans, pay cycle settings, and tracked stocks.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreBackupConfirm = false
                        onRestoreFullBackup()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(buttonCorner)
                ) {
                    Text(
                        text = if (isNothing) "SELECT JSON FILE" else "Select JSON file",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreBackupConfirm = false }) {
                    Text(
                        text = if (isNothing) "CANCEL" else "Cancel",
                        fontFamily = buttonFont
                    )
                }
            }
        )
    }

    editingCard?.let { cardToEdit ->
        CardSettlementConfigDialog(
            card = cardToEdit,
            accounts = accounts,
            onSave = { updated ->
                onUpdateCard(updated)
                editingCard = null
            },
            onDismiss = { editingCard = null }
        )
    }

    renamingAccount?.let { accountToRename ->
        AlertDialog(
            onDismissRequest = { renamingAccount = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (isNothing) "RENAME ACCOUNT" else "Rename Account",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Update the display name for ${accountToRename.name} (${accountToRename.type}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = renameAccountDraft,
                        onValueChange = { renameAccountDraft = it },
                        label = { Text("Account Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(buttonCorner),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameAccount(accountToRename, renameAccountDraft)
                        renamingAccount = null
                    },
                    enabled = renameAccountDraft.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryAccent,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(buttonCorner)
                ) {
                    Text(if (isNothing) "SAVE" else "Save", fontFamily = buttonFont, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingAccount = null }) {
                    Text(if (isNothing) "CANCEL" else "Cancel", fontFamily = buttonFont)
                }
            }
        )
    }

    if (showAddCardDialog) {
        AddCardDialog(
            initialName = newCardName,
            accounts = accounts,
            onConfirm = { cardName, mode, cutoff, debitDay, linkedAccId, createAcc ->
                if (onAddCardConfigured != null) {
                    onAddCardConfigured(cardName, mode, cutoff, debitDay, linkedAccId, createAcc)
                } else {
                    onAddCard(cardName)
                }
                newCardName = ""
            },
            onDismiss = { showAddCardDialog = false }
        )
    }
}

@Composable
private fun SetupHubGroupBanner(
    stepLabel: String,
    subtitle: String,
    accent: Color,
    isNothing: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(if (isNothing) 8.dp else 14.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = stepLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                fontFamily = if (isNothing) FontFamily.Monospace else FontFamily.Default,
                color = accent
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RemovableNothingPill(
    label: String,
    isNothingTheme: Boolean,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(if (isNothingTheme) 6.dp else 999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isNothingTheme) label.uppercase() else label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Remove $label",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun CsvImportGuideDialog(
    onDismiss: () -> Unit,
    onDownloadTemplate: () -> Unit,
    onSelectCsvFile: () -> Unit
) {
    val isNothing = LocalIsNothingTheme.current
    val primaryAccent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val buttonCorner = if (isNothing) 8.dp else 14.dp
    val buttonFont = if (isNothing) FontFamily.Monospace else FontFamily.Default

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isNothing) "CSV IMPORT // FORMAT GUIDE" else "CSV Import Format Guide",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Prepare your CSV file using the following 6-column order:",
                    style = MaterialTheme.typography.bodySmall
                )

                Surface(
                    shape = RoundedCornerShape(if (isNothing) 8.dp else 14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "1. Date      (dd/MM/yyyy or yyyy-MM-dd)\n" +
                                "2. Place     (Merchant name)\n" +
                                "3. Comments  (Optional notes)\n" +
                                "4. Amount    (e.g. 65.00 or -75.00 for Refund)\n" +
                                "5. Card      (e.g. Debit Card, Visa, Credit Card)\n" +
                                "6. Category  (e.g. Groceries, Work & Reimbursable)",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                Text(
                    text = "• Header row: Optional (automatically detected & skipped if kept).\n" +
                        "• Separator: Semicolon (;) or Comma (,).\n" +
                        "• Unknown Cards or Categories are created automatically.\n" +
                        "• Negative amounts (e.g. -75.00) are treated as NDF / reimbursements.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = onDownloadTemplate,
                    shape = RoundedCornerShape(buttonCorner),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isNothing) {
                            Color.Transparent
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isNothing) "DOWNLOAD SAMPLE TEMPLATE" else "Download sample template",
                        fontFamily = buttonFont,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onSelectCsvFile()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = primaryAccent,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(buttonCorner)
            ) {
                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isNothing) "SELECT CSV FILE" else "Select CSV file",
                    fontFamily = buttonFont,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = if (isNothing) "CANCEL" else "Cancel",
                    fontFamily = buttonFont
                )
            }
        }
    )
}

@Composable
private fun ThemeOptionCard(
    emoji: String,
    title: String,
    subtitle: String,
    badgeText: String?,
    badgeColor: Color,
    swatchColors: List<Color>,
    swatchBorderColor: Color?,
    isSelected: Boolean,
    isNothingTheme: Boolean,
    onClick: () -> Unit
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val borderColor = if (isSelected) activeColor else MaterialTheme.colorScheme.outline
    val containerColor = if (isSelected) MaterialTheme.colorScheme.outlineVariant else Color.Transparent

    Surface(
        shape = RoundedCornerShape(if (isNothingTheme) 10.dp else 16.dp),
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(colors = swatchColors))
                        .then(
                            if (swatchBorderColor != null) {
                                Modifier.border(1.dp, swatchBorderColor, RoundedCornerShape(12.dp))
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = emoji, fontSize = 18.sp)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (badgeText != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = badgeColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = badgeText,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(18.dp)
                    .border(
                        width = 2.dp,
                        color = if (isSelected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(activeColor)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsV461ExtrasCard(
    isNothing: Boolean,
    buttonCorner: androidx.compose.ui.unit.Dp,
    buttonFont: FontFamily
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) {
        context.getSharedPreferences(com.expenseless.app.data.PreferencesKeys.PREFS_NAME, android.content.Context.MODE_PRIVATE)
    }
    var statusText by remember { mutableStateOf<String?>(null) }
    var showEncryptDialog by remember { mutableStateOf(false) }
    var showRestorePassDialog by remember { mutableStateOf(false) }
    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var passphrase by remember { mutableStateOf("") }
    var passphraseConfirm by remember { mutableStateOf("") }
    var includeReceipts by remember { mutableStateOf(true) }
    var showMerchantRulesSheet by remember { mutableStateOf(false) }
    var activeRuleCount by remember { mutableStateOf(0) }
    var maskWidgets by remember { mutableStateOf(prefs.getBoolean(com.expenseless.app.data.PreferencesKeys.WIDGET_MASK_AMOUNTS, false)) }
    var sparklineMetric by remember { mutableStateOf(prefs.getString(com.expenseless.app.data.PreferencesKeys.WIDGET_SPARKLINE_METRIC, "NET_WORTH") ?: "NET_WORTH") }
    var showUris by remember { mutableStateOf(false) }

    val receiptsDir = remember(context) { java.io.File(context.filesDir, "receipts") }
    val receiptStats = remember(receiptsDir, statusText) {
        val files = receiptsDir.listFiles()?.filter { it.isFile } ?: emptyList()
        val totalMb = files.sumOf { it.length() } / (1024.0 * 1024.0)
        files.size to String.format(Locale.US, "%.1f MB", totalMb)
    }

    LaunchedEffect(showMerchantRulesSheet) {
        activeRuleCount = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.expenseless.app.data.AppDatabase.getInstance(context).merchantRuleDao().getAll().count { it.isEnabled }
        }
    }

    if (showMerchantRulesSheet) {
        com.expenseless.app.ui.sheets.MerchantRulesSheetHost(onDismiss = { showMerchantRulesSheet = false })
    }

    val exportExbakLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val pwdChars = passphrase.toCharArray().takeIf { it.isNotEmpty() }
                try {
                    val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val db = com.expenseless.app.data.AppDatabase.getInstance(context)
                        val dao = db.expenseDao()
                        val snapshot = com.expenseless.app.data.AppBackupSnapshot(
                            cycleSetting = dao.getCycleSettingOnce(),
                            cards = dao.getAllCardsOnce(),
                            categories = dao.getAllCategoriesOnce(),
                            installmentPlans = dao.getAllInstallmentPlansOnce(),
                            installmentSlices = dao.getAllInstallmentSlicesOnce(),
                            subscriptions = dao.getAllSubscriptionsOnce(),
                            loans = dao.getAllLoansOnce(),
                            transactions = dao.getAllTransactionEntitiesOnce(),
                            incomeSources = dao.getAllIncomeSourcesOnce(),
                            trackedStocks = dao.getAllTrackedStocksOnce(),
                            accounts = dao.getAllAccountsOnce(),
                            accountTransfers = dao.getAllAccountTransfersOnce(),
                            incomeEntries = dao.getAllIncomeEntriesOnce(),
                            netWorthSnapshots = dao.getAllNetWorthSnapshotsOnce(),
                            taxMilestones = dao.getAllTaxMilestonesOnce(),
                            rentalProperties = dao.getAllRentalPropertiesOnce(),
                            merchantRules = db.merchantRuleDao().getAll(),
                            savedSearchFilters = db.savedFilterDao().getAll(),
                            receiptAttachments = db.receiptDao().getAllOnce(),
                            pendingBankDetections = db.pendingDetectionDao().getAllOnce(),
                            categoryEnvelopes = db.envelopeDao().getAllOnce(),
                            envelopeCycleSnapshots = db.envelopeDao().getAllSnapshotsOnce(),
                            impulseItems = db.impulseDao().getAllOnce(),
                            mileageEntries = db.mileageDao().getAllOnce(),
                            fxRatesCache = db.fxRateDao().getAllOnce(),
                            splitGroups = db.splitLedgerDao().getAllGroupsOnce(),
                            splitParticipants = db.splitLedgerDao().getAllParticipantsOnce(),
                            splitLedgerEntries = db.splitLedgerDao().getAllEntriesOnce(),
                            statementImportBatches = db.statementImportDao().getBatchesOnce(),
                            accountReconciliations = db.statementImportDao().getAllReconciliationsOnce(),
                            savingsGoals = db.savingsGoalDao().getAllGoalsOnce(),
                            savingsGoalContributions = db.savingsGoalDao().getAllContributionsOnce(),
                            salaryProfiles = listOfNotNull(db.salaryProfileDao().getProfileOnce()),
                            dividendEntries = db.dividendDao().getAllDividendsOnce()
                        )
                        val receiptFiles = if (includeReceipts) {
                            receiptsDir.listFiles()?.filter { it.isFile } ?: emptyList()
                        } else emptyList()
                        val bytes = com.expenseless.app.data.EncryptedBackupBundleManager.createBundleFromSnapshot(
                            snapshot = snapshot,
                            receiptFiles = receiptFiles,
                            appVersion = "5.3.0",
                            schemaVersion = com.expenseless.app.data.AppBackupManager.CURRENT_SCHEMA_VERSION,
                            passphrase = pwdChars
                        )
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        bytes.size
                    }
                    statusText = "Saved .exbak bundle (${result / 1024} KB)"
                } catch (e: Exception) {
                    statusText = "Export failed: ${e.message}"
                } finally {
                    pwdChars?.fill('\u0000')
                    passphrase = ""
                    passphraseConfirm = ""
                }
            }
        }
    }

    val importExbakLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                } ?: return@launch
                if (com.expenseless.app.data.EncryptedBackupBundleManager.isEncryptedBundle(bytes)) {
                    pendingRestoreBytes = bytes
                    passphrase = ""
                    showRestorePassDialog = true
                } else {
                    try {
                        val json = if (com.expenseless.app.data.EncryptedBackupBundleManager.isZipBundle(bytes)) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                com.expenseless.app.data.EncryptedBackupBundleManager.unpackBundle(bytes, receiptsDir, null).backupJson
                            }
                        } else String(bytes, Charsets.UTF_8)
                        val parsed = com.expenseless.app.data.AppBackupManager.importJson(json)
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            restoreFullSnapshotToDb(context, parsed)
                        }
                        statusText = "Restored backup v${parsed.schemaVersion} (${parsed.transactions.size} tx, ${parsed.savingsGoals.size} goals)"
                    } catch (e: Exception) {
                        statusText = "Restore failed: ${e.message}"
                    }
                }
            }
        }
    }

    if (showEncryptDialog) {
        AlertDialog(
            onDismissRequest = { showEncryptDialog = false },
            title = { Text("Export .exbak Bundle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = includeReceipts, onCheckedChange = { includeReceipts = it })
                        Text("Include receipts (${receiptStats.first} files · ${receiptStats.second})", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Passphrase (optional, AES-256-GCM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = passphraseConfirm,
                        onValueChange = { passphraseConfirm = it },
                        label = { Text("Confirm passphrase") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (passphrase.isNotEmpty()) {
                        val strength = when {
                            passphrase.length >= 12 -> "Strong"
                            passphrase.length >= 8 -> "Medium"
                            else -> "Weak"
                        }
                        Text("Strength: $strength · Lost passphrases cannot be recovered.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (passphrase != passphraseConfirm) {
                            statusText = "Passphrases do not match"
                            return@Button
                        }
                        showEncryptDialog = false
                        exportExbakLauncher.launch("expenseless_backup_v4.6.1.exbak")
                    }
                ) { Text("Export") }
            },
            dismissButton = {
                TextButton(onClick = { showEncryptDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRestorePassDialog) {
        AlertDialog(
            onDismissRequest = { showRestorePassDialog = false },
            title = { Text("Decrypt .exbak Backup") },
            text = {
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Backup passphrase") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val bytes = pendingRestoreBytes ?: return@Button
                    val pwdChars = passphrase.toCharArray()
                    showRestorePassDialog = false
                    scope.launch {
                        try {
                            val unpacked = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                com.expenseless.app.data.EncryptedBackupBundleManager.unpackBundle(bytes, receiptsDir, pwdChars)
                            }
                            val parsed = com.expenseless.app.data.AppBackupManager.importJson(unpacked.backupJson)
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                restoreFullSnapshotToDb(context, parsed)
                            }
                            statusText = "Restored v${parsed.schemaVersion}: ${parsed.transactions.size} tx, ${unpacked.restoredReceiptFiles} receipts"
                        } catch (e: Exception) {
                            statusText = "Decrypt failed: ${e.message}"
                        } finally {
                            pwdChars.fill('\u0000')
                            passphrase = ""
                            pendingRestoreBytes = null
                        }
                    }
                }) { Text("Unlock") }
            },
            dismissButton = { TextButton(onClick = { showRestorePassDialog = false }) { Text("Cancel") } }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Encrypted ZIP Backup (.exbak)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { showEncryptDialog = true },
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isNothing) "EXPORT .EXBAK" else "Export .exbak", fontFamily = buttonFont, maxLines = 1)
            }
            OutlinedButton(
                onClick = { importExbakLauncher.launch(arrayOf("*/*")) },
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isNothing) "CHECK .EXBAK" else "Restore .exbak", fontFamily = buttonFont, maxLines = 1)
            }
        }
        Text(
            text = "Receipts folder: ${receiptStats.first} files · ${receiptStats.second} · Backup schema v${com.expenseless.app.data.AppBackupManager.CURRENT_SCHEMA_VERSION} (${com.expenseless.app.data.AppDatabase.TABLE_COUNT} tables)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        statusText?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }

        // v5.0.0 Connected Devices & E2EE Sync Status Card
        val e2eeSpacesState = remember { mutableStateOf(emptyList<com.expenseless.app.data.E2eeSyncSpaceEntity>()) }
        val driveLinkedState = remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            e2eeSpacesState.value = com.expenseless.app.data.AppDatabase.getInstance(context).e2eeSyncDao().getAllSpacesOnce()
            driveLinkedState.value = com.expenseless.app.data.GoogleDriveSyncManager(context).getValidAccessToken() != null
        }
        com.expenseless.app.ui.screens.settings.SettingsConnectedDevicesCard(
            e2eeSpaceCount = e2eeSpacesState.value.size,
            e2eeSyncedCount = e2eeSpacesState.value.count { it.syncStatus == "SYNCED" },
            driveLinked = driveLinkedState.value,
            onOpenSplits = {
                statusText = "Open Hubs → Couple & Group Splits to manage E2EE partner spaces."
            }
        )
        com.expenseless.app.ui.screens.settings.SettingsSecuritySummaryCard(
            backupSchemaVersion = com.expenseless.app.data.AppBackupManager.CURRENT_SCHEMA_VERSION,
            dbVersion = com.expenseless.app.data.AppDatabase.DB_VERSION
        )

        // Merchant Rules Shortcut
        OutlinedButton(
            onClick = { showMerchantRulesSheet = true },
            shape = RoundedCornerShape(buttonCorner),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isNothing) "MERCHANT RULES ($activeRuleCount ACTIVE)" else "Merchant Rules ($activeRuleCount active)", fontFamily = buttonFont)
        }

        // Widgets & Automation Hub
        Text(
            text = if (isNothing) "WIDGETS & AUTOMATION" else "Widgets & Automation",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
        var showWifiCompanionInSettings by remember { mutableStateOf(false) }
        var showNfcQuickLogInSettings by remember { mutableStateOf(false) }
        if (showWifiCompanionInSettings) {
            com.expenseless.app.ui.sheets.WifiCompanionSheet(
                snapshotProvider = {
                    com.expenseless.app.domain.CompanionDashboardSnapshot(
                        cycleLabel = "Local Snapshot",
                        currencySymbol = "€"
                    )
                },
                onDismiss = { showWifiCompanionInSettings = false }
            )
        }
        if (showNfcQuickLogInSettings) {
            com.expenseless.app.ui.sheets.NfcQuickLogSheet(
                onDismiss = { showNfcQuickLogInSettings = false }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showWifiCompanionInSettings = true },
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isNothing) "WI-FI WEB" else "Wi-Fi Companion", fontFamily = buttonFont, maxLines = 1)
            }
            OutlinedButton(
                onClick = { showNfcQuickLogInSettings = true },
                shape = RoundedCornerShape(buttonCorner),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isNothing) "NFC TAGS" else "NFC Quick-Log", fontFamily = buttonFont, maxLines = 1)
            }
        }
        val pinWidget: (Class<*>) -> Unit = { cls ->
            val mgr = android.appwidget.AppWidgetManager.getInstance(context)
            if (mgr.isRequestPinAppWidgetSupported) {
                mgr.requestPinAppWidget(android.content.ComponentName(context, cls), null, null)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = false, onClick = { pinWidget(com.expenseless.app.widget.ExpenselessWidgetProvider::class.java) }, label = { Text("+ Safe Allowance") })
            FilterChip(selected = false, onClick = { pinWidget(com.expenseless.app.widget.QuickLogWidgetProvider::class.java) }, label = { Text("+ Quick-Log") })
            FilterChip(selected = false, onClick = { pinWidget(com.expenseless.app.widget.EnvelopesWidgetProvider::class.java) }, label = { Text("+ Envelopes") })
            FilterChip(selected = false, onClick = { pinWidget(com.expenseless.app.widget.NetWorthSparklineWidgetProvider::class.java) }, label = { Text("+ Net Worth") })
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Mask amounts on home widgets", style = MaterialTheme.typography.bodySmall)
            Switch(
                checked = maskWidgets,
                onCheckedChange = {
                    maskWidgets = it
                    prefs.edit().putBoolean(com.expenseless.app.data.PreferencesKeys.WIDGET_MASK_AMOUNTS, it).apply()
                    com.expenseless.app.widget.WidgetCoordinator.updateAllWidgets(context)
                }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = sparklineMetric == "NET_WORTH",
                onClick = {
                    sparklineMetric = "NET_WORTH"
                    prefs.edit().putString(com.expenseless.app.data.PreferencesKeys.WIDGET_SPARKLINE_METRIC, "NET_WORTH").apply()
                    com.expenseless.app.widget.WidgetCoordinator.updateAllWidgets(context)
                },
                label = { Text("Sparkline: Net Worth") }
            )
            FilterChip(
                selected = sparklineMetric == "CYCLE_SPEND",
                onClick = {
                    sparklineMetric = "CYCLE_SPEND"
                    prefs.edit().putString(com.expenseless.app.data.PreferencesKeys.WIDGET_SPARKLINE_METRIC, "CYCLE_SPEND").apply()
                    com.expenseless.app.widget.WidgetCoordinator.updateAllWidgets(context)
                },
                label = { Text("Cycle Spend") }
            )
        }
        TextButton(onClick = { showUris = !showUris }) {
            Text(if (showUris) "Hide Routine URIs" else "Show Tasker / Routine URIs")
        }
        if (showUris) {
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            listOf(
                "com.expenseless.app://quick-add?amount=15&place=Lunch",
                "com.expenseless.app://voice-add",
                "com.expenseless.app://scan-receipt",
                "com.expenseless.app://travel-fx?enabled=true",
                "com.expenseless.app://calendar"
            ).forEach { uri ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(uri, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1)
                    TextButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(uri)) }) { Text("Copy") }
                }
            }
        }
    }
}

private suspend fun restoreFullSnapshotToDb(
    context: android.content.Context,
    snapshot: com.expenseless.app.data.AppBackupSnapshot
) {
    val db = com.expenseless.app.data.AppDatabase.getInstance(context)
    val dao = db.expenseDao()
    db.withTransaction {
        snapshot.cycleSetting?.let { dao.upsertCycleSetting(it) }
        if (snapshot.accounts.isNotEmpty()) {
            dao.deleteAllAccounts()
            dao.insertAccounts(snapshot.accounts)
        }
        if (snapshot.cards.isNotEmpty()) {
            dao.deleteAllCards()
            dao.insertCards(snapshot.cards)
        }
        if (snapshot.categories.isNotEmpty()) {
            dao.deleteAllCategories()
            dao.insertCategories(snapshot.categories)
        }
        dao.deleteAllInstallmentSlices()
        dao.deleteAllInstallmentPlans()
        if (snapshot.installmentPlans.isNotEmpty()) dao.insertInstallmentPlans(snapshot.installmentPlans)
        if (snapshot.installmentSlices.isNotEmpty()) dao.insertInstallmentSlices(snapshot.installmentSlices)
        dao.deleteAllSubscriptions()
        if (snapshot.subscriptions.isNotEmpty()) dao.insertSubscriptions(snapshot.subscriptions)
        dao.deleteAllLoans()
        if (snapshot.loans.isNotEmpty()) dao.insertLoans(snapshot.loans)
        dao.deleteAllTransactions()
        if (snapshot.transactions.isNotEmpty()) dao.insertTransactions(snapshot.transactions)
        dao.deleteAllIncomeSources()
        if (snapshot.incomeSources.isNotEmpty()) dao.insertIncomeSources(snapshot.incomeSources)
        dao.deleteAllTrackedStocks()
        if (snapshot.trackedStocks.isNotEmpty()) dao.insertTrackedStocks(snapshot.trackedStocks)
        dao.deleteAllAccountTransfers()
        if (snapshot.accountTransfers.isNotEmpty()) dao.insertAccountTransfers(snapshot.accountTransfers)
        dao.deleteAllIncomeEntries()
        if (snapshot.incomeEntries.isNotEmpty()) dao.insertIncomeEntries(snapshot.incomeEntries)
        dao.deleteAllNetWorthSnapshots()
        if (snapshot.netWorthSnapshots.isNotEmpty()) dao.insertNetWorthSnapshots(snapshot.netWorthSnapshots)
        dao.deleteAllTaxMilestones()
        if (snapshot.taxMilestones.isNotEmpty()) dao.insertTaxMilestones(snapshot.taxMilestones)
        dao.deleteAllRentalProperties()
        if (snapshot.rentalProperties.isNotEmpty()) dao.insertRentalProperties(snapshot.rentalProperties)

        db.merchantRuleDao().clearAll()
        if (snapshot.merchantRules.isNotEmpty()) db.merchantRuleDao().insertAll(snapshot.merchantRules)
        db.savedFilterDao().clearAll()
        if (snapshot.savedSearchFilters.isNotEmpty()) db.savedFilterDao().insertAll(snapshot.savedSearchFilters)
        db.receiptDao().clearAll()
        if (snapshot.receiptAttachments.isNotEmpty()) db.receiptDao().insertAll(snapshot.receiptAttachments)
        db.pendingDetectionDao().clearAll()
        if (snapshot.pendingBankDetections.isNotEmpty()) db.pendingDetectionDao().insertAll(snapshot.pendingBankDetections)
        db.envelopeDao().clearAllSnapshots()
        db.envelopeDao().clearAll()
        if (snapshot.categoryEnvelopes.isNotEmpty()) db.envelopeDao().insertAll(snapshot.categoryEnvelopes)
        if (snapshot.envelopeCycleSnapshots.isNotEmpty()) db.envelopeDao().insertAllSnapshots(snapshot.envelopeCycleSnapshots)
        db.impulseDao().clearAll()
        if (snapshot.impulseItems.isNotEmpty()) db.impulseDao().insertAll(snapshot.impulseItems)
        db.mileageDao().clearAll()
        if (snapshot.mileageEntries.isNotEmpty()) db.mileageDao().insertAll(snapshot.mileageEntries)
        db.fxRateDao().clearAll()
        if (snapshot.fxRatesCache.isNotEmpty()) db.fxRateDao().insertAll(snapshot.fxRatesCache)
        db.splitLedgerDao().clearAllEntries()
        db.splitLedgerDao().clearAllParticipants()
        db.splitLedgerDao().clearAllGroups()
        if (snapshot.splitGroups.isNotEmpty()) db.splitLedgerDao().insertAllGroups(snapshot.splitGroups)
        if (snapshot.splitParticipants.isNotEmpty()) db.splitLedgerDao().insertAllParticipants(snapshot.splitParticipants)
        if (snapshot.splitLedgerEntries.isNotEmpty()) db.splitLedgerDao().insertAllEntries(snapshot.splitLedgerEntries)
        db.statementImportDao().clearAllBatches()
        db.statementImportDao().clearAllReconciliations()
        if (snapshot.statementImportBatches.isNotEmpty()) db.statementImportDao().insertAllBatches(snapshot.statementImportBatches)
        if (snapshot.accountReconciliations.isNotEmpty()) db.statementImportDao().insertAllReconciliations(snapshot.accountReconciliations)
        db.savingsGoalDao().clearAllContributions()
        db.savingsGoalDao().clearAllGoals()
        if (snapshot.savingsGoals.isNotEmpty()) db.savingsGoalDao().insertAllGoals(snapshot.savingsGoals)
        if (snapshot.savingsGoalContributions.isNotEmpty()) db.savingsGoalDao().insertAllContributions(snapshot.savingsGoalContributions)
        db.e2eeSyncDao().clearAllSpaces()
        if (snapshot.e2eeSyncSpaces.isNotEmpty()) db.e2eeSyncDao().insertAllSpaces(snapshot.e2eeSyncSpaces)
        snapshot.salaryProfiles.firstOrNull()?.let { db.salaryProfileDao().upsertProfile(it) }
        db.dividendDao().deleteAllDividends()
        if (snapshot.dividendEntries.isNotEmpty()) db.dividendDao().insertDividends(snapshot.dividendEntries)
    }
    com.expenseless.app.widget.WidgetCoordinator.updateAllWidgets(context)
}
