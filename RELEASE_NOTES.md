# Release Notes — Expenseless v4.1.1

**Release Date:** December 20, 2026  
**Version Code:** `42` · **Room Schema:** `AppDatabase v15` · **Backup Schema:** `v13`

## Highlights — Wire v4.1.0 Features into Live UI

### UI Entry Points Added
- **Split Ledger QR Scanner (`SplitLedgerHubSheet.kt`)**: Added a **Scan QR** button right beside **Import P2P** opening the live CameraX + ML Kit `SplitQrScannerSheet.kt` and feeding scanned `expenseless-split://v1/...` payloads straight into the merge import flow.
- **Merchant Rules (`HubsToolsScreen.kt`)**: Added a **Merchant Rules** card inside `SHARED & WORK TOOLS` opening `MerchantRulesSheet.kt` wired directly to Room (`merchant_rules` DAO), supporting rule creation, toggle, delete, and **Bulk Apply**.
- **Advanced Activity Filters & Saved Presets (`TransactionListScreen.kt`)**: Added a **Tune / Filter** button inside the search bar opening `ActivityFilterSheet.kt`, plus pinned saved filter preset chips in the horizontal filter row powered by `ActivityFilterEngine` and `saved_search_filters`.

### Process Improvement
- Updated `AGENTS.md` to require that every UI checklist item in `architecture.md` is wired into live screens before packaging a release APK.
