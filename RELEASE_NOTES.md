# Expenseless v5.0.0 — Architecture Hardening & Zero-Knowledge E2EE Sync

**Release Date:** 2026-12-23 · **Version Code:** `55` · **Room Schema:** `v18` · **Backup Schema:** `v17`

## New Features
- **Zero-Knowledge E2EE Shared Split-Ledger Sync (Optional)**: Added client-side AES-256-GCM encryption (`E2eeCryptoEngine`) with Android Keystore key wrapping, in-person pairing QR payloads (`expenseless-e2ee://v1/...`) with 8-character Safety Fingerprint verification (`E2eePairingSheet`), and serverless Google Drive ciphertext sync (`E2eeDriveSyncManager`) using ETag optimistic concurrency and deterministic LWW CRDT merge on HTTP `412`/`409`.
- **Split Ledger Sync Status & Controls**: Each group card in **Hubs → Couple & Group Splits** now displays a live sync status pill (`Local Only`, `E2EE Paired`, `E2EE Ready`, `E2EE Synced`, `Conflict`, or `Sync Error`), an **Enable E2EE / E2EE** pairing button, and a **Sync** button when linked to a Drive file ID.
- **Connected Devices & Security Summary Cards**: Added modular `SettingsConnectedDevicesCard` and `SettingsSecuritySummaryCard` in **Settings**, surfacing E2EE space sync health, Google Drive link status, Room/Backup schema versions, and R8 hardening state.

## Improvements
- **Modular Strangler Refactor Foundation**:
  - Added manual DI root `AppContainer` wired through `ExpenselessApplication`.
  - Added typed `SheetRoute`, `SheetStack`, `SheetCoordinator`, and `ExpenselessSheetHost` for nested modal sheet navigation.
  - Added focused `E2eeSyncViewModel` and extracted modular Settings UI cards under `ui/screens/settings/`.
  - Consolidated remaining inline preference keys (`APP_THEME_STYLE`, `CURRENCY_SYMBOL`, `WIDGET_PRIVACY_BLUR_ENABLED`, `DAILY_SUMMARY_*`, `ONGOING_QUICK_ADD`) into `PreferencesKeys`.
- **Room `v18` & Backup `v17`**: Added `e2ee_sync_spaces` table via non-destructive `MIGRATION_17_18` (exported schema `18.json`). Backup `v17` serializes/restores all **33 tables** (E2EE metadata only — raw Keystore key bytes are never exported).
- **Release R8 Hardening**: Enabled `isMinifyEnabled = true` and `isShrinkResources = true` for `release` builds with audited ProGuard rules covering Room, ML Kit (OCR & Barcode), CameraX, ZXing Core, and `ui.navigation`.

## Tests
- Added `E2eeCryptoEngineTest` (AES-256-GCM round-trip, wrong-key/tamper rejection, pairing codec & fingerprint check, Backup `v17` metadata-only round-trip) and `SheetRouteTest` (nested push/pop, idempotent push, replace/clear).
- Updated `BackupV16AndBundleTest` for forward-compatible schema assertions (`>= 16`).
- Verified `./gradlew testDebugUnitTest assembleDebug --no-daemon` (**133/133 unit tests passing**, `Expenseless-v5.0.0.apk` packaged).
