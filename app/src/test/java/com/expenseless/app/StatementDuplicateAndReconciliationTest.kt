package com.expenseless.app

import com.expenseless.app.data.TransactionEntity
import com.expenseless.app.domain.statement.AccountReconciliationCalculator
import com.expenseless.app.domain.statement.MatchAction
import com.expenseless.app.domain.statement.MatchConfidence
import com.expenseless.app.domain.statement.ParsedStatementRow
import com.expenseless.app.domain.statement.StatementDuplicateMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatementDuplicateAndReconciliationTest {

    @Test
    fun `duplicate matcher skips exact FITID and merges probable match`() {
        val existing = listOf(
            TransactionEntity(
                id = "t1",
                dateEpochDay = 20000L,
                place = "Carrefour",
                amount = 42.50,
                cardId = "c1",
                categoryId = "cat1",
                externalFitId = "FIT-1"
            ),
            TransactionEntity(
                id = "t2",
                dateEpochDay = 20002L,
                place = "SNCF TGV",
                amount = 89.00,
                cardId = "c1",
                categoryId = "cat2"
            )
        )
        val rows = listOf(
            ParsedStatementRow(20000L, 42.50, "Carrefour Market", externalFitId = "FIT-1"),
            ParsedStatementRow(20003L, 89.00, "SNCF Voyageurs"),
            ParsedStatementRow(20005L, 12.00, "New Cafe")
        )

        val matched = StatementDuplicateMatcher.matchRows(rows, existing)
        assertEquals(MatchConfidence.HIGH_CONFIDENCE_DUPLICATE, matched[0].confidence)
        assertEquals(MatchAction.SKIP, matched[0].suggestedAction)

        assertEquals(MatchConfidence.PROBABLE_DUPLICATE, matched[1].confidence)
        assertEquals(MatchAction.MERGE_EXISTING, matched[1].suggestedAction)

        assertEquals(MatchConfidence.NEW, matched[2].confidence)
        assertEquals(MatchAction.IMPORT_NEW, matched[2].suggestedAction)
    }

    @Test
    fun `reconciliation calculator detects balanced and mismatched accounts`() {
        val balanced = AccountReconciliationCalculator.calculate(
            trackedBalance = 1000.0,
            statementClosingBalance = 1000.0,
            unreconciledTransactions = emptyList(),
            selectedClearedIds = emptySet()
        )
        assertTrue(balanced.isBalanced)

        val mismatched = AccountReconciliationCalculator.calculate(
            trackedBalance = 1000.0,
            statementClosingBalance = 950.0,
            unreconciledTransactions = emptyList(),
            selectedClearedIds = emptySet()
        )
        assertFalse(mismatched.isBalanced)
        assertEquals(-50.0, mismatched.remainingDiscrepancy, 0.001)
    }
}
