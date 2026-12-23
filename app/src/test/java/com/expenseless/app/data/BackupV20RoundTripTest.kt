package com.expenseless.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.StringReader
import java.io.StringWriter

class BackupV20RoundTripTest {

    @Test
    fun streamingExportAndImportRoundTripsDividendEntriesAndNewFields() {
        val snapshot = AppBackupSnapshot(
            schemaVersion = AppBackupManager.CURRENT_SCHEMA_VERSION,
            appVersion = "5.3.0",
            exportedAtEpochMs = 1700000000000L,
            accounts = listOf(
                AccountEntity(
                    id = "home_1",
                    name = "Paris Apt",
                    type = "INVESTMENT",
                    balance = 320_000.0,
                    assetClass = "REAL_ESTATE",
                    currency = "EUR",
                    linkedLoanId = "loan_1",
                    valuationDateEpochDay = 20_000L,
                    notes = "Estimated"
                )
            ),
            loans = listOf(
                LoanEntity(
                    id = "loan_1",
                    title = "Mortgage",
                    startDateEpochDay = 19_000L,
                    durationMonths = 240,
                    paymentDayOfMonth = 5,
                    monthlyInstallment = 1100.0,
                    cardId = "c1",
                    categoryId = "cat1",
                    annualInterestRatePercent = 3.25,
                    remainingPrincipalOverride = 210_000.0,
                    minimumPaymentOverride = 1100.0
                )
            ),
            dividendEntries = listOf(
                DividendEntryEntity(
                    id = "div_1",
                    symbol = "TTE.PA",
                    accountId = "home_1",
                    wrapperType = "PEA",
                    payDateEpochDay = 20_100L,
                    grossAmount = 100.0,
                    withholdingTaxAmount = 17.2,
                    netAmount = 82.8,
                    currency = "EUR",
                    fxRateToBase = 1.0,
                    status = "RECEIVED",
                    reinvested = true,
                    notes = "Q1 payout",
                    createdAtEpochMs = 1700000000000L
                )
            )
        )

        val sw = StringWriter()
        AppBackupManager.exportJsonToWriter(snapshot, sw)
        val json = sw.toString()

        val imported = AppBackupManager.importJsonFromReader(StringReader(json))
        assertEquals(AppBackupManager.CURRENT_SCHEMA_VERSION, imported.schemaVersion)
        assertEquals(1, imported.dividendEntries.size)
        assertEquals("TTE.PA", imported.dividendEntries.first().symbol)
        assertEquals("PEA", imported.dividendEntries.first().wrapperType)
        assertEquals(82.8, imported.dividendEntries.first().netAmount, 0.001)
        assertEquals("REAL_ESTATE", imported.accounts.first().assetClass)
        assertEquals("loan_1", imported.accounts.first().linkedLoanId)
        assertEquals(3.25, imported.loans.first().annualInterestRatePercent, 0.001)
        assertEquals(210_000.0, imported.loans.first().remainingPrincipalOverride!!, 0.01)
    }

    @Test(expected = IllegalArgumentException::class)
    fun tamperedChecksumPayloadIsRejected() {
        val snapshot = AppBackupSnapshot(
            dividendEntries = listOf(
                DividendEntryEntity(
                    id = "div_1",
                    symbol = "TTE.PA",
                    payDateEpochDay = 20_100L,
                    grossAmount = 100.0,
                    withholdingTaxAmount = 17.2,
                    netAmount = 82.8
                )
            )
        )
        val json = AppBackupManager.exportJson(snapshot)
        val tampered = json.replace("100.0", "999.0")
        AppBackupManager.importJson(tampered)
    }

    @Test(expected = IllegalArgumentException::class)
    fun futureSchemaVersionIsRejected() {
        val futureJson = """{"schemaVersion": 999, "accounts": []}"""
        AppBackupManager.importJson(futureJson)
    }

    @Test(expected = IllegalArgumentException::class)
    fun excessiveJsonNestingDepthIsRejected() {
        val deep = "{\"accounts\": " + "[".repeat(40) + "]".repeat(40) + "}"
        AppBackupManager.importJson(deep)
    }

    @Test
    fun legacyV19BackupRestoresWithSafeDefaults() {
        val v19Json = """
            {
              "schemaVersion": 19,
              "appVersion": "5.2.0",
              "exportedAtEpochMs": 1700000000000,
              "accounts": [{"id": "acc1", "name": "Checking", "type": "CHECKING", "balance": 500.0}],
              "loans": [{"id": "l1", "title": "Car", "startDateEpochDay": 19000, "durationMonths": 24, "paymentDayOfMonth": 5, "monthlyInstallment": 250.0, "cardId": "c1", "categoryId": "cat1"}]
            }
        """.trimIndent()
        val imported = AppBackupManager.importJson(v19Json)
        assertEquals(19, imported.schemaVersion)
        assertEquals("STANDARD", imported.accounts.first().assetClass)
        assertEquals("EUR", imported.accounts.first().currency)
        assertNull(imported.accounts.first().linkedLoanId)
        assertEquals(0.0, imported.loans.first().annualInterestRatePercent, 0.001)
        assertTrueOrEmpty(imported.dividendEntries)
    }

    private fun assertTrueOrEmpty(list: List<*>) {
        assertEquals(0, list.size)
    }
}
