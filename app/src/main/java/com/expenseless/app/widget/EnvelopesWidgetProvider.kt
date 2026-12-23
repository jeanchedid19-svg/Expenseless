package com.expenseless.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.expenseless.app.MainActivity
import com.expenseless.app.R
import com.expenseless.app.ui.theme.AppThemeStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class EnvelopesWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        updateInternal(context.applicationContext, appWidgetManager, appWidgetIds, pendingResult)
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, EnvelopesWidgetProvider::class.java))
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
                    val rowIds = listOf(
                        Triple(R.id.widget_env_row_1, R.id.widget_env_label_1, R.id.widget_env_bar_1),
                        Triple(R.id.widget_env_row_2, R.id.widget_env_label_2, R.id.widget_env_bar_2),
                        Triple(R.id.widget_env_row_3, R.id.widget_env_label_3, R.id.widget_env_bar_3),
                        Triple(R.id.widget_env_row_4, R.id.widget_env_label_4, R.id.widget_env_bar_4)
                    )
                    val openIntent = PendingIntent.getActivity(
                        context,
                        40,
                        Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    for (id in ids) {
                        val views = RemoteViews(context.packageName, R.layout.widget_envelopes)
                        views.setInt(R.id.widget_envelopes_root, "setBackgroundResource", bgRes)
                        views.setTextViewText(R.id.widget_env_title, if (isNothing) "CATEGORY ENVELOPES" else "Envelopes")
                        views.setTextColor(R.id.widget_env_title, titleColor)
                        views.setViewVisibility(R.id.widget_env_empty, if (snap.envelopes.isEmpty()) View.VISIBLE else View.GONE)
                        rowIds.forEachIndexed { idx, (rowId, labelId, barId) ->
                            val row = snap.envelopes.getOrNull(idx)
                            if (row == null) {
                                views.setViewVisibility(rowId, View.GONE)
                            } else {
                                views.setViewVisibility(rowId, View.VISIBLE)
                                val remText = WidgetDataLoader.formatWidgetAmount(row.remaining, snap.currencySymbol, snap.isMasked)
                                views.setTextViewText(labelId, "${row.name} · $remText left")
                                views.setTextColor(labelId, textColor)
                                views.setProgressBar(barId, 100, row.progressPercent, false)
                            }
                        }
                        views.setOnClickPendingIntent(R.id.widget_envelopes_root, openIntent)
                        manager.updateAppWidget(id, views)
                    }
                } catch (_: Exception) {
                } finally {
                    pendingResult?.finish()
                }
            }
        }
    }
}
