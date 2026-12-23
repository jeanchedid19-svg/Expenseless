package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.AccountTransferEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class QuinzaineCapStatus {
    OPEN,
    NEAR_CAP,
    AT_CAP,
    OVER_CAP
}

data class QuinzaineCapMeter(
    val accountId: String,
    val accountName: String,
    val accountType: String, // "LIVRET_A", "LDDS", "LEP", "PEA", "SAVINGS_OTHER"
    val currentAmount: Double,
    val legalCap: Double,
    val headroom: Double,
    val fillFraction: Float,
    val status: QuinzaineCapStatus,
    val apyPercent: Double,
    val isContributionCapOnly: Boolean, // true for PEA (150k deposits, gains excluded)
    val optimalDepositCutoffDate: LocalDate,
    val optimalWithdrawalDate: LocalDate,
    val daysUntilDepositCutoff: Long,
    val timingHint: String
)

data class QuinzaineOptimizationReport(
    val asOfDate: LocalDate,
    val isNudgeDay: Boolean,
    val nudgeHeadline: String?,
    val nextDepositCutoffDate: LocalDate,
    val nextWithdrawalOptimalDate: LocalDate,
    val daysUntilDepositCutoff: Long,
    val meters: List<QuinzaineCapMeter> = emptyList(),
    val totalHeadroomAcrossRegulated: Double = 0.0,
    val totalMissedInterestPer1000Eur: Double = 0.0,
    val ytdEstimatedInterestTotal: Double = 0.0
)

/**
 * Pure Kotlin French quinzaine optimizer & regulated cap monitor (Livret A / LDDS / LEP / PEA).
 * Zero `android.*` imports.
 */
object QuinzaineOptimizerCalculator {

    const val LIVRET_A_CAP = FrenchTaxRadarCalculator.LIVRET_A_LEGAL_CAP // 22_950.0
    const val LDDS_CAP = FrenchTaxRadarCalculator.LDDS_LEGAL_CAP // 12_000.0
    const val LEP_CAP = FrenchTaxRadarCalculator.LEP_LEGAL_CAP // 10_000.0
    const val PEA_CONTRIBUTION_CAP = FrenchTaxRadarCalculator.PEA_CONTRIBUTION_CAP // 150_000.0

    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

    /**
     * Returns true on the day before a quinzaine cutoff:
     * - 14th (before 15th cutoff)
     * - 29th on 30/31-day months, or `lengthOfMonth() - 1` in February (27th in common year, 28th in leap year).
     */
    fun isNudgeDay(date: LocalDate): Boolean {
        if (date.dayOfMonth == 14) return true
        val monthEndNudgeDay = (date.lengthOfMonth() - 1).coerceAtMost(29)
        return date.dayOfMonth == monthEndNudgeDay
    }

    fun nextDepositCutoff(today: LocalDate): LocalDate {
        return if (today.dayOfMonth <= 15) {
            today.withDayOfMonth(15)
        } else {
            today.withDayOfMonth(today.lengthOfMonth())
        }
    }

    fun nextWithdrawalOptimal(today: LocalDate): LocalDate {
        return if (today.dayOfMonth <= 15) {
            today.withDayOfMonth(16)
        } else {
            today.plusMonths(1).withDayOfMonth(1)
        }
    }

    /**
     * Interest lost for one missed quinzaine (1/24 of annual rate).
     */
    fun missedInterestIfLate(amount: Double, apyPercent: Double): Double {
        if (amount <= 0.0 || apyPercent <= 0.0) return 0.0
        return amount * (apyPercent / 100.0) / 24.0
    }

    fun classifyCapStatus(amount: Double, cap: Double): QuinzaineCapStatus {
        if (cap <= 0.0) return QuinzaineCapStatus.OPEN
        val ratio = amount / cap
        return when {
            amount > cap + 0.01 -> QuinzaineCapStatus.OVER_CAP
            ratio >= 0.999 -> QuinzaineCapStatus.AT_CAP
            ratio >= 0.85 -> QuinzaineCapStatus.NEAR_CAP
            else -> QuinzaineCapStatus.OPEN
        }
    }

    fun classifyRegulatedKind(account: AccountEntity): String? {
        val nameLower = account.name.lowercase(Locale.ROOT)
        val assetClass = account.assetClass.uppercase(Locale.ROOT)
        return when {
            assetClass == "PEA" || (account.type == "INVESTMENT" && nameLower.contains("pea")) -> "PEA"
            account.type == "SAVINGS" && nameLower.contains("livret a") -> "LIVRET_A"
            account.type == "SAVINGS" && (nameLower.contains("ldds") || nameLower.contains("ldd")) -> "LDDS"
            account.type == "SAVINGS" && nameLower.contains("lep") -> "LEP"
            account.type == "SAVINGS" && (account.regulatedCapAmount ?: 0.0) > 0.0 -> "SAVINGS_OTHER"
            else -> null
        }
    }

    fun computeReport(
        accounts: List<AccountEntity>,
        transfers: List<AccountTransferEntity>,
        today: LocalDate = LocalDate.now()
    ): QuinzaineOptimizationReport {
        val activeAccounts = accounts.filter { !it.isArchived }
        val cutoff = nextDepositCutoff(today)
        val withdraw = nextWithdrawalOptimal(today)
        val daysToCutoff = ChronoUnit.DAYS.between(today, cutoff).coerceAtLeast(0L)
        val nudgeDay = isNudgeDay(today)

        var ytdTotal = 0.0
        var highestApy = 0.0

        val meters = activeAccounts.mapNotNull { account ->
            val kind = classifyRegulatedKind(account) ?: return@mapNotNull null
            val isPea = kind == "PEA"
            val legalCap = if (isPea) {
                account.regulatedCapAmount?.takeIf { it > 0.0 } ?: PEA_CONTRIBUTION_CAP
            } else {
                FrenchTaxRadarCalculator.inferLegalCap(account) ?: return@mapNotNull null
            }

            val trackedAmount = if (isPea) {
                val relatedTransfers = transfers.filter {
                    it.toAccountId == account.id || it.fromAccountId == account.id
                }
                if (relatedTransfers.isNotEmpty()) {
                    val netContributions = relatedTransfers.sumOf { tr ->
                        var delta = 0.0
                        if (tr.toAccountId == account.id) delta += tr.amount
                        if (tr.fromAccountId == account.id) delta -= tr.amount
                        delta
                    }.coerceAtLeast(0.0)
                    netContributions
                } else {
                    account.balance.coerceAtLeast(0.0)
                }
            } else {
                account.balance.coerceAtLeast(0.0)
            }

            val headroom = (legalCap - trackedAmount).coerceAtLeast(0.0)
            val fillFraction = (trackedAmount / legalCap).toFloat().coerceIn(0f, 1f)
            val status = classifyCapStatus(trackedAmount, legalCap)
            val apy = if (isPea) 0.0 else (account.apyPercent?.coerceAtLeast(0.0) ?: 0.0)
            if (!isPea && apy > highestApy) highestApy = apy

            if (!isPea && apy > 0.0) {
                SavingsInterestCalculator.computeForAccount(account, transfers, today)?.let {
                    ytdTotal += it.ytdAccruedInterest
                }
            }

            val hint = when {
                isPea -> "Contribution cap (${String.format(Locale.US, "%,.0f", headroom)} € left; gains excluded)"
                status == QuinzaineCapStatus.OVER_CAP -> "Above cap via capitalized interest — no new deposits"
                status == QuinzaineCapStatus.AT_CAP -> "Cap reached — route surplus to LDDS / PEA"
                else -> "Deposit ≤ ${cutoff.format(shortDateFormatter)} • Withdraw ≥ ${withdraw.format(shortDateFormatter)}"
            }

            QuinzaineCapMeter(
                accountId = account.id,
                accountName = account.name,
                accountType = kind,
                currentAmount = trackedAmount,
                legalCap = legalCap,
                headroom = headroom,
                fillFraction = fillFraction,
                status = status,
                apyPercent = apy,
                isContributionCapOnly = isPea,
                optimalDepositCutoffDate = cutoff,
                optimalWithdrawalDate = withdraw,
                daysUntilDepositCutoff = daysToCutoff,
                timingHint = hint
            )
        }.sortedWith(compareBy<QuinzaineCapMeter> { it.isContributionCapOnly }.thenByDescending { it.apyPercent })

        val openRegulatedHeadroom = meters
            .filter { !it.isContributionCapOnly && it.headroom > 0.0 }
            .sumOf { it.headroom }

        val headline = if (nudgeDay && meters.any { !it.isContributionCapOnly && it.headroom > 0.0 }) {
            "Quinzaine cutoff tomorrow (${cutoff.format(shortDateFormatter)}): deposit before midnight to lock in this period's interest."
        } else if (daysToCutoff <= 2L && meters.any { !it.isContributionCapOnly && it.headroom > 0.0 }) {
            "Quinzaine cutoff in ${daysToCutoff}d (${cutoff.format(shortDateFormatter)})"
        } else {
            null
        }

        return QuinzaineOptimizationReport(
            asOfDate = today,
            isNudgeDay = nudgeDay,
            nudgeHeadline = headline,
            nextDepositCutoffDate = cutoff,
            nextWithdrawalOptimalDate = withdraw,
            daysUntilDepositCutoff = daysToCutoff,
            meters = meters,
            totalHeadroomAcrossRegulated = openRegulatedHeadroom,
            totalMissedInterestPer1000Eur = missedInterestIfLate(1000.0, highestApy),
            ytdEstimatedInterestTotal = ytdTotal
        )
    }
}
