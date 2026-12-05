package com.expenseless.app.domain

import com.expenseless.app.data.CardEntity
import com.expenseless.app.data.CategoryEntity
import com.expenseless.app.data.TransactionEntity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class TripCategorySlice(
    val categoryId: String?,
    val categoryName: String,
    val iconName: String,
    val colorHex: String,
    val amount: Double,
    val shareFraction: Float,
    val transactionCount: Int
)

data class TripCardSlice(
    val cardId: String?,
    val cardName: String,
    val colorHex: String,
    val amount: Double,
    val transactionCount: Int
)

data class TripClusterSummary(
    val tag: String,
    val netTotal: Double,
    val grossExpenseTotal: Double,
    val refundTotal: Double,
    val ndfReimbursableTotal: Double,
    val personalExpenseTotal: Double,
    val transactionCount: Int,
    val firstDateEpochDay: Long,
    val lastDateEpochDay: Long,
    val durationDays: Int,
    val topCategories: List<TripCategorySlice>,
    val cardBreakdown: List<TripCardSlice>
)

data class TripHubSummary(
    val clusters: List<TripClusterSummary> = emptyList(),
    val availableTags: List<String> = emptyList(),
    val totalTripSpend: Double = 0.0,
    val activeTripCount: Int = 0
)

object TripClusterCalculator {

    private val hashTagRegex = Regex("(?:^|\\s)#([A-Za-z][A-Za-z0-9_-]{1,31})")

    private fun roundCents(value: Double): Double {
        return (value * 100.0).roundToLong() / 100.0
    }

    fun normalizeTripTag(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val stripped = raw.trim().trimStart('#').replace("#", " ").trim()
        if (stripped.isEmpty()) return null
        val token = stripped
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString("") { word ->
                val cleaned = word.replace(Regex("[^A-Za-z0-9_-]"), "")
                cleaned.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                }
            }
        return if (token.isEmpty()) null else "#$token"
    }

    fun inferTripTag(place: String, comments: String = ""): String? {
        val combined = "$comments $place"
        val matches = hashTagRegex.findAll(combined)
            .mapNotNull { normalizeTripTag(it.groupValues[1]) }
            .filterNot { it.equals("#Ndf", ignoreCase = true) }
            .toList()
        if (matches.isNotEmpty()) {
            return matches.first()
        }
        return null
    }

    fun matchesTripTag(tx: TransactionEntity, filterTag: String?): Boolean {
        val target = normalizeTripTag(filterTag) ?: return true
        val actual = normalizeTripTag(tx.tripTag) ?: return false
        return actual.equals(target, ignoreCase = true)
    }

    fun computeSummary(
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        cards: List<CardEntity>
    ): TripHubSummary {
        val categoryMap = categories.associateBy { it.id }
        val cardMap = cards.associateBy { it.id }

        val taggedPairs = transactions.mapNotNull { tx ->
            val tag = normalizeTripTag(tx.tripTag) ?: return@mapNotNull null
            tag to tx
        }

        if (taggedPairs.isEmpty()) {
            return TripHubSummary()
        }

        val grouped = taggedPairs.groupBy { (tag, _) -> tag.lowercase(Locale.ROOT) }

        val clusters = grouped.values.map { entries ->
            val txs = entries.map { it.second }
            val canonicalTag = entries
                .groupingBy { it.first }
                .eachCount()
                .entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, Int>> { it.value }
                        .thenBy { it.key }
                )
                .first()
                .key

            val netTotal = roundCents(txs.sumOf { it.amount })
            val grossExpenseTotal = roundCents(txs.filter { it.amount > 0.0 }.sumOf { it.amount })
            val refundTotal = roundCents(txs.filter { it.amount < 0.0 }.sumOf { abs(it.amount) })
            val ndfReimbursableTotal = roundCents(
                txs.filter { it.isNdf && it.amount > 0.0 }.sumOf { it.amount }
            )
            val personalExpenseTotal = roundCents((grossExpenseTotal - ndfReimbursableTotal).coerceAtLeast(0.0))

            val firstDay = txs.minOf { it.dateEpochDay }
            val lastDay = txs.maxOf { it.dateEpochDay }
            val durationDays = ((lastDay - firstDay).toInt() + 1).coerceAtLeast(1)

            val catGrouped = txs
                .filter { it.amount > 0.0 }
                .groupBy { it.categoryId }
            val positiveTotal = catGrouped.values.sumOf { list -> list.sumOf { it.amount } }
            val topCategories = catGrouped.entries.map { (catId, list) ->
                val cat = categoryMap[catId]
                val catAmount = roundCents(list.sumOf { it.amount })
                TripCategorySlice(
                    categoryId = catId,
                    categoryName = cat?.name ?: "Other",
                    iconName = cat?.iconName ?: "Category",
                    colorHex = cat?.colorHex ?: "#94A3B8",
                    amount = catAmount,
                    shareFraction = if (positiveTotal > 0.0) {
                        (catAmount / positiveTotal).toFloat().coerceIn(0f, 1f)
                    } else 0f,
                    transactionCount = list.size
                )
            }.sortedByDescending { it.amount }

            val cardBreakdown = txs
                .groupBy { it.cardId }
                .entries
                .map { (cardId, list) ->
                    val card = cardMap[cardId]
                    TripCardSlice(
                        cardId = cardId,
                        cardName = card?.name ?: "No Card",
                        colorHex = card?.colorHex ?: "#64748B",
                        amount = roundCents(list.sumOf { it.amount }),
                        transactionCount = list.size
                    )
                }
                .sortedByDescending { abs(it.amount) }

            TripClusterSummary(
                tag = canonicalTag,
                netTotal = netTotal,
                grossExpenseTotal = grossExpenseTotal,
                refundTotal = refundTotal,
                ndfReimbursableTotal = ndfReimbursableTotal,
                personalExpenseTotal = personalExpenseTotal,
                transactionCount = txs.size,
                firstDateEpochDay = firstDay,
                lastDateEpochDay = lastDay,
                durationDays = durationDays,
                topCategories = topCategories,
                cardBreakdown = cardBreakdown
            )
        }.sortedWith(
            compareByDescending<TripClusterSummary> { it.lastDateEpochDay }
                .thenByDescending { abs(it.netTotal) }
        )

        return TripHubSummary(
            clusters = clusters,
            availableTags = clusters.map { it.tag },
            totalTripSpend = roundCents(clusters.sumOf { it.netTotal }),
            activeTripCount = clusters.size
        )
    }
}
