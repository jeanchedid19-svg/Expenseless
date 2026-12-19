# Expenseless v3.1.0 — Budgeting Intelligence & Mindful Spending

## New Features
- **Category Envelopes with Cycle Rollover & Sinking Funds (`CategoryEnvelopeCalculator.kt`, `EnvelopeDao.kt`, `EnvelopeManagerSheet.kt`)**:
  - Supports all 4 rollover strategies: `RESET_MONTHLY`, `ROLLOVER_SURPLUS`, `ROLLOVER_BOTH`, and `SINKING_FUND` with optional `rolloverCap` and suggested monthly contribution math.
  - Added `envelope_cycle_snapshots` with unique `(envelopeId, cycleStartEpochDay)` indexing for idempotent cycle settlement.
- **Burn Trajectory & "What-If" Simulator (`BurnTrajectoryCalculator.kt`, `WhatIfSimulatorSheet.kt`)**:
  - Computes ideal vs. actual vs. projected end-of-cycle spending, projected zero-day, and pace status (`ON_PACE`, `CAUTION`, `OVERSPEND`).
  - Stateless `simulateWhatIf(...)` previews Safe Daily Allowance delta, 3× installment preview, and sends tempting purchases straight to the Cooling-Off Locker.
- **Impulse Cooling-Off Locker (`ImpulseLockerCalculator.kt`, `ImpulseDao.kt`, `ImpulseLockerSheet.kt`)**:
  - Tracks cooling items (`7`, `14`, or `30` days), auto-transitions to `READY` on unlock day, and computes total resisted savings, resist rate %, and 10-year compound opportunity cost at 7%.

## Architecture & Persistence
- **Room `AppDatabase v12` (`MIGRATION_11_12`)**:
  - Added `category_envelopes`, `envelope_cycle_snapshots`, and `impulse_items` tables with indexed lookup columns.
  - Bumped `AppBackupManager.CURRENT_SCHEMA_VERSION` from `9` to `10` (`appVersion = "3.1.0"`).
  - Zero new Gradle dependencies (pure Kotlin domain + Compose Material 3).

## Testing
- Added pure JVM unit test suites: `CategoryEnvelopeCalculatorTest.kt`, `BurnTrajectoryCalculatorTest.kt`, and `ImpulseLockerCalculatorTest.kt`.
