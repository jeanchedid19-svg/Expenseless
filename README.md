# Expenseless — Local-First Personal Finance & Expense Tracker (Android)

A native, local-first Android expense tracker and personal finance companion built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room (SQLite)**.

## Key Features (`v2.8.0`)

- **Custom Pay Cycle (`26th – 25th`)**: Configurable cycle start day with cycle navigation, daily burn rate, and safe daily allowance.
- **Floating Dock & Swipeable 4-Tab Navigation**: Smooth `HorizontalPager` synced with a floating pill dock across **Overview**, **Activity**, **Cash Flow**, and **Invest**.
- **Multi-Card & Settlement-Aware Tracking**: Supports immediate debit cards, deferred monthly credit cards (cutoff & debit day), meal vouchers (e.g., Edenred), and hybrid/split-card purchases.
- **Cash Flow, Accounts & Wealth Cockpit**: Track checking, regulated savings (e.g., Livret A with target & *quinzaine* hints), investment vaults (PEA/CTO), internal transfers, recurring/variable income, next-cycle cash-flow forecasting, and **Total Net Worth**.
- **Installments, Subscriptions, Loans, Trips & NDF Hubs**:
  - Pay x2 / x3 / x4 installment schedules with slice-level due/paid tracking and early **Pay Now** settlement.
  - Recurring subscriptions & loan amortization tracking.
  - **NDF (*Notes de Frais*)** work expense ledger balancing out-of-pocket charges against reimbursements.
  - `#TripTag` clustering for consolidated trip & event budgets.
- **Investments & Watchlist**: Live stock/ETF quotes (Yahoo Finance & optional Finnhub), holdings & cost-basis (PRU) tracking, and unrealized P&L.
- **Optional AI & Sync (Privacy-First, Off by Default)**:
  - **Ask Gemini Advisors (BYOK)**: Optional Budget Coach and Investment Co-Pilot using your own Google AI Studio API key.
  - **Google Drive Financial Brief Sync**: Optional export of `Expenseless_Finance_Brief.md` via Android SAF or Google OAuth (`drive.file` scope).
- **Everyday Convenience & Privacy**: Warm & Nothing OS themes, multi-currency support, home screen widget, Quick Settings tile, optional on-device bank notification listener, native biometric/PIN App Lock, and full CSV / JSON import & export.

## Privacy

See [Privacy Policy](PRIVACY_POLICY.md) for local-first storage and optional network permission details.
