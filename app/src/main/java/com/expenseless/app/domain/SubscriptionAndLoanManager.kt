package com.expenseless.app.domain

import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.LoanEntity
import com.expenseless.app.data.SubscriptionEntity
import com.expenseless.app.data.TransactionEntity
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

data class SubscriptionUiModel(
    val subscription: SubscriptionEntity,
    val card: CardEntity?,
    val category: CategoryEntity?,
    val nextBillingDate: LocalDate?,
    val scheduledFutureCount: Int,
    val totalPaidToDate: Double,
    val isEffectiveActive: Boolean,
    val annualizedCost: Double = subscription.amount * (if (subscription.billingPeriod == "YEARLY") 1.0 else 12.0),
    val monthlyEquivalent: Double = if (subscription.billingPeriod == "YEARLY") subscription.amount / 12.0 else subscription.amount,
    val hasPriceHike: Boolean = false,
    val priceHikeDelta: Double = 0.0,
    val daysUntilNextRenewal: Long? = null,
    val isRenewalSoon: Boolean = false
)

data class SubscriptionHubSummary(
    val subscriptions: List<SubscriptionUiModel> = emptyList(),
    val activeMonthlyCommitment: Double = 0.0,
    val activeAnnualizedSpend: Double = 0.0,
    val activeCount: Int = 0,
    val stoppedCount: Int = 0,
    val priceHikeCount: Int = 0,
    val upcomingRenewalCount: Int = 0
)

data class LoanUiModel(
    val loan: LoanEntity,
    val card: CardEntity?,
    val category: CategoryEntity?,
    val paidInstallments: Int,
    val scheduledInstallments: Int,
    val totalRepayable: Double,
    val paidAmount: Double,
    val remainingBalance: Double,
    val nextPaymentDate: LocalDate?,
    val endDate: LocalDate?
)

data class LoanHubSummary(
    val loans: List<LoanUiModel> = emptyList(),
    val totalMonthlyLoanPayments: Double = 0.0,
    val totalRemainingDebt: Double = 0.0,
    val activeLoanCount: Int = 0,
    val completedLoanCount: Int = 0
)

data class LoanCreationResult(
    val loan: LoanEntity,
    val transactions: List<TransactionEntity>
)

object SubscriptionAndLoanManager {

    const val DEFAULT_SUBSCRIPTION_HORIZON_MONTHS = 12

    /**
     * Generates monthly subscription transactions from [SubscriptionEntity.startDateEpochDay]
     * up to [horizonMonths] beyond max(today, startDate), clamped to [SubscriptionEntity.endDateEpochDay]
     * if an end date is configured. Skips any month that already has a transaction linked to this
     * subscription so repeated top-ups remain idempotent.
     */
    fun generateSubscriptionTransactions(
        subscription: SubscriptionEntity,
        today: LocalDate = LocalDate.now(),
        existingTransactions: List<TransactionEntity> = emptyList(),
        horizonMonths: Int = DEFAULT_SUBSCRIPTION_HORIZON_MONTHS
    ): List<TransactionEntity> {
        val startDate = LocalDate.ofEpochDay(subscription.startDateEpochDay)
        val endDate = subscription.endDateEpochDay?.let { LocalDate.ofEpochDay(it) }
        if (endDate != null && endDate.isBefore(startDate)) {
            return emptyList()
        }

        val horizonAnchor = if (startDate.isAfter(today)) startDate else today
        val horizonEnd = horizonAnchor.plusMonths(horizonMonths.coerceAtLeast(1).toLong())
        val effectiveLimitDate = if (endDate != null && endDate.isBefore(horizonEnd)) endDate else horizonEnd

        val existingMonths = existingTransactions
            .filter { it.subscriptionId == subscription.id }
            .map { YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) }
            .toSet()

        val generated = mutableListOf<TransactionEntity>()
        var cursorMonth = YearMonth.from(startDate)
        val limitMonth = YearMonth.from(effectiveLimitDate)

        val isYearly = subscription.billingPeriod == "YEARLY"
        val periodLabel = if (isYearly) "Yearly" else "Monthly"

        while (!cursorMonth.isAfter(limitMonth)) {
            val clampedDay = subscription.billingDayOfMonth.coerceIn(1, cursorMonth.lengthOfMonth())
            val dueDate = cursorMonth.atDay(clampedDay)

            if (!dueDate.isBefore(startDate) && !dueDate.isAfter(effectiveLimitDate)) {
                if (cursorMonth !in existingMonths) {
                    val status = if (!dueDate.isAfter(today)) "CONFIRMED" else "SCHEDULED"
                    val formattedMonth = cursorMonth.monthValue.toString().padStart(2, '0')
                    generated += TransactionEntity(
                        id = "tx_sub_${subscription.id}_${cursorMonth.year}_$formattedMonth",
                        amount = subscription.amount,
                        place = subscription.title,
                        comments = "$periodLabel subscription · Day ${subscription.billingDayOfMonth}",
                        dateEpochDay = dueDate.toEpochDay(),
                        cardId = subscription.cardId,
                        categoryId = subscription.categoryId,
                        isNdf = false,
                        transactionStatus = status,
                        ndfStatus = "NONE",
                        subscriptionId = subscription.id
                    )
                }
            }
            cursorMonth = if (isYearly) cursorMonth.plusYears(1) else cursorMonth.plusMonths(1)
        }

        return generated
    }

    /**
     * Creates a fixed-term [LoanEntity] and its full schedule of monthly [TransactionEntity] debits.
     * The first installment occurs on the first [paymentDayOfMonth] on or after [startDate].
     */
    fun createLoanAndTransactions(
        loanId: String = "loan_${UUID.randomUUID().toString().take(8)}",
        title: String,
        startDate: LocalDate,
        durationMonths: Int,
        paymentDayOfMonth: Int,
        monthlyInstallment: Double,
        cardId: String,
        categoryId: String,
        today: LocalDate = LocalDate.now()
    ): LoanCreationResult {
        val safeDuration = durationMonths.coerceIn(1, 360)
        val safeDay = paymentDayOfMonth.coerceIn(1, 31)
        val cleanTitle = title.trim().ifBlank { "Personal Loan" }

        var firstMonth = YearMonth.from(startDate)
        val firstMonthCandidate = firstMonth.atDay(safeDay.coerceAtMost(firstMonth.lengthOfMonth()))
        if (firstMonthCandidate.isBefore(startDate)) {
            firstMonth = firstMonth.plusMonths(1)
        }

        val transactions = (0 until safeDuration).map { index ->
            val targetMonth = firstMonth.plusMonths(index.toLong())
            val clampedDay = safeDay.coerceAtMost(targetMonth.lengthOfMonth())
            val dueDate = targetMonth.atDay(clampedDay)
            val status = if (!dueDate.isAfter(today)) "CONFIRMED" else "SCHEDULED"
            val installmentIndex = index + 1
            TransactionEntity(
                id = "tx_loan_${loanId}_${installmentIndex.toString().padStart(3, '0')}",
                amount = monthlyInstallment,
                place = "$cleanTitle ($installmentIndex/$safeDuration)",
                comments = "Loan installment $installmentIndex/$safeDuration · ${
                    String.format(Locale.US, "%.2f", monthlyInstallment)
                }/mo",
                dateEpochDay = dueDate.toEpochDay(),
                cardId = cardId,
                categoryId = categoryId,
                isNdf = false,
                transactionStatus = status,
                ndfStatus = "NONE",
                loanId = loanId
            )
        }

        val allConfirmed = transactions.all { it.transactionStatus == "CONFIRMED" }
        val loan = LoanEntity(
            id = loanId,
            title = cleanTitle,
            startDateEpochDay = startDate.toEpochDay(),
            durationMonths = safeDuration,
            paymentDayOfMonth = safeDay,
            monthlyInstallment = monthlyInstallment,
            cardId = cardId,
            categoryId = categoryId,
            status = if (allConfirmed) "COMPLETED" else "ACTIVE"
        )

        return LoanCreationResult(loan = loan, transactions = transactions)
    }

    fun computeSubscriptionHubSummary(
        subscriptions: List<SubscriptionEntity>,
        subscriptionTransactions: List<TransactionEntity>,
        cards: List<CardEntity>,
        categories: List<CategoryEntity>,
        today: LocalDate = LocalDate.now()
    ): SubscriptionHubSummary {
        val cardMap = cards.associateBy { it.id }
        val categoryMap = categories.associateBy { it.id }
        val txBySub = subscriptionTransactions
            .filter { it.subscriptionId != null }
            .groupBy { it.subscriptionId!! }

        val uiModels = subscriptions.map { sub ->
            val linkedTxs = txBySub[sub.id].orEmpty()
            val futureScheduled = linkedTxs
                .filter {
                    it.transactionStatus == "SCHEDULED" &&
                        !LocalDate.ofEpochDay(it.dateEpochDay).isBefore(today)
                }
                .sortedBy { it.dateEpochDay }
            val nextBilling = futureScheduled.firstOrNull()?.let { LocalDate.ofEpochDay(it.dateEpochDay) }
            val paidToDate = linkedTxs
                .filter { it.transactionStatus != "SCHEDULED" }
                .sumOf { it.amount }
            val endDate = sub.endDateEpochDay?.let { LocalDate.ofEpochDay(it) }
            val effectiveActive = sub.status == "ACTIVE" && (endDate == null || !endDate.isBefore(today))
            val isYearly = sub.billingPeriod == "YEARLY"
            val annualized = if (isYearly) sub.amount else sub.amount * 12.0
            val monthlyEq = if (isYearly) sub.amount / 12.0 else sub.amount

            val latestConfirmed = linkedTxs
                .filter { it.transactionStatus != "SCHEDULED" }
                .maxByOrNull { it.dateEpochDay }
            val creepFromModel = sub.previousAmount?.let { prev ->
                if (sub.amount > prev + 0.01) sub.amount - prev else 0.0
            } ?: 0.0
            val creepFromTx = latestConfirmed?.let { tx ->
                if (tx.amount > sub.amount + 0.01) tx.amount - sub.amount else 0.0
            } ?: 0.0
            val priceHikeDelta = maxOf(creepFromModel, creepFromTx)
            val hasPriceHike = priceHikeDelta > 0.01

            val daysUntil = nextBilling?.let { ChronoUnit.DAYS.between(today, it) }
            val isRenewalSoon = effectiveActive &&
                daysUntil != null &&
                daysUntil in 0L..sub.renewalReminderDays.coerceAtLeast(1).toLong()

            SubscriptionUiModel(
                subscription = sub,
                card = cardMap[sub.cardId],
                category = categoryMap[sub.categoryId],
                nextBillingDate = nextBilling,
                scheduledFutureCount = futureScheduled.size,
                totalPaidToDate = paidToDate,
                isEffectiveActive = effectiveActive,
                annualizedCost = annualized,
                monthlyEquivalent = monthlyEq,
                hasPriceHike = hasPriceHike,
                priceHikeDelta = priceHikeDelta,
                daysUntilNextRenewal = daysUntil,
                isRenewalSoon = isRenewalSoon
            )
        }.sortedWith(
            compareByDescending<SubscriptionUiModel> { it.isEffectiveActive }
                .thenBy { it.nextBillingDate?.toEpochDay() ?: Long.MAX_VALUE }
                .thenByDescending { it.subscription.amount }
        )

        val activeList = uiModels.filter { it.isEffectiveActive }
        return SubscriptionHubSummary(
            subscriptions = uiModels,
            activeMonthlyCommitment = activeList.sumOf { it.monthlyEquivalent },
            activeAnnualizedSpend = activeList.sumOf { it.annualizedCost },
            activeCount = activeList.size,
            stoppedCount = uiModels.size - activeList.size,
            priceHikeCount = activeList.count { it.hasPriceHike },
            upcomingRenewalCount = activeList.count { it.isRenewalSoon }
        )
    }

    fun computeLoanHubSummary(
        loans: List<LoanEntity>,
        loanTransactions: List<TransactionEntity>,
        cards: List<CardEntity>,
        categories: List<CategoryEntity>
    ): LoanHubSummary {
        val cardMap = cards.associateBy { it.id }
        val categoryMap = categories.associateBy { it.id }
        val txByLoan = loanTransactions
            .filter { it.loanId != null }
            .groupBy { it.loanId!! }

        val uiModels = loans.map { loan ->
            val linkedTxs = txByLoan[loan.id].orEmpty().sortedBy { it.dateEpochDay }
            val paidTxs = linkedTxs.filter { it.transactionStatus != "SCHEDULED" }
            val scheduledTxs = linkedTxs.filter { it.transactionStatus == "SCHEDULED" }
            val totalRepayable = loan.monthlyInstallment * loan.durationMonths
            val paidAmount = paidTxs.sumOf { it.amount }
            val remainingBalance = (totalRepayable - paidAmount).coerceAtLeast(0.0)
            val nextPaymentDate = scheduledTxs.firstOrNull()?.let { LocalDate.ofEpochDay(it.dateEpochDay) }
            val endDate = linkedTxs.lastOrNull()?.let { LocalDate.ofEpochDay(it.dateEpochDay) }

            LoanUiModel(
                loan = loan,
                card = cardMap[loan.cardId],
                category = categoryMap[loan.categoryId],
                paidInstallments = paidTxs.size,
                scheduledInstallments = scheduledTxs.size,
                totalRepayable = totalRepayable,
                paidAmount = paidAmount,
                remainingBalance = remainingBalance,
                nextPaymentDate = nextPaymentDate,
                endDate = endDate
            )
        }.sortedWith(
            compareByDescending<LoanUiModel> { it.remainingBalance > 0.0 && it.loan.status == "ACTIVE" }
                .thenBy { it.nextPaymentDate?.toEpochDay() ?: Long.MAX_VALUE }
                .thenByDescending { it.remainingBalance }
        )

        val activeLoans = uiModels.filter { it.loan.status == "ACTIVE" && it.remainingBalance > 0.0 }
        return LoanHubSummary(
            loans = uiModels,
            totalMonthlyLoanPayments = activeLoans.sumOf { it.loan.monthlyInstallment },
            totalRemainingDebt = uiModels.sumOf { it.remainingBalance },
            activeLoanCount = activeLoans.size,
            completedLoanCount = uiModels.size - activeLoans.size
        )
    }
}
