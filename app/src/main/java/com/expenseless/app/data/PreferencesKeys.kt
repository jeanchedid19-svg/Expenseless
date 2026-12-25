package com.expenseless.app.data

/**
 * Centralized SharedPreferences keys across core, v3.x, v4.x, and v5.0 modules.
 */
object PreferencesKeys {
    const val PREFS_NAME = "expenseless_preferences"

    // Appearance & Locale
    const val APP_THEME_STYLE = "pref_app_theme_style"
    const val CURRENCY_SYMBOL = "pref_currency_symbol"

    // Privacy & Lock
    const val PRIVACY_BLUR_ENABLED = "privacy_blur_enabled"
    const val WIDGET_PRIVACY_BLUR_ENABLED = "pref_privacy_blur_enabled"
    const val HIDE_AMOUNTS_ON_LOCKSCREEN = "pref_hide_amounts_on_lockscreen"
    const val APP_LOCK_ENABLED = "pref_app_lock_enabled"
    const val SECURE_RECENTS_SCREEN = "pref_secure_recents_screen"

    // Notifications & Daily Summary
    const val ONGOING_QUICK_ADD = "pref_ongoing_quick_add"
    const val AUTO_DETECT_BANK_NOTIFICATIONS = "pref_auto_detect_bank_notifications"
    const val NOTIFICATION_ALLOWED_PACKAGES_CSV = "pref_notification_allowed_packages_csv"
    const val DAILY_SUMMARY_ENABLED = "pref_daily_summary_enabled"
    const val DAILY_SUMMARY_HOUR = "pref_daily_summary_hour"
    const val DAILY_SUMMARY_MINUTE = "pref_daily_summary_minute"
    const val DAILY_SUMMARY_EXCLUDE_FIXED = "pref_daily_summary_exclude_fixed"

    // Smart Capture (v3.0.0) & AI (v4.5–v4.6)
    const val MICRO_LOG_AMOUNT_1 = "pref_micro_log_amount_1"
    const val MICRO_LOG_AMOUNT_2 = "pref_micro_log_amount_2"
    const val MICRO_LOG_AMOUNT_3 = "pref_micro_log_amount_3"
    const val QUICK_LOG_CARD_ID = "pref_quick_log_card_id"
    const val DAILY_VOUCHER_CAP_EUR = "pref_daily_voucher_cap_eur"
    const val GEMINI_API_KEY = "gemini_api_key"
    const val GEMINI_VOICE_ENABLED = "pref_gemini_voice_enabled"
    const val RECEIPT_GEMINI_VISION_ENABLED = "pref_receipt_gemini_vision_enabled"

    // Layout & Widgets (v4.6.1)
    const val DASHBOARD_LAYOUT_JSON = "pref_dashboard_layout_v1"
    const val WIDGET_SPARKLINE_METRIC = "pref_widget_sparkline_metric" // "NET_WORTH" or "CYCLE_SPEND"
    const val WIDGET_MASK_AMOUNTS = "pref_widget_mask_amounts"

    // Calendar & Planning
    const val LOW_BALANCE_WARNING_EUR = "pref_low_balance_warning_eur"

    // Backup & E2EE Sync (v5.0.0)
    const val BACKUP_INCLUDE_RECEIPTS_ZIP = "pref_backup_include_receipts_zip"
    const val E2EE_AUTO_SYNC_DEFAULT = "pref_e2ee_auto_sync_default"

    // Wealth Depth & Quinzaine Nudges (v5.3.0)
    const val QUINZAINE_NUDGES_ENABLED = "pref_quinzaine_nudges_enabled"
    const val LAST_QUINZAINE_NUDGE_EPOCH_DAY = "pref_last_quinzaine_nudge_epoch_day"
    const val INCLUDE_HOME_EQUITY_IN_NET_WORTH = "pref_include_home_equity_in_net_worth"

    // Shared Household E2EE, Wi-Fi Companion & Anomaly Alerts (v5.4.0)
    const val DISMISSED_ANOMALY_IDS_CSV = "pref_dismissed_anomaly_ids_csv"
    const val WIFI_COMPANION_MASK_AMOUNTS = "pref_wifi_companion_mask_amounts"

    // Defaults
    const val DEFAULT_MICRO_1 = 5.0
    const val DEFAULT_MICRO_2 = 15.0
    const val DEFAULT_MICRO_3 = 30.0
    const val DEFAULT_DAILY_VOUCHER_CAP = 25.0
    const val DEFAULT_LOW_BALANCE_WARNING_EUR = 200.0
}
