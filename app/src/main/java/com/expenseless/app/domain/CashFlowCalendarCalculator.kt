package com.expenseless.app.domain

import com.expenseless.app.data.IncomeEntryEntity
import com.expenseless.app.data.SubscriptionEntity
import com.expenseless.app.data.TransactionEntity
import java.time.LocalDate
import java.time.YearMonth

/**
 * Pure Kotlin aggregator mapping every day of a calendar month to actual spend,
 * scheduled subscriptions, expected incomes, and low-balance warnings.
 */
object CashFlowCalendarCalculator {

    data class CalendarDayCell(
        val date: LocalDate,
        val dayOfMonth: Int,
        val actualSpend: Double,
        val expectedIncome: Double,
        val scheduledBills: Double,
        val netDelta: Double,
        val itemsCount: Int
    )

    data class MonthCalendarSummary(
        val yearMonth: YearMonth,
        val days: List<CalendarDayCell>,
        val totalSpend: Double,
        val totalIncome: Double,
        val totalBills: Double
    )

    fun buildMonth(
        yearMonth: YearMonth,
        transactions: List<TransactionEntity>,
        subscriptions: List<SubscriptionEntity>,
        incomeEntries: List<IncomeEntryEntity>
    ): MonthCalendarSummary {
        val daysInMonth = yearMonth.lengthOfMonth()
        val cells = (1..daysInMonth).map { dom ->
            val date = yearMonth.atDay(dom)
            val epochDay = date.toEpochDay()

            val dayTxs = transactions.filter { it.dateEpochDay == epochDay }
            val actualSpend = dayTxs.filter { it.amount > 0 }.sumOf { it.amount }
            val refunds = dayTxs.filter { it.amount < 0 }.sumOf { -it.amount }

            val daySubs = subscriptions.filter {
                it.status == "ACTIVE" && it.billingDayOfMonth.coerceIn(1, daysInMonth) == dom
            }
            val scheduledBills = daySubs.sumOf { it.amount }

            val dayIncomes = incomeEntries.filter { it.expectedDateEpochDay == epochDay }
            val expectedIncome = dayIncomes.sumOf { it.actualAmount ?: it.expectedAmount } + refunds

            CalendarDayCell(
                date = date,
                dayOfMonth = dom,
                actualSpend = actualSpend,
                expectedIncome = expectedIncome,
                scheduledBills = scheduledBills,
                netDelta = expectedIncome - actualSpend - scheduledBills,
                itemsCount = dayTxs.size + daySubs.size + dayIncomes.size
            )
        }

        return MonthCalendarSummary(
            yearMonth = yearMonth,
            days = cells,
            totalSpend = cells.sumOf { it.actualSpend },
            totalIncome = cells.sumOf { it.expectedIncome },
            totalBills = cells.sumOf { it.scheduledBills }
        )
    }
}
