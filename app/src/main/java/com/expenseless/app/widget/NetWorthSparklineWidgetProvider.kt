package com.expenseless.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.expenseless.app.MainActivity
import com.expenseless.app.R
import com.expenseless.app.ui.theme.AppThemeStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

class NetWorthSparklineWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        updateInternal(context.applicationContext, appWidgetManager, appWidgetIds, pendingResult)
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NetWorthSparklineWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateInternal(context.applicationContext, manager, ids, null)
            }
        }

        private fun updateInternal(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            pendingResult: PendingResult?
        ) {
            scope.launch {
                try {
                    val snap = WidgetDataLoader.load(context)
                    val isNothing = snap.themeStyle == AppThemeStyle.NOTHING
                    val bgRes = when (snap.themeStyle) {
                        AppThemeStyle.WARM_LIGHT -> R.drawable.widget_background_warm_light
                        AppThemeStyle.WARM_DARK -> R.drawable.widget_background_warm_dark
                        AppThemeStyle.NOTHING -> R.drawable.widget_background
                    }
                    val textColor = Color.parseColor(
                        if (snap.themeStyle == AppThemeStyle.WARM_LIGHT) "#1F1A24" else "#FFFFFF"
                    )
                    val titleColor = Color.parseColor(if (isNothing) "#D71921" else "#FF6B6B")
                    val title = if (snap.sparklineMetric == "CYCLE_SPEND") {
                        if (isNothing) "CYCLE SPEND" else "Cycle Spend"
                    } else {
                        if (isNothing) "NET WORTH" else "Net Worth"
                    }
                    val valueText = WidgetDataLoader.formatWidgetAmount(snap.headlineSeriesValue, snap.currencySymbol, snap.isMasked)
                    val deltaText = when {
                        snap.isMasked -> "MASKED"
                        snap.seriesDeltaPercent == null -> "--"
                        snap.sparklineMetric == "CYCLE_SPEND" -> String.format(Locale.US, "%.0f%%", snap.seriesDeltaPercent)
                        else -> String.format(Locale.US, "%+.1f%%", snap.seriesDeltaPercent)
                    }
                    val deltaColor = Color.parseColor(
                        when {
                            snap.isMasked -> "#9E9E9E"
                            (snap.seriesDeltaPercent ?: 0.0) >= 0.0 && snap.sparklineMetric != "CYCLE_SPEND" -> "#10B981"
                            else -> "#F59E0B"
                        }
                    )
                    val bitmap = WidgetCanvasRenderer.renderSparkline(
                        points = snap.seriesPoints,
                        themeStyle = snap.themeStyle,
                        masked = snap.isMasked
                    )
                    val openIntent = PendingIntent.getActivity(
                        context,
                        50,
                        Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    try {
                        for (id in ids) {
                            val views = RemoteViews(context.packageName, R.layout.widget_net_worth)
                            views.setInt(R.id.widget_nw_root, "setBackgroundResource", bgRes)
                            views.setTextViewText(R.id.widget_nw_title, title)
                            views.setTextColor(R.id.widget_nw_title, titleColor)
                            views.setTextViewText(R.id.widget_nw_delta, deltaText)
                            views.setTextColor(R.id.widget_nw_delta, deltaColor)
                            views.setTextViewText(R.id.widget_nw_value, valueText)
                            views.setTextColor(R.id.widget_nw_value, textColor)
                            views.setImageViewBitmap(R.id.widget_nw_sparkline, bitmap)
                            views.setOnClickPendingIntent(R.id.widget_nw_root, openIntent)
                            manager.updateAppWidget(id, views)
                        }
                    } finally {
                        if (!bitmap.isRecycled) bitmap.recycle()
                    }
                } catch (_: Exception) {
                } finally {
                    pendingResult?.finish()
                }
            }
        }
    }
}
