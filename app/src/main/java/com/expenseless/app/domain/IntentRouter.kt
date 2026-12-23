package com.expenseless.app.domain

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Pure Kotlin router for Expenseless deep links & automation triggers
 * (Tasker, Samsung Modes & Routines, Quick-Log widgets, NFC tags, shortcuts).
 * Zero `android.*` imports.
 */
object IntentRouter {

    sealed class Route {
        data class QuickLog(
            val amount: Double? = null,
            val place: String? = null,
            val trip: String? = null
        ) : Route()
        data object ScanReceipt : Route()
        data object VoiceEntry : Route()
        data object BillCalendar : Route()
        data object SavingsGoals : Route()
        data object MerchantRules : Route()
        data object TravelFx : Route()
        data object Unknown : Route()
    }

    val NFC_PRESETS: List<Pair<String, String>> = listOf(
        "Coffee +5 €" to "com.expenseless.app://quick-log?amount=5&place=Coffee",
        "Lunch +15 €" to "com.expenseless.app://quick-log?amount=15&place=Lunch",
        "Scan Receipt" to "com.expenseless.app://scan-receipt",
        "Voice Entry" to "com.expenseless.app://voice-entry",
        "Travel FX Mode" to "com.expenseless.app://travel-fx"
    )

    fun buildQuickLogUri(
        amount: Double? = null,
        place: String? = null,
        trip: String? = null
    ): String {
        val params = mutableListOf<String>()
        if (amount != null && amount > 0.0 && amount.isFinite()) {
            val formatted = if (amount % 1.0 == 0.0) amount.toInt().toString() else amount.toString()
            params.add("amount=${encodeParam(formatted)}")
        }
        place?.trim()?.takeIf { it.isNotEmpty() }?.let {
            params.add("place=${encodeParam(it)}")
        }
        trip?.trim()?.takeIf { it.isNotEmpty() }?.let {
            params.add("trip=${encodeParam(it)}")
        }
        return if (params.isEmpty()) {
            "com.expenseless.app://quick-log"
        } else {
            "com.expenseless.app://quick-log?${params.joinToString("&")}"
        }
    }

    private fun encodeParam(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private fun decodeParam(value: String): String =
        runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)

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
                val queryMap = query
                    .split("&")
                    .mapNotNull { pair ->
                        val eq = pair.indexOf('=')
                        if (eq <= 0) null
                        else pair.substring(0, eq).lowercase() to decodeParam(pair.substring(eq + 1))
                    }
                    .toMap()
                val amount = queryMap["amount"]?.replace(",", ".")?.toDoubleOrNull()
                val place = queryMap["place"]?.trim()?.takeIf { it.isNotEmpty() }
                val trip = queryMap["trip"]?.trim()?.takeIf { it.isNotEmpty() }
                Route.QuickLog(amount = amount, place = place, trip = trip)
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
