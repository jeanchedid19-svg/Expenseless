package com.expenseless.app.data

/**
 * Centralized SharedPreferences keys across core and v3.x modules.
 */
object PreferencesKeys {
    const val PREFS_NAME = "expenseless_preferences"

    // Privacy & Lock
    const val PRIVACY_BLUR_ENABLED = "privacy_blur_enabled"
    const val HIDE_AMOUNTS_ON_LOCKSCREEN = "pref_hide_amounts_on_lockscreen"
    const val APP_LOCK_ENABLED = "pref_app_lock_enabled"

    // Smart Capture (v3.0.0)
    const val MICRO_LOG_AMOUNT_1 = "pref_micro_log_amount_1"
    const val MICRO_LOG_AMOUNT_2 = "pref_micro_log_amount_2"
    const val MICRO_LOG_AMOUNT_3 = "pref_micro_log_amount_3"
    const val QUICK_LOG_CARD_ID = "pref_quick_log_card_id"
    const val DAILY_VOUCHER_CAP_EUR = "pref_daily_voucher_cap_eur"
    const val GEMINI_API_KEY = "gemini_api_key"
    const val RECEIPT_GEMINI_VISION_ENABLED = "pref_receipt_gemini_vision_enabled"

    // Defaults
    const val DEFAULT_MICRO_1 = 5.0
    const val DEFAULT_MICRO_2 = 15.0
    const val DEFAULT_MICRO_3 = 30.0
    const val DEFAULT_DAILY_VOUCHER_CAP = 25.0
}
