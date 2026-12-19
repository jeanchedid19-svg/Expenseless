package com.expenseless.app

import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.domain.BankEventType
import com.expenseless.app.domain.BankNotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class BankNotificationParserTest {

    private val cards = listOf(
        CardEntity(id = "c_amex", name = "AMEX", colorHex = "#0000FF", type = "DEFERRED", billingCutoffDay = 25),
        CardEntity(id = "c_revolut", name = "Revolut", colorHex = "#00FFFF", type = "IMMEDIATE", billingCutoffDay = 25),
        CardEntity(id = "c_edenred", name = "Edenred", colorHex = "#FF0000", type = "MEAL_VOUCHER", billingCutoffDay = 25)
    )
    private val categories = listOf(
        CategoryEntity(id = "cat_groceries", name = "Groceries", colorHex = "#00FF00", iconName = "shopping_cart")
    )

    @Test
    fun dropsOtpAndSecurityMessages() {
        val parsed = BankNotificationParser.parse(
            packageName = "com.americanexpress.android.acctsvcs.fr",
            title = "SafeKey 3-D Secure",
            text = "Votre code de vérification est 123456 pour 49,99 €",
            cards = cards,
            categories = categories
        )
        assertNotNull(parsed)
        assertEquals(BankEventType.IGNORED_SECURITY, parsed!!.eventType)
    }

    @Test
    fun parsesDebitAndBuildsStableDedupKey() {
        val amex = BankNotificationParser.parse(
            packageName = "com.americanexpress.android.acctsvcs.fr",
            title = "AMEX Alert",
            text = "Approved charge of 34.20 € at Carrefour",
            cards = cards,
            categories = categories
        )
        val wallet = BankNotificationParser.parse(
            packageName = "com.google.android.apps.walletnfcrel",
            title = "Carrefour",
            text = "34,20 €",
            cards = cards,
            categories = categories
        )
        assertNotNull(amex)
        assertNotNull(wallet)
        assertEquals(BankEventType.DEBIT, amex!!.eventType)
        assertEquals("c_amex", amex.matchedCardId)
        assertEquals("cat_groceries", amex.matchedCategoryId)
        assertEquals(amex.dedupKey, wallet!!.dedupKey)
    }

    @Test
    fun classifiesCreditIncomeAndRefund() {
        val salary = BankNotificationParser.parse(
            packageName = "com.boursorama.android.clients",
            title = "Virement reçu",
            text = "Virement reçu de 2850,00 € Salaire",
            cards = cards,
            categories = categories
        )
        assertEquals(BankEventType.CREDIT_INCOME, salary!!.eventType)

        val refund = BankNotificationParser.parse(
            packageName = "com.revolut.revolut",
            title = "Refunded",
            text = "You were refunded €19.99 at Amazon",
            cards = cards,
            categories = categories
        )
        assertEquals(BankEventType.REFUND, refund!!.eventType)
    }
}
