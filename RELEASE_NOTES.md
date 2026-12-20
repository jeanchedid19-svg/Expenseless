# Release Notes — Expenseless v4.2.0

**Release Date:** December 20, 2026  
**Version Code:** `43` · **Room Schema:** `AppDatabase v16` (`MIGRATION_15_16`) · **Backup Schema:** `v14`

## Highlights — Bank Statement Import & Reconciliation

### New Features
- **Multi-Format Statement Importer (`StatementImportSheet.kt`)**: Parse `.OFX` / `.QFX` (SGML & XML) and `.QIF` statements with bank preset chips (`Auto`, `BoursoBank`, `SG`, `Revolut`, `AMEX`, `Custom`), automatic `MerchantRuleEngine` auto-tagging for new entries, and a **per-row duplicate review** (`New` / `Merge` / `Skip`).
- **Smart Duplicate Detector & Merger (`StatementDuplicateMatcher.kt`)**: Exact `FITID` deduplication plus date-window + amount + merchant token overlap scoring to avoid double-counting.
- **Account Balance Reconciliation (`AccountReconciliationSheet.kt`)**: Compare statement closing balance against tracked balance with a live delta bar, unreconciled transaction checklist, **Mark All Cleared**, and **Finish Balanced** / **Adjust & Reconcile** actions.
- **Import History & Undo (`HubsToolsScreen.kt`)**: Inspect past statement import batches and roll back an entire batch atomically.

### Live UI Entry Points
- **Activity (`TransactionListScreen.kt`)**: Added **Import Statement** upload icon button in the header opening `StatementImportSheet.kt`.
- **Hubs (`HubsToolsScreen.kt`)**: Added **Reconcile** and **Import Undo** tiles under `SHARED & WORK TOOLS`.

### Verification
- Pure-JVM unit tests added: `StatementParsersTest.kt` and `StatementDuplicateAndReconciliationTest.kt`.
