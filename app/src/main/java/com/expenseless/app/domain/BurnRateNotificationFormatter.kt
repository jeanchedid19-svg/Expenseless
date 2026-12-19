package com.expenseless.app.domain

import java.util.Locale
import kotlin.math.abs

data class BurnRateNotificationContent(
    val title: String,
    val subtitle: String,
    val redactedTitle: String,
    val redactedSubtitle: String,
    val microAmounts: List<Double>
)

/**
 * Pure Kotlin formatter for the persistent Burn-Rate Shade Notification.
 */
object BurnRateNotificationFormatter {

    fun format(
        safeDailyAllowance: Double,
        daysRemaining: Int,
        spentToday: Double,
        cycleProgressPercent: Int,
        microAmounts: List<Double> = listOf(5.0, 15.0, 30.0)
    ): BurnRateNotificationContent {
        val safeDays = daysRemaining.coerceAtLeast(0)
        val clampedProgress = cycleProgressPercent.coerceIn(0, 100)
        val title = if (safeDailyAllowance >= 0.0) {
            String.format(Locale.US, "%.2f €/day safe • %dd left", safeDailyAllowance, safeDays)
        } else {
            String.format(Locale.US, "Over pace by %.2f € • %dd left", abs(safeDailyAllowance), safeDays)
        }
        val subtitle = String.format(
            Locale.US,
            "Spent today: %.2f € • Cycle: %d%%",
            spentToday.coerceAtLeast(0.0),
            clampedProgress
        )
        return BurnRateNotificationContent(
            title = title,
            subtitle = subtitle,
            redactedTitle = "Daily budget active",
            redactedSubtitle = "Tap to view or quick-log",
            microAmounts = microAmounts.take(3)
        )
    }
}
