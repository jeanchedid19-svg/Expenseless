package com.expenseless.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.expenseless.app.domain.statement.BankPdfLineParser
import com.expenseless.app.domain.statement.ParsedStatement
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume

/**
 * Renders bank statement PDF pages via native `PdfRenderer` (capped `<= 1800px` wide)
 * and extracts text via on-device ML Kit OCR, recycling every bitmap immediately.
 */
object BankPdfStatementParser {

    private const val MAX_RENDER_WIDTH_PX = 1800

    suspend fun parsePdfUri(context: Context, uri: Uri): ParsedStatement {
        val tempFile = File.createTempFile("stmt_", ".pdf", context.cacheDir)
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            }
            val fullText = StringBuilder()
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val pageCount = renderer.pageCount.coerceAtMost(25)
                        for (i in 0 until pageCount) {
                            renderer.openPage(i).use { page ->
                                val scale = (MAX_RENDER_WIDTH_PX.toFloat() / page.width.coerceAtLeast(1)).coerceAtMost(2.5f)
                                val width = (page.width * scale).toInt().coerceAtLeast(1)
                                val height = (page.height * scale).toInt().coerceAtLeast(1)
                                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                try {
                                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    val pageText = recognizeText(recognizer, bitmap)
                                    if (pageText.isNotBlank()) {
                                        fullText.append(pageText).append('\n')
                                    }
                                } finally {
                                    if (!bitmap.isRecycled) bitmap.recycle()
                                }
                            }
                        }
                    }
                }
            } finally {
                recognizer.close()
            }
            BankPdfLineParser.parseLines(fullText.toString())
        } finally {
            tempFile.delete()
        }
    }

    private suspend fun recognizeText(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        bitmap: Bitmap
    ): String = suspendCancellableCoroutine { cont ->
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result.text)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume("")
            }
    }
}
