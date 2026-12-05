package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.AccountTransferEntity
import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.IncomeSourceEntity
import com.expenseless.app.data.TransactionWithDetails
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

data class DeferredCardStatementSummary(
    val card: CardEntity,
    val linkedAccountId: String?,
    val windowLabel: String,
    val statementStartEpochDay: Long,
    val statementEndEpochDay: Long,
    val debitDateEpochDay: Long,
    val confirmedSpend: Double,
    val scheduledSpend: Double,
    val settledAmount: Double,
    val unsettledAmount: Double,
    val isClosedStatement: Boolean,
    val isSettled: Boolean,
    val settlementTransferId: String
)

data class AccountLiquiditySummary(
    val account: AccountEntity,
    val unsettledDeferredCardTotal: Double,
    val remainingScheduledImmediateBills: Double,
    val expectedIncomeBeforeNextCycle: Double,
    val trueFreeCash: Double,
    val targetProgressFraction: Float?,
    val targetGap: Double,
    val estimatedAnnualInterest: Double?,
    val quinzaineHint: String?
)

data class CashFlowTimelineItem(
    val id: String,
    val dateEpochDay: Long,
    val title: String,
    val subtitle: String,
    val amountDelta: Double,
    val kind: String, // "EXPECTED_INCOME", "DEFERRED_CARD_DEBIT", "SCHEDULED_BILL", "EXPECTED_NDF_REFUND", "TRANSFER"
    val accountId: String?,
    val isProjected: Boolean
)

data class SurplusWaterfallSummary(
    val checkingBalance: Double = 0.0,
    val unsettledDeferredStatements: Double = 0.0,
    val remainingScheduledBills: Double = 0.0,
    val operatingBuffer: Double = 0.0,
    val trueFreeCash: Double = 0.0,
    val livretATargetGap: Double = 0.0,
    val deployableSurplus: Double = 0.0,
    val voucherBalance: Double = 0.0
)

data class CashFlowForecastSummary(
    val totalLiquidNetWorth: Double = 0.0,
    val checkingTotal: Double = 0.0,
    val savingsTotal: Double = 0.0,
    val voucherTotal: Double = 0.0,
    val investmentVaultTotal: Double = 0.0,
    val totalUnsettledDeferred: Double = 0.0,
    val totalTrueFreeCash: Double = 0.0,
    val accountSummaries: List<AccountLiquiditySummary> = emptyList(),
    val deferredStatements: List<DeferredCardStatementSummary> = emptyList(),
    val timelineItems: List<CashFlowTimelineItem> = emptyList(),
    val waterfall: SurplusWaterfallSummary = SurplusWaterfallSummary(),
    val nextCycleExpectedIncome: Double = 0.0,
    val currentCycleReceivedIncome: Double = 0.0,
    val currentCycleExpectedIncome: Double = 0.0
)

data class AccountCardLinkPlan(
    val updatedCards: List<CardEntity>,
    val reassignedCardNames: List<String>,
    val unlinkedCardNames: List<String>
)

data class DeletedAccountCleanupResult(
    val updatedCards: List<CardEntity>,
    val updatedIncomeSources: List<IncomeSourceEntity>,
    val updatedIncomeEntries: List<IncomeEntryEntity>
)

object CashFlowForecastEngine {

    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd MMM", Locale.US)

    fun settlementTransferId(cardId: String, statementEndEpochDay: Long): String =
        "settle_${cardId}_${statementEndEpochDay}"

    fun computeDebitDate(statementEnd: LocalDate, debitDayOfMonth: Int): LocalDate {
        val clampedDaySameMonth = debitDayOfMonth.coerceIn(1, statementEnd.lengthOfMonth())
        return if (debitDayOfMonth > statementEnd.dayOfMonth) {
            statementEnd.withDayOfMonth(clampedDaySameMonth)
        } else {
            val nextMonth = statementEnd.plusMonths(1)
            nextMonth.withDayOfMonth(debitDayOfMonth.coerceIn(1, nextMonth.lengthOfMonth()))
        }
    }

    fun livretAQuinzaineHint(today: LocalDate): String {
        val day = today.dayOfMonth
        return if (day <= 15) {
            val daysLeft = 15 - day
            if (daysLeft == 0) {
                "Quinzaine cutoff today (15th): deposit today to earn from the 16th; withdraw from tomorrow."
            } else {
                "Quinzaine: deposit within ${daysLeft}d (by the 15th) to earn from the 16th."
            }
        } else {
            val lastDay = today.lengthOfMonth()
            val daysLeft = lastDay - day
            if (daysLeft == 0) {
                "Quinzaine cutoff today (${lastDay}th): deposit today to earn from the 1st."
            } else {
                "Quinzaine: deposit within ${daysLeft}d (by ${lastDay}th) to earn from the 1st."
            }
        }
    }

    fun generateRecurringIncomeEntries(
        sources: List<IncomeSourceEntity>,
        existingEntries: List<IncomeEntryEntity>,
        today: LocalDate = LocalDate.now(),
        horizonMonths: Int = 9
    ): List<IncomeEntryEntity> {
        val existingIds = existingEntries.mapTo(HashSet()) { it.id }
        val startMonth = YearMonth.from(today)
        val generated = mutableListOf<IncomeEntryEntity>()

        for (source in sources) {
            if (!source.isActive || source.monthlyAmount <= 0.0) continue
            for (offset in 0..horizonMonths) {
                val ym = startMonth.plusMonths(offset.toLong())
                val clampedDay = source.payDayOfMonth.coerceIn(1, ym.lengthOfMonth())
                val expectedDate = ym.atDay(clampedDay)
                if (expectedDate.isBefore(today)) continue

                val deterministicId = "inc_entry_${source.id}_${ym.year}_${ym.monthValue}"
                if (deterministicId in existingIds) continue

                generated += IncomeEntryEntity(
                    id = deterministicId,
                    sourceId = source.id,
                    title = source.title,
                    targetAccountId = source.targetAccountId,
                    targetCardId = source.targetCardId,
                    expectedDateEpochDay = expectedDate.toEpochDay(),
                    expectedAmount = source.monthlyAmount,
                    actualAmount = null,
                    receivedDateEpochDay = null,
                    status = "EXPECTED",
                    notes = if (source.incomeKind == "FIXED") "Recurring fixed" else "Recurring variable"
                )
            }
        }
        return generated
    }

    fun compute(
        accounts: List<AccountEntity>,
        cards: List<CardEntity>,
        allTransactions: List<TransactionWithDetails>,
        transfers: List<AccountTransferEntity>,
        incomeEntries: List<IncomeEntryEntity>,
        cycleWindow: BillingCycleWindow,
        ndfLedgerSummary: NdfLedgerSummary,
        today: LocalDate = LocalDate.now()
    ): CashFlowForecastSummary {
        val activeAccounts = accounts.filter { !it.isArchived }
        val accountMap = activeAccounts.associateBy { it.id }
        val cardMap = cards.associateBy { it.id }
        val todayEpoch = today.toEpochDay()
        val zoneId = ZoneId.systemDefault()

        val deferredCards = cards.filter { it.settlementMode == "DEFERRED_MONTHLY" }
        val deferredStatements = mutableListOf<DeferredCardStatementSummary>()

        for (card in deferredCards) {
            val statementStartDay = if (card.billingCutoffDay >= 28) 1 else (card.billingCutoffDay + 1).coerceIn(1, 28)
            val linkedAcc = card.linkedAccountId?.let { accountMap[it] }
            val reconciledLocalDate = linkedAcc?.let {
                Instant.ofEpochMilli(it.lastReconciledEpochMs).atZone(zoneId).toLocalDate()
            }

            // Evaluate closed prior cycle (-1) and current running cycle (0)
            for (offset in listOf(-1, 0)) {
                val window = BillingCycleCalculator.calculateCycle(
                    referenceDate = today,
                    startDay = statementStartDay,
                    cycleOffset = offset
                )
                val debitDate = computeDebitDate(window.endDate, card.debitDayOfMonth)
                val debitEpoch = debitDate.toEpochDay()
                val transferId = settlementTransferId(card.id, window.endEpochDay)

                val cardTxs = allTransactions.asSequence()
                    .map { it.transaction }
                    .filter {
                        it.cardId == card.id &&
                            it.dateEpochDay in window.startEpochDay..window.endEpochDay
                    }
                    .toList()

                val confirmedSpend = cardTxs
                    .filter { it.transactionStatus != "SCHEDULED" }
                    .sumOf { it.amount }
                    .coerceAtLeast(0.0)
                val scheduledSpend = cardTxs
                    .filter { it.transactionStatus == "SCHEDULED" }
                    .sumOf { it.amount }
                    .coerceAtLeast(0.0)
                val grossStatement = (confirmedSpend + scheduledSpend).coerceAtLeast(0.0)

                val settledAmount = transfers
                    .filter { tr ->
                        tr.kind == "CARD_SETTLEMENT" && (
                            tr.id == transferId || (
                                tr.toAccountId == "card_settlement:${card.id}" &&
                                    tr.dateEpochDay in window.endEpochDay..debitDate.plusDays(14).toEpochDay()
                                )
                            )
                    }
                    .sumOf { it.amount.coerceAtLeast(0.0) }

                val rawUnsettled = (grossStatement - settledAmount).coerceAtLeast(0.0)
                val isClosed = offset < 0
                val isSettled = rawUnsettled <= 0.01

                if (isClosed) {
                    val withinGraceAndUnreconciled = debitDate >= today.minusDays(7) &&
                        (reconciledLocalDate == null || reconciledLocalDate.isBefore(debitDate))
                    val stillPending = rawUnsettled > 0.01 && (debitDate >= today || withinGraceAndUnreconciled)
                    if (stillPending) {
                        deferredStatements += DeferredCardStatementSummary(
                            card = card,
                            linkedAccountId = card.linkedAccountId,
                            windowLabel = window.label,
                            statementStartEpochDay = window.startEpochDay,
                            statementEndEpochDay = window.endEpochDay,
                            debitDateEpochDay = debitEpoch,
                            confirmedSpend = confirmedSpend,
                            scheduledSpend = scheduledSpend,
                            settledAmount = settledAmount,
                            unsettledAmount = rawUnsettled,
                            isClosedStatement = true,
                            isSettled = false,
                            settlementTransferId = transferId
                        )
                    }
                } else {
                    if (grossStatement > 0.0 || settledAmount > 0.0) {
                        deferredStatements += DeferredCardStatementSummary(
                            card = card,
                            linkedAccountId = card.linkedAccountId,
                            windowLabel = window.label,
                            statementStartEpochDay = window.startEpochDay,
                            statementEndEpochDay = window.endEpochDay,
                            debitDateEpochDay = debitEpoch,
                            confirmedSpend = confirmedSpend,
                            scheduledSpend = scheduledSpend,
                            settledAmount = settledAmount,
                            unsettledAmount = rawUnsettled,
                            isClosedStatement = false,
                            isSettled = isSettled,
                            settlementTransferId = transferId
                        )
                    }
                }
            }
        }

        val sortedStatements = deferredStatements.sortedBy { it.debitDateEpochDay }
        val nextCycleWindow = BillingCycleCalculator.calculateCycle(
            referenceDate = today,
            startDay = cycleWindow.startDaySetting,
            cycleOffset = 1
        )
        val timelineHorizonEndEpoch = nextCycleWindow.endEpochDay

        // Compute per-account liquidity, Free Cash & progress
        val accountSummaries = activeAccounts.map { account ->
            val unsettledForAccount = sortedStatements
                .filter { it.linkedAccountId == account.id && !it.isSettled }
                .sumOf { it.unsettledAmount }

            // Future scheduled immediate/ringfenced expenses linked to this account in the current cycle
            // Confirmed expenses are already reflected in live account.balance (Option A: no double counting).
            val scheduledImmediate = allTransactions.asSequence()
                .map { it.transaction }
                .filter { tx ->
                    tx.transactionStatus == "SCHEDULED" &&
                        tx.amount > 0.0 &&
                        tx.dateEpochDay in todayEpoch..cycleWindow.endEpochDay
                }
                .filter { tx ->
                    val card = tx.cardId?.let { cardMap[it] } ?: return@filter false
                    val expectedMode = if (account.type == "VOUCHER") "RINGFENCED" else "IMMEDIATE"
                    card.linkedAccountId == account.id && card.settlementMode == expectedMode
                }
                .sumOf { it.amount }

            val expectedIncomeCurrentWindow = incomeEntries
                .filter {
                    it.status == "EXPECTED" &&
                        it.targetAccountId == account.id &&
                        it.expectedDateEpochDay in todayEpoch..cycleWindow.endEpochDay
                }
                .sumOf { it.expectedAmount.coerceAtLeast(0.0) }

            val trueFreeCash = account.balance - unsettledForAccount - scheduledImmediate - account.minimumBuffer

            val target = account.targetBalance?.takeIf { it > 0.0 }
            val targetProgress = target?.let { (account.balance / it).toFloat().coerceIn(0f, 1f) }
            val targetGap = target?.let { (it - account.balance).coerceAtLeast(0.0) } ?: 0.0
            val annualInterest = account.apyPercent?.takeIf { it > 0.0 }?.let { apy ->
                account.balance.coerceAtLeast(0.0) * (apy / 100.0)
            }
            val hint = if (account.type == "SAVINGS") livretAQuinzaineHint(today) else null

            AccountLiquiditySummary(
                account = account,
                unsettledDeferredCardTotal = unsettledForAccount,
                remainingScheduledImmediateBills = scheduledImmediate,
                expectedIncomeBeforeNextCycle = expectedIncomeCurrentWindow,
                trueFreeCash = trueFreeCash,
                targetProgressFraction = targetProgress,
                targetGap = targetGap,
                estimatedAnnualInterest = annualInterest,
                quinzaineHint = hint
            )
        }

        val checkingSummaries = accountSummaries.filter { it.account.type == "CHECKING" }
        val savingsSummaries = accountSummaries.filter { it.account.type == "SAVINGS" }
        val voucherSummaries = accountSummaries.filter { it.account.type == "VOUCHER" }
        val investmentSummaries = accountSummaries.filter { it.account.type == "INVESTMENT" }

        val checkingTotal = checkingSummaries.sumOf { it.account.balance }
        val savingsTotal = savingsSummaries.sumOf { it.account.balance }
        val voucherTotal = voucherSummaries.sumOf { it.account.balance }
        val investmentTotal = investmentSummaries.sumOf { it.account.balance }
        val totalLiquidNetWorth = checkingTotal + savingsTotal + voucherTotal + investmentTotal

        val totalUnsettledDeferred = checkingSummaries.sumOf { it.unsettledDeferredCardTotal }
        val totalScheduledImmediateChecking = checkingSummaries.sumOf { it.remainingScheduledImmediateBills }
        val totalOperatingBuffer = checkingSummaries.sumOf { it.account.minimumBuffer }
        val checkingFreeCash = checkingSummaries.sumOf { it.trueFreeCash }
        val livretGap = savingsSummaries.sumOf { it.targetGap }
        val deployableSurplus = (checkingFreeCash.coerceAtLeast(0.0) - livretGap).coerceAtLeast(0.0)

        val waterfall = SurplusWaterfallSummary(
            checkingBalance = checkingTotal,
            unsettledDeferredStatements = totalUnsettledDeferred,
            remainingScheduledBills = totalScheduledImmediateChecking,
            operatingBuffer = totalOperatingBuffer,
            trueFreeCash = checkingFreeCash,
            livretATargetGap = livretGap,
            deployableSurplus = deployableSurplus,
            voucherBalance = voucherTotal
        )

        // Income cycle stats (RECEIVED already in account balances; EXPECTED projected)
        val currentCycleReceivedIncome = incomeEntries
            .filter { entry ->
                val targetAcc = entry.targetAccountId?.let { accountMap[it] }
                val isVoucher = targetAcc?.type == "VOUCHER"
                val recDay = entry.receivedDateEpochDay ?: entry.expectedDateEpochDay
                entry.status == "RECEIVED" &&
                    !isVoucher &&
                    recDay in cycleWindow.startEpochDay..cycleWindow.endEpochDay
            }
            .sumOf { (it.actualAmount ?: it.expectedAmount).coerceAtLeast(0.0) }

        val currentCycleExpectedIncome = incomeEntries
            .filter { entry ->
                val targetAcc = entry.targetAccountId?.let { accountMap[it] }
                val isVoucher = targetAcc?.type == "VOUCHER"
                entry.status == "EXPECTED" &&
                    !isVoucher &&
                    entry.expectedDateEpochDay in cycleWindow.startEpochDay..cycleWindow.endEpochDay
            }
            .sumOf { it.expectedAmount.coerceAtLeast(0.0) }

        val nextCycleExpectedIncome = incomeEntries
            .filter { entry ->
                val targetAcc = entry.targetAccountId?.let { accountMap[it] }
                val isVoucher = targetAcc?.type == "VOUCHER"
                entry.status == "EXPECTED" &&
                    !isVoucher &&
                    entry.expectedDateEpochDay in nextCycleWindow.startEpochDay..nextCycleWindow.endEpochDay
            }
            .sumOf { it.expectedAmount.coerceAtLeast(0.0) }

        // Next-Cycle & Upcoming Cash-Flow Timeline (strictly zero double-counting)
        val timelineItems = mutableListOf<CashFlowTimelineItem>()

        // 1. Expected (NOT received / NOT skipped) incomes in horizon
        incomeEntries
            .filter {
                it.status == "EXPECTED" &&
                    it.expectedDateEpochDay in todayEpoch..timelineHorizonEndEpoch
            }
            .forEach { entry ->
                val accName = entry.targetAccountId?.let { accountMap[it]?.name } ?: "Unassigned"
                timelineItems += CashFlowTimelineItem(
                    id = "tl_inc_${entry.id}",
                    dateEpochDay = entry.expectedDateEpochDay,
                    title = entry.title,
                    subtitle = "Expected inflow -> $accName",
                    amountDelta = +entry.expectedAmount.coerceAtLeast(0.0),
                    kind = "EXPECTED_INCOME",
                    accountId = entry.targetAccountId,
                    isProjected = true
                )
            }

        // 2. Unsettled deferred card statement debits
        sortedStatements
            .filter { !it.isSettled && it.unsettledAmount > 0.01 && it.debitDateEpochDay <= timelineHorizonEndEpoch }
            .forEach { stmt ->
                val accName = stmt.linkedAccountId?.let { accountMap[it]?.name } ?: "Checking"
                timelineItems += CashFlowTimelineItem(
                    id = "tl_stmt_${stmt.card.id}_${stmt.statementEndEpochDay}",
                    dateEpochDay = stmt.debitDateEpochDay,
                    title = "${stmt.card.name} Statement Debit",
                    subtitle = "${stmt.windowLabel} -> debits $accName",
                    amountDelta = -stmt.unsettledAmount,
                    kind = "DEFERRED_CARD_DEBIT",
                    accountId = stmt.linkedAccountId,
                    isProjected = true
                )
            }

        // 3. Remaining SCHEDULED immediate/ringfenced bills (exclude deferred cards already summed above)
        allTransactions.asSequence()
            .map { it.transaction }
            .filter { tx ->
                tx.transactionStatus == "SCHEDULED" &&
                    tx.amount > 0.0 &&
                    tx.dateEpochDay in todayEpoch..timelineHorizonEndEpoch
            }
            .forEach { tx ->
                val card = tx.cardId?.let { cardMap[it] }
                if (card?.settlementMode == "DEFERRED_MONTHLY") return@forEach
                val accId = card?.linkedAccountId
                val accName = accId?.let { accountMap[it]?.name } ?: (card?.name ?: "Account")
                timelineItems += CashFlowTimelineItem(
                    id = "tl_bill_${tx.id}",
                    dateEpochDay = tx.dateEpochDay,
                    title = tx.place.ifBlank { "Scheduled Expense" },
                    subtitle = "Scheduled bill -> $accName",
                    amountDelta = -abs(tx.amount),
                    kind = "SCHEDULED_BILL",
                    accountId = accId,
                    isProjected = true
                )
            }

        // 4. Pending corporate NDF reimbursement expectation
        val pendingNdf = ndfLedgerSummary.netCompanyOwesYou.coerceAtLeast(0.0)
        if (pendingNdf > 0.01) {
            timelineItems += CashFlowTimelineItem(
                id = "tl_ndf_reimb",
                dateEpochDay = cycleWindow.endEpochDay.coerceAtLeast(todayEpoch),
                title = "Expected NDF Reimbursement",
                subtitle = "${ndfLedgerSummary.openReceiptsCount} open expense receipt(s)",
                amountDelta = +pendingNdf,
                kind = "EXPECTED_NDF_REFUND",
                accountId = checkingSummaries.firstOrNull()?.account?.id,
                isProjected = true
            )
        }

        val sortedTimeline = timelineItems.sortedWith(
            compareBy<CashFlowTimelineItem> { it.dateEpochDay }.thenByDescending { it.amountDelta }
        )

        return CashFlowForecastSummary(
            totalLiquidNetWorth = totalLiquidNetWorth,
            checkingTotal = checkingTotal,
            savingsTotal = savingsTotal,
            voucherTotal = voucherTotal,
            investmentVaultTotal = investmentTotal,
            totalUnsettledDeferred = totalUnsettledDeferred,
            totalTrueFreeCash = checkingFreeCash,
            accountSummaries = accountSummaries,
            deferredStatements = sortedStatements,
            timelineItems = sortedTimeline,
            waterfall = waterfall,
            nextCycleExpectedIncome = nextCycleExpectedIncome,
            currentCycleReceivedIncome = currentCycleReceivedIncome,
            currentCycleExpectedIncome = currentCycleExpectedIncome
        )
    }

    fun formatShortDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(shortDateFormatter)

    fun cardsLinkedToAccount(
        accountId: String,
        cards: List<CardEntity>
    ): List<CardEntity> = cards.filter { it.linkedAccountId == accountId }

    fun unlinkedCards(
        cards: List<CardEntity>,
        accounts: List<AccountEntity>
    ): List<CardEntity> {
        val activeIds = accounts.filter { !it.isArchived }.mapTo(HashSet()) { it.id }
        return cards.filter { it.linkedAccountId.isNullOrBlank() || it.linkedAccountId !in activeIds }
    }

    fun formatCardSettlementPill(card: CardEntity): String = when (card.settlementMode) {
        "DEFERRED_MONTHLY" -> "${card.name} · Deferred ${card.billingCutoffDay}→${card.debitDayOfMonth}"
        "RINGFENCED" -> "${card.name} · Ring-fenced"
        else -> "${card.name} · Immediate"
    }

    fun formatCardRoutingHint(
        card: CardEntity?,
        accounts: List<AccountEntity>
    ): String {
        if (card == null) return "No card selected (expense tracking only)"
        val linkedAcc = card.linkedAccountId?.let { id ->
            accounts.firstOrNull { !it.isArchived && it.id == id }
        } ?: return "Not linked to an account (expense tracking only)"
        return when (card.settlementMode) {
            "DEFERRED_MONTHLY" -> "Adds to ${card.name} statement · debits ${linkedAcc.name} on day ${card.debitDayOfMonth}"
            "RINGFENCED" -> "Draws from ${linkedAcc.name} (excluded from checking cash)"
            else -> "Debits ${linkedAcc.name} immediately"
        }
    }

    fun formatAccountLabelWithLinkedCards(
        account: AccountEntity,
        cards: List<CardEntity>
    ): String {
        val linkedNames = cardsLinkedToAccount(account.id, cards).map { it.name }
        return if (linkedNames.isEmpty()) {
            account.name
        } else {
            "${account.name} (${linkedNames.joinToString(", ")})"
        }
    }

    fun applyAccountCardLinks(
        accountId: String,
        selectedCardIds: Set<String>,
        allCards: List<CardEntity>
    ): AccountCardLinkPlan {
        val updated = mutableListOf<CardEntity>()
        val reassignedNames = mutableListOf<String>()
        val unlinkedNames = mutableListOf<String>()

        for (card in allCards) {
            val isSelected = card.id in selectedCardIds
            val currentlyLinkedToTarget = card.linkedAccountId == accountId
            when {
                isSelected && !currentlyLinkedToTarget -> {
                    if (!card.linkedAccountId.isNullOrBlank()) {
                        reassignedNames += card.name
                    }
                    updated += card.copy(linkedAccountId = accountId)
                }

                !isSelected && currentlyLinkedToTarget -> {
                    unlinkedNames += card.name
                    updated += card.copy(linkedAccountId = null)
                }
            }
        }
        return AccountCardLinkPlan(
            updatedCards = updated,
            reassignedCardNames = reassignedNames,
            unlinkedCardNames = unlinkedNames
        )
    }

    fun cleanupDeletedAccountReferences(
        deletedAccountId: String,
        cards: List<CardEntity>,
        incomeSources: List<IncomeSourceEntity>,
        incomeEntries: List<IncomeEntryEntity>
    ): DeletedAccountCleanupResult {
        val updatedCards = cards.map { card ->
            if (card.linkedAccountId == deletedAccountId) card.copy(linkedAccountId = null) else card
        }
        val updatedSources = incomeSources.map { src ->
            if (src.targetAccountId == deletedAccountId) src.copy(targetAccountId = null) else src
        }
        val updatedEntries = incomeEntries.map { entry ->
            if (entry.targetAccountId == deletedAccountId) entry.copy(targetAccountId = null) else entry
        }
        return DeletedAccountCleanupResult(
            updatedCards = updatedCards,
            updatedIncomeSources = updatedSources,
            updatedIncomeEntries = updatedEntries
        )
    }
}
