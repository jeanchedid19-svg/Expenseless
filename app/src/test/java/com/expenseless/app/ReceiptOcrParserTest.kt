package com.expenseless.app

import com.expenseless.app.domain.OcrLine
import com.expenseless.app.domain.ReceiptOcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReceiptOcrParserTest {

    @Test
    fun parsesFrenchReceiptWithTvaAndMealVoucherSplit() {
        val lines = listOf(
            OcrLine("CARREFOUR MARKET", 10f),
            OcrLine("12/12/2026", 30f),
            OcrLine("SALADE CESAR 8,50", 60f),
            OcrLine("SANDWICH POULET 5,00", 80f),
            OcrLine("BIERE BLONDE 4,50", 100f),
            OcrLine("LESSIVE LIQUIDE 12,00", 120f),
            OcrLine("TOTAL TTC 30,00 EUR", 150f),
            OcrLine("TVA 5,5% 0,70", 170f),
            OcrLine("TVA 20% 2,75", 190f)
        )
        val draft = ReceiptOcrParser.parse(
            lines = lines,
            today = LocalDate.of(2026, 12, 19),
            dailyVoucherCapEur = 25.0,
            voucherAlreadySpentToday = 0.0
        )

        assertEquals("CARREFOUR MARKET", draft.merchant)
        assertEquals(LocalDate.of(2026, 12, 12).toEpochDay(), draft.dateEpochDay)
        assertNotNull(draft.totalAmount)
        assertEquals(30.0, draft.totalAmount!!, 0.01)
        assertEquals(2, draft.vatBreakdown.size)
        assertEquals(3.45, draft.totalVatAmount!!, 0.01)
        assertEquals(13.50, draft.voucherEligibleTotal, 0.01)
        assertEquals(16.50, draft.personalComplementTotal, 0.01)
        assertTrue(draft.confidence >= 0.8f)
    }

    @Test
    fun enforcesRemainingDailyVoucherCap() {
        val lines = listOf(
            OcrLine("MONOPRIX", 10f),
            OcrLine("PLAT CHAUD 18,00", 40f),
            OcrLine("TOTAL TTC 18,00 €", 70f)
        )
        val draft = ReceiptOcrParser.parse(
            lines = lines,
            today = LocalDate.of(2026, 12, 19),
            dailyVoucherCapEur = 25.0,
            voucherAlreadySpentToday = 15.0
        )
        assertEquals(10.0, draft.voucherEligibleTotal, 0.01)
        assertEquals(8.0, draft.personalComplementTotal, 0.01)
    }
}
