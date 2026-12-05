package com.expenseless.app.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class BillingCycleWindow(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val startDaySetting: Int,
    val totalDays: Int,
    val daysElapsed: Int,
    val daysRemaining: Int
) {
    private val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    val label: String
        get() = "${startDate.format(formatter)} – ${endDate.format(formatter)}"

    val startEpochDay: Long
        get() = startDate.toEpochDay()

    val endEpochDay: Long
        get() = endDate.toEpochDay()
}

object BillingCycleCalculator {

    fun calculateCycle(
        referenceDate: LocalDate = LocalDate.now(),
        startDay: Int = 26,
        cycleOffset: Int = 0
    ): BillingCycleWindow {
        val safeStartDay = startDay.coerceIn(1, 28)

        val baseStartYearMonth = if (safeStartDay == 1) {
            YearMonth.from(referenceDate)
        } else if (referenceDate.dayOfMonth >= safeStartDay) {
            YearMonth.from(referenceDate)
        } else {
            YearMonth.from(referenceDate).minusMonths(1)
        }

        val targetStartYearMonth = baseStartYearMonth.plusMonths(cycleOffset.toLong())
        val startDate = targetStartYearMonth.atDay(
            safeStartDay.coerceAtMost(targetStartYearMonth.lengthOfMonth())
        )

        val endDate = if (safeStartDay == 1) {
            targetStartYearMonth.atEndOfMonth()
        } else {
            val nextMonth = targetStartYearMonth.plusMonths(1)
            val endDay = (safeStartDay - 1).coerceAtMost(nextMonth.lengthOfMonth())
            nextMonth.atDay(endDay)
        }

        val totalDays = (ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1).coerceAtLeast(1)

        val today = referenceDate
        val daysElapsed = when {
            today.isBefore(startDate) -> 0
            today.isAfter(endDate) -> totalDays
            else -> (ChronoUnit.DAYS.between(startDate, today).toInt() + 1).coerceIn(1, totalDays)
        }
        val daysRemaining = (totalDays - daysElapsed).coerceAtLeast(0)

        return BillingCycleWindow(
            startDate = startDate,
            endDate = endDate,
            startDaySetting = safeStartDay,
            totalDays = totalDays,
            daysElapsed = daysElapsed,
            daysRemaining = daysRemaining
        )
    }
}
