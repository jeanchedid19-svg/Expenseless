package com.expenseless.app.domain

import java.time.LocalDate

/**
 * Pure Kotlin mapper validating structured expense items returned by Gemini Native Audio.
 * Strictly guards against hallucinated card/category IDs, invalid dates, and invalid amounts.
 * Zero `android.*` imports.
 */
object GeminiVoiceExpenseMapper {

    data class RawSplitLeg(
        val amount: Double,
        val cardId: String? = null
    )

    data class ValidatedSplitLeg(
        val amount: Double,
        val cardId: String?
    )

    data class RawVoiceExpense(
        val place: String,
        val amount: Double,
        val cardId: String? = null,
        val categoryId: String? = null,
        val tripTag: String? = null,
        val isNdf: Boolean = false,
        val comments: String = "",
        val dateIso: String? = null,
        val splitLegs: List<RawSplitLeg> = emptyList()
    )

    data class ValidatedVoiceExpense(
        val place: String,
        val amount: Double,
        val cardId: String?,
        val categoryId: String?,
        val tripTag: String?,
        val isNdf: Boolean,
        val comments: String,
        val dateIso: String? = null,
        val splitLegs: List<ValidatedSplitLeg> = emptyList()
    )

    fun validate(
        items: List<RawVoiceExpense>,
        validCardIds: Set<String>,
        validCategoryIds: Set<String>
    ): List<ValidatedVoiceExpense> {
        return items.mapNotNull { raw ->
            if (raw.place.isBlank() || !raw.amount.isFinite() || raw.amount == 0.0 || raw.amount > 1_000_000.0) {
                return@mapNotNull null
            }
            val safeDateIso = raw.dateIso?.trim()?.takeIf { candidate ->
                try {
                    LocalDate.parse(candidate)
                    true
                } catch (_: Exception) {
                    false
                }
            }
            val safeSplits = raw.splitLegs.mapNotNull { leg ->
                if (!leg.amount.isFinite() || leg.amount <= 0.0 || leg.amount > 1_000_000.0) {
                    null
                } else {
                    ValidatedSplitLeg(
                        amount = leg.amount,
                        cardId = leg.cardId?.takeIf { it in validCardIds }
                    )
                }
            }
            ValidatedVoiceExpense(
                place = raw.place.trim(),
                amount = raw.amount,
                cardId = raw.cardId?.takeIf { it in validCardIds },
                categoryId = raw.categoryId?.takeIf { it in validCategoryIds },
                tripTag = raw.tripTag?.trim()?.takeIf { it.isNotBlank() },
                isNdf = raw.isNdf,
                comments = raw.comments.trim(),
                dateIso = safeDateIso,
                splitLegs = safeSplits
            )
        }
    }
}
