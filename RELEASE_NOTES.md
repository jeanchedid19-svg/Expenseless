# Expenseless v3.0.0 — Smart Capture & Zero-Friction Logging

## New Features
- **Pure-Domain Receipt & Invoice OCR Parser (`ReceiptOcrParser.kt`)**:
  - Parses French & English receipts (`TOTAL TTC`, `NET A PAYER`, `MONTANT TOTAL`, `TOTAL DUE`), statutory TVA/VAT rates (`2.1%`, `5.5%`, `10%`, `20%`), and dates (`DD/MM/YYYY`, `YYYY-MM-DD`, French month names).
  - Automatically splits meal-voucher-eligible items (Edenred / Swile) against the configurable daily cap (`25.00 €` default) and computes the personal complement.
- **Natural-Language & Voice Quick-Entry Parser (`NaturalLanguageExpenseParser.kt`)**:
  - Bilingual multi-card split lexer (e.g., `"32€ Carrefour, 19€ Edenred rest AMEX #Paris ndf"`) with remainder inference, mismatch warnings, `#TripTag`, `NDF` markers, and relative FR/EN dates.
  - Shared `MerchantCategoryMatcher.kt` for merchant-to-category resolution across voice/NL input and bank alerts.
- **Bank Push Auto-Classification 2.0 (`BankNotificationParser.kt`, `PendingDetectionDao.kt`, `PendingDetectionsChipBar.kt`)**:
  - Classifies BoursoBank, Société Générale, AMEX, Revolut, Edenred/Swile, and Google Wallet pushes into `DEBIT`, `CREDIT_INCOME`, `REFUND`, or `IGNORED_SECURITY` (dropping OTP / 3-D Secure / SafeKey alerts immediately).
  - Persists pending detections in Room with a 90-second dedup key and displays dismissible floating quick-confirm chips (`PendingDetectionsChipBar.kt`).
- **Burn-Rate Notification Foundation (`BurnRateNotificationFormatter.kt`, `QuickLogReceiver.kt`)**:
  - Formats safe daily allowance, cycle progress, and redacted lock-screen copy.
  - Adds `ACTION_MICRO_QUICK_LOG` and `ACTION_UNDO_QUICK_LOG` handlers to `QuickLogReceiver.kt` with atomic `AccountBalanceCoordinator` updates and widget refreshes.

## Architecture, Persistence & Safety
- **Room `AppDatabase v11` (`MIGRATION_10_11`)**:
  - Added `vatAmount` and `vatRatePercent` columns to `transactions`.
  - Added `receipt_attachments` and `pending_bank_detections` tables with indexed lookup columns (`transactionId`, `splitGroupId`, `status`, `dedupKey`).
  - Introduced domain-scoped `ReceiptDao.kt`, `PendingDetectionDao.kt`, and centralized `PreferencesKeys.kt`.
  - Removed unconditional `.fallbackToDestructiveMigration()` from `AppDatabase.kt` to protect user financial records.
- **Platform Readiness**:
  - Added CameraX (`1.4.1`) and ML Kit Text Recognition (`16.0.1`) dependencies in `gradle/libs.versions.toml` and `app/build.gradle.kts`.
  - Added `CAMERA` and `RECORD_AUDIO` permissions, `FileProvider` (`res/xml/file_paths.xml`), and `ACTION_SCAN_RECEIPT` intent support in `AndroidManifest.xml`.
  - Bumped `AppBackupManager.CURRENT_SCHEMA_VERSION` from `8` to `9` (`appVersion = "3.0.0"`).

## Testing
- Added pure JVM unit test suites: `ReceiptOcrParserTest.kt`, `NaturalLanguageExpenseParserTest.kt`, `BankNotificationParserTest.kt`, and `BurnRateNotificationFormatterTest.kt`.
