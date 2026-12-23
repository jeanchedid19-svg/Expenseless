package com.expenseless.app

import com.expenseless.app.ui.navigation.SheetRoute
import com.expenseless.app.ui.navigation.SheetStack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetRouteTest {

    @Test
    fun nestedPushAndPopRestoresParentSheet() {
        val initial = SheetStack()
        assertTrue(initial.isEmpty)
        assertNull(initial.current)

        val withAdd = initial.push(SheetRoute.AddTransaction(autoStartVoice = false))
        assertEquals(SheetRoute.AddTransaction(autoStartVoice = false), withAdd.current)

        val withReceipt = withAdd.push(SheetRoute.ScanReceipt)
        assertEquals(SheetRoute.ScanReceipt, withReceipt.current)
        assertEquals(2, withReceipt.entries.size)

        val popped = withReceipt.pop()
        assertEquals(SheetRoute.AddTransaction(autoStartVoice = false), popped.current)
        assertEquals(1, popped.entries.size)
    }

    @Test
    fun pushingDuplicateTopRouteIsIdempotent() {
        val stack = SheetStack()
            .push(SheetRoute.Settings)
            .push(SheetRoute.Settings)
        assertEquals(1, stack.entries.size)
    }

    @Test
    fun replaceTopAndClearWorkAsExpected() {
        val stack = SheetStack()
            .push(SheetRoute.SplitLedger)
            .replaceTop(SheetRoute.E2eePairing("grp-1", "Paris Trip"))

        assertEquals(1, stack.entries.size)
        assertTrue(stack.contains { it is SheetRoute.E2eePairing })
        assertTrue(stack.clear().isEmpty)
    }

    @Test
    fun incomeHubRoutePushesAndPopsCleanly() {
        val stack = SheetStack()
            .push(SheetRoute.IncomeHub)
        assertEquals(SheetRoute.IncomeHub, stack.current)
        assertTrue(stack.contains { it == SheetRoute.IncomeHub })
        assertTrue(stack.pop().isEmpty)
    }

    @Test
    fun paydayAndVaultRoutesWorkWithNestedBackStack() {
        val stack = SheetStack()
            .push(SheetRoute.PaydayRoutine)
            .push(SheetRoute.ReceiptVault)
        assertEquals(SheetRoute.ReceiptVault, stack.current)
        assertEquals(SheetRoute.PaydayRoutine, stack.pop().current)
    }
}
