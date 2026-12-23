# Expenseless v5.1.1 — Split Ledger Group Deletion

**Release Date:** 2026-12-23 · **Version Code:** `57` · **Room Schema:** `v19` · **Backup Schema:** `v18`

## New Features
- **Delete Split Ledger Groups (`SplitLedgerHubSheet`)**: Added a delete button (`DeleteOutline`) with a confirmation dialog on every group card in **Hubs → Couple & Group Splits**.
  - Clearly warns before removing the group, its participants, and its split ledger entries (and notes if a linked E2EE sync pairing and local Keystore encryption key will also be removed).

## Improvements
- **CRDT-Safe Tombstone Cascade (`SplitLedgerDao.softDeleteGroupCascade`)**: Deletes groups inside a Room `@Transaction` by setting `isDeleted = 1` and updating `updatedAtEpochMs` across the group, its participants, and its ledger entries so deleted groups never resurrect during subsequent offline QR P2P or E2EE sync merges.
- **Automatic E2EE Cleanup**: Deleting an E2EE-paired group also deletes its local `e2ee_sync_spaces` metadata row and Android Keystore-wrapped space key (`E2eeCryptoEngine.deleteWrappedSpaceKey`).

## Tests
- Added `SplitLedgerSyncCodecTest.mergePreservesNewerGroupTombstoneOverOlderRemoteUpdate` verifying tombstoned groups win LWW merges over stale remote updates.
- Verified `./gradlew.bat testDebugUnitTest assembleDebug --no-daemon` (**148/148 unit tests passing**, zero warnings, `Expenseless-v5.1.1.apk` packaged).
