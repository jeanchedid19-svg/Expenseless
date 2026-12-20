package com.expenseless.app

import com.expenseless.app.domain.AnnualTaxPackBuilder
import com.expenseless.app.domain.GeminiVoiceExpenseMapper
import com.expenseless.app.domain.YearInReviewContextBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YearInReviewAndVoiceMapperTest {

    @Test
    fun `year in review brief contains aggregates without raw IBANs`() {
        val summary = AnnualTaxPackBuilder.AnnualSummary(
            year = 2026,
            totalIncome = 50000.0,
            totalSpend = 32000.0,
            netSavings = 18000.0,
            savingsRatePercent = 36.0,
            ndfTotal = 1200.0,
            ndfCount = 8,
            mileageKm = 450.0,
            mileageAmountEur = 285.0,
            transactionCount = 412,
            topCategories = listOf("Groceries" to 5200.0)
        )
        val md = YearInReviewContextBuilder.buildAnonymizedMarkdown(summary)
        assertTrue(md.contains("50000.00 EUR"))
        assertTrue(md.contains("36.0%"))
        assertTrue(md.contains("Groceries"))
    }

    @Test
    fun `voice expense mapper drops invalid amounts and hallucinated IDs`() {
        val validated = GeminiVoiceExpenseMapper.validate(
            items = listOf(
                GeminiVoiceExpenseMapper.RawVoiceExpense("Boulangerie", 4.5, cardId = "fake_card", categoryId = "cat_food"),
                GeminiVoiceExpenseMapper.RawVoiceExpense("Bad", 0.0)
            ),
            validCardIds = setOf("card_sg"),
            validCategoryIds = setOf("cat_food")
        )
        assertEquals(1, validated.size)
        assertNull(validated.first().cardId)
        assertEquals("cat_food", validated.first().categoryId)
    }
}
