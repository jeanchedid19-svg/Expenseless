package com.expenseless.app.domain

import com.expenseless.app.data.MerchantRuleEntity
import com.expenseless.app.data.TransactionEntity
import java.util.Locale
import java.util.regex.PatternSyntaxException

/**
 * Pure Kotlin domain engine for evaluating user-defined merchant auto-tagging rules.
 * Zero `android.*` imports so it stays 100% JVM-testable.
 */
object MerchantRuleEngine {

    data class RuleMatchResult(
        val rule: MerchantRuleEntity,
        val targetCategoryId: String?,
        val targetCardId: String?,
        val targetTripTag: String?,
        val setIsNdf: Boolean?
    )

    data class BulkPreview(
        val matchedCount: Int,
        val matchedTransactionIds: List<String>
    )

    /**
     * Validates a rule pattern safely. Returns null if valid, or a user-facing error message.
     */
    fun validatePattern(pattern: String, matchMode: String): String? {
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) return "Pattern cannot be empty"
        if (trimmed.length > 200) return "Pattern is too long (max 200 chars)"
        if (matchMode.equals("REGEX", ignoreCase = true)) {
            return try {
                Regex(trimmed, RegexOption.IGNORE_CASE)
                null
            } catch (e: PatternSyntaxException) {
                "Invalid regex: ${e.description ?: "syntax error"}"
            }
        }
        return null
    }

    /**
     * Evaluates whether a single [rule] matches the given [merchant] and [comments].
     */
    fun matches(
        rule: MerchantRuleEntity,
        merchant: String,
        comments: String = ""
    ): Boolean {
        val pattern = rule.pattern.trim()
        if (pattern.isEmpty()) return false

        val haystack = when (rule.matchField.uppercase(Locale.ROOT)) {
            "COMMENTS" -> comments
            "ANY" -> "$merchant $comments"
            else -> merchant
        }.trim()

        if (haystack.isEmpty()) return false

        return when (rule.matchMode.uppercase(Locale.ROOT)) {
            "EXACT" -> haystack.equals(pattern, ignoreCase = true)
            "REGEX" -> try {
                Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(haystack)
            } catch (_: Exception) {
                false
            }
            else -> haystack.contains(pattern, ignoreCase = true)
        }
    }

    /**
     * Evaluates enabled [rules] sorted by `(priority ASC, createdAtEpochMs ASC)` and returns the
     * first matching rule result, or null if none match.
     */
    fun findFirstMatch(
        rules: List<MerchantRuleEntity>,
        merchant: String,
        comments: String = ""
    ): RuleMatchResult? {
        val sorted = rules
            .asSequence()
            .filter { it.isEnabled }
            .sortedWith(compareBy<MerchantRuleEntity> { it.priority }.thenBy { it.createdAtEpochMs })

        for (rule in sorted) {
            if (matches(rule, merchant, comments)) {
                return RuleMatchResult(
                    rule = rule,
                    targetCategoryId = rule.targetCategoryId?.takeIf { it.isNotBlank() },
                    targetCardId = rule.targetCardId?.takeIf { it.isNotBlank() },
                    targetTripTag = rule.targetTripTag?.trim()?.takeIf { it.isNotBlank() },
                    setIsNdf = rule.setIsNdf
                )
            }
        }
        return null
    }

    /**
     * Previews how many historical [transactions] would be matched and updated by [rule].
     */
    fun previewRuleApplication(
        rule: MerchantRuleEntity,
        transactions: List<TransactionEntity>
    ): BulkPreview {
        val matchedIds = transactions
            .filter { matches(rule, it.place, it.comments) }
            .map { it.id }
        return BulkPreview(
            matchedCount = matchedIds.size,
            matchedTransactionIds = matchedIds
        )
    }

    /**
     * Applies [rule] to [tx], returning an updated copy with only non-null rule targets overridden.
     */
    fun applyRule(rule: MerchantRuleEntity, tx: TransactionEntity): TransactionEntity {
        val newCategoryId = rule.targetCategoryId?.takeIf { it.isNotBlank() } ?: tx.categoryId
        val newCardId = rule.targetCardId?.takeIf { it.isNotBlank() } ?: tx.cardId
        val newTripTag = rule.targetTripTag?.trim()?.takeIf { it.isNotBlank() } ?: tx.tripTag
        val newIsNdf = rule.setIsNdf ?: tx.isNdf
        val newNdfStatus = when {
            rule.setIsNdf == true && tx.ndfStatus == "NONE" -> "OPEN"
            rule.setIsNdf == false && tx.ndfStatus != "NONE" -> "NONE"
            else -> tx.ndfStatus
        }
        return tx.copy(
            categoryId = newCategoryId,
            cardId = newCardId,
            tripTag = newTripTag,
            isNdf = newIsNdf,
            ndfStatus = newNdfStatus
        )
    }
}
