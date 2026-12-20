package com.expenseless.app.domain.statement

import com.expenseless.app.data.TransactionEntity

enum class StatementFormat { OFX, QIF, CSV, PDF }

enum class BankPreset(val label: String) {
    AUTO("Auto"),
    BOURSOBANK("BoursoBank"),
    SG("SG"),
    REVOLUT("Revolut"),
    AMEX("AMEX"),
    CUSTOM("Custom")
}

data class ParsedStatementRow(
    val dateEpochDay: Long,
    val amount: Double, // Positive = Expense, Negative = Credit/Refund (Expenseless convention)
    val merchant: String,
    val memo: String = "",
    val externalFitId: String? = null,
    val rawLine: String = ""
)

data class ParsedStatement(
    val format: StatementFormat,
    val rows: List<ParsedStatementRow>,
    val closingBalance: Double? = null,
    val startEpochDay: Long? = rows.minOfOrNull { it.dateEpochDay },
    val endEpochDay: Long? = rows.maxOfOrNull { it.dateEpochDay }
)

enum class MatchConfidence {
    NEW,
    PROBABLE_DUPLICATE,
    HIGH_CONFIDENCE_DUPLICATE
}

enum class MatchAction {
    IMPORT_NEW,
    MERGE_EXISTING,
    SKIP
}

data class StatementMatchCandidate(
    val row: ParsedStatementRow,
    val existingTransaction: TransactionEntity? = null,
    val confidence: MatchConfidence = MatchConfidence.NEW,
    val score: Double = 0.0,
    val suggestedAction: MatchAction = MatchAction.IMPORT_NEW
)
