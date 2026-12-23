package com.expenseless.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.expenseless.app.ui.theme.AppThemeStyle

/**
 * Offscreen Bitmap renderer for widget progress rings and sparklines.
 * Dimensions are kept compact to remain safely below Android RemoteViews IPC limits.
 */
object WidgetCanvasRenderer {

    fun renderProgressRing(
        progress: Float,
        themeStyle: AppThemeStyle,
        sizePx: Int = 112
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val strokeWidth = sizePx * 0.11f
        val pad = strokeWidth / 2f + 2f
        val rect = RectF(pad, pad, sizePx - pad, sizePx - pad)

        val trackColor = when (themeStyle) {
            AppThemeStyle.WARM_LIGHT -> Color.parseColor("#22000000")
            AppThemeStyle.WARM_DARK -> Color.parseColor("#33FFFFFF")
            AppThemeStyle.NOTHING -> Color.parseColor("#33FFFFFF")
        }
        val accentColor = when {
            progress >= 1f -> Color.parseColor("#E11D48")
            themeStyle == AppThemeStyle.NOTHING -> Color.parseColor("#D71921")
            progress >= 0.75f -> Color.parseColor("#F59E0B")
            else -> Color.parseColor("#10B981")
        }

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = trackColor
            strokeCap = Paint.Cap.ROUND
        }
        val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = accentColor
            strokeCap = Paint.Cap.ROUND
        }

        canvas.drawArc(rect, 0f, 360f, false, trackPaint)
        canvas.drawArc(rect, -90f, progress.coerceIn(0f, 1f) * 360f, false, progressPaint)
        return bitmap
    }

    fun renderSparkline(
        points: List<Double>,
        themeStyle: AppThemeStyle,
        masked: Boolean,
        widthPx: Int = 360,
        heightPx: Int = 96
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val accent = if (themeStyle == AppThemeStyle.NOTHING) {
            Color.parseColor("#D71921")
        } else {
            Color.parseColor("#FF6B6B")
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
            color = if (masked) Color.parseColor("#669E9E9E") else accent
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        if (masked || points.size < 2) {
            val midY = heightPx / 2f
            canvas.drawLine(8f, midY, widthPx - 8f, midY, linePaint)
            return bitmap
        }

        val minV = points.minOrNull() ?: 0.0
        val maxV = points.maxOrNull() ?: 1.0
        val range = (maxV - minV).takeIf { it > 0.0001 } ?: 1.0
        val padX = 8f
        val padY = 12f
        val stepX = (widthPx - padX * 2f) / (points.size - 1).coerceAtLeast(1)

        val path = Path()
        points.forEachIndexed { idx, value ->
            val x = padX + idx * stepX
            val normalized = ((value - minV) / range).toFloat()
            val y = heightPx - padY - normalized * (heightPx - padY * 2f)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, linePaint)
        return bitmap
    }
}
