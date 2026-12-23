package com.expenseless.app.domain

import com.expenseless.app.data.SavedSearchFilterEntity
import com.expenseless.app.data.TransactionEntity
import kotlin.math.abs

/**
 * Pure Kotlin domain filter engine for advanced Activity search & saved filter presets.
 * Zero `android.*` imports so it stays 100% JVM-testable.
 */
object ActivityFilterEngine {

    data class FilterCriteria(
        val queryText: String = "",
        val cardIds: Set<String> = emptySet(),
        val categoryIds: Set<String> = emptySet(),
        val tripTag: String? = null,
        val ndfFilter: String = "ALL", // 'ALL', 'NDF_ONLY', 'NON_NDF'
        val minAmount: Double? = null,
        val maxAmount: Double? = null,
        val startEpochDay: Long? = null,
        val endEpochDay: Long? = null,
        val onlyUnreconciled: Boolean = false
    ) {
        val isActive: Boolean
            get() = queryText.isNotBlank() ||
                cardIds.isNotEmpty() ||
                categoryIds.isNotEmpty() ||
                !tripTag.isNullOrBlank() ||
                ndfFilter != "ALL" ||
                minAmount != null ||
                maxAmount != null ||
                startEpochDay != null ||
                endEpochDay != null ||
                onlyUnreconciled

        val activeBadgeCount: Int
            get() = listOf(
                cardIds.isNotEmpty(),
                categoryIds.isNotEmpty(),
                !tripTag.isNullOrBlank(),
                ndfFilter != "ALL",
                minAmount != null || maxAmount != null,
                startEpochDay != null || endEpochDay != null,
                onlyUnreconciled
            ).count { it }
    }

    fun fromSavedPreset(preset: SavedSearchFilterEntity): FilterCriteria {
        return FilterCriteria(
            queryText = preset.queryText,
            cardIds = preset.cardIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            categoryIds = preset.categoryIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            tripTag = preset.tripTag?.takeIf { it.isNotBlank() },
            ndfFilter = preset.ndfFilter.ifBlank { "ALL" },
            minAmount = preset.minAmount,
            maxAmount = preset.maxAmount,
            startEpochDay = preset.startEpochDay,
            endEpochDay = preset.endEpochDay
        )
    }

    fun toSavedPreset(
        id: String,
        name: String,
        criteria: FilterCriteria,
        sortOrder: Int = 0
    ): SavedSearchFilterEntity {
        return SavedSearchFilterEntity(
            id = id,
            name = name.trim(),
            queryText = criteria.queryText.trim(),
            cardIdsCsv = criteria.cardIds.sorted().joinToString(","),
            categoryIdsCsv = criteria.categoryIds.sorted().joinToString(","),
            tripTag = criteria.tripTag?.trim()?.takeIf { it.isNotBlank() },
            ndfFilter = criteria.ndfFilter,
            minAmount = criteria.minAmount,
            maxAmount = criteria.maxAmount,
            startEpochDay = criteria.startEpochDay,
            endEpochDay = criteria.endEpochDay,
            sortOrder = sortOrder
        )
    }

    fun matches(
        tx: TransactionEntity,
        criteria: FilterCriteria,
        cardName: String = "",
        categoryName: String = ""
    ): Boolean {
        if (criteria.cardIds.isNotEmpty() && tx.cardId !in criteria.cardIds) return false
        if (criteria.categoryIds.isNotEmpty() && tx.categoryId !in criteria.categoryIds) return false

        val tripFilter = criteria.tripTag?.trim()?.takeIf { it.isNotBlank() }
        if (tripFilter != null && !tx.tripTag.orEmpty().equals(tripFilter, ignoreCase = true)) {
            return false
        }

        if (criteria.onlyUnreconciled && tx.isReconciled) return false

        when (criteria.ndfFilter.uppercase()) {
            "NDF_ONLY" -> if (!tx.isNdf && tx.ndfStatus == "NONE") return false
            "NON_NDF" -> if (tx.isNdf || tx.ndfStatus != "NONE") return false
        }

        val absAmount = abs(tx.amount)
        criteria.minAmount?.let { if (absAmount < it - 0.0001) return false }
        criteria.maxAmount?.let { if (absAmount > it + 0.0001) return false }

        criteria.startEpochDay?.let { if (tx.dateEpochDay < it) return false }
        criteria.endEpochDay?.let { if (tx.dateEpochDay > it) return false }

        val query = criteria.queryText.trim()
        if (query.isNotEmpty()) {
            val matched = tx.place.contains(query, ignoreCase = true) ||
                tx.comments.contains(query, ignoreCase = true) ||
                cardName.contains(query, ignoreCase = true) ||
                categoryName.contains(query, ignoreCase = true) ||
                tx.tripTag.orEmpty().contains(query, ignoreCase = true)
            if (!matched) return false
        }

        return true
    }

    fun filter(
        transactions: List<TransactionEntity>,
        criteria: FilterCriteria,
        cardNamesById: Map<String, String> = emptyMap(),
        categoryNamesById: Map<String, String> = emptyMap()
    ): List<TransactionEntity> {
        if (!criteria.isActive) return transactions
        return transactions.filter { tx ->
            matches(
                tx = tx,
                criteria = criteria,
                cardName = cardNamesById[tx.cardId].orEmpty(),
                categoryName = categoryNamesById[tx.categoryId].orEmpty()
            )
        }
    }
}
