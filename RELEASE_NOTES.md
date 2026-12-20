# Release Notes — Expenseless v4.5.3

**Release Date:** December 20, 2026  
**Version Code:** `50` · **Room Schema:** `AppDatabase v17` (unchanged) · **Backup Schema:** `v15` (unchanged)

## Bug Fix
- **Fixed Gemini Voice falling back to Google Speech Services**: Read `PREF_GEMINI_API_KEY` from the app's actual `"expenseless_preferences"` SharedPreferences file in `AddTransactionSheet.kt` (was `"expenseless_prefs"`).
