package com.expenseless.app

import com.expenseless.app.domain.IntentRouter
import org.junit.Assert.assertEquals
import org.junit.Test

class IntentRouterTest {

    @Test
    fun `parses quick log deep link with amount`() {
        val route = IntentRouter.parseUri("com.expenseless.app://quick-log?amount=15")
        assertEquals(IntentRouter.Route.QuickLog(15.0), route)
    }

    @Test
    fun `parses automation feature routes`() {
        assertEquals(IntentRouter.Route.ScanReceipt, IntentRouter.parseUri("expenseless://scan-receipt"))
        assertEquals(IntentRouter.Route.BillCalendar, IntentRouter.parseUri("com.expenseless.app://bill-calendar"))
        assertEquals(IntentRouter.Route.SavingsGoals, IntentRouter.parseUri("com.expenseless.app://savings-goals"))
        assertEquals(IntentRouter.Route.Unknown, IntentRouter.parseUri("https://example.com"))
    }
}
