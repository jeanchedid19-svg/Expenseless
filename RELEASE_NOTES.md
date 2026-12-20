# Release Notes — Expenseless v4.2.1

**Release Date:** December 20, 2026  
**Version Code:** `44` · **Room Schema:** `AppDatabase v16` (`MIGRATION_15_16`) · **Backup Schema:** `v14`

## Bug Fix
- **Fixed launch crash after upgrading to `v4.2.0`**: Declared `index_transactions_importBatchId` and `index_transactions_externalFitId` on `TransactionEntity` so Room's schema validator matches `MIGRATION_15_16` identically.
