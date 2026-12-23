package com.expenseless.app

import com.expenseless.app.data.AccountEntity
import com.expenseless.app.data.CardEntity
import com.expenseless.app.domain.SmartCardOptimizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SmartCardOptimizerTest {

    private val voucherCard = CardEntity(
        id = "c_edenred",
        name = "Edenred",
        colorHex = "#FF5A5F",
        type = "MEAL_VOUCHER",
        settlementMode = "RINGFENCED",
        linkedAccountId = "acc_edenred"
    )
    private val amexCard = CardEntity(
        id = "c_amex",
        name = "AMEX",
        colorHex = "#006FCF",
        type = "CREDIT",
        settlementMode = "DEFERRED_MONTHLY",
        pointsPerEuro = 1.0,
        pointValueEur = 0.01,
        fxFeePercent = 2.8,
        fxWeekendFeePercent = 2.8
    )
    private val revolutCard = CardEntity(
        id = "c_rev",
        name = "Revolut",
        colorHex = "#111111",
        type = "DEBIT",
        settlementMode = "IMMEDIATE",
        fxFeePercent = 0.0,
        fxWeekendFeePercent = 1.0
    )
    private val accounts = listOf(
        AccountEntity(id = "acc_edenred", name = "Edenred", type = "VOUCHER", colorHex = "#FF5A5F", balance = 120.0)
    )

    @Test
    fun picksVoucherCardForEligibleFoodPurchase() {
        val rec = SmartCardOptimizer.recommend(
            cards = listOf(amexCard, revolutCard, voucherCard),
            accounts = accounts,
            amountEur = 18.0,
            categoryName = "Restaurant",
            merchantName = "Boulangerie"
        )
        assertNotNull(rec)
        assertEquals("c_edenred", rec!!.bestCard.id)
        assertTrue(rec.isVoucherPick)
    }

    @Test
    fun picksLowestFxCardOnWeekdayForeignSpend() {
        val rec = SmartCardOptimizer.recommend(
            cards = listOf(amexCard, revolutCard),
            accounts = accounts,
            amountEur = 100.0,
            currencyCode = "USD",
            date = LocalDate.of(2026, 12, 23) // Wednesday
        )
        assertNotNull(rec)
        assertEquals("c_rev", rec!!.bestCard.id)
        assertTrue(rec.isFxPick)
        assertTrue(rec.reason.contains("0% FX"))
    }

    @Test
    fun picksRewardsCardForDomesticNonFoodPurchase() {
        val rec = SmartCardOptimizer.recommend(
            cards = listOf(amexCard, revolutCard, voucherCard),
            accounts = accounts,
            amountEur = 200.0,
            currencyCode = "EUR",
            categoryName = "Shopping"
        )
        assertNotNull(rec)
        assertEquals("c_amex", rec!!.bestCard.id)
        assertEquals(2.0, rec.estimatedSavingsOrRewardEur, 0.01)
    }
}
