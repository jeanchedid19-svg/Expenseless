# Expenseless v5.2.0 — Everyday Automation & Smart Money

**Release Date:** 2026-12-23 · **Version Code:** `58` · **Room Schema:** `v20` · **Backup Schema:** `v19`

## New Features
- **Payday Routine Wizard (`PaydayRoutineSheet`)**: Accessible from **Cash Flow → Payday Reset** and **Hubs → Payday Routine**. Builds a monthly reset checklist across pending deferred card statements, French Livret A/LDDS *quinzaine* deposit timing, active savings goals, category envelopes, and investable DCA surplus with progress tracking and 1-tap tab jumps.
- **Smart Card Optimizer (`SmartCardOptimizer`)**: Displays a live **Best card** recommendation pill inside **Add Transaction** with a 1-tap **Use** button, scoring meal-voucher balance/cap eligibility, weekday vs. weekend FX fees, card rewards yield, and deferred debit float.
- **Automatic Recurring Bill & Price-Hike Detector (`RecurringBillDetector`)**: Added a **Detected Bills & Price Hikes** card inside **Subscriptions Hub** scanning the last 400 days of transactions to flag untracked monthly/yearly recurring charges (with 1-tap **Track** pre-fill) and silent price hikes (`>= 5%` and `>= 1.00 €`).
- **Receipt Vault (`ReceiptVaultSheet`)**: Accessible from **Hubs → Receipt Vault**. Tracks return deadlines (`+14d`, `+30d`), warranty expiries (`+1y`, `+2y EU`, `+3y`), provider notes, and serial/order numbers with expiring-soon alerts.
- **Itemized Receipt Line-Splitting (`ReceiptLineSplitSheet`)**: Split receipt line items across **Personal**, **NDF (Business)**, and **Shared** buckets directly from **Scan Receipt** before applying to the expense form.

## Improvements
- **Room `v20` & Backup `v19`**: Extended `receipt_attachments` via non-destructive `MIGRATION_19_20` (exported schema `20.json`) with `returnDeadlineEpochDay`, `warrantyExpiryEpochDay`, `warrantyProviderNote`, and `serialNumberNote` — all safely defaulted for older backups.
- **Strangler Split Phase 2**: Removed the 5 legacy hub booleans (`InstallmentHub`, `NdfHub`, `SubscriptionHub`, `LoanHub`, `TripHub`) from `MainActivity.kt` and routed all 5 hubs plus `PaydayRoutine`, `ReceiptVault`, and `IncomeHub` through `SheetCoordinator` / `ExpenselessSheetHost`.

## Tests
- Added `SmartCardOptimizerTest`, `RecurringBillDetectorTest`, `PaydayRoutineAndVaultTest`, `SheetRouteTest` coverage for `PaydayRoutine`/`ReceiptVault`, and Backup `v19` round-trip assertions in `BackupV16AndBundleTest`.
- Verified `./gradlew.bat testDebugUnitTest assembleDebug --no-daemon` (**158/158 unit tests passing**, zero warnings, `Expenseless-v5.2.0.apk` packaged).
