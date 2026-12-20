package com.expenseless.app

import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.ActivityFilterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityFilterEngineTest {

    private val txs = listOf(
        TransactionEntity(
            id = "t1",
            amount = 15.0,
            dateEpochDay = 100L,
            cardId = "card_sg",
            categoryId = "cat_food",
            place = "Boulangerie",
            comments = "Breakfast",
            tripTag = "Paris",
            isNdf = false
        ),
        TransactionEntity(
            id = "t2",
            amount = 120.0,
            dateEpochDay = 105L,
            cardId = "card_amex",
            categoryId = "cat_travel",
            place = "SNCF",
            comments = "Client visit",
            tripTag = "Lyon",
            isNdf = true,
            ndfStatus = "OPEN"
        )
    )

    @Test
    fun `filters by amount range and NDF status`() {
        val criteria = ActivityFilterEngine.FilterCriteria(
            ndfFilter = "NDF_ONLY",
            minAmount = 50.0,
            maxAmount = 200.0
        )
        val result = ActivityFilterEngine.filter(txs, criteria)
        assertEquals(1, result.size)
        assertEquals("t2", result.first().id)
        assertEquals(2, criteria.activeBadgeCount)
    }

    @Test
    fun `round-trips saved search filter preset`() {
        val criteria = ActivityFilterEngine.FilterCriteria(
            queryText = "client",
            cardIds = setOf("card_amex"),
            categoryIds = setOf("cat_travel"),
            tripTag = "Lyon",
            ndfFilter = "NDF_ONLY",
            minAmount = 10.0
        )
        val entity = ActivityFilterEngine.toSavedPreset("p1", "Work Travel", criteria)
        val restored = ActivityFilterEngine.fromSavedPreset(entity)
        assertEquals(criteria, restored)
        assertTrue(restored.isActive)
    }
}
