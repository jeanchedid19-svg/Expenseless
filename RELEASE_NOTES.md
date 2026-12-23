# Expenseless v5.1.0 — Unified Income Hub (Salary, Tax & Recurring Inflows) + Core Hardening

**Release Date:** 2026-12-23 · **Version Code:** `56` · **Room Schema:** `v19` · **Backup Schema:** `v18`

## New Features
- **Unified Income Hub (`IncomeHubSheet`)**: Consolidates recurring incomes and French salary/tax estimation into one sheet with zero duplicate salary setup — accessible from **Cash Flow → Income Hub**, **Hubs → Income Hub**, **Invest → Manage Income**, and **Settings**.
  - **Tab 1 — Salary & Tax**: Single source of truth for your salary with a deposit account selector and 1-tap **Save & Sync Salary**. Supports **Simple Net** (manual monthly estimate) or **Detailed FR Gross-to-Net & Tax** (annual gross, *Cadre* / *Non-Cadre* / *Fonction Publique*, 12/13 months, bonus, *mutuelle*, *titres-restaurant*, Navigo reimbursement, PAS rate, *parts fiscales* / couple, *défiscalisation*, and *frais réels* with live YTD `mileage_entries` vs. 10% *abattement*), computing monthly *net à payer*, PAS, annual IR, TMI, and estimated September *solde / remboursement*.
  - **Optional On-Device Document Auto-Fill**: Upload up to **3 *fiches de paie*** (PDF/image) and **1 *avis d'imposition*** (PDF/image) to average payslip figures and auto-populate the profile 100% locally via `PdfRenderer` + ML Kit OCR without storing raw documents.
  - **Tab 2 — All Incomes & Buffer**: Quick-add presets (**Vouchers (Ticket Resto)**, **Rent Income**, **Expected Bonus**, **Freelance**), recurring inflow toggles/deletion, linked `Salary & Tax` badge (tap to jump back to Tab 1), and the minimum cash cushion / safety buffer.
- **Hide App in Recents Switcher (`FLAG_SECURE`)**: Added a new toggle in **Settings → Automation & Security** to block screenshots and blank the app preview in Android's recent apps switcher.

## Improvements
- **Room `v19` & Backup `v18`**: Added the singleton `salary_profiles` table via `MIGRATION_18_19` (exported schema `19.json`) and optional `salary_profiles` backup/restore support (older `v1`–`v17` backups default safely to empty).
- **Database & Navigation Hardening**:
  - Extracted `MIGRATION_1_2`–`MIGRATION_18_19` out of `AppDatabase.kt` into `DatabaseMigrations.kt`.
  - Added composite indices on `transactions`: `(dateEpochDay, cardId)`, `(isNdf, ndfStatus)`, and `(categoryId, dateEpochDay)`.
  - Wired `AppContainer` directly in `MainActivity.kt` and routed all 4 income entry points through `ExpenselessSheetHost` / `SheetCoordinator` (`SheetRoute.IncomeHub`).
- **Roadmap Cleanup**: Permanently removed Wear OS (`:wear` module) from `ROADMAP.md` and `ARCHITECTURE.md` and mapped out `v5.1.0` – `v5.4.0`.

## Tests
- Added `FrenchSalaryTaxCalculatorTest`, `FrenchPayrollDocumentParserTest`, `SheetRouteTest` coverage for `IncomeHub`, and `BackupV16AndBundleTest` round-trip tests for Backup `v18`.
- Fixed `FrenchPayrollDocumentParser` to skip `"net à payer avant impôt"` lines when extracting PAS and properly parse space-separated integer French amounts on *avis d'imposition*.
- Replaced deprecated `Icons.Filled.ReceiptLong` with `Icons.AutoMirrored.Filled.ReceiptLong`.
