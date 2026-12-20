# Release Notes — Expenseless v4.1.0

**Release Date:** December 20, 2026  
**Version Code:** `41` · **Room Schema:** `AppDatabase v15` (`MIGRATION_14_15`) · **Backup Schema:** `v13`

## Highlights — Close the Loops & Quality of Life

### New Features
- **In-App CameraX QR Scanner (`SplitQrScannerSheet.kt`)**: Shared `CameraXPreviewBox.kt` viewfinder with torch toggle, Nothing OS corner-bracket / Warm rounded reticle styling, and offline ML Kit Barcode Scanning (`17.3.0`) for `expenseless-split://v1/...` Split Ledger QR payloads.
- **Encrypted ZIP Backup Bundle (`EncryptedBackupBundleManager.kt`)**: Packages `manifest.json`, `backup.json`, and `filesDir/receipts/` JPEGs into a `.exbak` ZIP bundle with optional **AES-256-GCM** passphrase encryption (`PBKDF2WithHmacSHA256`, `EXBAK1` header), Zip Slip protection, and a 500 MB extraction safety cap.
- **Merchant Rules & Auto-Tagging (`MerchantRuleEngine.kt` & `MerchantRulesSheet.kt`)**: New Room `merchant_rules` table + DAO + pure-domain engine supporting `CONTAINS`, `EXACT`, and `REGEX` patterns, priority ordering, live match previews, and **Bulk Apply** confirmation.
- **Advanced Activity Search & Saved Filter Presets (`ActivityFilterEngine.kt` & `ActivityFilterSheet.kt`)**: New Room `saved_search_filters` table + DAO + pure-domain filter engine supporting full-text search, amount range, NDF status, multi-card/category filters, trip tags, and saved presets.

### Improvements & Architecture
- Bumped `AppDatabase` from `v14` to `v15` with non-destructive `MIGRATION_14_15`.
- Bumped `AppBackupManager.CURRENT_SCHEMA_VERSION` from `12` to `13` and added `merchantRules` and `savedSearchFilters` to `AppBackupSnapshot`.
- Added unit tests: `MerchantRuleEngineTest.kt` and `ActivityFilterEngineTest.kt`.
