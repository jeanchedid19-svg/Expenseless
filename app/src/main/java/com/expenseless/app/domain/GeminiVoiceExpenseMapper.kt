package com.expenseless.app.domain

/**
 * Pure Kotlin mapper validating structured expense items returned by Gemini Native Audio.
 * Strictly guards against hallucinated card/category IDs and invalid amounts.
 * Zero `android.*` imports.
 */
object GeminiVoiceExpenseMapper {

    data class RawVoiceExpense(
        val place: String,
        val amount: Double,
        val cardId: String? = null,
        val categoryId: String? = null,
        val tripTag: String? = null,
        val isNdf: Boolean = false,
        val comments: String = ""
    )

    data class ValidatedVoiceExpense(
        val place: String,
        val amount: Double,
        val cardId: String?,
        val categoryId: String?,
        val tripTag: String?,
        val isNdf: Boolean,
        val comments: String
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
            ValidatedVoiceExpense(
                place = raw.place.trim(),
                amount = raw.amount,
                cardId = raw.cardId?.takeIf { it in validCardIds },
                categoryId = raw.categoryId?.takeIf { it in validCategoryIds },
                tripTag = raw.tripTag?.trim()?.takeIf { it.isNotBlank() },
                isNdf = raw.isNdf,
                comments = raw.comments.trim()
            )
        }
    }
}
