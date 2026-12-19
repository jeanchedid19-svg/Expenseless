package com.expenseless.app

import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.domain.NaturalLanguageExpenseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NaturalLanguageExpenseParserTest {

    private val cards = listOf(
        CardEntity(id = "c_edenred", name = "Edenred", colorHex = "#FF0000", type = "MEAL_VOUCHER", billingCutoffDay = 25),
        CardEntity(id = "c_amex", name = "AMEX", colorHex = "#0000FF", type = "DEFERRED", billingCutoffDay = 25),
        CardEntity(id = "c_sg", name = "SG", colorHex = "#111111", type = "IMMEDIATE", billingCutoffDay = 25)
    )
    private val categories = listOf(
        CategoryEntity(id = "cat_groceries", name = "Groceries", colorHex = "#00FF00", iconName = "shopping_cart"),
        CategoryEntity(id = "cat_dining", name = "Dining", colorHex = "#FFAA00", iconName = "restaurant")
    )

    @Test
    fun parsesMultiCardSplitWithRemainderAndTags() {
        val today = LocalDate.of(2026, 12, 19)
        val cmd = NaturalLanguageExpenseParser.parse(
            input = "32€ Carrefour, 19€ Edenred rest AMEX #Paris ndf",
            cards = cards,
            categories = categories,
            today = today
        )

        assertEquals(32.0, cmd.totalAmount!!, 0.01)
        assertEquals("Carrefour", cmd.place)
        assertEquals("cat_groceries", cmd.categoryId)
        assertEquals("Paris", cmd.tripTag)
        assertTrue(cmd.isNdf)
        assertEquals(2, cmd.legs.size)
        assertEquals(19.0, cmd.legs[0].amount, 0.01)
        assertEquals("c_edenred", cmd.legs[0].cardId)
        assertEquals(13.0, cmd.legs[1].amount, 0.01)
        assertEquals("c_amex", cmd.legs[1].cardId)
        assertTrue(cmd.warnings.isEmpty())
    }

    @Test
    fun emitsWarningWhenSplitLegsMismatchTotal() {
        val cmd = NaturalLanguageExpenseParser.parse(
            input = "50€ Carrefour, 19€ Edenred and 13€ AMEX",
            cards = cards,
            categories = categories
        )
        assertEquals(50.0, cmd.totalAmount!!, 0.01)
        assertEquals(2, cmd.legs.size)
        assertFalse(cmd.warnings.isEmpty())
    }

    @Test
    fun resolvesSingleCardMentionAfterComma() {
        val cmd = NaturalLanguageExpenseParser.parse(
            input = "15€ McDonald's, SG",
            cards = cards,
            categories = categories
        )
        assertEquals(15.0, cmd.totalAmount!!, 0.01)
        assertEquals("McDonald's", cmd.place)
        assertEquals("c_sg", cmd.primaryCardId)
    }
}
