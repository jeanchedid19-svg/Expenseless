package com.expenseless.app

import com.expenseless.app.domain.TravelFxAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Test

class TravelFxAnalyzerTest {

    @Test
    fun convertsAndComparesWeekdayVsWeekend() {
        val conv = TravelFxAnalyzer.convert(100.0, "USD", 0.92, feePercent = 2.8)
        assertEquals(92.0, conv.baseBeforeFeeEur, 0.01)
        assertEquals(2.58, conv.feeEur, 0.01)
        assertEquals(94.58, conv.totalSettledEur, 0.01)

        val wkdy = TravelFxAnalyzer.compareCards(100.0, isWeekend = false)
        assertEquals("Revolut", wkdy.recommendedCard)
        assertEquals(100.0, wkdy.revolutNetCostEur, 0.01)
        assertEquals(102.3, wkdy.amexNetCostEur, 0.01)

        val wknd = TravelFxAnalyzer.compareCards(100.0, isWeekend = true)
        assertEquals("Revolut", wknd.recommendedCard)
        assertEquals(101.0, wknd.revolutNetCostEur, 0.01)
    }
}
