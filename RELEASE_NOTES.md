# Expenseless v2.11.0 — Rental Property, Card Rewards & Subscription Guard

## New Features
- **Rental Property Tracker (*Suivi Locatif*)**:
  - Dedicated Rental Property Hub accessible from Cash Flow (`RentalPropertyHubSheet`) tracking rent inflows (`IncomeSourceEntity` / `IncomeEntryEntity`) minus mortgage (`LoanEntity`), condo fees (*charges de copropriété*), amortized *taxe foncière* & insurance, and repair transactions tagged with `propertyId`.
  - Computes monthly net cash flow, gross & net yield %, and 1-tap copyable annual tax-prep summaries.
- **Card Rewards & Annual Fee Break-Even (`CardRewardsCalculator.kt`)**:
  - Configure reward program name, points per EUR, EUR value per point, annual fee, and renewal month on any card (`CardSettlementConfigDialog`).
  - Live break-even meter on Dashboard & Settings plus **Optimize Subscriptions** suggestions to switch eligible recurring bills onto your highest-earning reward card.
- **Subscription Creep & Renewal Guard (`SubscriptionAndLoanManager.kt`)**:
  - Supports both `MONTHLY` and `YEARLY` billing periods with true annualized cost calculation.
  - Detects price hikes (`previousAmount` vs. current or transaction overshoots) with inline alert badges, and triggers 7-day pre-renewal countdown chips & notifications (`QuickNotificationManager`).

## Architecture, Persistence & Build Hygiene
- **Room DB `v9 -> v10`** (exported schema `app/schemas/com.expenseless.app.data.AppDatabase/10.json`): Added `rental_properties`, `propertyId` on `transactions`, reward metadata on `cards`, and `billingPeriod`/`previousAmount`/`renewalReminderDays` on `subscriptions` via `MIGRATION_9_10`.
- **Backup Schema `v8`**: Full JSON export/import with `v1–v7` backward compatibility.
- Replaced deprecated `Icons.Default.TrendingUp` in `WealthPhase3Components.kt` and enabled Gradle caching & parallel execution in `gradle.properties`.
