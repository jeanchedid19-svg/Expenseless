package com.expenseless.app

import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.domain.BankEventType
import com.expenseless.app.domain.BankNotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BankNotificationParserTest {

    private val walletPkg = BankNotificationParser.GOOGLE_WALLET_PACKAGE

    private val cards = listOf(
        CardEntity(id = "c_amex", name = "AMEX", colorHex = "#0000FF", type = "DEFERRED", billingCutoffDay = 25),
        CardEntity(id = "c_revolut", name = "Revolut", colorHex = "#00FFFF", type = "IMMEDIATE", billingCutoffDay = 25),
        CardEntity(id = "c_edenred", name = "Edenred", colorHex = "#FF0000", type = "MEAL_VOUCHER", billingCutoffDay = 25)
    )
    private val categories = listOf(
        CategoryEntity(id = "cat_groceries", name = "Groceries", colorHex = "#00FF00", iconName = "shopping_cart")
    )

    @Test
    fun allowlistAcceptsOnlyGoogleWalletPackage() {
        assertTrue(BankNotificationParser.isGoogleWalletPackage(walletPkg))
        assertTrue(BankNotificationParser.isSupportedPackage(walletPkg))

        listOf(
            "com.americanexpress.android.acctsvcs.fr",
            "com.boursorama.android.clients",
            "com.revolut.revolut",
            "fr.sg.android",
            "com.google.android.gm",
            "com.google.android.apps.messaging"
        ).forEach { pkg ->
            assertFalse(BankNotificationParser.isGoogleWalletPackage(pkg))
            assertNull(
                BankNotificationParser.parse(
                    packageName = pkg,
                    title = "Carrefour",
                    text = "34,20 €",
                    cards = cards,
                    categories = categories
                )
            )
        }
    }

    @Test
    fun parsesFrenchAndEnglishGoogleWalletTaps() {
        val fr = BankNotificationParser.parse(
            packageName = walletPkg,
            title = "Carrefour City",
            text = "14,50 € avec AMEX •••• 1004",
            cards = cards,
            categories = categories
        )
        assertNotNull(fr)
        assertEquals(BankEventType.DEBIT, fr!!.eventType)
        assertEquals(14.50, fr.amount, 0.001)
        assertEquals("EUR", fr.currency)
        assertEquals("Carrefour City", fr.merchant)
        assertEquals("c_amex", fr.matchedCardId)
        assertEquals("cat_groceries", fr.matchedCategoryId)
        assertEquals("DEBIT|1450", fr.dedupKey)

        val en = BankNotificationParser.parse(
            packageName = walletPkg,
            title = "Google Wallet - Starbucks",
            text = "€12.90 with Revolut ••4242",
            cards = cards,
            categories = categories
        )
        assertNotNull(en)
        assertEquals(BankEventType.DEBIT, en!!.eventType)
        assertEquals(12.90, en.amount, 0.001)
        assertEquals("Starbucks", en.merchant)
        assertEquals("c_revolut", en.matchedCardId)
    }

    @Test
    fun classifiesWalletRefundAndDropsSecurityOrPassAlerts() {
        val refund = BankNotificationParser.parse(
            packageName = walletPkg,
            title = "Refunded",
            text = "You were refunded €19.99 at Amazon",
            cards = cards,
            categories = categories
        )
        assertNotNull(refund)
        assertEquals(BankEventType.REFUND, refund!!.eventType)
        assertEquals("Amazon", refund.merchant)

        val declined = BankNotificationParser.parse(
            packageName = walletPkg,
            title = "Payment declined",
            text = "49,99 € declined at Store",
            cards = cards,
            categories = categories
        )
        assertEquals(BankEventType.IGNORED_SECURITY, declined!!.eventType)

        val loyalty = BankNotificationParser.parse(
            packageName = walletPkg,
            title = "Loyalty card added",
            text = "Your Carrefour loyalty pass is ready",
            cards = cards,
            categories = categories
        )
        assertEquals(BankEventType.IGNORED_SECURITY, loyalty!!.eventType)

        val otp = BankNotificationParser.parse(
            packageName = walletPkg,
            title = "SafeKey 3-D Secure",
            text = "Votre code de vérification est 123456 pour 49,99 €",
            cards = cards,
            categories = categories
        )
        assertEquals(BankEventType.IGNORED_SECURITY, otp!!.eventType)
    }
}
