# Release Notes — Expenseless v4.3.0

**Release Date:** December 20, 2026  
**Version Code:** `45` · **Room Schema:** `AppDatabase v17` (`MIGRATION_16_17`) · **Backup Schema:** `v15`

## Highlights — Visual Cash-Flow Calendar & Savings Goals

### New Features
- **Visual Monthly Bill Calendar (`BillCalendarSheet.kt`)**: 7-column interactive month grid plotting daily spend, active subscriptions, and expected incomes with color-coded event dots and an inline Day Agenda card.
- **Savings Goals & Buckets (`SavingsGoalsSheet.kt`)**: Track long-term targets with progress bars, projected ETA months, **+ Add Funds** quick contribution logging, and account over-allocation detection (`SavingsGoalCalculator.kt`).

### Live UI Entry Points
- **Hubs (`HubsToolsScreen.kt`)**: Added **Calendar** and **Goals** tiles under `SHARED & WORK TOOLS`.

### Schema & Verification
- Added `savings_goals` and `savings_goal_contributions` (`index_savings_goal_contributions_goalId` declared in both `@Entity` and `MIGRATION_16_17`).
- Bumped `AppBackupManager.CURRENT_SCHEMA_VERSION` to `15`.
- Added unit tests: `SavingsGoalAndCalendarTest.kt`.
