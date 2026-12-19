package com.expenseless.app

import com.expenseless.app.domain.BurnRateNotificationFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BurnRateNotificationFormatterTest {

    @Test
    fun formatsPositiveAllowanceAndRedactedCopy() {
        val content = BurnRateNotificationFormatter.format(
            safeDailyAllowance = 42.5,
            daysRemaining = 11,
            spentToday = 12.5,
            cycleProgressPercent = 61
        )
        assertEquals("42.50 €/day safe • 11d left", content.title)
        assertEquals("Spent today: 12.50 € • Cycle: 61%", content.subtitle)
        assertEquals("Daily budget active", content.redactedTitle)
        assertEquals(listOf(5.0, 15.0, 30.0), content.microAmounts)
    }

    @Test
    fun formatsOverPaceState() {
        val content = BurnRateNotificationFormatter.format(
            safeDailyAllowance = -8.2,
            daysRemaining = 3,
            spentToday = 55.0,
            cycleProgressPercent = 90
        )
        assertTrue(content.title.startsWith("Over pace by 8.20 €"))
    }
}
