# Expenseless v3.4.0 — Social Splits, No-Spend Heatmap & Cycle Wrapped

## New Features
- **Couple & Group Split Ledger (`SplitBalanceCalculator.kt`, `SplitLedgerDao.kt`, `SplitLedgerHubSheet.kt`)**:
  - Create shared groups (`split_groups`), track participants (`split_participants`) and entries (`split_ledger_entries`) with LWW CRDT timestamps & tombstones.
  - Computes net signed balances and greedy minimal-transfer debt simplification with zero cent drift.
  - Live **`Splits`** button integrated directly on Overview.
- **No-Spend Days Heatmap & Cycle Wrapped (`NoSpendHeatmapCalculator.kt`, `CycleWrappedCalculator.kt`, `CycleWrappedSheet.kt`)**:
  - Computes zero-spend streaks and 0..4 intensity tiers relative to Safe Daily Allowance.
  - Generates retrospective story cards (Cycle Verdict, No-Spend Streak, Top Category, Mindful Wins).
  - Live **`Wrapped`** button integrated directly on Overview.

## Architecture & Persistence
- **Room `AppDatabase v14` (`MIGRATION_13_14`)**:
  - Added `split_groups`, `split_participants`, and `split_ledger_entries` tables.
  - Bumped `AppBackupManager.CURRENT_SCHEMA_VERSION` from `11` to `12` (`appVersion = "3.4.0"`).

## Testing
- Added pure JVM unit test suites: `SplitBalanceCalculatorTest.kt` and `NoSpendHeatmapCalculatorTest.kt`.
