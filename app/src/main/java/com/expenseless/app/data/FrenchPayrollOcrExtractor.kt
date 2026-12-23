package com.expenseless.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.expenseless.app.domain.FrenchPayrollDocumentParser
import com.expenseless.app.domain.ParsedPayslip
import com.expenseless.app.domain.ParsedTaxNotice
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume

/**
 * On-device OCR extractor for French payslips (*fiches de paie*) and tax notices
 * (*avis d'imposition*). Accepts PDF or image URIs via SAF, recycles rendered bitmaps
 * immediately, and deletes all temporary files inside `finally` — raw documents are
 * never permanently stored.
 */
object FrenchPayrollOcrExtractor {

    private const val MAX_RENDER_WIDTH_PX = 1800
    private const val MAX_PAGES_PER_DOCUMENT = 6

    suspend fun extractPayslips(context: Context, uris: List<Uri>): List<ParsedPayslip> =
        withContext(Dispatchers.IO) {
            uris.take(3).map { uri ->
                val text = extractTextFromUri(context, uri)
                FrenchPayrollDocumentParser.parsePayslipText(text)
            }
        }

    suspend fun extractTaxNotice(context: Context, uri: Uri): ParsedTaxNotice =
        withContext(Dispatchers.IO) {
            val text = extractTextFromUri(context, uri)
            FrenchPayrollDocumentParser.parseTaxNoticeText(text)
        }

    private suspend fun extractTextFromUri(context: Context, uri: Uri): String {
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val isPdf = mime.contains("pdf") || uri.toString().lowercase().endsWith(".pdf")
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            if (isPdf) {
                extractPdfText(context, uri, recognizer)
            } else {
                val image = InputImage.fromFilePath(context, uri)
                recognizeText(recognizer, image)
            }
        } catch (_: Exception) {
            ""
        } finally {
            recognizer.close()
        }
    }

    private suspend fun extractPdfText(
        context: Context,
        uri: Uri,
        recognizer: TextRecognizer
    ): String {
        val tempFile = File.createTempFile("payroll_ocr_", ".pdf", context.cacheDir)
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            }
            val fullText = StringBuilder()
            ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val pageCount = renderer.pageCount.coerceAtMost(MAX_PAGES_PER_DOCUMENT)
                    for (i in 0 until pageCount) {
                        renderer.openPage(i).use { page ->
                            val scale = (MAX_RENDER_WIDTH_PX.toFloat() / page.width.coerceAtLeast(1))
                                .coerceAtMost(2.5f)
                            val width = (page.width * scale).toInt().coerceAtLeast(1)
                            val height = (page.height * scale).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val pageText = recognizeText(recognizer, InputImage.fromBitmap(bitmap, 0))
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
            fullText.toString()
        } finally {
            tempFile.delete()
        }
    }

    private suspend fun recognizeText(
        recognizer: TextRecognizer,
        image: InputImage
    ): String = suspendCancellableCoroutine { cont ->
        recognizer.process(image)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result.text)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume("")
            }
    }
}
