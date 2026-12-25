# Expenseless v5.4.1 — Selectable Notification Source Apps

**Release Date:** 2026-12-25 · **Version Code:** `61` · **Room Schema:** `v22` · **Backup Schema:** `v21`

## New Features
- **Notification Source Apps Picker (`NotificationAppsPickerSheet`)**: Choose exactly which installed apps Expenseless reads payment notifications from via **Settings → Automation & Notifications → Notification Source Apps → Choose Apps ›**. Includes live search, **All | Selected | Finance** filter chips, lazy-loaded app icons, **Default / Finance / Not installed** badges, a **0-selected warning banner**, a collapsible validated **manual package-name** input (for work-profile or headless apps), and 1-tap **Reset to Google Wallet**, styled for both Warm and Nothing themes.
- **Generalized Payment Notification Parsing (`BankNotificationParser`)**: Works across user-selected banking and payment apps while preserving **Google Wallet** (`com.google.android.apps.walletnfcrel`) as the default allowlist on upgrade. Adds known finance app metadata for display badges and card hints (never auto-enabled), strips common bank title prefixes, falls back to `"Payment"` for non-Wallet merchants, and keeps OTP/3DS, declined, and loyalty-pass filters active for all apps.

## Improvements
- **Privacy-Minimal Strict Allowlist Gate (`ExpenseNotificationListenerService`, `InstalledAppsHelper`)**: Reads the live `pref_notification_allowed_packages_csv` allowlist (`null` defaults to Google Wallet only; explicit empty string `""` selects zero apps and never silently re-enables Wallet) and drops non-selected apps **before** accessing `notification.extras`. Declares a minimal `<queries>` block in `AndroidManifest.xml` (`com.google.android.apps.walletnfcrel` + `MAIN/LAUNCHER` intent) instead of `QUERY_ALL_PACKAGES`.
- **Cross-App Deduplication**: Preserves the existing 90-second amount + type deduplication key so simultaneous alerts from Google Wallet and your banking app merge cleanly into one suggestion.
- **Clearer Privacy & Permission Copy**: Renamed the Android listener label to **"Expenseless Payment Listener"**, renamed the **Settings** toggle to **Auto-Detect Payment Notifications** with dynamic source-app count badge, and updated `PRIVACY_POLICY.md` (line 38).
- **Zero Schema or Dependency Changes**: Room stays at `v22`, Backup stays at `v21`, and zero new Gradle dependencies were added.

## Tests
- Expanded `BankNotificationParserTest` to **8/8 passing tests** covering `null` vs. `""` CSV parsing, package normalization/formatting, default vs. custom allowlists, unchecked Wallet rejection, bank prefix stripping, `"Payment"`/Wallet fallbacks, card hints, OTP/3DS filtering for non-Wallet apps, and cross-app deduplication keys.
- Verified `./gradlew.bat testDebugUnitTest assembleDebug --no-daemon` (**50 suites, 188/188 unit tests passing**, 0 failures, 0 errors, 0 skipped; `Expenseless-v5.4.1.apk` verified at **88,188,020 bytes / 84.10 MB**, `sha256:a0b0acd3fdf3d81ee8c2e396b2f8aa8d7326a587706846030d87390fb4e34af1`).
