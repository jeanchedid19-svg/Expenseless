package com.expenseless.app

import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.AnnualTaxPackBuilder
import com.expenseless.app.domain.YearOverYearCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class AnnualTaxAndYoYTest {

    @Test
    fun `annual tax pack aggregates spend, NDF, and YoY comparison`() {
        val txs = listOf(
            TransactionEntity(
                id = "t1",
                dateEpochDay = LocalDate.of(2025, 6, 10).toEpochDay(),
                place = "Hotel",
                amount = 100.0,
                cardId = null,
                categoryId = "cat_travel"
            ),
            TransactionEntity(
                id = "t2",
                dateEpochDay = LocalDate.of(2026, 3, 15).toEpochDay(),
                place = "SNCF",
                amount = 150.0,
                cardId = null,
                categoryId = "cat_travel",
                isNdf = true,
                ndfStatus = "OPEN"
            )
        )
        val prev = AnnualTaxPackBuilder.build(2025, txs, emptyList(), emptyList(), mapOf("cat_travel" to "Travel"))
        val cur = AnnualTaxPackBuilder.build(2026, txs, emptyList(), emptyList(), mapOf("cat_travel" to "Travel"))

        assertEquals(100.0, prev.totalSpend, 0.001)
        assertEquals(150.0, cur.totalSpend, 0.001)
        assertEquals(150.0, cur.ndfTotal, 0.001)
        assertEquals(1, cur.ndfCount)

        val yoy = YearOverYearCalculator.compare(cur, prev)
        assertEquals(50.0, yoy.spendDelta, 0.001)
        assertEquals(50.0, yoy.spendChangePercent!!, 0.001)
    }
}
