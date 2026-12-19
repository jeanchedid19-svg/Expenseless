package com.expenseless.app.domain

data class HeatmapDayCell(
    val dateEpochDay: Long,
    val discretionarySpend: Double,
    val intensityTier: Int, // 0 = no-spend, 1..4 = scaled
    val isFuture: Boolean
)

data class NoSpendHeatmapSummary(
    val cells: List<HeatmapDayCell>,
    val totalNoSpendDays: Int,
    val currentNoSpendStreak: Int,
    val longestNoSpendStreak: Int
)

/**
 * Pure Kotlin calculator for the "No-Spend Days" heatmap & streak tracker.
 */
object NoSpendHeatmapCalculator {

    fun compute(
        startEpochDay: Long,
        endEpochDay: Long,
        todayEpochDay: Long,
        dailySpend: Map<Long, Double>,
        recommendedDailyAllowance: Double
    ): NoSpendHeatmapSummary {
        val allowance = recommendedDailyAllowance.coerceAtLeast(1.0)
        val cells = mutableListOf<HeatmapDayCell>()
        var totalNoSpend = 0
        var longestStreak = 0
        var runningStreak = 0

        for (day in startEpochDay..endEpochDay) {
            val isFuture = day > todayEpochDay
            val spend = if (isFuture) 0.0 else (dailySpend[day] ?: 0.0).coerceAtLeast(0.0)
            val tier = when {
                isFuture -> 0
                spend <= 0.0 -> 0
                spend <= allowance * 0.5 -> 1
                spend <= allowance -> 2
                spend <= allowance * 1.5 -> 3
                else -> 4
            }
            if (!isFuture) {
                if (spend <= 0.0) {
                    totalNoSpend++
                    runningStreak++
                    if (runningStreak > longestStreak) longestStreak = runningStreak
                } else {
                    runningStreak = 0
                }
            }
            cells += HeatmapDayCell(day, spend, tier, isFuture)
        }

        return NoSpendHeatmapSummary(
            cells = cells,
            totalNoSpendDays = totalNoSpend,
            currentNoSpendStreak = runningStreak,
            longestNoSpendStreak = longestStreak
        )
    }
}
