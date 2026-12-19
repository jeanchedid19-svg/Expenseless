# Expenseless — Local-First Personal Finance & Expense Tracker (Android)

A native, local-first Android expense tracker and personal finance companion built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room (SQLite)**.

## Key Features (`v4.0.0`)

### Core Money, Navigation & Onboarding
- **Interactive Feature Tour & Guided First-Time Setup**: Swipeable 5-slide feature tour (replayable anytime from Settings without changing data), 4-step guided onboarding with Clean Neutral Starter or optional French Bank & Voucher Pack templates, customizable checking/savings names & balances, and a dismissible 5-item Overview Setup Checklist (`Complete Setup X/5`).
- **Centralized Setup & Settings Hub**: Organized into 4 groups (*Core Money Setup*, *Automation & Security*, *Optional AI & Cloud Sync*, *Data & Help*) with quick jump navigation and inline account renaming.
- **Custom Pay Cycle (`1st` / `26th – 25th` or any day `1–28`)**: Configurable cycle start day with cycle navigation, daily burn rate, and safe daily allowance.
- **Single-Layer 5-Tab Floating Dock & Inline Action Button (`v4.0.0`)**: Smooth `HorizontalPager` synced with a translucent Liquid Lens pill dock across **Overview**, **Activity**, **Cash Flow**, **Invest**, and **Hubs**, paired with an inline circular **`+`** action button (contextual Transfer icon on Cash Flow).
- **Dedicated Hubs & Tools Tab (`v4.0.0`)**: Consolidates all 12+ hubs and utilities into 3 scannable groups (*Commitments & Tracking*, *Shared & Work Tools*, *Planning & Insights*), paired with a decluttered **Overview** (Category Donut above the fold + horizontal **Quick Tools** rail).
- **Streamlined Logging & Activity Filtering (`v4.0.0`)**: Add Transaction combines Voice Mic and Receipt Camera Scan inside one unified AI Magic Entry pill bar with a collapsible **More details** accordion; **Activity** features a single unified horizontal filter chip bar with inline dismissible chips.

### Smart Capture & Zero-Friction Logging (`v3.0.0`+)
- **Receipt & Invoice OCR**: Scan restaurant bills and grocery receipts on-device with CameraX + ML Kit Text Recognition to extract totals, VAT/TVA, and split meal-voucher-eligible items from personal complements.
- **Natural-Language / Voice Quick-Entry**: Type or speak split expenses to auto-fill multi-card entries in one step.
- **Interactive Burn-Rate Notification**: Persistent notification showing today's remaining Safe Daily Allowance with quick-log micro-buttons (`+5 €`, `+15 €`, `+30 €`).
- **Bank Push Auto-Classification 2.0**: Real-time on-device detection for BoursoBank, SG, AMEX, Revolut, and incoming salary/Edenred credits with quick-confirm chips.
- **Android Assistant App Actions (`v3.4.1`)**: Static launcher shortcuts and offline `shortcuts.xml` capabilities (`OPEN_APP_FEATURE`, `CREATE_EXPENSE`) with `com.expenseless.app://` deep links for Quick Add, Daily Summary, Scan Receipt, and Splits — no cloud sync required.

### Budgeting Intelligence & Mindful Spending (`v3.1.0` – `v3.1.1`)
- **Category Envelopes with Cycle Rollover**: Category-level caps with optional carryover into next cycle and full envelope CRUD on Overview.
- **End-of-Cycle Burn Trajectory & "What-If" Simulator**: Pace-vs-ideal trend plus instant daily-allowance impact previews before purchasing.
- **Impulse Cooling-Off Locker**: 7-, 14-, or 30-day wishlist timer tracking money saved from resisted impulses.

### Business Expenses (NDF Pro) & Multi-Currency Travel (`v3.2.0`)
- **1-Click NDF PDF Expense Claim Packager**: Bundle expenses, VAT, and attached receipt images by batch into a clean exportable PDF claim.
- **Mileage Allowance Calculator (*Barème Kilométrique Français*)**: Compute deductible travel expenses by distance and vehicle fiscal horsepower (CV) straight into NDF.
- **Multi-Currency Trip Mode & FX Fee Tracker**: Log foreign travel expenses in local currency inside `#TripTag` clusters with EUR conversion and card FX-fee comparison.

### Social Splits, Offline P2P QR Sync & Retrospectives (`v3.4.0` – `v3.4.1`)
- **Couple & Group Split Ledger**: Track shared household/trip groups, participants, net signed balances, and minimal-transfer debt simplification with zero cent drift.
- **Offline P2P QR Sync (`v3.4.1`)**: Share scannable QR codes (`zxing-core`) or copy/share compact CRC32-verified, GZIP-compressed `expenseless-split://v1/...` payloads with deterministic Last-Write-Wins (LWW) CRDT merging and tombstone preservation — no server required.
- **No-Spend Days Heatmap & Cycle Wrapped**: Zero-spend streaks, 0..4 intensity tiers relative to Safe Daily Allowance, and retrospective story cards (*Cycle Verdict*, *No-Spend Streak*, *Top Category*, *Mindful Wins*).

### Wealth, Cards, Rental & Investments
- **Multi-Card, Settlement & Rewards Break-Even**: Immediate debit cards, deferred monthly credit cards (cutoff & debit day), meal vouchers (e.g., Edenred), hybrid/split-card purchases, YTD points/value vs. annual fee break-even tracking, and subscription optimization recommendations.
- **Cash Flow, Accounts & Wealth Cockpit**: Checking, regulated savings (Livret A / LDDS with *quinzaine* YTD accrued interest estimator & cap headroom), PEA/CTO vaults (5-year tax exemption countdown), **Historical Net Worth Curve**, **5 / 10 / 20Y Compound Wealth Simulator**, **French Tax Radar**, internal transfers, recurring/variable income, and next-cycle cash-flow forecasting.
- **Installments, Subscriptions Guard, Loans & Rental Property Hub**: Pay x2/x3/x4 schedules with early **Pay Now**, Monthly/Yearly subscriptions with price-creep & 7-day pre-renewal alerts, loan amortization, and *Suivi Locatif* net cash flow / yield % / tax-prep totals.
- **Investments, Target Allocation & 1-Tap DCA**: Live stock/ETF quotes, PRU cost-basis tracking, per-ticker target allocation & drift alerts, and atomic **1-Tap DCA** execution.

### Optional AI, Cloud Sync & Privacy
- **Ask Gemini Advisors (BYOK)**: Optional Budget Coach and Investment Co-Pilot using your own Google AI Studio API key.
- **Google Drive Financial Brief Sync**: Optional export of `Expenseless_Finance_Brief.md` via Android SAF or Google OAuth (`drive.file` scope).
- **Everyday Convenience & Privacy**: Warm & Nothing OS themes, multi-currency support, **Discreet / Privacy Blur Mode**, home screen widget, Quick Settings tile, native biometric/PIN App Lock, and full CSV / JSON import & export (`schemaVersion = 12`).

## Privacy

See [Privacy Policy](PRIVACY_POLICY.md) for local-first storage and optional network permission details.
