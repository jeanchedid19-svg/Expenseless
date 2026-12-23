# Expenseless v4.7.0 — Google Wallet-Only Notification Engine

**Release Date:** 2026-12-23 · **Version Code:** `54` · **Room Schema:** `v17` (unchanged) · **Backup Schema:** `v16` (unchanged)

## New Features
- **Strict Google Wallet-Only Notification Gate**: `ExpenseNotificationListenerService` now checks `BankNotificationParser.isGoogleWalletPackage(pkgName)` (`com.google.android.apps.walletnfcrel`) **before** accessing `notification.extras` or querying Room. All notifications from every other app (banking apps, SMS, email, messaging) are dropped immediately with zero content inspection.

## Improvements
- **Google Wallet FR/EN Parsing & Merchant Rules Priority**: Replaced legacy multi-bank package/keyword matching with tailored Google Wallet title/merchant extraction (stripping prefixes like `"Google Wallet"`, `"Google Pay"`, `"Payment to "`, `"Paiement chez "`), card matching against user-configured cards, and `MerchantRuleEngine` evaluation before static category fallback.
- **Non-Payment Wallet Filtering**: Automatically ignores OTP/3DS, declined/refused alerts, boarding passes, transit passes, loyalty cards, and `"pass added"` notifications.
- **Clearer Privacy & Settings Copy**: Renamed the Android notification listener service label to `"Expenseless Google Wallet Listener"`, updated Settings Group 2 toggle to **Auto-Detect Google Wallet Payments**, and updated `PRIVACY_POLICY.md`.

## Tests
- Updated `BankNotificationParserTest` to verify strict `com.google.android.apps.walletnfcrel` allowlisting, rejection of non-Wallet packages, FR/EN Google Wallet tap & refund parsing, and filtering of declined/OTP/loyalty pass alerts.
- Verified `./gradlew testDebugUnitTest assembleDebug --no-daemon` (**all unit tests passing**, `Expenseless-v4.7.0.apk` packaged).
