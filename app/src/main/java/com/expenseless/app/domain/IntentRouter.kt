package com.expenseless.app.domain

/**
 * Pure Kotlin router for Expenseless deep links & automation triggers
 * (Tasker, Samsung Modes & Routines, Quick-Log widgets, shortcuts).
 * Zero `android.*` imports.
 */
object IntentRouter {

    sealed class Route {
        data class QuickLog(val amount: Double? = null) : Route()
        data object ScanReceipt : Route()
        data object VoiceEntry : Route()
        data object BillCalendar : Route()
        data object SavingsGoals : Route()
        data object MerchantRules : Route()
        data object TravelFx : Route()
        data object Unknown : Route()
    }

    val SUPPORTED_URIS: List<Pair<String, String>> = listOf(
        "Quick Log +15 €" to "com.expenseless.app://quick-log?amount=15",
        "Scan Receipt" to "com.expenseless.app://scan-receipt",
        "Voice Entry" to "com.expenseless.app://voice-entry",
        "Bill Calendar" to "com.expenseless.app://bill-calendar",
        "Savings Goals" to "com.expenseless.app://savings-goals",
        "Merchant Rules" to "com.expenseless.app://merchant-rules",
        "Travel FX Tool" to "com.expenseless.app://travel-fx"
    )

    fun parseUri(rawUri: String?): Route {
        if (rawUri.isNullOrBlank()) return Route.Unknown
        val normalized = rawUri.trim()
        val afterScheme = when {
            normalized.startsWith("com.expenseless.app://", ignoreCase = true) ->
                normalized.substring("com.expenseless.app://".length)
            normalized.startsWith("expenseless://", ignoreCase = true) ->
                normalized.substring("expenseless://".length)
            else -> return Route.Unknown
        }

        val parts = afterScheme.split("?", limit = 2)
        val path = parts[0].trim('/').lowercase()
        val query = parts.getOrNull(1).orEmpty()

        return when (path) {
            "quick-log", "quick_log", "add" -> {
                val amount = query
                    .split("&")
                    .firstOrNull { it.startsWith("amount=", ignoreCase = true) }
                    ?.substringAfter("=")
                    ?.replace(",", ".")
                    ?.toDoubleOrNull()
                Route.QuickLog(amount)
            }
            "scan-receipt", "scan_receipt", "receipt" -> Route.ScanReceipt
            "voice-entry", "voice_entry", "voice" -> Route.VoiceEntry
            "bill-calendar", "calendar" -> Route.BillCalendar
            "savings-goals", "goals" -> Route.SavingsGoals
            "merchant-rules", "rules" -> Route.MerchantRules
            "travel-fx", "fx" -> Route.TravelFx
            else -> Route.Unknown
        }
    }
}
