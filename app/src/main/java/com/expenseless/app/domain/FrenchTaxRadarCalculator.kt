package com.expenseless.app.domain

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.TaxMilestoneEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class PeaExemptionStatus {
    TAX_EXEMPT_IR,
    COUNTDOWN,
    DATE_MISSING
}

data class PeaTaxSummary(
    val accountId: String,
    val accountName: String,
    val balance: Double,
    val openedDate: LocalDate?,
    val maturityDate: LocalDate?,
    val daysRemaining: Long,
    val monthsRemaining: Long,
    val status: PeaExemptionStatus,
    val statusSummary: String
)

data class RegulatedCapSummary(
    val accountId: String,
    val accountName: String,
    val balance: Double,
    val legalCap: Double,
    val headroom: Double,
    val fillFraction: Float,
    val isNearOrAtCap: Boolean
)

data class UpcomingFiscalMilestone(
    val milestone: TaxMilestoneEntity,
    val effectiveDueDate: LocalDate,
    val daysUntilDue: Long,
    val isOverdue: Boolean
)

data class FrenchTaxRadarSummary(
    val peaSummaries: List<PeaTaxSummary> = emptyList(),
    val regulatedCaps: List<RegulatedCapSummary> = emptyList(),
    val upcomingMilestones: List<UpcomingFiscalMilestone> = emptyList(),
    val nextAlertSummary: String? = null
)

object FrenchTaxRadarCalculator {

    const val LIVRET_A_LEGAL_CAP = 22_950.0
    const val LDDS_LEGAL_CAP = 12_000.0
    const val LEP_LEGAL_CAP = 10_000.0
    const val PEA_CONTRIBUTION_CAP = 150_000.0

    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    fun inferLegalCap(account: AccountEntity): Double? {
        account.regulatedCapAmount?.takeIf { it > 0.0 }?.let { return it }
        val nameLower = account.name.lowercase(Locale.ROOT)
        return when {
            account.type == "SAVINGS" && nameLower.contains("livret a") -> LIVRET_A_LEGAL_CAP
            account.type == "SAVINGS" && (nameLower.contains("ldds") || nameLower.contains("ldd")) -> LDDS_LEGAL_CAP
            account.type == "SAVINGS" && nameLower.contains("lep") -> LEP_LEGAL_CAP
            else -> null
        }
    }

    fun isPeaAccount(account: AccountEntity): Boolean {
        if (account.type != "INVESTMENT") return false
        val nameLower = account.name.lowercase(Locale.ROOT)
        return nameLower.contains("pea")
    }

    fun evaluatePeaExemption(
        account: AccountEntity,
        today: LocalDate = LocalDate.now()
    ): PeaTaxSummary {
        val openedDate = account.openedDateEpochDay?.let { LocalDate.ofEpochDay(it) }
        if (openedDate == null) {
            return PeaTaxSummary(
                accountId = account.id,
                accountName = account.name,
                balance = account.balance,
                openedDate = null,
                maturityDate = null,
                daysRemaining = 0L,
                monthsRemaining = 0L,
                status = PeaExemptionStatus.DATE_MISSING,
                statusSummary = "Set opening date to track 5-year tax exemption (17.2% vs 30% PFU)"
            )
        }
        val maturityDate = openedDate.plusYears(5)
        val daysRemaining = ChronoUnit.DAYS.between(today, maturityDate).coerceAtLeast(0L)
        return if (!today.isBefore(maturityDate)) {
            PeaTaxSummary(
                accountId = account.id,
                accountName = account.name,
                balance = account.balance,
                openedDate = openedDate,
                maturityDate = maturityDate,
                daysRemaining = 0L,
                monthsRemaining = 0L,
                status = PeaExemptionStatus.TAX_EXEMPT_IR,
                statusSummary = "Exempt (>5 yrs since ${openedDate.format(shortDateFormatter)}) • 17.2% social levies only"
            )
        } else {
            val monthsRemaining = ChronoUnit.MONTHS.between(today, maturityDate).coerceAtLeast(0L)
            val years = monthsRemaining / 12
            val months = monthsRemaining % 12
            val horizonLabel = when {
                years > 0 && months > 0 -> "${years}y ${months}m left"
                years > 0 -> "${years}y left"
                months > 0 -> "${months}m left"
                else -> "${daysRemaining}d left"
            }
            PeaTaxSummary(
                accountId = account.id,
                accountName = account.name,
                balance = account.balance,
                openedDate = openedDate,
                maturityDate = maturityDate,
                daysRemaining = daysRemaining,
                monthsRemaining = monthsRemaining,
                status = PeaExemptionStatus.COUNTDOWN,
                statusSummary = "$horizonLabel ($daysRemaining d) -> 17.2% exemption on ${maturityDate.format(shortDateFormatter)}"
            )
        }
    }

    fun defaultAnnualMilestones(year: Int): List<TaxMilestoneEntity> = listOf(
        TaxMilestoneEntity(
            id = "tax_default_declaration_$year",
            title = "Déclaration de revenus",
            dueDateEpochDay = LocalDate.of(year, 5, 25).toEpochDay(),
            category = "DECLARATION",
            isRecurringAnnual = true,
            notes = "Annual French income tax filing deadline (zone/department dependent)"
        ),
        TaxMilestoneEntity(
            id = "tax_default_solde_ir_$year",
            title = "Solde Impôt sur le Revenu",
            dueDateEpochDay = LocalDate.of(year, 9, 25).toEpochDay(),
            category = "SOLDE_IR",
            isRecurringAnnual = true,
            notes = "Annual income tax balance settlement if applicable"
        ),
        TaxMilestoneEntity(
            id = "tax_default_fonciere_$year",
            title = "Taxe foncière",
            dueDateEpochDay = LocalDate.of(year, 10, 15).toEpochDay(),
            category = "TAXE_FONCIERE",
            isRecurringAnnual = true,
            notes = "Annual property tax payment deadline"
        )
    )

    fun computeRadar(
        accounts: List<AccountEntity>,
        milestones: List<TaxMilestoneEntity>,
        today: LocalDate = LocalDate.now()
    ): FrenchTaxRadarSummary {
        val activeAccounts = accounts.filter { !it.isArchived }

        val peaSummaries = activeAccounts
            .filter { isPeaAccount(it) }
            .map { evaluatePeaExemption(it, today) }

        val regulatedCaps = activeAccounts
            .mapNotNull { acc ->
                val cap = inferLegalCap(acc) ?: return@mapNotNull null
                val headroom = (cap - acc.balance).coerceAtLeast(0.0)
                val fraction = (acc.balance / cap).toFloat().coerceIn(0f, 1f)
                RegulatedCapSummary(
                    accountId = acc.id,
                    accountName = acc.name,
                    balance = acc.balance,
                    legalCap = cap,
                    headroom = headroom,
                    fillFraction = fraction,
                    isNearOrAtCap = fraction >= 0.90f
                )
            }

        val combinedMilestones = if (milestones.isEmpty()) {
            defaultAnnualMilestones(today.year)
        } else {
            milestones
        }

        val upcomingMilestones = combinedMilestones.map { ms ->
            val rawDate = LocalDate.ofEpochDay(ms.dueDateEpochDay)
            val effectiveDate = if (ms.isRecurringAnnual && rawDate.year < today.year) {
                rawDate.withYear(today.year).let { adjusted ->
                    if (ms.isCompleted && adjusted.isBefore(today)) adjusted.plusYears(1) else adjusted
                }
            } else {
                rawDate
            }
            val daysUntil = ChronoUnit.DAYS.between(today, effectiveDate)
            UpcomingFiscalMilestone(
                milestone = ms,
                effectiveDueDate = effectiveDate,
                daysUntilDue = daysUntil,
                isOverdue = !ms.isCompleted && daysUntil < 0L
            )
        }.sortedWith(compareBy<UpcomingFiscalMilestone> { it.milestone.isCompleted }.thenBy { it.effectiveDueDate })

        val nextPending = upcomingMilestones.firstOrNull { !it.milestone.isCompleted }
        val nearCap = regulatedCaps.firstOrNull { it.isNearOrAtCap }
        val peaSoon = peaSummaries.firstOrNull { it.status == PeaExemptionStatus.COUNTDOWN }
        val nextAlertSummary = when {
            nextPending != null && nextPending.daysUntilDue in 0..30 ->
                "${nextPending.milestone.title} in ${nextPending.daysUntilDue}d (${nextPending.effectiveDueDate.format(shortDateFormatter)})"
            nearCap != null ->
                "${nearCap.accountName} at ${(nearCap.fillFraction * 100).toInt()}% of legal cap"
            peaSoon != null ->
                "${peaSoon.accountName}: ${peaSoon.statusSummary}"
            else -> null
        }

        return FrenchTaxRadarSummary(
            peaSummaries = peaSummaries,
            regulatedCaps = regulatedCaps,
            upcomingMilestones = upcomingMilestones,
            nextAlertSummary = nextAlertSummary
        )
    }
}
