# Expenseless v2.9.1 — Financial Brief 7-Day Transaction Window

## Improvements
- **Rolling 7-Day Transaction Window in Financial Brief (`Expenseless_Finance_Brief.md`)**:
  - Replaced the fixed 12-item cap in Section 7 (`## Current Cycle Spending & Recent Activity`) with a complete rolling 7-day window (`today.minusDays(6)..today` inclusive, sorted descending by date, no truncation).
  - Added explicit date range, transaction count, and 7-day net total in the subsection header (`- Confirmed Transactions — Last 7 Days (YYYY-MM-DD to YYYY-MM-DD, N tx, Total X.XX €):`), plus a clear empty-state line when no confirmed transactions occurred in the last 7 days.
  - Preserved `contentFingerprint` hashing behavior.

## Verification
- Added unit tests in `ExpenselessDomainTest.kt` covering 7-day boundary inclusion/exclusion (`today`, `today.minusDays(6)`, `today.minusDays(7)`, future dates, and `SCHEDULED` exclusion), >12 transactions without truncation, and empty-window output.
