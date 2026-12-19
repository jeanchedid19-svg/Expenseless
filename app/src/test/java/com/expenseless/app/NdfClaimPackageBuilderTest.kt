package com.expenseless.app

import com.expenseless.app.data.MileageEntryEntity
import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.NdfClaimPackageBuilder
import org.junit.Assert.assertEquals
import org.junit.Test

class NdfClaimPackageBuilderTest {

    @Test
    fun aggregatesTtcVatHtAndMileage() {
        val txs = listOf(
            TransactionEntity(
                dateEpochDay = 20000L,
                place = "Hotel",
                amount = 110.0,
                cardId = null,
                categoryId = null,
                isNdf = true,
                vatAmount = 10.0
            ),
            TransactionEntity(
                dateEpochDay = 20001L,
                place = "Train",
                amount = 50.0,
                cardId = null,
                categoryId = null,
                isNdf = true
            )
        )
        val mileage = listOf(
            MileageEntryEntity(
                dateEpochDay = 20000L,
                fiscalYear = 2026,
                origin = "Paris",
                destination = "Lyon",
                oneWayDistanceKm = 100.0,
                totalDistanceKm = 100.0,
                calculatedAmountEur = 63.60
            )
        )
        val summary = NdfClaimPackageBuilder.buildSummary("BATCH-1", txs, mileage)
        assertEquals(160.0, summary.totalTtcEur, 0.01)
        assertEquals(10.0, summary.totalVatEur, 0.01)
        assertEquals(150.0, summary.totalHtEur, 0.01)
        assertEquals(63.60, summary.totalMileageEur, 0.01)
        assertEquals(223.60, summary.grandTotalReimbursableEur, 0.01)
        assertEquals(1, summary.missingVatCount)
    }
}
