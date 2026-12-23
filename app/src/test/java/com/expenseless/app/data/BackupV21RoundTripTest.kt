package com.expenseless.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupV21RoundTripTest {

    @Test
    fun v21RoundTripsHouseholdSyncColumnsAndDefaultsLegacyV20() {
        val snapshot = AppBackupSnapshot(
            schemaVersion = AppBackupManager.CURRENT_SCHEMA_VERSION,
            appVersion = "5.4.0",
            e2eeSyncSpaces = listOf(
                E2eeSyncSpaceEntity(
                    groupId = "grp_home",
                    driveFileId = "drv_1",
                    wrappedKeyAlias = "alias_1",
                    keyFingerprintHex = "abcd",
                    syncStatus = "SYNCED",
                    syncScopesCsv = "SPLITS,ENVELOPES,GOALS",
                    envelopesLastSyncedAtEpochMs = 111L,
                    goalsLastSyncedAtEpochMs = 222L
                )
            ),
            categoryEnvelopes = listOf(
                CategoryEnvelopeEntity(
                    id = "env_1",
                    categoryId = "cat_food",
                    monthlyCap = 450.0,
                    syncSpaceId = "grp_home",
                    updatedAtEpochMs = 333L,
                    originDeviceId = "dev_a",
                    isDeleted = false
                )
            ),
            savingsGoals = listOf(
                SavingsGoalEntity(
                    id = "goal_1",
                    name = "House",
                    targetAmount = 50_000.0,
                    syncSpaceId = "grp_home",
                    updatedAtEpochMs = 444L,
                    originDeviceId = "dev_b",
                    isDeleted = true
                )
            )
        )

        val json = AppBackupManager.exportJson(snapshot)
        val restored = AppBackupManager.importJson(json)
        assertEquals(21, restored.schemaVersion)
        assertEquals("SPLITS,ENVELOPES,GOALS", restored.e2eeSyncSpaces.single().syncScopesCsv)
        assertEquals(111L, restored.e2eeSyncSpaces.single().envelopesLastSyncedAtEpochMs)
        assertEquals("grp_home", restored.categoryEnvelopes.single().syncSpaceId)
        assertEquals(333L, restored.categoryEnvelopes.single().updatedAtEpochMs)
        assertEquals("dev_a", restored.categoryEnvelopes.single().originDeviceId)
        assertTrue(restored.savingsGoals.single().isDeleted)

        val v20Json = """
            {
              "schemaVersion": 20,
              "transactions": [],
              "category_envelopes": [{"id": "e_old", "categoryId": "c1", "monthlyCap": 200.0}],
              "savings_goals": [{"id": "g_old", "name": "Old", "targetAmount": 1000.0}],
              "e2ee_sync_spaces": [{"groupId": "grp_old", "wrappedKeyAlias": "a1", "keyFingerprintHex": "ff"}]
            }
        """.trimIndent()
        val legacy = AppBackupManager.importJson(v20Json)
        assertEquals("SPLITS", legacy.e2eeSyncSpaces.single().syncScopesCsv)
        assertNull(legacy.categoryEnvelopes.single().syncSpaceId)
        assertEquals("local", legacy.categoryEnvelopes.single().originDeviceId)
        assertEquals(0L, legacy.savingsGoals.single().updatedAtEpochMs)
    }
}
