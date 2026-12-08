# Expenseless v2.12.0 — First-Time User Experience Overhaul

## New Features
- **Interactive 5-Slide Feature Tour & Guided Onboarding (`OnboardingSheet.kt`)**:
  - **Stage A — Visual Walkthrough**: Swipeable 5-card `HorizontalPager` previewing *Overview*, *Activity*, *Cash Flow*, *Invest*, and the *Setup & Privacy Hub*, skippable anytime and replayable on demand via **Replay Tutorial** in Group 4 of Settings without altering existing ledger data.
  - **Stage B — 4-Step Guided Setup Wizard**: Live theme preview (`Warm Light`, `Warm Dark`, `Nothing OS`), currency & pay cycle configuration, **Clean Neutral Starter** vs. optional **French Bank & Voucher Pack**, custom primary checking & optional savings account names/balances, preset & custom payment cards (`Debit`, `Credit`, `Visa`, `Mastercard`, `AMEX`), optional first recurring income, and Clean Slate vs. Generic Demo Data.
- **Neutral Fresh-Install Defaults & Opt-In Presets (`SeedData.kt`, `AccountResolutionHelper.kt`)**:
  - Fresh installs start cleanly with `Main Checking` (`acc_main_checking`), `Debit Card` (`card_main_debit`), neutral categories (`Groceries`, `Dining & Delivery`, `Transport`, `Shopping`, `Housing & Bills`, `Subscriptions`, `Work & Reimbursable`, `Travel`), and `1st` / `2000.0` default cycle settings — zero hardcoded personal institutions unless opted into via the French pack.
  - Generic demo mode (`sampleAccounts`, `sampleIncomeSources`, `sampleTransactions`) uses clean neutral fixtures (`Main Checking`, `Savings Vault`, `Employer Salary`, `Supermarket`, `City Transit`).
- **Centralized Setup Hub & First-Time Checklist (`SettingsSheet.kt`, `DashboardScreen.kt`, `SetupChecklistCalculator.kt`)**:
  - Reorganized Settings into **4 structured groups** (*Group 1: Core Money Setup*, *Group 2: Automation & Security*, *Group 3: Optional AI & Cloud Sync*, *Group 4: Data, Backups & Help*) with quick-jump pills, inline **Accounts & Vaults** renaming & management, and **Recurring Incomes** access.
  - Added a compact dismissible **Complete Setup (X/5)** checklist card on Overview that tracks pay cycle, primary checking naming/balance, linked cards, recurring income, and savings/lock review — tapping any row jumps straight to that Setup Hub section.
- **Obvious Account Renaming (`CashFlowScreen.kt`, `AccountAndTransferSheets.kt`)**:
  - Added a direct inline rename/edit button in `AccountVaultCard` and relabeled the action button to **Rename & Link** alongside instant renaming right inside Setup Hub.

## Reliability, Persistence & Upgrade Safety
- Eliminated remaining `"acc_sg"` / `"acc_edenred"` fallbacks in `ExpenselessViewModel.kt`, `AppBackupManager.kt`, and `CsvTransferManager.kt` in favor of dynamic checking/voucher lookups (`AccountResolutionHelper`).
- **Zero-Migration Upgrade Safety**: Preserves Room `DB v10` (`schemaVersion = 8` backup format) and never overwrites existing users' accounts, cards, categories, or cycle settings.
- Added comprehensive unit tests in `ExpenselessDomainTest.kt` for neutral defaults, opt-in presets, dynamic account resolution, setup checklist `0/5 -> 5/5` progression, backup import fallback resolution, and CSV neutral card fallback.
