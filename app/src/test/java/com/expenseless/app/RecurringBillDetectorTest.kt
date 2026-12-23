package com.expenseless.app

import com.expenseless.app.data.SubscriptionEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.data.TransactionWithDetails
import com.expenseless.app.domain.RecurringBillDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RecurringBillDetectorTest {

    private fun tx(id: String, place: String, amount: Double, date: LocalDate) = TransactionWithDetails(
        transaction = TransactionEntity(
            id = id,
            dateEpochDay = date.toEpochDay(),
            place = place,
            comments = "",
            amount = amount,
            cardId = "c1",
            categoryId = "cat1"
        ),
        card = null,
        category = null
    )

    @Test
    fun detectsUntrackedMonthlyBillAndIgnoresAlreadyTracked() {
        val txs = listOf(
            tx("1", "Spotify", 11.99, LocalDate.of(2026, 9, 10)),
            tx("2", "Spotify", 11.99, LocalDate.of(2026, 10, 10)),
            tx("3", "Spotify", 11.99, LocalDate.of(2026, 11, 10)),
            tx("4", "Basic Fit", 24.99, LocalDate.of(2026, 9, 1)),
            tx("5", "Basic Fit", 24.99, LocalDate.of(2026, 10, 1)),
            tx("6", "Basic Fit", 24.99, LocalDate.of(2026, 11, 1))
        )
        val existing = listOf(
            SubscriptionEntity(
                id = "s1", title = "Spotify", amount = 11.99,
                billingDayOfMonth = 10, startDateEpochDay = LocalDate.of(2026, 1, 10).toEpochDay(),
                endDateEpochDay = null, cardId = "c1", categoryId = "cat1", status = "ACTIVE"
            )
        )
        val report = RecurringBillDetector.detect(txs, existing)
        assertEquals(1, report.untrackedBills.size)
        assertEquals("Basic Fit", report.untrackedBills.first().merchant)
        assertEquals("MONTHLY", report.untrackedBills.first().billingPeriod)
    }

    @Test
    fun detectsSilentPriceHikeOverFivePercentAndOneEuro() {
        val txs = listOf(
            tx("1", "Orange Fibre", 29.99, LocalDate.of(2026, 9, 5)),
            tx("2", "Orange Fibre", 29.99, LocalDate.of(2026, 10, 5)),
            tx("3", "Orange Fibre", 34.99, LocalDate.of(2026, 11, 5))
        )
        val report = RecurringBillDetector.detect(txs, emptyList())
        assertEquals(1, report.priceHikes.size)
        val hike = report.priceHikes.first()
        assertEquals("Orange Fibre", hike.merchant)
        assertTrue(hike.increasePercent > 15.0)
        assertEquals(60.0, hike.annualImpactEur, 0.1)
    }
}
