package com.expenseless.app

import com.expenseless.app.domain.statement.BankPdfLineParser
import com.expenseless.app.domain.statement.BankPreset
import com.expenseless.app.domain.statement.StatementColumnMapper
import com.expenseless.app.domain.statement.StatementFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class StatementColumnMapperAndPdfTest {

    @Test
    fun parsesAutoDetectedCsvWithFrenchDecimal() {
        val csv = """
            Date;Libelle;Montant
            12/12/2026;Carrefour;-42,50
        """.trimIndent()
        val parsed = StatementColumnMapper.parseCsv(csv, BankPreset.AUTO)
        assertEquals(StatementFormat.CSV, parsed.format)
        assertEquals(1, parsed.rows.size)
        assertEquals("Carrefour", parsed.rows.first().merchant)
        assertEquals(42.50, parsed.rows.first().amount, 0.001)
    }

    @Test
    fun parsesPdfOcrLinesAndClosingBalance() {
        val raw = """
            12/12/2026 BOULANGERIE DUPONT -6,20 €
            Nouveau solde: 1 250,40 €
        """.trimIndent()
        val parsed = BankPdfLineParser.parseLines(raw)
        assertEquals(StatementFormat.PDF, parsed.format)
        assertEquals(1, parsed.rows.size)
        assertEquals(6.20, parsed.rows.first().amount, 0.001)
        assertNotNull(parsed.closingBalance)
        assertEquals(1250.40, parsed.closingBalance ?: 0.0, 0.001)
    }
}
