package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.AccountTransferEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class SavingsInterestSummary(
    val accountId: String,
    val accountName: String,
    val apyPercent: Double,
    val ytdAccruedInterest: Double,
    val projectedYearEndInterest: Double,
    val completedQuinzaines: Int,
    val regulatedCapAmount: Double?,
    val capRemaining: Double?,
    val nextDepositCutoffDate: LocalDate,
    val nextWithdrawalOptimalDate: LocalDate,
    val windowHint: String
)

object SavingsInterestCalculator {

    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

    /**
     * Returns 0-based quinzaine index in [0..23] for a given date:
     * Day 1..15 -> 2*(month-1)
     * Day 16..endOfMonth -> 2*(month-1) + 1
     */
    fun quinzaineIndex(date: LocalDate): Int {
        val monthBase = (date.monthValue - 1) * 2
        return if (date.dayOfMonth <= 15) monthBase else monthBase + 1
    }

    /**
     * Computes French regulated savings (Livret A / LDDS) quinzaine YTD accrued interest
     * and optimal deposit/withdrawal timing.
     */
    fun computeForAccount(
        account: AccountEntity,
        transfers: List<AccountTransferEntity>,
        today: LocalDate = LocalDate.now()
    ): SavingsInterestSummary? {
        if (account.type != "SAVINGS") return null
        val apy = account.apyPercent?.takeIf { it > 0.0 } ?: return null

        val currentYear = today.year
        val yearStartEpoch = LocalDate.of(currentYear, 1, 1).toEpochDay()
        val todayEpoch = today.toEpochDay()

        val yearTransfers = transfers.filter { tr ->
            tr.dateEpochDay in yearStartEpoch..todayEpoch &&
                (tr.toAccountId == account.id || tr.fromAccountId == account.id)
        }

        val netTransfersInYear = yearTransfers.sumOf { tr ->
            var delta = 0.0
            if (tr.toAccountId == account.id) delta += tr.amount
            if (tr.fromAccountId == account.id) delta -= tr.amount
            delta
        }

        // Reconstruct Jan 1 opening balance from current balance minus YTD net transfers
        val jan1Balance = (account.balance - netTransfersInYear).coerceAtLeast(0.0)

        val completedQuinzaines = quinzaineIndex(today).coerceIn(0, 24)
        var ytdInterestFromQuinzaines = 0.0

        val depositsByQuinzaine = DoubleArray(24)
        val withdrawalsByQuinzaine = DoubleArray(24)

        yearTransfers.forEach { tr ->
            val date = LocalDate.ofEpochDay(tr.dateEpochDay)
            val qIdx = quinzaineIndex(date).coerceIn(0, 23)
            if (tr.toAccountId == account.id) {
                depositsByQuinzaine[qIdx] += tr.amount
            }
            if (tr.fromAccountId == account.id) {
                withdrawalsByQuinzaine[qIdx] += tr.amount
            }
        }

        for (q in 0 until completedQuinzaines) {
            // Deposit in quinzaine k earns starting at k+1 -> included if k < q
            var depositsActive = 0.0
            for (k in 0 until q) {
                depositsActive += depositsByQuinzaine[k]
            }
            // Withdrawal in quinzaine k stops earning at start of k -> deducted if k <= q
            var withdrawalsActive = 0.0
            for (k in 0..q) {
                withdrawalsActive += withdrawalsByQuinzaine[k]
            }
            val effectiveBalance = (jan1Balance + depositsActive - withdrawalsActive).coerceAtLeast(0.0)
            ytdInterestFromQuinzaines += effectiveBalance * (apy / 100.0) / 24.0
        }

        val ytdAccrued = (account.ytdInterestSeed.coerceAtLeast(0.0) + ytdInterestFromQuinzaines)
        val remainingQuinzaines = (24 - completedQuinzaines).coerceAtLeast(0)
        val projectedYearEnd = ytdAccrued +
            (remainingQuinzaines * account.balance.coerceAtLeast(0.0) * (apy / 100.0) / 24.0)

        val nextDepositCutoff = if (today.dayOfMonth <= 15) {
            today.withDayOfMonth(15)
        } else {
            today.withDayOfMonth(today.lengthOfMonth())
        }

        val nextWithdrawalOptimal = if (today.dayOfMonth <= 15) {
            today.withDayOfMonth(16)
        } else {
            today.plusMonths(1).withDayOfMonth(1)
        }

        val capRemaining = account.regulatedCapAmount?.let { cap ->
            (cap - account.balance).coerceAtLeast(0.0)
        }

        val hint = "Deposit ≤ ${nextDepositCutoff.format(shortDateFormatter)} • Withdraw ≥ ${nextWithdrawalOptimal.format(shortDateFormatter)}"

        return SavingsInterestSummary(
            accountId = account.id,
            accountName = account.name,
            apyPercent = apy,
            ytdAccruedInterest = ytdAccrued,
            projectedYearEndInterest = projectedYearEnd,
            completedQuinzaines = completedQuinzaines,
            regulatedCapAmount = account.regulatedCapAmount,
            capRemaining = capRemaining,
            nextDepositCutoffDate = nextDepositCutoff,
            nextWithdrawalOptimalDate = nextWithdrawalOptimal,
            windowHint = hint
        )
    }

    fun computeAll(
        accounts: List<AccountEntity>,
        transfers: List<AccountTransferEntity>,
        today: LocalDate = LocalDate.now()
    ): Map<String, SavingsInterestSummary> {
        return accounts
            .filter { !it.isArchived && it.type == "SAVINGS" }
            .mapNotNull { acc -> computeForAccount(acc, transfers, today)?.let { acc.id to it } }
            .toMap()
    }
}
