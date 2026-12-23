package com.expenseless.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Metadata for an optional zero-knowledge E2EE shared split-ledger sync space.
 * The raw 256-bit AES-GCM space key is never stored in SQLite; it is wrapped
 * at rest using Android Keystore under [wrappedKeyAlias].
 */
@Entity(tableName = "e2ee_sync_spaces")
data class E2eeSyncSpaceEntity(
    @PrimaryKey val groupId: String,
    val driveFileId: String? = null,
    val lastEtag: String? = null,
    val wrappedKeyAlias: String,
    val keyFingerprintHex: String,
    val syncStatus: String = "LOCAL_ONLY", // 'LOCAL_ONLY', 'SYNCED', 'SYNCING', 'CONFLICT', 'ERROR'
    val lastSyncedAtEpochMs: Long? = null,
    val autoSyncEnabled: Boolean = false,
    val syncScopesCsv: String = "SPLITS", // comma-separated: 'SPLITS', 'ENVELOPES', 'GOALS'
    val envelopesLastSyncedAtEpochMs: Long? = null,
    val goalsLastSyncedAtEpochMs: Long? = null
)
