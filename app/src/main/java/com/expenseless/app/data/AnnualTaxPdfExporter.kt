package com.expenseless.app.data

import android.content.Context
import com.expenseless.app.domain.AnnualTaxPackBuilder
import java.io.File
import java.util.Locale

/**
 * Generates an accountant-ready Annual Tax & Year-End PDF using the shared `PdfDocumentEngine`.
 */
object AnnualTaxPdfExporter {

    fun export(context: Context, summary: AnnualTaxPackBuilder.AnnualSummary): File {
        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val outFile = File(exportsDir, "Expenseless_Annual_Tax_Pack_${summary.year}.pdf")

        val engine = PdfDocumentEngine(
            title = "Expenseless — Annual Tax & Year-End Pack (${summary.year})",
            subtitle = "Local-first accountant summary · ${summary.transactionCount} transactions"
        )

        engine.addHeading("Financial Overview")
        engine.addLine(String.format(Locale.US, "Total Income: %.2f EUR", summary.totalIncome))
        engine.addLine(String.format(Locale.US, "Total Spend: %.2f EUR", summary.totalSpend))
        engine.addLine(String.format(Locale.US, "Net Savings: %.2f EUR (%.1f%%)", summary.netSavings, summary.savingsRatePercent))
        engine.addSpacer()

        engine.addHeading("Business Expenses (NDF) & Mileage")
        engine.addLine(String.format(Locale.US, "NDF Expenses: %.2f EUR (%d items)", summary.ndfTotal, summary.ndfCount))
        engine.addLine(String.format(Locale.US, "Mileage Allowance: %.1f km / %.2f EUR", summary.mileageKm, summary.mileageAmountEur))
        engine.addSpacer()

        if (summary.topCategories.isNotEmpty()) {
            engine.addHeading("Top Spending Categories")
            summary.topCategories.forEach { (name, total) ->
                engine.addLine(String.format(Locale.US, "• %s: %.2f EUR", name, total), indent = 8f)
            }
        }

        return engine.writeToFile(outFile)
    }
}
