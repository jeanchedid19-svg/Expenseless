package com.expenseless.app.ui.components

import android.content.Context
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.expenseless.app.ui.theme.LocalIsNothingTheme
import java.util.concurrent.Executors

/**
 * Shared CameraX viewfinder used by Receipt OCR and Split Ledger QR Scanner.
 * Honors Nothing OS corner brackets vs. Warm rounded reticle styling.
 */
@Composable
fun CameraXPreviewBox(
    modifier: Modifier = Modifier,
    torchEnabled: Boolean = false,
    showReticle: Boolean = true,
    imageAnalyzer: ImageAnalysis.Analyzer? = null,
    onCameraReady: ((Camera) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isNothing = LocalIsNothingTheme.current

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val cameraHolder = remember { arrayOfNulls<Camera>(1) }

    LaunchedEffect(torchEnabled) {
        cameraHolder[0]?.cameraControl?.enableTorch(torchEnabled)
    }

    DisposableEffect(lifecycleOwner, imageAnalyzer) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = imageAnalyzer?.let { analyzer ->
                    ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { it.setAnalyzer(executor, analyzer) }
                }
                cameraProvider.unbindAll()
                val camera = if (analysis != null) {
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                } else {
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview
                    )
                }
                cameraHolder[0] = camera
                camera.cameraControl.enableTorch(torchEnabled)
                onCameraReady?.invoke(camera)
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            runCatching {
                cameraProviderFuture.get().unbindAll()
            }
            executor.shutdown()
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
        if (showReticle) {
            val reticleColor = if (isNothing) Color.White else Color(0xFFFFB74D)
            Canvas(
                modifier = Modifier
                    .size(220.dp)
                    .align(Alignment.Center)
            ) {
                val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                if (isNothing) {
                    val corner = 28.dp.toPx()
                    val w = size.width
                    val h = size.height
                    // Top-left
                    drawLine(reticleColor, Offset(0f, corner), Offset(0f, 0f), stroke.width, StrokeCap.Round)
                    drawLine(reticleColor, Offset(0f, 0f), Offset(corner, 0f), stroke.width, StrokeCap.Round)
                    // Top-right
                    drawLine(reticleColor, Offset(w - corner, 0f), Offset(w, 0f), stroke.width, StrokeCap.Round)
                    drawLine(reticleColor, Offset(w, 0f), Offset(w, corner), stroke.width, StrokeCap.Round)
                    // Bottom-left
                    drawLine(reticleColor, Offset(0f, h - corner), Offset(0f, h), stroke.width, StrokeCap.Round)
                    drawLine(reticleColor, Offset(0f, h), Offset(corner, h), stroke.width, StrokeCap.Round)
                    // Bottom-right
                    drawLine(reticleColor, Offset(w - corner, h), Offset(w, h), stroke.width, StrokeCap.Round)
                    drawLine(reticleColor, Offset(w, h - corner), Offset(w, h), stroke.width, StrokeCap.Round)
                } else {
                    drawRoundRect(
                        color = reticleColor,
                        topLeft = Offset.Zero,
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                        style = stroke
                    )
                }
            }
        }
    }
}
