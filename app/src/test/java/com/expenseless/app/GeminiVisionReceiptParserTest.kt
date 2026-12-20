package com.expenseless.app

import com.expenseless.app.domain.GeminiVisionReceiptParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GeminiVisionReceiptParserTest {

    @Test
    fun `parseAndValidate computes Edenred split and guards hallucinated IDs`() {
        val json = """
            {
              "merchant": "Carrefour City",
              "dateIso": "2026-12-19",
              "totalTtc": 30.0,
              "totalHt": 27.5,
              "totalVat": 2.5,
              "cardId": "hallucinated_card",
              "categoryId": "cat_groceries",
              "vatLines": [{"ratePercent": 5.5, "htAmount": 18.96, "vatAmount": 1.04}],
              "items": [
                {"name": "Baguette & Salad", "amount": 18.0, "mealVoucherEligible": true},
                {"name": "Laundry Detergent", "amount": 12.0, "mealVoucherEligible": false}
              ]
            }
        """.trimIndent()
        val parsed = GeminiVisionReceiptParser.parseAndValidate(
            rawJson = json,
            validCardIds = setOf("card_edenred", "card_amex"),
            validCategoryIds = setOf("cat_groceries")
        )
        assertNotNull(parsed)
        assertEquals("Carrefour City", parsed!!.merchant)
        assertEquals("2026-12-19", parsed.dateIso)
        assertNull(parsed.suggestedCardId)
        assertEquals("cat_groceries", parsed.suggestedCategoryId)
        assertEquals(18.0, parsed.mealVoucherEligibleTotal, 0.001)
        assertEquals(12.0, parsed.personalRemainderTotal, 0.001)
        assertEquals(1, parsed.vatLines.size)
    }

    @Test
    fun `parseAndValidate rejects invalid totalTtc`() {
        assertNull(
            GeminiVisionReceiptParser.parseAndValidate(
                rawJson = """{"merchant":"Test","totalTtc":-5.0}""",
                validCardIds = emptySet(),
                validCategoryIds = emptySet()
            )
        )
    }
}
