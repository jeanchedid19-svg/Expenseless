# Expenseless v5.4.2 — Activity Search Input Fix

**Release Date:** 2026-12-25 · **Version Code:** `62` · **Room Schema:** `v22` · **Backup Schema:** `v21`

## Bug Fixes
- **Activity Search Input Fix (`ExpenselessViewModel`, `MainActivity`, `TransactionListScreen`)**: Fixed typing in the **Activity** search bar dropping or reverting keystrokes and breaking IME composition. Added synchronous Compose snapshot state (`activitySearchQuery`) updated alongside `searchQueryFlow` via `setSearchQueryInternal(...)` (used by `updateSearchQuery`, `drillDownToCategory`, `drillDownToTripTag`, and `importFullBackupJson`), and bound `TransactionListScreen` directly to `viewModel.activitySearchQuery` instead of waiting on the heavy `Dispatchers.Default` `uiState` combine pipeline.
- **Older-Cycle SQL Search Empty State (`TransactionListScreen`)**: Switched the empty-state guard from `transactions.isEmpty()` (cycle-scoped) to `displayTransactions.isEmpty()` with search-aware empty copy so matching transactions from older cycles render properly instead of showing `"NO TRANSACTIONS FOUND."`.
- **Stale SQL Results Flash (`TransactionListScreen`)**: Cleared `sqlPagedResults`, `sqlPagedTotalCount`, and `sqlPageIndex` immediately at the start of `LaunchedEffect` before the `180 ms` debounce delay so previous query rows no longer flash while typing.

## Improvements
- **Debounced Filter Pipeline (`ExpenselessViewModel`)**: Fed `debouncedSearchQueryFlow` (`0 ms` when blank, `150 ms` otherwise, `distinctUntilChanged()`) into `filterFlow` to avoid redundant recomputations during rapid typing.
- **Keyboard Search Action (`TransactionListScreen`)**: Added `KeyboardOptions(imeAction = ImeAction.Search)` and `KeyboardActions(onSearch = { focusManager.clearFocus() })` to the Activity search field.
- **Backup Export Version Metadata (`ExpenselessViewModel`)**: Updated `exportFullBackupJson` `appVersion` from `"5.4.0"` to `"5.4.2"`.
- **Zero Schema or Dependency Changes**: Room stays at `v22`, Backup stays at `v21`, and zero new Gradle dependencies were added.

## Tests
- Verified `./gradlew.bat testDebugUnitTest assembleDebug --no-daemon` (**50 suites, 188/188 unit tests passing**, 0 failures, 0 errors, 0 skipped; `Expenseless-v5.4.2.apk` verified at **88,188,020 bytes / 84.10 MB**, `sha256:0e8a84a96a0420031561325e8aa45b51f7841e21075b7f42491a181ba65e4e48`).
