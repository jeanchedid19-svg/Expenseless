# Expenseless v3.4.1 — Android Assistant App Actions & Offline P2P QR Sync

## New Features
- **Android Assistant App Actions (`res/xml/shortcuts.xml`, `AndroidManifest.xml`, `MainActivity.kt`)**:
  - Added static launcher shortcuts and offline Assistant capabilities (`actions.intent.OPEN_APP_FEATURE`, `actions.intent.CREATE_EXPENSE`) for **Quick Add**, **Daily Summary**, **Scan Receipt**, and **Splits**.
  - Added `com.expenseless.app://` deep-link routing (`quick-add`, `daily-summary`, `scan-receipt`, `feature`, `splits`) while preserving existing Google Drive OAuth redirects.
- **Offline P2P QR Sync for Split Ledgers (`SplitLedgerSyncCodec.kt`, `QrCodeGenerator.kt`, `SplitLedgerHubSheet.kt`)**:
  - Encodes shared group metadata, participants, and entries (including deletion tombstones) into a compact, GZIP-compressed, Base64 URL-safe, CRC32-checksummed `expenseless-split://v1/...` payload.
  - Deterministic **Last-Write-Wins (LWW)** CRDT merge on `updatedAtEpochMs` (tie-breaking on `originDeviceId`) with no cloud server required.
  - Renders scannable QR codes offline using `com.google.zxing:core:3.5.3`, with one-tap **Copy**, **Share**, and **Import P2P** merge UI inside `SplitLedgerHubSheet`.

## Documentation
- Updated `README.md` and `ROADMAP.md` to reflect `v3.4.1` and all shipped features from `v3.0.0` through `v3.4.1`.

## Testing
- Added pure JVM unit test suite `SplitLedgerSyncCodecTest.kt` verifying round-trip encoding/decoding (including special characters and tombstones), CRC32 corruption rejection, and LWW tie-breaking merge semantics.
