# Expenseless v4.0.0 — UI Optimization, Hubs & Tools Tab & Inline Action Dock

## New Features
- **New `Hubs & Tools` Tab (`HubsToolsScreen.kt`)**:
  - Consolidated all 12+ hubs and utilities into a dedicated 5th pager tab organized into 3 scannable groups: **Commitments & Tracking** (Work Expenses / NDF, Pay in X with due badge, Subscriptions, Loans, Trips & Getaways), **Shared & Work Tools** (Split Ledger, Mileage, FX Rates), and **Planning & Insights** (Envelopes, What-If, Cool-Off, Cycle Wrapped).
- **Single-Layer Inline Action Dock (`FloatingBottomNavBar.kt`, `MainActivity.kt`)**:
  - Added the 5th **Hubs** tab to the Liquid Lens glass bottom navigation bar.
  - Moved the primary action button inline beside the pill bar (contextual `+` / Transfer icon), eliminating the stacked floating FAB layer and reclaiming vertical screen space across all tabs.

## Improvements
- **Decluttered Overview Tab (`DashboardScreen.kt`)**:
  - Moved the **Category Breakdown Donut** chart immediately above the fold right beneath the Hero Card and KPI strip.
  - Replaced 4 stacked tool-button rows and the duplicate `InstallmentsSummaryCard` with a single compact horizontal **Quick Tools** rail linking directly to `All hubs ›`.
  - Trimmed bottom scroll padding from `164.dp` to `104.dp`.
- **Streamlined Add Transaction Sheet (`AddTransactionSheet.kt`)**:
  - Unified **Voice Mic** and **Receipt Camera Scan** directly inside the AI Magic Entry pill bar and removed the redundant header `SCAN` chip.
  - Wrapped optional metadata (**Comments / Notes**, **Trip / Getaway Tag**, **Rental Property Tag**) into a collapsible **More details** accordion (auto-expanded when editing or populated).
- **Cleaner Activity Tab (`TransactionListScreen.kt`)**:
  - Aligned header title to **Activity** (`ACTIVITY` in Nothing theme) to match the bottom navigation label.
  - Replaced stacked full-width Trip and Category filter banners with a single unified horizontal filter chip bar (`LazyRow`) featuring inline dismissible chips.
  - Trimmed bottom scroll padding from `164.dp` to `104.dp`.
