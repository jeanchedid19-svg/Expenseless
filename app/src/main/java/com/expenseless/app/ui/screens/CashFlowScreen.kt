package com.expenseless.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.AccountTransferEntity
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.domain.AccountLiquiditySummary
import com.expenseless.app.domain.CashFlowForecastEngine
import com.expenseless.app.domain.CashFlowForecastSummary
import com.expenseless.app.domain.CashFlowTimelineItem
import com.expenseless.app.domain.DeferredCardStatementSummary
import com.expenseless.app.domain.DriveSyncState
import com.expenseless.app.domain.QuinzaineCapStatus
import com.expenseless.app.domain.QuinzaineOptimizationReport
import com.expenseless.app.domain.QuinzaineOptimizerCalculator
import com.expenseless.app.domain.RentalHubSummary
import com.expenseless.app.domain.SavingsInterestSummary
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CashFlowScreen(
    forecastSummary: CashFlowForecastSummary,
    accounts: List<AccountEntity>,
    cards: List<CardEntity> = emptyList(),
    transfers: List<AccountTransferEntity>,
    incomeEntries: List<IncomeEntryEntity>,
    incomeSources: List<IncomeSourceEntity> = emptyList(),
    currencySymbol: String,
    onAddAccountClick: () -> Unit,
    onEditAccountClick: (AccountEntity) -> Unit,
    onReconcileAccountClick: (AccountEntity) -> Unit,
    onEditCardLinkClick: (CardEntity) -> Unit = {},
    onOpenTransferClick: () -> Unit,
    onDeleteTransferClick: (AccountTransferEntity) -> Unit,
    onSettleStatementClick: (DeferredCardStatementSummary) -> Unit,
    onOpenManageIncomeSources: () -> Unit,
    onOpenPaydayRoutineClick: () -> Unit = {},
    onAddOneOffIncomeClick: () -> Unit,
    onEditExpectedIncomeClick: (IncomeEntryEntity) -> Unit = {},
    onMarkIncomeReceivedClick: (IncomeEntryEntity) -> Unit,
    onRevertIncomeClick: (IncomeEntryEntity) -> Unit,
    onSkipIncomeClick: (IncomeEntryEntity) -> Unit,
    onOpenSettings: () -> Unit,
    driveSyncState: DriveSyncState = DriveSyncState(),
    onSyncDriveNow: () -> Unit = {},
    savingsInterestSummaries: Map<String, SavingsInterestSummary> = emptyMap(),
    onTogglePrivacyBlur: () -> Unit = {},
    rentalHubSummary: RentalHubSummary = RentalHubSummary(),
    onOpenRentalHub: () -> Unit = {},
    quinzaineReport: QuinzaineOptimizationReport? = null,
    wealthAssetBreakdown: WealthAssetBreakdown = WealthAssetBreakdown()
) {
    val isNothing = LocalIsNothingTheme.current
    val primaryAccent = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    val cardCorner = if (isNothing) 12.dp else 20.dp
    val buttonCorner = if (isNothing) 8.dp else 14.dp
    val titleFont = if (isNothing) FontFamily.Monospace else FontFamily.SansSerif
    val accountMap = remember(accounts) { accounts.associateBy { it.id } }
    val incomeSourceMap = remember(incomeSources) { incomeSources.associateBy { it.id } }
    val unlinkedCardList = remember(cards, accounts) {
        CashFlowForecastEngine.unlinkedCards(cards, accounts)
    }

    var showAllIncomes by remember { mutableStateOf(false) }
    var showBillCalendarSheet by remember { mutableStateOf(false) }
    if (showBillCalendarSheet) {
        com.expenseless.app.ui.sheets.BillCalendarSheet(onDismiss = { showBillCalendarSheet = false })
    }
    val today = remember { LocalDate.now() }
    val todayEpoch = today.toEpochDay()
    val displayedIncomeEntries = remember(incomeEntries, showAllIncomes, todayEpoch) {
        if (showAllIncomes) {
            incomeEntries.take(24)
        } else {
            val expectedUpcoming = incomeEntries
                .filter { it.status == "EXPECTED" && it.expectedDateEpochDay >= todayEpoch - 31 }
                .sortedBy { it.expectedDateEpochDay }
                .take(5)
            val recentReceived = incomeEntries
                .filter { it.status == "RECEIVED" }
                .sortedByDescending { it.receivedDateEpochDay ?: it.expectedDateEpochDay }
                .take(3)
            (expectedUpcoming + recentReceived)
                .distinctBy { it.id }
                .sortedBy { it.expectedDateEpochDay }
        }
    }

    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val effectiveQuinzaine = quinzaineReport ?: remember(accounts, transfers) {
        QuinzaineOptimizerCalculator.computeReport(accounts, transfers)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 164.dp + navBarBottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isNothing) "CASH FLOW // ACCOUNTS" else "Cash Flow & Accounts",
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isNothing) {
                            "LIQUIDITY • DEFERRED DEBITS • EXPECTED INFLOWS"
                        } else {
                            "Balances, deferred card debits & paycheck timeline"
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

        // Timeline | Calendar segmented toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showBillCalendarSheet,
                    onClick = { showBillCalendarSheet = false },
                    label = { Text(if (isNothing) "TIMELINE" else "Timeline") }
                )
                FilterChip(
                    selected = showBillCalendarSheet,
                    onClick = { showBillCalendarSheet = true },
                    label = { Text(if (isNothing) "BILL CALENDAR" else "Bill Calendar") }
                )
            }
        }

        // Quinzaine & Regulated Cap Optimizer Card (v5.3.0)
        if (effectiveQuinzaine.meters.isNotEmpty()) {
            item(key = "quinzaine_optimizer_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(cardCorner),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (effectiveQuinzaine.isNudgeDay) WarmAmber else MaterialTheme.colorScheme.outline
                    )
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
                                text = if (isNothing) "QUINZAINE & CAP OPTIMIZER" else "Quinzaine & Cap Optimizer",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Cutoff in ${effectiveQuinzaine.daysUntilDepositCutoff}d",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (effectiveQuinzaine.isNudgeDay) WarmAmber else WarmEmerald
                            )
                        }
                        effectiveQuinzaine.nudgeHeadline?.let { headline ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = WarmAmber.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = headline,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WarmAmber,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        effectiveQuinzaine.meters.forEach { meter ->
                            val barColor = when (meter.status) {
                                QuinzaineCapStatus.OVER_CAP, QuinzaineCapStatus.AT_CAP -> WarmCoral
                                QuinzaineCapStatus.NEAR_CAP -> WarmAmber
                                QuinzaineCapStatus.OPEN -> WarmEmerald
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${meter.accountName} (${meter.accountType.replace("_", " ")})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${formatMaskedAmount(meter.currentAmount, currencySymbol)} / ${formatMaskedAmount(meter.legalCap, currencySymbol)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { meter.fillFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Text(
                                    text = meter.timingHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact Google Drive & Gemini Snapshot Sync Pill
        item {
            val isDriveConnected = driveSyncState.isConnected
            val lastSyncText = remember(driveSyncState.lastSyncedEpochMs) {
                driveSyncState.lastSyncedEpochMs?.let { ts ->
                    DateTimeFormatter.ofPattern("dd MMM HH:mm", Locale.getDefault())
                        .withZone(ZoneId.systemDefault())
                        .format(Instant.ofEpochMilli(ts))
                }
            }
            Surface(
                shape = RoundedCornerShape(if (isNothing) 10.dp else 14.dp),
                color = if (isDriveConnected) {
                    WarmEmerald.copy(alpha = 0.10f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                },
                border = BorderStroke(
                    1.dp,
                    if (isDriveConnected) WarmEmerald.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isDriveConnected) { onOpenSettings() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isDriveConnected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = if (isDriveConnected) WarmEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isDriveConnected) {
                                val target = driveSyncState.linkedFileName ?: "Expenseless_Finance_Brief.md"
                                val syncLabel = lastSyncText?.let { "Synced $it" } ?: "Ready to sync"
                                "$target • $syncLabel"
                            } else {
                                if (isNothing) "LINK GOOGLE DRIVE // GEMINI CFO" else "Link Google Drive for Gemini App"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isDriveConnected) WarmEmerald else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (isDriveConnected) {
                        TextButton(
                            onClick = onSyncDriveNow,
                            enabled = !driveSyncState.isSyncing
                        ) {
                            if (driveSyncState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = WarmEmerald
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Sync Drive now",
                                    tint = WarmEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isNothing) "SYNC" else "Sync",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmEmerald
                                )
                            }
                        }
                    } else {
                        Text(
                            text = if (isNothing) "SETUP" else "Setup",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = primaryAccent
                        )
                    }
                }
            }
        }

        // Hero True Free Cash & Net Liquidity Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(cardCorner),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = if (isNothing) 1.dp else 1.5.dp,
                    color = if (forecastSummary.totalTrueFreeCash >= 0.0) {
                        MaterialTheme.colorScheme.outline
                    } else {
                        WarmCoral.copy(alpha = 0.7f)
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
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
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = null,
                                tint = primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isNothing) "TRUE FREE CASH TODAY" else "True Free Cash Today",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = WarmIndigo.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Net ${formatMaskedAmount(forecastSummary.totalLiquidNetWorth, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = WarmIndigo,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = formatMaskedAmount(forecastSummary.totalTrueFreeCash, currencySymbol),
                        style = MaterialTheme.typography.headlineLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = if (forecastSummary.totalTrueFreeCash >= 0.0) WarmEmerald else WarmCoral
                    )

                    Text(
                        text = "Checking balance minus unsettled deferred cards, remaining scheduled immediate bills & operating buffer.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LiquidityPill(
                            label = "Checking ${formatMaskedAmount(forecastSummary.checkingTotal, currencySymbol)}",
                            accent = WarmIndigo
                        )
                        LiquidityPill(
                            label = "Savings ${formatMaskedAmount(forecastSummary.savingsTotal, currencySymbol)}",
                            accent = WarmEmerald
                        )
                        LiquidityPill(
                            label = "Deferred -${formatMaskedAmount(forecastSummary.totalUnsettledDeferred, currencySymbol)}",
                            accent = WarmCoral
                        )
                        if (forecastSummary.voucherTotal > 0.0) {
                            LiquidityPill(
                                label = "Vouchers ${formatMaskedAmount(forecastSummary.voucherTotal, currencySymbol)}",
                                accent = WarmAmber
                            )
                        }
                    }
                }
            }
        }

        // Unlinked Cards Quick-Action Banner
        if (unlinkedCardList.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(cardCorner),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CreditCard,
                                contentDescription = null,
                                tint = WarmAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isNothing) {
                                    "UNLINKED CARDS (${unlinkedCardList.size})"
                                } else {
                                    "Unlinked Cards (${unlinkedCardList.size})"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = titleFont,
                                fontWeight = FontWeight.Bold,
                                color = WarmAmber
                            )
                        }
                        Text(
                            text = "Tap any card below to link it to an account, adjust cutoff/debit timing, or keep it track-only.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            unlinkedCardList.forEach { card ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onEditCardLinkClick(card) },
                                    label = { Text("${card.name} · Tap to link") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Accounts & Vaults Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNothing) "ACCOUNTS & VAULTS (${accounts.size})" else "Accounts & Vaults",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onOpenTransferClick,
                        shape = RoundedCornerShape(buttonCorner),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isNothing) "TRANSFER" else "Transfer",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = onAddAccountClick,
                        shape = RoundedCornerShape(buttonCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryAccent,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isNothing) "ACCOUNT" else "Account",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Account Cards
        items(forecastSummary.accountSummaries, key = { it.account.id }) { accSummary ->
            val linkedCards = remember(cards, accSummary.account.id) {
                CashFlowForecastEngine.cardsLinkedToAccount(accSummary.account.id, cards)
            }
            AccountVaultCard(
                summary = accSummary,
                linkedCards = linkedCards,
                savingsInterestSummary = savingsInterestSummaries[accSummary.account.id],
                currencySymbol = currencySymbol,
                isNothing = isNothing,
                cardCorner = cardCorner,
                buttonCorner = buttonCorner,
                titleFont = titleFont,
                onReconcile = { onReconcileAccountClick(accSummary.account) },
                onEdit = { onEditAccountClick(accSummary.account) },
                onCardClick = onEditCardLinkClick,
                convertedEurBalance = wealthAssetBreakdown.convertedAccounts[accSummary.account.id]?.convertedEurBalance
            )
        }

        // Suivi Locatif (Rental Property Hub) Trigger Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenRentalHub() },
                shape = RoundedCornerShape(cardCorner),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isNothing) "SUIVI LOCATIF // RENTAL PROPERTIES" else "Rental Property Hub (Suivi Locatif)",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold
                        )
                        val subtitle = if (rentalHubSummary.properties.isEmpty()) {
                            "Track rent inflows, mortgage, condo fees, taxe foncière & yield %"
                        } else {
                            val sign = if (rentalHubSummary.totalMonthlyNetCashFlow >= 0.0) "+" else ""
                            "${rentalHubSummary.activeCount} active • Net $sign${formatMaskedAmount(rentalHubSummary.totalMonthlyNetCashFlow, currencySymbol)}/mo • Yield ${String.format(Locale.US, "%.2f%%", rentalHubSummary.averageNetYieldPercent)}"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Open ->",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = primaryAccent
                    )
                }
            }
        }

        // Deferred Card Statements Section
        if (forecastSummary.deferredStatements.isNotEmpty()) {
            item {
                Text(
                    text = if (isNothing) "DEFERRED CARD STATEMENTS" else "Deferred Card Statements",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
            }

            items(
                forecastSummary.deferredStatements,
                key = { "stmt_${it.card.id}_${it.statementEndEpochDay}" }
            ) { stmt ->
                DeferredStatementCard(
                    statement = stmt,
                    linkedAccountName = stmt.linkedAccountId?.let { accountMap[it]?.name } ?: "Checking",
                    currencySymbol = currencySymbol,
                    isNothing = isNothing,
                    cardCorner = cardCorner,
                    buttonCorner = buttonCorner,
                    titleFont = titleFont,
                    onSettleClick = { onSettleStatementClick(stmt) }
                )
            }
        }

        // Expected & Received Income Ledger Section
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isNothing) "EXPECTED & RECEIVED INCOMES" else "Incomes Ledger",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Cycle received ${formatMaskedAmount(forecastSummary.currentCycleReceivedIncome, currencySymbol)} • Pending ${formatMaskedAmount(forecastSummary.currentCycleExpectedIncome, currencySymbol)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenManageIncomeSources,
                        shape = RoundedCornerShape(buttonCorner),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Income Hub", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onOpenPaydayRoutineClick,
                        shape = RoundedCornerShape(buttonCorner),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Payday Reset", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onAddOneOffIncomeClick,
                        shape = RoundedCornerShape(buttonCorner),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("One-off", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (incomeEntries.isNotEmpty()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showAllIncomes,
                        onClick = { showAllIncomes = false },
                        label = { Text("Upcoming & Recent") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryAccent.copy(alpha = 0.16f)
                        )
                    )
                    FilterChip(
                        selected = showAllIncomes,
                        onClick = { showAllIncomes = true },
                        label = { Text("All Horizon (${incomeEntries.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = primaryAccent.copy(alpha = 0.16f)
                        )
                    )
                }
            }
        }

        if (displayedIncomeEntries.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(cardCorner),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No recurring or expected incomes yet",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Configure monthly income sources (salary, apartment rent, Edenred top-ups) or log a one-off inflow to project next-cycle cash flow.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(displayedIncomeEntries, key = { it.id }) { entry ->
                val templateAmount = entry.sourceId?.let { incomeSourceMap[it]?.monthlyAmount }
                val isAdjusted = entry.status == "EXPECTED" &&
                    templateAmount != null &&
                    kotlin.math.abs(entry.expectedAmount - templateAmount) > 0.01
                IncomeEntryCard(
                    entry = entry,
                    targetAccountName = entry.targetAccountId?.let { accountMap[it]?.name } ?: "Unassigned",
                    currencySymbol = currencySymbol,
                    isAdjusted = isAdjusted,
                    isNothing = isNothing,
                    cardCorner = cardCorner,
                    buttonCorner = buttonCorner,
                    onEditClick = { onEditExpectedIncomeClick(entry) },
                    onMarkReceived = { onMarkIncomeReceivedClick(entry) },
                    onRevertToExpected = { onRevertIncomeClick(entry) },
                    onSkip = { onSkipIncomeClick(entry) }
                )
            }
        }

        // Next-Cycle Timeline Section
        if (forecastSummary.timelineItems.isNotEmpty()) {
            item {
                Text(
                    text = if (isNothing) "UPCOMING CASH-FLOW TIMELINE" else "Upcoming Cash-Flow Timeline",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
            }

            items(forecastSummary.timelineItems.take(14), key = { it.id }) { item ->
                CashFlowTimelineRow(
                    item = item,
                    currencySymbol = currencySymbol,
                    cardCorner = cardCorner
                )
            }
        }

        // Recent Internal Transfers Section
        if (transfers.isNotEmpty()) {
            item {
                Text(
                    text = if (isNothing) "RECENT TRANSFERS & SETTLEMENTS" else "Recent Transfers & Settlements",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold
                )
            }

            items(transfers.take(8), key = { it.id }) { tr ->
                val fromName = accountMap[tr.fromAccountId]?.name ?: tr.fromAccountId
                val toName = if (tr.toAccountId.startsWith("card_settlement:")) {
                    "Card Settlement"
                } else {
                    accountMap[tr.toAccountId]?.name ?: tr.toAccountId
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(cardCorner),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$fromName -> $toName",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${CashFlowForecastEngine.formatShortDate(tr.dateEpochDay)} • ${tr.note.ifBlank { tr.kind }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = formatMaskedAmount(tr.amount, currencySymbol),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { onDeleteTransferClick(tr) }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Undo Transfer",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidityPill(label: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = accent.copy(alpha = 0.13f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountVaultCard(
    summary: AccountLiquiditySummary,
    linkedCards: List<CardEntity>,
    savingsInterestSummary: SavingsInterestSummary? = null,
    currencySymbol: String,
    isNothing: Boolean,
    cardCorner: androidx.compose.ui.unit.Dp,
    buttonCorner: androidx.compose.ui.unit.Dp,
    titleFont: FontFamily,
    onReconcile: () -> Unit,
    onEdit: () -> Unit,
    onCardClick: (CardEntity) -> Unit,
    convertedEurBalance: Double? = null
) {
    val account = summary.account
    val accent = when (account.type) {
        "SAVINGS" -> WarmEmerald
        "VOUCHER" -> WarmAmber
        "INVESTMENT" -> WarmIndigo
        else -> if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
    }
    val reconciledStr = remember(account.lastReconciledEpochMs) {
        val date = Instant.ofEpochMilli(account.lastReconciledEpochMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        date.format(DateTimeFormatter.ofPattern("dd MMM", Locale.US))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Column {
                        Text(
                            text = account.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = buildString {
                                append(account.type)
                                if (account.assetClass != "STANDARD") {
                                    append(" · ")
                                    append(account.assetClass.replace("_", " "))
                                }
                                if (account.currency != "EUR") {
                                    append(" · ")
                                    append(account.currency)
                                }
                                append(" • Reconciled ")
                                append(reconciledStr)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        val displaySymbol = if (account.currency != "EUR") account.currency else currencySymbol
                        Text(
                            text = formatMaskedAmount(account.balance, displaySymbol),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        if (account.currency != "EUR" && convertedEurBalance != null) {
                            Text(
                                text = "≈ ${formatMaskedAmount(convertedEurBalance, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Rename or edit ${account.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            when (account.type) {
                "CHECKING" -> {
                    Text(
                        text = "Free Cash: ${formatMaskedAmount(summary.trueFreeCash, currencySymbol)} " +
                            "(Deferred -${formatMaskedAmount(summary.unsettledDeferredCardTotal, currencySymbol)}, Buffer -${formatMaskedAmount(account.minimumBuffer, currencySymbol)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (summary.trueFreeCash >= 0.0) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            WarmCoral
                        }
                    )
                }

                "SAVINGS" -> {
                    val target = account.targetBalance
                    val progress = summary.targetProgressFraction
                    if (target != null && progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = WarmEmerald,
                            trackColor = WarmEmerald.copy(alpha = 0.16f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Target ${formatMaskedAmount(target, currencySymbol)} (${(progress * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmEmerald,
                                fontWeight = FontWeight.SemiBold
                            )
                            summary.estimatedAnnualInterest?.let { annualInt ->
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", account.apyPercent ?: 0.0)}% APY (~${formatMaskedAmount(annualInt, currencySymbol)}/yr)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    savingsInterestSummary?.let { interestInfo ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = WarmEmerald.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "YTD Interest: ${formatMaskedAmount(interestInfo.ytdAccruedInterest, currencySymbol)} (${interestInfo.completedQuinzaines}/24 quinzaines • Proj ${formatMaskedAmount(interestInfo.projectedYearEndInterest, currencySymbol)}/yr)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmEmerald,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val capText = interestInfo.capRemaining?.let { rem ->
                                    " • Cap room ${formatMaskedAmount(rem, currencySymbol)}"
                                }.orEmpty()
                                Text(
                                    text = "${interestInfo.windowHint}$capText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    summary.quinzaineHint?.let { hint ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = WarmEmerald.copy(alpha = 0.10f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = WarmEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = hint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmEmerald
                                )
                            }
                        }
                    }
                }

                "VOUCHER" -> {
                    Text(
                        text = "Ring-fenced meal/voucher wallet • excluded from checking cash drain & surplus",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmAmber
                    )
                }

                "INVESTMENT" -> {
                    Text(
                        text = "Tracked capital vault • excluded from day-to-day spending buffer",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmIndigo
                    )
                }
            }

            if (linkedCards.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    linkedCards.forEach { card ->
                        FilterChip(
                            selected = true,
                            onClick = { onCardClick(card) },
                            label = {
                                Text(
                                    text = CashFlowForecastEngine.formatCardSettlementPill(card),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.13f),
                                selectedLabelColor = accent
                            )
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (linkedCards.isEmpty()) "Rename & Link" else "Rename & Link")
                }
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedButton(
                    onClick = onReconcile,
                    shape = RoundedCornerShape(buttonCorner),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isNothing) "RECONCILE" else "Reconcile",
                        fontFamily = titleFont,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun DeferredStatementCard(
    statement: DeferredCardStatementSummary,
    linkedAccountName: String,
    currencySymbol: String,
    isNothing: Boolean,
    cardCorner: androidx.compose.ui.unit.Dp,
    buttonCorner: androidx.compose.ui.unit.Dp,
    titleFont: FontFamily,
    onSettleClick: () -> Unit
) {
    val accent = if (statement.isSettled) WarmEmerald else WarmCoral
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CreditCard,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "${statement.card.name} (${statement.windowLabel})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Debits $linkedAccountName on ${CashFlowForecastEngine.formatShortDate(statement.debitDateEpochDay)}" +
                                if (statement.isClosedStatement) " • Closed cycle" else " • Current cycle",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = formatMaskedAmount(statement.unsettledAmount, currencySymbol),
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Confirmed ${formatMaskedAmount(statement.confirmedSpend, currencySymbol)}" +
                        if (statement.scheduledSpend > 0.0) {
                            " • Scheduled ${formatMaskedAmount(statement.scheduledSpend, currencySymbol)}"
                        } else {
                            ""
                        },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (statement.isSettled) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = WarmEmerald.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "Settled",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = WarmEmerald,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Button(
                        onClick = onSettleClick,
                        shape = RoundedCornerShape(buttonCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WarmCoral,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isNothing) "SETTLE STATEMENT" else "Settle Statement",
                            fontFamily = titleFont,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomeEntryCard(
    entry: IncomeEntryEntity,
    targetAccountName: String,
    currencySymbol: String,
    isAdjusted: Boolean = false,
    isNothing: Boolean,
    cardCorner: androidx.compose.ui.unit.Dp,
    buttonCorner: androidx.compose.ui.unit.Dp,
    onEditClick: () -> Unit,
    onMarkReceived: () -> Unit,
    onRevertToExpected: () -> Unit,
    onSkip: () -> Unit
) {
    val statusColor = when (entry.status) {
        "RECEIVED" -> WarmEmerald
        "SKIPPED" -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> WarmAmber
    }
    val displayAmount = if (entry.status == "RECEIVED") {
        entry.actualAmount ?: entry.expectedAmount
    } else {
        entry.expectedAmount
    }
    val dateLabel = if (entry.status == "RECEIVED" && entry.receivedDateEpochDay != null) {
        "Received ${CashFlowForecastEngine.formatShortDate(entry.receivedDateEpochDay)}"
    } else {
        "Expected ${CashFlowForecastEngine.formatShortDate(entry.expectedDateEpochDay)}"
    }
    val customNote = entry.notes.trim().takeIf {
        it.isNotEmpty() && it != "Recurring fixed" && it != "Recurring variable"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (entry.status == "EXPECTED") {
                    Modifier.clickable { onEditClick() }
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = statusColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = entry.status,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        if (isAdjusted) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = WarmIndigo.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Adjusted",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmIndigo,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "$dateLabel -> $targetAccountName",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (customNote != null) {
                        Text(
                            text = customNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = "+${formatMaskedAmount(displayAmount, currencySymbol)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = if (entry.status == "SKIPPED") {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        WarmEmerald
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (entry.status == "EXPECTED") {
                    TextButton(onClick = onEditClick) {
                        Text("Edit")
                    }
                    TextButton(onClick = onSkip) {
                        Text("Skip")
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Button(
                        onClick = onMarkReceived,
                        shape = RoundedCornerShape(buttonCorner),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WarmEmerald,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isNothing) "MARK RECEIVED" else "Mark Received",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                } else {
                    TextButton(onClick = onRevertToExpected) {
                        Text("Undo to Expected")
                    }
                }
            }
        }
    }
}

@Composable
private fun CashFlowTimelineRow(
    item: CashFlowTimelineItem,
    currencySymbol: String,
    cardCorner: androidx.compose.ui.unit.Dp
) {
    val isInflow = item.amountDelta >= 0.0
    val deltaColor = if (isInflow) WarmEmerald else WarmCoral
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = deltaColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = CashFlowForecastEngine.formatShortDate(item.dateEpochDay),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = deltaColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val sign = if (isInflow) "+" else "-"
            Text(
                text = "$sign${formatMaskedAmount(kotlin.math.abs(item.amountDelta), currencySymbol)}",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = deltaColor
            )
        }
    }
}
