package com.expenseless.app.domain

import com.expenseless.app.data.CategoryEntity
import java.util.Locale

/**
 * Pure Kotlin merchant -> category resolver shared by BankNotificationParser,
 * NaturalLanguageExpenseParser, and QuickLogReceiver.
 */
object MerchantCategoryMatcher {

    private val keywordRules: List<Pair<List<String>, List<String>>> = listOf(
        listOf("carrefour", "monoprix", "lidl", "auchan", "leclerc", "franprix", "intermarche", "picard", "casino", "biocoop", "courses", "grocery", "groceries", "supermarket") to
            listOf("groceries", "courses", "food"),
        listOf("uber eats", "deliveroo", "restaurant", "bistro", "brasserie", "mcdo", "mcdonald", "burger", "sushi", "pizza", "cafe", "starbucks", "bakery", "boulangerie", "paul", "pret", "lunch", "dinner", "meal") to
            listOf("dining", "restaurants", "restaurant", "food"),
        listOf("sncf", "ratp", "navigo", "uber", "bolt", "taxi", "lime", "velib", "shell", "totalenergies", "bp ", "esso", "parking", "peage", "vinci", "air france", "easyjet", "ryanair", "train", "metro", "bus", "fuel", "gas") to
            listOf("transport", "transportation", "travel", "commute"),
        listOf("pharmacie", "pharmacy", "doctolib", "medecin", "doctor", "dentist", "hopital", "hospital", "laboratoire", "health", "sante") to
            listOf("health", "healthcare", "medical"),
        listOf("amazon", "fnac", "darty", "zara", "uniqlo", "h&m", "decathlon", "ikea", "apple", "sephora", "leroy merlin", "shopping") to
            listOf("shopping", "retail"),
        listOf("netflix", "spotify", "disney", "canal", "orange", "sfr", "bouygues", "free mobile", "edf", "engie", "veolia", "internet", "electric", "electricity", "water", "subscription") to
            listOf("subscriptions", "utilities", "bills"),
        listOf("cinema", "ugc", "pathe", "mk2", "concert", "ticketmaster", "museum", "musee", "bar", "pub", "club", "steam", "playstation", "entertainment") to
            listOf("entertainment", "leisure", "fun")
    )

    fun resolveCategoryId(
        merchantOrText: String,
        categories: List<CategoryEntity>
    ): String? {
        if (categories.isEmpty() || merchantOrText.isBlank()) return null
        val lower = merchantOrText.lowercase(Locale.ROOT)

        // Direct category name match first
        categories.firstOrNull { cat ->
            val nameLower = cat.name.lowercase(Locale.ROOT)
            nameLower.length >= 3 && lower.contains(nameLower)
        }?.let { return it.id }

        // Keyword rules matched against available user categories
        for ((keywords, targetNames) in keywordRules) {
            if (keywords.any { lower.contains(it) }) {
                val matched = categories.firstOrNull { cat ->
                    val nameLower = cat.name.lowercase(Locale.ROOT)
                    targetNames.any { target -> nameLower.contains(target) }
                }
                if (matched != null) return matched.id
            }
        }
        return null
    }
}
