# Expenseless v2.9.0 — Portfolio Depth, Smart DCA & Privacy Polish

## New Features
- **Target Asset Allocation & Rebalancing Alerts**: Set per-ticker target allocation weights (%) on holdings, view live actual vs. target weight drift, receive >100% over-allocation warnings, and get recommended `deployableSurplus` DCA splits across underweight holdings.
- **1-Tap DCA Execution**: Guided bottom sheet pre-filled from your `deployableSurplus`, source checking account, destination PEA/CTO vault, ticker, amount, and live weighted-average PRU preview — atomically deducting checking, recording an `INVESTMENT_CONTRIBUTION` transfer, and updating shares & PRU.
- **Livret A / LDDS *Quinzaine* Accrued Interest Estimator**: Tracks year-to-date accumulated interest across elapsed French *quinzaines* (including leap-year February boundaries), optional regulated cap headroom, and optimal next deposit/withdrawal dates on `SAVINGS` accounts.
- **Discreet / Privacy Blur Mode**: One-tap eye icon toggle in the top bar across Overview, Activity, Cash Flow, Invest, and the Home Widget to mask monetary values, plus an optional **Auto-Hide Amounts on Launch** setting.

## Architecture, Persistence & CI
- **Room DB `v7 -> v8`** (`exportSchema = true` with exported schemas in `app/schemas/`): Added `targetAllocationPercent` on `TrackedStockEntity` and `regulatedCapAmount` & `ytdInterestSeed` on `AccountEntity` via non-destructive `MIGRATION_7_8`.
- **Backup Schema `v6`**: Full JSON export/import support for all `v2.9.0` fields with backward compatibility for `v1–v5` backups.
- **Focused Repositories & GitHub Actions CI**: Extracted `PortfolioRepository`, `CashFlowRepository`, `NdfRepository`, and `SyncRepository`, and added `.github/workflows/android-ci.yml` for automated unit tests and debug APK builds.
