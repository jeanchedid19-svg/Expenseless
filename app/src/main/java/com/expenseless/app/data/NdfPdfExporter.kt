package com.expenseless.app.data

import android.content.Context
import com.expenseless.app.domain.NdfClaimPackageBuilder
import java.io.File
import java.time.LocalDate
import java.util.Locale

/**
 * Generates an accountant-ready A4 NDF Expense Claim PDF using `PdfDocumentEngine`
 * and `NdfClaimPackageBuilder` (HT / TVA / TTC, mileage, and itemized lines).
 */
object NdfPdfExporter {

    fun exportClaimPdf(
        context: Context,
        batchId: String,
        transactions: List<TransactionEntity>,
        mileageEntries: List<MileageEntryEntity>,
        currencySymbol: String = "€"
    ): File {
        val summary = NdfClaimPackageBuilder.buildSummary(
            batchId = batchId,
            transactions = transactions,
            mileageEntries = mileageEntries
        )
        val engine = PdfDocumentEngine(
            title = "NDF Expense Claim",
            subtitle = "Batch: ${summary.batchId} · Generated ${LocalDate.now()}"
        )

        engine.addHeading("Summary")
        engine.addLine("Total TTC: ${fmt(summary.totalTtcEur, currencySymbol)}")
        engine.addLine("Total VAT: ${fmt(summary.totalVatEur, currencySymbol)}")
        engine.addLine("Total HT: ${fmt(summary.totalHtEur, currencySymbol)}")
        engine.addLine("Mileage Indemnity: ${fmt(summary.totalMileageEur, currencySymbol)}")
        engine.addLine("Grand Total Reimbursable: ${fmt(summary.grandTotalReimbursableEur, currencySymbol)}")
        if (summary.missingVatCount > 0) {
            engine.addLine("Audit Note: ${summary.missingVatCount} expense(s) missing VAT breakdown.")
        }

        engine.addSpacer(8f)
        engine.addHeading("Itemized Expenses (${transactions.size})")
        transactions.sortedBy { it.dateEpochDay }.forEach { tx ->
            val vatNote = tx.vatAmount?.let { " (VAT ${fmt(it, currencySymbol)})" } ?: ""
            engine.addLine("${LocalDate.ofEpochDay(tx.dateEpochDay)} · ${tx.place} · ${fmt(tx.amount, currencySymbol)}$vatNote", indent = 8f)
        }

        if (mileageEntries.isNotEmpty()) {
            engine.addSpacer(8f)
            engine.addHeading("Mileage Allowance (${mileageEntries.size})")
            mileageEntries.sortedBy { it.dateEpochDay }.forEach { m ->
                engine.addLine(
                    "${LocalDate.ofEpochDay(m.dateEpochDay)} · ${m.origin} → ${m.destination} (${String.format(Locale.US, "%.1f", m.totalDistanceKm)} km) · ${fmt(m.calculatedAmountEur, currencySymbol)}",
                    indent = 8f
                )
            }
        }

        val safeBatch = batchId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val outFile = File(context.filesDir, "exports/Expenseless_NDF_${safeBatch}.pdf")
        return engine.writeToFile(outFile)
    }

    private fun fmt(value: Double, currencySymbol: String): String {
        return String.format(Locale.US, "%.2f %s", value, currencySymbol)
    }
}
