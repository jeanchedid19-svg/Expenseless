package com.expenseless.app.data

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream

/**
 * Shared native A4 PDF layout helper (`595 x 842 pt`, print-safe high-contrast palette).
 * Used by both `AnnualTaxPdfExporter` and NDF PDF export workflows.
 */
class PdfDocumentEngine(
    private val title: String,
    private val subtitle: String = ""
) {
    companion object {
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN_X = 48f
        const val TOP_Y = 56f
        const val BOTTOM_LIMIT_Y = 786f
    }

    private val document = PdfDocument()
    private var pageNumber = 0
    private var currentPage: PdfDocument.Page? = null
    private var canvas: Canvas? = null
    private var cursorY = TOP_Y

    private val titlePaint = Paint().apply {
        color = Color.BLACK
        textSize = 18f
        isFakeBoldText = true
    }
    private val subtitlePaint = Paint().apply {
        color = Color.DKGRAY
        textSize = 11f
    }
    private val headingPaint = Paint().apply {
        color = Color.rgb(30, 41, 59)
        textSize = 13f
        isFakeBoldText = true
    }
    private val bodyPaint = Paint().apply {
        color = Color.BLACK
        textSize = 11f
    }
    private val linePaint = Paint().apply {
        color = Color.LTGRAY
        strokeWidth = 1f
    }

    init {
        startNewPage()
    }

    private fun startNewPage() {
        currentPage?.let {
            drawFooter(it.canvas)
            document.finishPage(it)
        }
        pageNumber++
        val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        val page = document.startPage(info)
        currentPage = page
        canvas = page.canvas
        cursorY = TOP_Y

        if (pageNumber == 1) {
            page.canvas.drawText(title, MARGIN_X, cursorY, titlePaint)
            cursorY += 18f
            if (subtitle.isNotBlank()) {
                page.canvas.drawText(subtitle, MARGIN_X, cursorY, subtitlePaint)
                cursorY += 16f
            }
            page.canvas.drawLine(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY, linePaint)
            cursorY += 22f
        }
    }

    private fun drawFooter(c: Canvas) {
        c.drawLine(MARGIN_X, BOTTOM_LIMIT_Y + 14f, PAGE_WIDTH - MARGIN_X, BOTTOM_LIMIT_Y + 14f, linePaint)
        c.drawText("Expenseless · Page $pageNumber", MARGIN_X, BOTTOM_LIMIT_Y + 30f, subtitlePaint)
    }

    private fun ensureSpace(heightNeeded: Float) {
        if (cursorY + heightNeeded > BOTTOM_LIMIT_Y) {
            startNewPage()
        }
    }

    fun addHeading(text: String) {
        ensureSpace(28f)
        cursorY += 8f
        canvas?.drawText(text, MARGIN_X, cursorY, headingPaint)
        cursorY += 18f
    }

    fun addLine(text: String, indent: Float = 0f) {
        ensureSpace(18f)
        canvas?.drawText(text, MARGIN_X + indent, cursorY, bodyPaint)
        cursorY += 16f
    }

    fun addSpacer(height: Float = 10f) {
        cursorY += height
    }

    fun writeToFile(outFile: File): File {
        currentPage?.let {
            drawFooter(it.canvas)
            document.finishPage(it)
            currentPage = null
        }
        outFile.parentFile?.mkdirs()
        FileOutputStream(outFile).use { document.writeTo(it) }
        document.close()
        return outFile
    }
}
