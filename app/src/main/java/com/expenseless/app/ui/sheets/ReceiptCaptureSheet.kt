package com.expenseless.app.ui.sheets

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expenseless.app.domain.OcrLine
import com.expenseless.app.domain.ParsedReceiptDraft
import com.expenseless.app.domain.ReceiptOcrParser
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

/**
 * On-device ML Kit Receipt & Invoice OCR sheet (v3.0.0).
 * Captures from camera preview or gallery, strips EXIF metadata when saving to filesDir/receipts/,
 * parses totals/TVA/Edenred split via ReceiptOcrParser, and returns draft to AddTransactionSheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptCaptureSheet(
    onDismiss: () -> Unit,
    onApplyDraft: (ParsedReceiptDraft, String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf<ParsedReceiptDraft?>(null) }
    var savedFilePath by remember { mutableStateOf<String?>(null) }
    var showLineSplitter by remember { mutableStateOf(false) }
    var appliedSplitSummary by remember { mutableStateOf<String?>(null) }

    fun processBitmap(bitmap: Bitmap) {
        isProcessing = true
        errorMessage = null
        scope.launch {
            try {
                // Save EXIF-stripped JPEG copy to app-private filesDir/receipts/
                val path = withContext(Dispatchers.IO) {
                    val dir = File(context.filesDir, "receipts").apply { mkdirs() }
                    val file = File(dir, "${UUID.randomUUID()}.jpg")
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    }
                    file.absolutePath
                }
                savedFilePath = path

                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                val inputImage = InputImage.fromBitmap(bitmap, 0)
                recognizer.process(inputImage)
                    .addOnSuccessListener { visionText ->
                        val lines = visionText.textBlocks.flatMap { block ->
                            block.lines.map { line ->
                                OcrLine(
                                    text = line.text,
                                    topY = line.boundingBox?.top?.toFloat() ?: 0f,
                                    leftX = line.boundingBox?.left?.toFloat() ?: 0f
                                )
                            }
                        }
                        draft = ReceiptOcrParser.parse(lines = lines)
                        isProcessing = false
                    }
                    .addOnFailureListener { e ->
                        errorMessage = e.message ?: "OCR failed"
                        isProcessing = false
                    }
            } catch (e: Exception) {
                errorMessage = e.message ?: "Failed to process image"
                isProcessing = false
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
            if (bitmap != null) {
                processBitmap(bitmap)
            } else {
                errorMessage = "Could not load selected image"
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            processBitmap(bitmap)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                cameraLauncher.launch(null)
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to open camera"
            }
        } else {
            errorMessage = "Camera permission is required to scan receipts. You can still use Gallery."
        }
    }

    fun launchCameraWithPermissionCheck() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            try {
                cameraLauncher.launch(null)
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to open camera"
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Scan Receipt (Offline OCR)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Capture a receipt or choose a photo. Processed on-device with ML Kit; EXIF metadata is stripped before saving.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { launchCameraWithPermissionCheck() },
                    modifier = Modifier.weight(1f),
                    enabled = !isProcessing
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Camera")
                }
                OutlinedButton(
                    onClick = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !isProcessing
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Gallery")
                }
            }

            if (isProcessing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Reading receipt on-device...")
                }
            }

            errorMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            draft?.let { parsed ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Detected Receipt",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Merchant: ${parsed.merchant ?: "Unknown"}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Total: ${parsed.totalAmount?.let { String.format(Locale.US, "%.2f €", it) } ?: "—"}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        parsed.totalVatAmount?.let { vat ->
                            Text(
                                text = "TVA detected: ${String.format(Locale.US, "%.2f €", vat)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (parsed.voucherEligibleTotal > 0.0 && parsed.personalComplementTotal > 0.0) {
                            Text(
                                text = "Suggested split: ${String.format(Locale.US, "%.2f €", parsed.voucherEligibleTotal)} Voucher / ${String.format(Locale.US, "%.2f €", parsed.personalComplementTotal)} Personal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        appliedSplitSummary?.let { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showLineSplitter = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Split Line Items (Personal / NDF / Shared)")
                }
                Button(
                    onClick = { onApplyDraft(parsed, savedFilePath) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Apply to Expense Form")
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showLineSplitter && draft != null) {
        val currentDraft = draft!!
        val initialLines = remember(currentDraft) {
            buildList {
                if (currentDraft.voucherEligibleTotal > 0.0) {
                    add(
                        com.expenseless.app.domain.ReceiptSplitLine(
                            id = "voucher",
                            label = "Meal voucher items",
                            amount = currentDraft.voucherEligibleTotal,
                            bucket = com.expenseless.app.domain.ReceiptSplitBucket.PERSONAL
                        )
                    )
                }
                if (currentDraft.personalComplementTotal > 0.0) {
                    add(
                        com.expenseless.app.domain.ReceiptSplitLine(
                            id = "personal",
                            label = "Personal items",
                            amount = currentDraft.personalComplementTotal,
                            bucket = com.expenseless.app.domain.ReceiptSplitBucket.PERSONAL
                        )
                    )
                }
            }
        }
        ReceiptLineSplitSheet(
            receiptTotal = currentDraft.totalAmount ?: 0.0,
            initialLines = initialLines,
            onApplySplit = { splitSummary, _ ->
                appliedSplitSummary = "Split: Personal ${String.format(Locale.US, "%.2f €", splitSummary.personalTotal)} • NDF ${String.format(Locale.US, "%.2f €", splitSummary.ndfTotal)} • Shared ${String.format(Locale.US, "%.2f €", splitSummary.sharedTotal)}"
            },
            onDismiss = { showLineSplitter = false }
        )
    }
}
