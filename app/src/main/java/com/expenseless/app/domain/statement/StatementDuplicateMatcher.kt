package com.expenseless.app.domain.statement

import com.expenseless.app.data.TransactionEntity
import kotlin.math.abs

/**
 * Pure Kotlin smart duplicate detector comparing imported statement lines
 * against existing Room transactions.
 */
object StatementDuplicateMatcher {

    fun matchRows(
        rows: List<ParsedStatementRow>,
        existingTransactions: List<TransactionEntity>,
        dateWindowDays: Int = 4
    ): List<StatementMatchCandidate> {
        return rows.map { row -> matchSingle(row, existingTransactions, dateWindowDays) }
    }

    private fun matchSingle(
        row: ParsedStatementRow,
        existing: List<TransactionEntity>,
        dateWindowDays: Int
    ): StatementMatchCandidate {
        if (!row.externalFitId.isNullOrBlank()) {
            val exactFit = existing.firstOrNull {
                !it.externalFitId.isNullOrBlank() &&
                    it.externalFitId.equals(row.externalFitId, ignoreCase = true)
            }
            if (exactFit != null) {
                return StatementMatchCandidate(
                    row = row,
                    existingTransaction = exactFit,
                    confidence = MatchConfidence.HIGH_CONFIDENCE_DUPLICATE,
                    score = 1.0,
                    suggestedAction = MatchAction.SKIP
                )
            }
        }

        val candidates = existing.mapNotNull { tx ->
            val dateDiff = abs(tx.dateEpochDay - row.dateEpochDay)
            val amountDiff = abs(tx.amount - row.amount)
            if (dateDiff > dateWindowDays || amountDiff > 0.01) {
                return@mapNotNull null
            }
            val tokenScore = merchantSimilarity(row.merchant, tx.place)
            val dateScore = 1.0 - (dateDiff.toDouble() / (dateWindowDays + 1).coerceAtLeast(1))
            val totalScore = (tokenScore * 0.6) + (dateScore * 0.4)
            if (tokenScore > 0.0 || dateDiff <= 1L) {
                tx to totalScore
            } else {
                null
            }
        }

        val best = candidates.maxByOrNull { it.second }
        return if (best != null) {
            StatementMatchCandidate(
                row = row,
                existingTransaction = best.first,
                confidence = MatchConfidence.PROBABLE_DUPLICATE,
                score = best.second,
                suggestedAction = MatchAction.MERGE_EXISTING
            )
        } else {
            StatementMatchCandidate(
                row = row,
                existingTransaction = null,
                confidence = MatchConfidence.NEW,
                score = 0.0,
                suggestedAction = MatchAction.IMPORT_NEW
            )
        }
    }

    private fun merchantSimilarity(a: String, b: String): Double {
        val normA = a.lowercase().replace(Regex("[^a-z0-9 ]"), " ")
        val normB = b.lowercase().replace(Regex("[^a-z0-9 ]"), " ")
        if (normA.isBlank() || normB.isBlank()) return 0.0
        if (normA.contains(normB) || normB.contains(normA)) return 1.0

        val tokensA = normA.split(Regex("\\s+")).filter { it.length >= 2 }.toSet()
        val tokensB = normB.split(Regex("\\s+")).filter { it.length >= 2 }.toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0

        val intersection = tokensA.intersect(tokensB).size.toDouble()
        val union = tokensA.union(tokensB).size.toDouble()
        return if (union == 0.0) 0.0 else intersection / union
    }
}
