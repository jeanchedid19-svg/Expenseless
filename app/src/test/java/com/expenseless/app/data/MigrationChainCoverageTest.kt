package com.expenseless.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MigrationChainCoverageTest {

    @Test
    fun allMigrationsFormContiguousChainUpToAppDatabaseDbVersion() {
        val migrations = DatabaseMigrations.ALL_MIGRATIONS
        assertEquals(AppDatabase.DB_VERSION - 1, migrations.size)
        for (i in migrations.indices) {
            assertEquals("Expected startVersion ${i + 1}", i + 1, migrations[i].startVersion)
            assertEquals("Expected endVersion ${i + 2}", i + 2, migrations[i].endVersion)
        }
        assertEquals(22, AppDatabase.DB_VERSION)
        assertEquals(35, AppDatabase.TABLE_COUNT)
        assertEquals(21, AppBackupManager.CURRENT_SCHEMA_VERSION)
    }
}
