# Expenseless v5.4.0 — Shared Household E2EE, Local Wi-Fi Companion, NFC & AI Ledger Tools

**Release Date:** 2026-12-23 · **Version Code:** `60` · **Room Schema:** `v22` · **Backup Schema:** `v21`

## New Features
- **E2EE Shared Household Envelopes & Savings Goals (`HouseholdSyncCodec`)**: Added per-space **Sync Scopes** (`Splits`, `Envelopes`, `Goals`) and **Sync Household** in **Split Ledger Hub**, plus **Share with Household Space** linking inside **Envelope Manager** and **Savings Goals**. Reuses zero-knowledge `E2eeCryptoEngine` and `E2eeDriveSyncManager` with deterministic LWW CRDT timestamps, tombstones, and CRC32-checked GZIP payloads.
- **Opt-In Local Wi-Fi Web Companion (`WifiCompanionSheet`)**: Accessible from **Hubs → Wi-Fi Companion** and **Settings → Widgets & Automation**. Runs a temporary, read-only pure-JDK `ServerSocket` LAN dashboard (zero new Gradle deps) strictly while open — with QR-code pairing, constant-time 32-hex session token, private-IP enforcement, XSS-escaped HTML/SVG + `/api/summary`, CSP/`nosniff`/`no-store` headers, **Mask Amounts** toggle, and 15-minute idle auto-stop.
- **NFC Tag Quick-Log Triggers (`NfcQuickLogSheet`)**: Accessible from **Hubs → NFC Quick-Log** and **Settings → Widgets & Automation**. Write `com.expenseless.app://` NDEF URI tags for presets (`Coffee +5 €`, `Lunch +15 €`, `Scan Receipt`, `Voice Entry`, `Travel FX Mode`) or custom `amount`/`place`/`trip` entries, with `NDEF_DISCOVERED` handling via `IntentRouter` and graceful fallback on devices without NFC or with NFC disabled.
- **Tool-Augmented "Ask My Ledger" & Proactive Anomaly Alerts (`LedgerQueryEngine`, `SpendingAnomalyDetector`)**: Added horizontal **"Ask My Ledger"** read-only tool chips in **Gemini Advisor** (`Top Merchants`, `Compare Category`, `Largest Spends`, `Anomalies`, `Velocity`) for instant offline answers and grounded Gemini prompts. Added a dismissible **Proactive Anomaly Banner** on **Overview** flagging cash-crunch warnings, merchant spikes, category pacing alerts, and suspected duplicate charges.

## Improvements
- **Keystore-Backed API Key Storage (`SecurePrefsHelper`)**: Encrypts Gemini API keys at rest with Android Keystore AES-256-GCM, auto-migrating both legacy `pref_gemini_api_key` and `gemini_api_key` entries and wiping plaintext keys.
- **Room `v22` & Backup `v21`**: Non-destructive `MIGRATION_21_22` (exported schema `22.json`, 35 tables, 15 DAOs) extends `e2ee_sync_spaces`, `category_envelopes`, and `savings_goals` with sync metadata — all safely defaulted for older backups (`v1`–`v20`). Added single-source-of-truth `AppDatabase.DB_VERSION` and `AppDatabase.TABLE_COUNT` constants, fixing the stale table-count (`33` → `35`) and schema version (`18` → `22`) labels in **Settings**.

## Bug Fixes
- **Overview Anomaly Alerts Dismiss**: Wired `dismissedAnomalyIdsFlow` reactively into `uiState` (with trimmed non-blank guard and keyed alert cards via `key(alert.id)`) so tapping **Dismiss** immediately hides the alert, promotes the next alert into the top 3, and persists across restarts.

## Tests
- Added `HouseholdSyncCodecTest`, `CompanionHtmlBuilderTest`, `IntentRouterTest`, `LedgerQueryEngineTest`, `SpendingAnomalyDetectorTest`, `BackupV21RoundTripTest`, and `MigrationChainCoverageTest` (plus updated `BackupV20RoundTripTest`).
- Verified `./gradlew.bat testDebugUnitTest assembleDebug --no-daemon` (**50 suites, 183/183 unit tests passing**, 0 failures, 0 errors, 0 skipped; `Expenseless-v5.4.0.apk` verified at **88,138,768 bytes / 84.06 MB**, `sha256:c07d6ab2cb619ff4ee8e2de818370f004f3b5c38ecfa1418f4223e738132c588`).
