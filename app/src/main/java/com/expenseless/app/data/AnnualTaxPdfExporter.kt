package com.expenseless.app.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.expenseless.app.domain.AnnualTaxPackBuilder
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Generates an accountant-ready Annual Tax & Year-End PDF using native `PdfDocument`.
 */
object AnnualTaxPdfExporter {

    fun export(context: Context, summary: AnnualTaxPackBuilder.AnnualSummary): File {
        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val outFile = File(exportsDir, "Expenseless_Annual_Tax_Pack_${summary.year}.pdf")

        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 20f
            isFakeBoldText = true
        }
        val headingPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 14f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12f
        }

        var y = 60f
        canvas.drawText("Expenseless — Annual Tax & Year-End Pack (${summary.year})", 48f, y, titlePaint)
        y += 36f

        canvas.drawText("Financial Overview", 48f, y, headingPaint)
        y += 22f
        canvas.drawText(String.format(Locale.US, "Total Income: %.2f EUR", summary.totalIncome), 48f, y, bodyPaint); y += 18f
        canvas.drawText(String.format(Locale.US, "Total Spend: %.2f EUR (%d transactions)", summary.totalSpend, summary.transactionCount), 48f, y, bodyPaint); y += 18f
        canvas.drawText(String.format(Locale.US, "Net Savings: %.2f EUR (%.1f%%)", summary.netSavings, summary.savingsRatePercent), 48f, y, bodyPaint); y += 30f

        canvas.drawText("Business Expenses (NDF) & Mileage", 48f, y, headingPaint)
        y += 22f
        canvas.drawText(String.format(Locale.US, "NDF Expenses: %.2f EUR (%d items)", summary.ndfTotal, summary.ndfCount), 48f, y, bodyPaint); y += 18f
        canvas.drawText(String.format(Locale.US, "Mileage Allowance: %.1f km / %.2f EUR", summary.mileageKm, summary.mileageAmountEur), 48f, y, bodyPaint); y += 30f

        if (summary.topCategories.isNotEmpty()) {
            canvas.drawText("Top Spending Categories", 48f, y, headingPaint)
            y += 22f
            summary.topCategories.forEach { (name, total) ->
                canvas.drawText(String.format(Locale.US, "• %s: %.2f EUR", name, total), 56f, y, bodyPaint)
                y += 18f
            }
        }

        document.finishPage(page)
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        return outFile
    }
}
