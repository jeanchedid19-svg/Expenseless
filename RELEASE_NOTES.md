# Expenseless v4.6.1 — Pre-v4.6 Backlog Completion & Polish

**Release Date:** 2026-12-23 · **Version Code:** `53` · **Room Schema:** `v17` (unchanged) · **Backup Schema:** `v16`

## New Features
- **3-Option Add Transaction Quick-Capture Menu**: Tapping `+` on Overview, Activity, or Hubs now opens an anchored speed-dial menu with **New Transaction** (normal form), **Voice** (starts voice entry immediately), and **Camera / Invoice** (opens receipt camera / invoice upload directly). Cash Flow and Invest keep direct single-tap **Transfer** and **Track Stock** actions.
- **Customizable Overview & Cross-Tab Shortcuts**: Reorder or toggle Overview sections and pin up to 6 Quick Tools chips via the new **Customize Overview** sheet (`DashboardLayoutConfig`). Added a `Timeline | Bill Calendar` toggle in Cash Flow, a **Savings Goals Summary Card** and **Year-End Tax Report** shortcut in Invest, and a December **Year-in-Review & Tax Pack** CTA in Cycle Wrapped.
- **Full 4-Widget Home Screen Suite & Automation Hub**: Added **Category Envelopes** and **Net Worth / Cycle Sparkline** widgets, and upgraded **Safe Daily Allowance** with a progress ring bitmap and inline `HIDE/SHOW` privacy toggle. Added a **Widgets & Automation** hub in Settings with 1-tap widget pinning, masking/sparkline options, and copyable Tasker / Modes & Routines URIs.
- **Encrypted `.exbak` Backup UI & Backup `v16` (32+ Tables)**: Expanded `AppBackupManager` to serialize all missing `v3.x`, `v4.2`, and `v4.3` tables with safe defaults for older backups. Wired `.exbak` ZIP bundle export (optional receipt photos + AES-256-GCM passphrase encryption) and transactional database restore directly into Settings.
- **Activity Bulk Actions & Statement CSV/PDF Import**: Added long-press multi-select with a contextual Bulk Action Bar (`Category`, `Trip`, `NDF`, `Delete`, `Select All`) and 1-tap **UNDO** in Activity, plus `✓` **Reconciled** row badges and an **Unreconciled only** filter. Added **CSV** column mapping (BoursoBank, SG, Revolut, AMEX, Custom) and **Bank PDF OCR** draft import to `StatementImportSheet`.
- **1-Click NDF PDF Claim Export & YoY Comparison Chart**: Added **Export PDF** beside **Export CSV** in NDF Reimbursement (using the shared A4 `PdfDocumentEngine` with HT/TVA/TTC, itemized lines, and mileage) and added a dual-bar **Year-over-Year Chart** in the Annual Report.

## Improvements
- **Account Reconciliation Wiring**: Cash Flow's **Reconcile** action now opens the full `AccountReconciliationSheet` instead of the legacy dialog.
- **Settings Polish**: Added an explicit **Gemini Native Audio Voice Entry** opt-in toggle with privacy disclosure (off = Android speech fallback), a **Merchant Rules** link row showing the active rule count, and a `"Prefilled from Shortcut / Routine"` chip on deep-linked Add Transaction entries.
- **Surplus Calculator Hook**: Added optional `savingsGoalsMonthlyTotal` support in `CashFlowSurplusCalculator` (defaulted to `0.0`).
- **Pure-Kotlin Bundle Manifest**: Replaced `org.json.JSONObject` manifest handling in `EncryptedBackupBundleManager` for clean JVM unit testing.

## Tests
- Added `DashboardLayoutConfigTest`, `BackupV16AndBundleTest`, `StatementColumnMapperAndPdfTest`, and `WidgetDataLoaderTest`.
- Verified `./gradlew testDebugUnitTest assembleDebug --no-daemon` (**124/124 unit tests passing**, `Expenseless-v4.6.1.apk` packaged).
