# Expenseless — Local-First Personal Finance & Expense Tracker (Android)

A native, local-first Android expense tracker and personal finance companion built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room (SQLite)**.

## Key Features (`v2.12.0`)

- **Interactive Feature Tour & Guided First-Time Setup**: Swipeable 5-slide feature tour (replayable anytime from Settings without changing data), 4-step guided onboarding with Clean Neutral Starter or optional French Bank & Voucher Pack templates, customizable checking/savings names & balances, and a dismissible 5-item Overview Setup Checklist (`Complete Setup X/5`).
- **Centralized Setup & Settings Hub**: Organized into 4 groups (*Core Money Setup*, *Automation & Security*, *Optional AI & Cloud Sync*, *Data & Help*) with quick jump navigation and inline account renaming.
- **Custom Pay Cycle (`1st` / `26th – 25th` or any day `1–28`)**: Configurable cycle start day with cycle navigation, daily burn rate, and safe daily allowance.
- **Floating Dock & Swipeable 4-Tab Navigation**: Smooth `HorizontalPager` synced with a floating pill dock across **Overview**, **Activity**, **Cash Flow**, and **Invest**.
- **Multi-Card, Settlement & Rewards Break-Even**: Supports immediate debit cards, deferred monthly credit cards (cutoff & debit day), meal vouchers (e.g., Edenred), hybrid/split-card purchases, YTD points/value vs. annual fee break-even tracking, and 1-tap subscription optimization recommendations.
- **Cash Flow, Accounts & Wealth Cockpit**: Track checking, regulated savings (e.g., Livret A / LDDS with target, *quinzaine* YTD accrued interest estimator, and regulated cap headroom), investment vaults (PEA/CTO with 5-year tax exemption countdown), **Historical Net Worth Curve** with automatic cycle-boundary snapshots, **5 / 10 / 20Y Compound Wealth Simulator**, **French Tax Radar**, internal transfers, recurring/variable income, and next-cycle cash-flow forecasting.
- **Installments, Subscriptions Guard, Loans, Trips, Rental & NDF Hubs**:
  - Pay x2 / x3 / x4 installment schedules with slice-level due/paid tracking and early **Pay Now** settlement.
  - Recurring subscriptions (**Monthly & Yearly**, true annualized spend, price-creep alerts, 7-day pre-renewal notifications) & loan amortization tracking.
  - **Rental Property Hub (*Suivi Locatif*)**: Tracks rent inflows vs. mortgage, condo fees, *taxe foncière*, insurance & tagged repairs with gross/net yield % and 1-tap tax-prep summary.
  - **NDF (*Notes de Frais*)** work expense ledger balancing out-of-pocket charges against reimbursements.
  - `#TripTag` clustering for consolidated trip & event budgets.
- **Investments, Target Allocation & 1-Tap DCA**: Live stock/ETF quotes (Yahoo Finance & optional Finnhub), holdings & cost-basis (PRU) tracking, per-ticker target allocation & drift alerts, surplus DCA split recommendations, and atomic **1-Tap DCA** execution (`SG -> PEA/CTO` + PRU update).
- **Optional AI & Sync (Privacy-First, Off by Default)**:
  - **Ask Gemini Advisors (BYOK)**: Optional Budget Coach and Investment Co-Pilot using your own Google AI Studio API key.
  - **Google Drive Financial Brief Sync**: Optional export of `Expenseless_Finance_Brief.md` (with a full rolling 7-day confirmed transaction window) via Android SAF or Google OAuth (`drive.file` scope).
- **Everyday Convenience & Privacy**: Warm & Nothing OS themes, multi-currency support, **Discreet / Privacy Blur Mode** (top-bar eye toggle + optional auto-hide on launch), home screen widget, Quick Settings tile, optional on-device bank notification listener, native biometric/PIN App Lock, and full CSV / JSON import & export (`schemaVersion = 8`).

## Privacy

See [Privacy Policy](PRIVACY_POLICY.md) for local-first storage and optional network permission details.
