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
    private val revolutPkg = "com.revolut.revolut"
    private val boursoPkg = "com.boursorama.android.clients"
    private val sgPkg = "fr.sg.android"

    private val cards = listOf(
        CardEntity(id = "c_amex", name = "AMEX", colorHex = "#0000FF", type = "DEFERRED", billingCutoffDay = 25),
        CardEntity(id = "c_revolut", name = "Revolut", colorHex = "#00FFFF", type = "IMMEDIATE", billingCutoffDay = 25),
        CardEntity(id = "c_edenred", name = "Edenred", colorHex = "#FF0000", type = "MEAL_VOUCHER", billingCutoffDay = 25),
        CardEntity(id = "c_sg", name = "SG Visa", colorHex = "#111111", type = "IMMEDIATE", billingCutoffDay = 25)
    )
    private val categories = listOf(
        CategoryEntity(id = "cat_groceries", name = "Groceries", colorHex = "#00FF00", iconName = "shopping_cart")
    )

    @Test
    fun csvAllowlistBackwardCompatNullVsEmpty() {
        // Absent preference (null) defaults to Google Wallet only
        assertEquals(setOf(walletPkg), BankNotificationParser.parseAllowedPackagesCsv(null))

        // Explicit empty/blank string disables ALL apps (never silently re-enables Wallet)
        assertTrue(BankNotificationParser.parseAllowedPackagesCsv("").isEmpty())
        assertTrue(BankNotificationParser.parseAllowedPackagesCsv("   ").isEmpty())
        assertFalse(BankNotificationParser.isAllowedPackage(walletPkg, BankNotificationParser.parseAllowedPackagesCsv("")))
    }

    @Test
    fun csvNormalizationAndFormatting() {
        val parsed = BankNotificationParser.parseAllowedPackagesCsv(
            "  COM.Revolut.Revolut , , $walletPkg , com.revolut.revolut , $sgPkg "
        )
        assertEquals(setOf(walletPkg, revolutPkg, sgPkg), parsed)
        assertEquals(
            "$walletPkg,$revolutPkg,$sgPkg",
            BankNotificationParser.formatAllowedPackagesCsv(parsed)
        )
    }

    @Test
    fun defaultAllowlistAcceptsOnlyGoogleWalletPackage() {
        assertTrue(BankNotificationParser.isGoogleWalletPackage(walletPkg))
        assertTrue(BankNotificationParser.isSupportedPackage(walletPkg))

        listOf(
            "com.americanexpress.android.acctsvcs.fr",
            boursoPkg,
            revolutPkg,
            sgPkg,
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
    fun customAllowlistAcceptsSelectedBankAndRejectsUncheckedWallet() {
        val customAllowlist = setOf(revolutPkg, sgPkg)

        // Google Wallet is rejected if user unchecked it
        assertNull(
            BankNotificationParser.parse(
                packageName = walletPkg,
                title = "Carrefour City",
                text = "14,50 €",
                cards = cards,
                categories = categories,
                allowedPackages = customAllowlist
            )
        )

        // Selected banking app is accepted & normalized
        val rev = BankNotificationParser.parse(
            packageName = "  COM.REVOLUT.REVOLUT ",
            title = "Revolut - Payment to Uber Eats",
            text = "18,40 €",
            cards = cards,
            categories = categories,
            allowedPackages = customAllowlist
        )
        assertNotNull(rev)
        assertEquals(revolutPkg, rev!!.sourcePackage)
        assertEquals("Uber Eats", rev.merchant)
        assertEquals("c_revolut", rev.matchedCardId)
        assertEquals("DEBIT|1840", rev.dedupKey)
    }

    @Test
    fun parsesBankTitlePrefixesFallbackMerchantAndCardHints() {
        val sg = BankNotificationParser.parse(
            packageName = sgPkg,
            title = "Paiement par carte chez Boulangerie Paul",
            text = "7,90 €",
            cards = cards,
            categories = categories,
            allowedPackages = setOf(sgPkg)
        )
        assertNotNull(sg)
        assertEquals("Boulangerie Paul", sg!!.merchant)
        assertEquals("c_sg", sg.matchedCardId)

        val genericBank = BankNotificationParser.parse(
            packageName = boursoPkg,
            title = "Transaction",
            text = "22,00 €",
            cards = cards,
            categories = categories,
            allowedPackages = setOf(boursoPkg)
        )
        assertNotNull(genericBank)
        assertEquals("Payment", genericBank!!.merchant)

        val genericWallet = BankNotificationParser.parse(
            packageName = walletPkg,
            title = "Google Wallet",
            text = "22,00 €",
            cards = cards,
            categories = categories
        )
        assertNotNull(genericWallet)
        assertEquals("Google Wallet Payment", genericWallet!!.merchant)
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
    fun classifiesWalletRefundAndDropsSecurityOrPassAlertsForAllApps() {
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

        val otpWallet = BankNotificationParser.parse(
            packageName = walletPkg,
            title = "SafeKey 3-D Secure",
            text = "Votre code de vérification est 123456 pour 49,99 €",
            cards = cards,
            categories = categories
        )
        assertEquals(BankEventType.IGNORED_SECURITY, otpWallet!!.eventType)

        val otpBank = BankNotificationParser.parse(
            packageName = revolutPkg,
            title = "Verification code",
            text = "Your OTP is 654321 for 49,99 €",
            cards = cards,
            categories = categories,
            allowedPackages = setOf(revolutPkg)
        )
        assertEquals(BankEventType.IGNORED_SECURITY, otpBank!!.eventType)

        val threeDsBank = BankNotificationParser.parse(
            packageName = boursoPkg,
            title = "Validez votre paiement",
            text = "Authentification 3-D Secure de 89,00 €",
            cards = cards,
            categories = categories,
            allowedPackages = setOf(boursoPkg)
        )
        assertEquals(BankEventType.IGNORED_SECURITY, threeDsBank!!.eventType)
    }

    @Test
    fun dedupKeyMatchesAcrossWalletAndBankingApp() {
        val both = setOf(walletPkg, revolutPkg)
        val walletTx = BankNotificationParser.parse(
            packageName = walletPkg,
            title = "Carrefour City",
            text = "14,50 € avec Revolut",
            cards = cards,
            categories = categories,
            allowedPackages = both
        )
        val bankTx = BankNotificationParser.parse(
            packageName = revolutPkg,
            title = "Revolut - Carrefour City",
            text = "14,50 €",
            cards = cards,
            categories = categories,
            allowedPackages = both
        )
        assertNotNull(walletTx)
        assertNotNull(bankTx)
        assertEquals(walletTx!!.dedupKey, bankTx!!.dedupKey)
        assertEquals("DEBIT|1450", walletTx.dedupKey)
    }
}
