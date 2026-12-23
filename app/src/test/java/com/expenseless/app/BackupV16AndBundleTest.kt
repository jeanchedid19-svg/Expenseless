package com.expenseless.app

import com.expenseless.app.data.AppBackupManager
import com.expenseless.app.data.AppBackupSnapshot
import com.expenseless.app.data.EncryptedBackupBundleManager
import com.expenseless.app.data.SalaryProfileEntity
import com.expenseless.app.data.SavingsGoalEntity
import com.expenseless.app.data.SplitGroupEntity
import com.expenseless.app.data.StatementImportBatchEntity
import com.expenseless.app.data.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class BackupV16AndBundleTest {

    @Test
    fun v16RoundTripIncludesFeatureTables() {
        val snapshot = AppBackupSnapshot(
            transactions = listOf(
                TransactionEntity(id = "t1", dateEpochDay = 20000L, place = "Cafe", amount = 4.5, comments = "", cardId = null, categoryId = null)
            ),
            splitGroups = listOf(SplitGroupEntity(id = "g1", name = "Trip")),
            statementImportBatches = listOf(StatementImportBatchEntity(id = "b1", sourceFormat = "CSV", fileName = "bank.csv")),
            savingsGoals = listOf(SavingsGoalEntity(id = "s1", name = "Emergency", targetAmount = 5000.0))
        )
        val json = AppBackupManager.exportJson(snapshot)
        val restored = AppBackupManager.importJson(json)
        assertTrue(restored.schemaVersion >= 16)
        assertEquals(1, restored.transactions.size)
        assertEquals(1, restored.splitGroups.size)
        assertEquals(1, restored.statementImportBatches.size)
        assertEquals(1, restored.savingsGoals.size)
    }

    @Test
    fun v18RoundTripIncludesSalaryProfileAndOlderBackupDefaultsEmpty() {
        val snapshot = AppBackupSnapshot(
            salaryProfiles = listOf(
                SalaryProfileEntity(
                    id = 1,
                    mode = SalaryProfileEntity.MODE_DETAILED_FR_TAX,
                    annualGrossSalary = 54_000.0,
                    employmentStatus = SalaryProfileEntity.STATUS_CADRE,
                    monthsPaidPerYear = 13,
                    pasRatePercent = 8.4,
                    useAutomaticPasEstimate = false,
                    taxParts = 1.5,
                    perAnnualContribution = 2_000.0
                )
            )
        )
        val json = AppBackupManager.exportJson(snapshot)
        val restored = AppBackupManager.importJson(json)
        assertEquals(18, restored.schemaVersion)
        assertEquals(1, restored.salaryProfiles.size)
        val p = restored.salaryProfiles.first()
        assertEquals(SalaryProfileEntity.MODE_DETAILED_FR_TAX, p.mode)
        assertEquals(54_000.0, p.annualGrossSalary, 0.01)
        assertEquals(13, p.monthsPaidPerYear)
        assertEquals(8.4, p.pasRatePercent, 0.01)
        assertEquals(2_000.0, p.perAnnualContribution, 0.01)

        // Older v17 backup without salary_profiles section must restore cleanly with empty list
        val legacyRestored = AppBackupManager.importJson("""{"schemaVersion":17,"transactions":[]}""")
        assertTrue(legacyRestored.salaryProfiles.isEmpty())
    }

    @Test
    fun encryptedBundleRoundTripWorks() {
        val tempDir: File = Files.createTempDirectory("exbak_test").toFile()
        try {
            val bundle = EncryptedBackupBundleManager.createBundle(
                backupJson = """{"schemaVersion":16,"transactions":[]}""",
                receiptFiles = emptyList(),
                appVersion = "4.6.1",
                schemaVersion = 16,
                passphrase = "strong-test-passphrase".toCharArray()
            )
            assertTrue(EncryptedBackupBundleManager.isEncryptedBundle(bundle))
            val unpacked = EncryptedBackupBundleManager.unpackBundle(
                bundleBytes = bundle,
                receiptsTargetDir = tempDir,
                passphrase = "strong-test-passphrase".toCharArray()
            )
            assertTrue(unpacked.backupJson.contains("\"schemaVersion\":16"))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
