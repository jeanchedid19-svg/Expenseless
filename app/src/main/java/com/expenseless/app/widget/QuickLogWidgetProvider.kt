package com.expenseless.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.expenseless.app.MainActivity
import com.expenseless.app.R

/**
 * Quick-Log Launcher home screen widget with one-tap +5€, +15€, +30€, Voice, and Scan actions.
 */
class QuickLogWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, QuickLogWidgetProvider::class.java))
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_log)
            views.setOnClickPendingIntent(R.id.btn_quick_5, deepLinkIntent(context, 1, "com.expenseless.app://quick-log?amount=5"))
            views.setOnClickPendingIntent(R.id.btn_quick_15, deepLinkIntent(context, 2, "com.expenseless.app://quick-log?amount=15"))
            views.setOnClickPendingIntent(R.id.btn_quick_30, deepLinkIntent(context, 3, "com.expenseless.app://quick-log?amount=30"))
            views.setOnClickPendingIntent(R.id.btn_quick_scan, deepLinkIntent(context, 4, "com.expenseless.app://scan-receipt"))
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun deepLinkIntent(context: Context, requestCode: Int, uriString: String): PendingIntent {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString), context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
