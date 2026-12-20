# Release Notes — Expenseless v4.4.0

**Release Date:** December 20, 2026  
**Version Code:** `46` · **Room Schema:** `AppDatabase v17` (unchanged) · **Backup Schema:** `v15` (unchanged)

## Highlights — Home Screen Widgets Suite & Automation

### New Features
- **Quick-Log Launcher Widget (`QuickLogWidgetProvider.kt`)**: 4×1 home screen widget with one-tap **`+5€`**, **`+15€`**, **`+30€`**, and **`Scan`** actions via deep links.
- **Widget Coordinator (`WidgetCoordinator.kt`)**: Centralized refresh helper updating all Expenseless home screen widget providers together.
- **Automation Deep Link Router (`IntentRouter.kt`)**: Pure-JVM URI parser for `com.expenseless.app://` / `expenseless://` triggers compatible with Tasker and Samsung Modes & Routines (`quick-log`, `scan-receipt`, `voice-entry`, `bill-calendar`, `savings-goals`, `merchant-rules`, `travel-fx`).

### Live UI Entry Points
- **Hubs (`HubsToolsScreen.kt`)**: Added **Widgets & Automation** card under `SHARED & WORK TOOLS` displaying supported deep links and a one-tap **Pin Quick-Log** action.

### Verification
- Pure-JVM unit tests added: `IntentRouterTest.kt`.
