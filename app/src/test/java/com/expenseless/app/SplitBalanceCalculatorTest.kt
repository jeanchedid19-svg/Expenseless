package com.expenseless.app

import com.expenseless.app.data.SplitLedgerEntryEntity
import com.expenseless.app.data.SplitParticipantEntity
import com.expenseless.app.domain.SplitBalanceCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitBalanceCalculatorTest {

    @Test
    fun computesBalancesAndMinimalTransfers() {
        val participants = listOf(
            SplitParticipantEntity(id = "a", groupId = "g1", displayName = "Alice", isSelf = true),
            SplitParticipantEntity(id = "b", groupId = "g1", displayName = "Bob")
        )
        val entries = listOf(
            SplitLedgerEntryEntity(
                id = "e1",
                groupId = "g1",
                paidByParticipantId = "a",
                amount = 100.0,
                dateEpochDay = 20000L,
                title = "Groceries"
            )
        )
        val balances = SplitBalanceCalculator.computeNetBalances(participants, entries)
        assertEquals(50.0, balances["a"]!!, 0.01)
        assertEquals(-50.0, balances["b"]!!, 0.01)

        val suggestions = SplitBalanceCalculator.simplifyDebts(balances)
        assertEquals(1, suggestions.size)
        assertEquals("b", suggestions[0].fromParticipantId)
        assertEquals("a", suggestions[0].toParticipantId)
        assertEquals(50.0, suggestions[0].amount, 0.01)
    }
}
