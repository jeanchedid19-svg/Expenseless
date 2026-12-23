package com.expenseless.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.util.UUID

/**
 * Tracks received and expected dividend / passive income payouts per holding or account.
 * Introduced in v5.3.0 (Room schema v21).
 */
@Entity(
    tableName = "dividend_entries",
    indices = [
        Index(value = ["payDateEpochDay"], name = "index_dividend_entries_payDate"),
        Index(value = ["symbol"], name = "index_dividend_entries_symbol"),
        Index(value = ["accountId"], name = "index_dividend_entries_accountId")
    ]
)
data class DividendEntryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val symbol: String,
    val accountId: String? = null,
    val wrapperType: String = "CTO", // 'PEA', 'CTO', 'ASSURANCE_VIE', 'SCPI', 'OTHER'
    val exDateEpochDay: Long? = null,
    val payDateEpochDay: Long,
    val grossAmount: Double,
    val withholdingTaxAmount: Double = 0.0,
    val netAmount: Double,
    val currency: String = "EUR",
    val fxRateToBase: Double = 1.0,
    val status: String = "RECEIVED", // 'EXPECTED', 'RECEIVED'
    val reinvested: Boolean = false,
    val notes: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    val payLocalDate: LocalDate
        get() = LocalDate.ofEpochDay(payDateEpochDay)

    val exLocalDate: LocalDate?
        get() = exDateEpochDay?.let { LocalDate.ofEpochDay(it) }
}
