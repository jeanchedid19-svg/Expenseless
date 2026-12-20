package com.expenseless.app

import com.expenseless.app.data.MerchantRuleEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.MerchantRuleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MerchantRuleEngineTest {

    private fun sampleTx(
        id: String = "tx_1",
        place: String = "Uber Eats Paris",
        comments: String = "Team lunch",
        categoryId: String = "cat_other",
        cardId: String = "card_sg"
    ) = TransactionEntity(
        id = id,
        amount = 24.50,
        dateEpochDay = 20000L,
        cardId = cardId,
        categoryId = categoryId,
        place = place,
        comments = comments
    )

    @Test
    fun `contains match finds rule by priority order`() {
        val lowPriority = MerchantRuleEntity(
            id = "r1",
            name = "Generic Uber",
            pattern = "uber",
            targetCategoryId = "cat_transport",
            priority = 50
        )
        val highPriority = MerchantRuleEntity(
            id = "r2",
            name = "Uber Eats",
            pattern = "uber eats",
            targetCategoryId = "cat_food",
            targetTripTag = "Work",
            setIsNdf = true,
            priority = 10
        )

        val match = MerchantRuleEngine.findFirstMatch(
            rules = listOf(lowPriority, highPriority),
            merchant = "UBER EATS *ORDER"
        )
        assertNotNull(match)
        assertEquals("r2", match!!.rule.id)
        assertEquals("cat_food", match.targetCategoryId)
        assertEquals("Work", match.targetTripTag)
        assertEquals(true, match.setIsNdf)
    }

    @Test
    fun `regex validation rejects invalid patterns`() {
        assertNotNull(MerchantRuleEngine.validatePattern("[unclosed", "REGEX"))
        assertNull(MerchantRuleEngine.validatePattern("^sncf\\b", "REGEX"))
    }

    @Test
    fun `applyRule overrides only non-null targets and promotes ndfStatus`() {
        val rule = MerchantRuleEntity(
            id = "r_ndf",
            name = "SNCF",
            matchMode = "REGEX",
            pattern = "^sncf",
            targetCategoryId = "cat_travel",
            setIsNdf = true
        )
        val updated = MerchantRuleEngine.applyRule(rule, sampleTx(place = "SNCF TGV"))
        assertEquals("cat_travel", updated.categoryId)
        assertEquals("card_sg", updated.cardId)
        assertTrue(updated.isNdf)
        assertEquals("OPEN", updated.ndfStatus)
    }
}
