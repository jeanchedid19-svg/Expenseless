package com.expenseless.app

import com.expenseless.app.data.SalaryProfileEntity
import com.expenseless.app.domain.FrenchPayrollDocumentParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FrenchPayrollDocumentParserTest {

    @Test
    fun parsePayslipText_extractsFrenchAmountsAndStatus() {
        val ocrText = """
            BULLETIN DE PAIE - OCTOBRE 2026
            Statut : Cadre
            Salaire de base          4 200,00
            Complémentaire santé       42,50   65,00
            Titres restaurant          84,00
            Remboursement Navigo       43,20
            Net à payer avant impôt sur le revenu   3 150,00
            Net imposable            3 245,80
            Impôt sur le revenu prélevé à la source  9,40 %   305,11
            Net payé en euros        2 844,89
        """.trimIndent()

        val parsed = FrenchPayrollDocumentParser.parsePayslipText(ocrText)
        assertTrue(parsed.hasAnyValue)
        assertEquals(4200.0, parsed.monthlyGross ?: 0.0, 0.01)
        assertEquals(3150.0, parsed.netBeforeTax ?: 0.0, 0.01)
        assertEquals(3245.80, parsed.netImposable ?: 0.0, 0.01)
        assertEquals(9.40, parsed.pasRatePercent ?: 0.0, 0.01)
        assertEquals(305.11, parsed.pasAmount ?: 0.0, 0.01)
        assertEquals(2844.89, parsed.netAPayer ?: 0.0, 0.01)
        assertEquals(42.50, parsed.mutuelleEmployee ?: 0.0, 0.01)
        assertEquals(84.0, parsed.titresRestoEmployee ?: 0.0, 0.01)
        assertEquals(43.20, parsed.transportReimbursed ?: 0.0, 0.01)
        assertEquals(true, parsed.isCadreHint)
    }

    @Test
    fun parseTaxNoticeText_extractsKeyTaxFields() {
        val ocrText = """
            AVIS D'IMPÔT établi en 2026
            Revenus de 2025
            Situation : Marié(e)
            Total des salaires et assimilés   62 400
            Nombre de parts : 2,00
            Revenu fiscal de référence        56 160
            Impôt sur le revenu net            3 820
            Taux personnalisé de prélèvement à la source : 6,8 %
        """.trimIndent()

        val parsed = FrenchPayrollDocumentParser.parseTaxNoticeText(ocrText)
        assertTrue(parsed.hasAnyValue)
        assertEquals(2026, parsed.taxYear)
        assertEquals(56_160.0, parsed.revenuFiscalDeReference ?: 0.0, 0.01)
        assertEquals(62_400.0, parsed.netImposableAnnual ?: 0.0, 0.01)
        assertEquals(2.0, parsed.taxParts ?: 0.0, 0.01)
        assertEquals(3_820.0, parsed.annualTaxNet ?: 0.0, 0.01)
        assertEquals(6.8, parsed.pasRatePercent ?: 0.0, 0.01)
        assertEquals(true, parsed.isCoupleHint)
    }

    @Test
    fun mergeDocuments_averagesMultiplePayslipsWithPartialFields() {
        val p1 = FrenchPayrollDocumentParser.parsePayslipText("Salaire brut 4 000,00\nNet imposable 3 100,00\nStatut Cadre")
        val p2 = FrenchPayrollDocumentParser.parsePayslipText("Salaire brut 4 400,00\nNet imposable 3 300,00")
        val p3 = FrenchPayrollDocumentParser.parsePayslipText("Salaire brut 4 200,00\nPAS 8,5%")
        val notice = FrenchPayrollDocumentParser.parseTaxNoticeText("Nombre de parts 1,50\nTaux personnalisé 7,2%")

        val merged = FrenchPayrollDocumentParser.mergeDocuments(
            payslips = listOf(p1, p2, p3),
            taxNotice = notice,
            monthsPaidPerYear = 12
        )
        assertEquals(3, merged.payslipCount)
        assertTrue(merged.hasTaxNotice)
        assertEquals(4200.0, merged.averageMonthlyGross ?: 0.0, 0.01)
        assertEquals(50_400.0, merged.estimatedAnnualGross ?: 0.0, 0.01)
        assertEquals(3200.0, merged.averageNetImposable ?: 0.0, 0.01)
        assertEquals(7.2, merged.pasRatePercent ?: 0.0, 0.01) // prefers tax notice PAS
        assertEquals(1.5, merged.taxParts ?: 0.0, 0.01)
        assertEquals(SalaryProfileEntity.STATUS_CADRE, merged.employmentStatusHint)
        assertTrue(merged.extractedFieldsSummary.isNotEmpty())
    }

    @Test
    fun emptyOrMalformedInput_returnsEmptyResultSafely() {
        val p = FrenchPayrollDocumentParser.parsePayslipText("   ??? ###  ")
        val t = FrenchPayrollDocumentParser.parseTaxNoticeText("")
        assertFalse(p.hasAnyValue)
        assertFalse(t.hasAnyValue)
        assertNull(p.monthlyGross)
        assertNull(t.taxParts)
        assertNotNull(FrenchPayrollDocumentParser.mergeDocuments(emptyList(), null))
    }
}
