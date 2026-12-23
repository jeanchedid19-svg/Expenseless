package com.expenseless.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionHtmlBuilderTest {

    @Test
    fun buildDashboardHtml_escapesXssAndMasksAmountsWhenRequested() {
        val snapshot = CompanionDashboardSnapshot(
            cycleLabel = "May 2026",
            currencySymbol = "€",
            spentInCycle = 420.50,
            monthlyBudget = 1200.0,
            safeDailyAllowance = 55.0,
            daysRemaining = 14,
            netWorth = 25_000.0,
            categories = listOf(CompanionCategoryRow("<script>alert(1)</script>", 420.5, 100.0)),
            recentTransactions = listOf(
                CompanionTxRow("2026-05-10", "Cafe \"Evil\" <img src=x onerror=alert(1)>", "Food", "SG", 12.34)
            ),
            envelopes = listOf(CompanionEnvelopeRow("Groceries", 100.0, 300.0)),
            goals = listOf(CompanionGoalRow("Emergency", 5000.0, 10000.0))
        )

        val html = CompanionHtmlBuilder.buildDashboardHtml(snapshot, maskAmounts = true)
        assertFalse(html.contains("<script>"))
        assertFalse(html.contains("<img src=x"))
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))
        assertTrue(html.contains("•••• €"))
        assertFalse(html.contains("420.50"))

        val json = CompanionHtmlBuilder.buildSummaryJson(snapshot, maskAmounts = true)
        assertTrue(json.contains("\"masked\":true"))
        assertFalse(json.contains("420.50"))
    }
}
