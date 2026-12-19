# Expenseless v3.2.0 — NDF Pro & Multi-Currency Travel

## New Features
- **Mileage Allowance Calculator (*Barème Kilométrique Français*) (`FrenchMileageCalculator.kt`, `MileageDao.kt`, `MileageSheet.kt`)**:
  - Official French piecewise brackets for cars (3–7+ CV), motorcycles, and mopeds with exact marginal cumulative math (including `5,000` / `20,000` km bracket crossings) and `+20%` EV bonus.
  - Full log/list/delete UI integrated directly on Overview (`Mileage` button).
- **Multi-Currency Travel FX & Fee Comparator (`TravelFxAnalyzer.kt`, `FxRateDao.kt`, `FxRateToolSheet.kt`)**:
  - Converts foreign amounts (`USD`, `GBP`, `CHF`, `JPY`, or custom rates) and compares AMEX vs. Revolut weekday/weekend net cost including rewards offset.
  - Live `Travel FX` button integrated directly on Overview.
- **NDF Claim Package Builder (`NdfClaimPackageBuilder.kt`)**:
  - Groups TTC, TVA, HT, and mileage indemnity totals with missing-VAT audit flagging.

## Architecture & Persistence
- **Room `AppDatabase v13` (`MIGRATION_12_13`)**:
  - Added FX columns (`originalAmount`, `originalCurrency`, `fxRateToBase`, `fxFeeEur`, `fxRateSource`) to `transactions` and `fxFeePercent` / `fxWeekendFeePercent` to `cards`.
  - Added `mileage_entries` and `fx_rates_cache` tables.
  - Bumped `AppBackupManager.CURRENT_SCHEMA_VERSION` from `10` to `11` (`appVersion = "3.2.0"`).

## Testing
- Added pure JVM unit test suites: `FrenchMileageCalculatorTest.kt`, `TravelFxAnalyzerTest.kt`, and `NdfClaimPackageBuilderTest.kt`.
