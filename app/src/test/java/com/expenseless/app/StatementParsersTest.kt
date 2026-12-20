package com.expenseless.app

import com.expenseless.app.domain.statement.OfxStatementParser
import com.expenseless.app.domain.statement.QifStatementParser
import com.expenseless.app.domain.statement.StatementFormat
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StatementParsersTest {

    @Test
    fun `OFX parser extracts transactions and ledger closing balance`() {
        val ofx = """
            <OFX>
            <BANKTRANLIST>
            <STMTTRN>
            <TRNTYPE>DEBIT
            <DTPOSTED>20261215120000
            <TRNAMT>-42.50
            <FITID>FIT-1001
            <NAME>Carrefour Market
            <MEMO>Groceries
            </STMTTRN>
            </BANKTRANLIST>
            <LEDGERBAL>
            <BALAMT>1250.75
            </LEDGERBAL>
            </OFX>
        """.trimIndent()

        val result = OfxStatementParser.parse(ofx)
        assertEquals(StatementFormat.OFX, result.format)
        assertEquals(1, result.rows.size)
        val row = result.rows.first()
        assertEquals(LocalDate.of(2026, 12, 15).toEpochDay(), row.dateEpochDay)
        assertEquals(42.50, row.amount, 0.001)
        assertEquals("FIT-1001", row.externalFitId)
        assertEquals("Carrefour Market", row.merchant)
        assertEquals(1250.75, result.closingBalance!!, 0.001)
    }

    @Test
    fun `QIF parser extracts European date and comma decimal`() {
        val qif = """
            !Type:Bank
            D15/12/2026
            T-18,90
            PBoulangerie Paul
            MMorning coffee
            ^
        """.trimIndent()

        val result = QifStatementParser.parse(qif)
        assertEquals(StatementFormat.QIF, result.format)
        assertEquals(1, result.rows.size)
        val row = result.rows.first()
        assertEquals(LocalDate.of(2026, 12, 15).toEpochDay(), row.dateEpochDay)
        assertEquals(18.90, row.amount, 0.001)
        assertEquals("Boulangerie Paul", row.merchant)
    }
}
