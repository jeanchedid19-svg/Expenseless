package com.expenseless.app.domain

import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerQueryEngineTest {

    private val cats = listOf(
        CategoryEntity("cat_food", "Food", "Restaurant", "#F59E0B"),
        CategoryEntity("cat_tech", "Tech", "Devices", "#6366F1")
    )

    private val txs = listOf(
        TransactionEntity("t1", 100L, "Carrefour", "Groceries", 50.0, "c1", "cat_food"),
        TransactionEntity("t2", 105L, "Carrefour", "Snacks", 30.0, "c1", "cat_food"),
        TransactionEntity("t3", 106L, "Apple Store", "Cable", 25.0, "c1", "cat_tech"),
        TransactionEntity("t4", 70L, "Carrefour", "Last cycle", 40.0, "c1", "cat_food"),
        TransactionEntity("t5", 107L, "Hotel NDF", "Work trip", 200.0, "c1", "cat_food", isNdf = true)
    )

    @Test
    fun sumByMerchantAndCompareCategoryExcludeNdf() {
        val sum = LedgerQueryEngine.sumByMerchant(txs, "carrefour", 90L, 120L)
        assertEquals(2, sum.count)
        assertEquals(80.0, sum.total, 0.01)
        assertEquals(40.0, sum.average, 0.01)

        val cmp = LedgerQueryEngine.compareCategory(txs, cats, "Food", 90L, 120L, 60L, 89L)
        assertEquals(80.0, cmp.currentTotal, 0.01)
        assertEquals(40.0, cmp.priorTotal, 0.01)
        assertEquals(40.0, cmp.deltaAmount, 0.01)
        assertEquals(100.0, cmp.deltaPercent, 0.01)
    }

    @Test
    fun topMerchantsVelocityAndOfflineAnswerWork() {
        val top = LedgerQueryEngine.topMerchants(txs, 90L, 120L, 3)
        assertEquals("Carrefour", top.first().merchant)
        assertEquals(80.0, top.first().total, 0.01)

        val velocity = LedgerQueryEngine.spendingVelocity(txs, 100L, 129L, 600.0, 109L)
        assertEquals(105.0, velocity.spentToDate, 0.01)
        assertEquals(10.5, velocity.burnPerDay, 0.01)

        val offline = LedgerQueryEngine.answerOfflineQuestion("Who are my top merchants?", txs, cats, 90L, 120L, 600.0, 110L)
        assertTrue(offline.summaryText.contains("Carrefour"))
    }
}
