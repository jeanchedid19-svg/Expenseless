# Privacy Policy for Expenseless

**Effective Date:** December 23, 2026  
**Version:** 5.0.0

Expenseless ("we", "our", or "the app") is a **local-first, privacy-first personal expense tracker** built for Android. Your financial records belong exclusively to you and stay on your device by default.

---

## 1. Local-First Operation & Zero Passive Tracking

- **100% Local Ledger by Default:** Zero user accounts, zero analytics SDKs, zero ad trackers, zero telemetry, and zero third-party cloud sync.
- **All Core Math Runs Offline:** Payday billing cycles, split-payment (BNPL) schedules, subscriptions, loans, NDF reimbursement ledgers, trip clusters, multi-account cash-flow forecasting, deferred card statement timing, cash-flow investable surplus calculations, and Daily Spending Summary notifications are computed strictly on your device.
- **Zero Bank Credentials or Scraping:** Expenseless never asks for bank logins, Open Banking tokens, or remote account scraping. Account balances and transfers remain manual/local on your phone.

## 2. Local Data Storage

All financial records you create or import (transactions, payment cards, settlement timing rules, categories, accounts & vaults, internal transfers, billing cycle settings, split-payment plans, subscriptions, loans, recurring income sources, expected/received income entries, cached watchlist stocks, and preferences such as currency, theme, daily summary schedule, investment risk/buffer preferences, and your optional Gemini / Finnhub API keys) are stored locally inside your app's sandboxed Android storage:

- Private Android **Room / SQLite database** (`expenseless.db`).
- Private Android **SharedPreferences** (`expenseless_preferences`).

## 3. Optional Online Features (`INTERNET` Permission)

Expenseless uses `android.permission.INTERNET` strictly for user-initiated features:

- **Optional Ask Gemini AI Advisors (BYOK):** Zero requests occur unless you enter your own Google AI Studio API key (`pref_gemini_api_key`) and tap Send in the Budget Coach or Investment Co-Pilot. Your prompt, chat turns, and a compact anonymized context summary (cycle totals, obligations, cash-flow surplus, or tracked ticker quotes) are sent via HTTPS to Google's Gemini API (`https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent`, falling back automatically to `gemini-3.6-flash` or `gemini-3.5-flash-lite` on temporary HTTP 503 high demand). In **Investment Co-Pilot**, optional Google Search Grounding (`googleSearch`) fetches live market context for your question.
- **Real-Time Watchlist Quotes (Investments Tab):** When viewing, searching, or refreshing stocks/ETFs on the Investments tab, Expenseless queries public market endpoints on Yahoo Finance (`query1.finance.yahoo.com` / `query2.finance.yahoo.com`) or, if configured by you, Finnhub (`finnhub.io`) using only ticker symbols and cached quotes locally for offline viewing.
- **Optional Google Drive Financial Snapshot Sync (`Expenseless_Finance_Brief.md`):** Off by default. Only if you explicitly link a Drive file via Android Storage Access Framework or sign in via Google OAuth (`https://www.googleapis.com/auth/drive.file` single-file scope) does Expenseless write your structured Markdown brief `Expenseless_Finance_Brief.md` to your own Google Drive so you can connect it to a Custom Gem in the Gemini app. Your Drive tokens, URI grant, and file ID stay strictly on your device and can be disconnected anytime in **Settings**.
- **Optional Zero-Knowledge E2EE Partner Sync (`expenseless_space_*.enc`):** Off by default. When you pair a shared Split Ledger group with a partner in person via QR (`expenseless-e2ee://v1/...`), a random 256-bit AES-GCM space key is generated locally and wrapped at rest in Android Keystore. If you link a shared Google Drive file ID, only opaque AES-256-GCM ciphertext is uploaded/downloaded — Google Drive never sees plaintext amounts, merchants, or participant names. Plaintext space keys are never included in JSON backups.

> *Educational Notice: Content shown in the Investments tab and Investment Co-Pilot is for educational and informational research only — not regulated financial or investment advice.*

## 4. Other Permissions We Request & Why

- **Post Notifications (`POST_NOTIFICATIONS` — Optional):** Used for the persistent Quick Add shade shortcut, detected payment prompts from your selected notification source apps (default: Google Wallet), and your configured Daily Spending Summary notification.
- **Boot Completed (`RECEIVE_BOOT_COMPLETED`):** Used solely to reschedule your local Daily Spending Summary alarm automatically after your phone restarts.
- **Notification Listener Access (`BIND_NOTIFICATION_LISTENER_SERVICE` — Optional):** Off by default unless you manually grant Notification Access in Android Settings. When enabled, Expenseless **strictly filters to user-selected apps (defaulting to Google Wallet `com.google.android.apps.walletnfcrel` only)** and parses their payment alerts **in memory on-device** to suggest 1-tap logging. All notifications from every non-selected app are dropped immediately before reading their content. Raw notifications are never uploaded or logged.

## 5. App Privacy Lock

If you enable **App Lock on Launch** in Settings, Expenseless delegates authentication to Android's native `KeyguardManager` (device PIN, pattern, or biometrics). Expenseless never reads or stores your PIN or biometric credentials.

## 6. Backups, CSV/JSON Export & Deletion

- **User-Initiated Exports Only:** Export `.csv` reports or full `.json` snapshots (including income sources and tracked watchlist symbols) directly via Android Storage Access Framework (`CreateDocument` / `OpenDocument`). Note: `.json` backups contain your ledger data, never your Gemini or Finnhub API keys.
- **Full Deletion:** Clear transactions from **Settings → Clear all**, delete income sources/watchlist items in **Investments**, clear API keys from **Settings**, or uninstall Expenseless to remove all local data permanently.
