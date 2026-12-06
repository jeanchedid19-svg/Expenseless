# Expenseless v2.10.0 — Net Worth History, Compound Projector & French Tax Radar

## New Features
- **Historical Net Worth Curve & Cycle Auto-Capture**:
  - Automatically captures idempotent `NetWorthSnapshotEntity` records at each cycle rollover (`25th / 26th`), plus a manual **Snapshot** button.
  - Interactive Compose `Canvas` Net Worth History chart on the **Invest** tab with `6M`, `12M`, `24M`, and `ALL` range filters, touch/drag inspection tooltips, and Privacy Blur compatibility.
- **5 / 10 / 20-Year Compound Wealth Simulator (`WealthProjector.kt`)**:
  - Interactive bottom sheet with sliders for monthly contribution and expected equity CAGR %, `5Y / 10Y / 20Y` horizon selector, and a `2.0%` annual inflation adjustment toggle.
  - Simulates regulated savings APY capped at Livret A (`22,950 €`) / LDDS (`12,000 €`) ceilings with automatic deposit spillover into the equity bucket, showing Principal vs. Compounded Growth breakdown.
- **French Tax & Regulated-Account Radar (`FrenchTaxRadarCalculator.kt`)**:
  - **PEA 5-Year Exemption Countdown**: Set your PEA opening date in Account Settings to track exact days/months remaining until income-tax exemption (`17.2%` social levies vs. `30%` PFU).
  - **Regulated Cap Headroom**: Live progress bars and near-cap alerts for Livret A (`22,950 €`), LDDS (`12,000 €`), and LEP (`10,000 €`).
  - **Fiscal Calendar Milestones**: Pre-populated annual deadlines (*Déclaration de revenus*, *Solde Impôt sur le Revenu*, *Taxe foncière*) plus custom milestones with check-off tracking.

## Architecture, Persistence & AI Contexts
- **Room DB `v8 -> v9`** (exported schema `app/schemas/com.expenseless.app.data.AppDatabase/9.json`): Added `net_worth_snapshots`, `tax_milestones`, and `openedDateEpochDay` on `accounts` via non-destructive `MIGRATION_8_9`.
- **Backup Schema `v7`**: Full JSON export/import support for `v2.10.0` data with backward compatibility for `v1–v6` backups.
- Updated `FinancialSnapshotGenerator.kt`, `GeminiFinancialContextBuilder.kt`, and `InvestmentContextBuilder.kt` with Net Worth history deltas and French Tax Radar milestones.
