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
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.domain.BillingCycleCalculator
import com.expenseless.app.domain.DashboardAnalytics
import com.expenseless.app.ui.theme.AppThemeStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class ExpenselessWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        updateWidgetsInternal(context.applicationContext, appWidgetManager, appWidgetIds, pendingResult)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_TOGGLE_WIDGET_PRIVACY) {
            val prefs = context.getSharedPreferences(com.expenseless.app.data.PreferencesKeys.PREFS_NAME, Context.MODE_PRIVATE)
            val next = !prefs.getBoolean(com.expenseless.app.data.PreferencesKeys.WIDGET_PRIVACY_BLUR_ENABLED, false)
            prefs.edit().putBoolean(com.expenseless.app.data.PreferencesKeys.WIDGET_PRIVACY_BLUR_ENABLED, next).apply()
            WidgetCoordinator.updateAllWidgets(context)
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_QUICK_ADD = "com.expenseless.app.ACTION_QUICK_ADD"
        const val ACTION_TOGGLE_WIDGET_PRIVACY = "com.expenseless.app.ACTION_TOGGLE_WIDGET_PRIVACY"
        private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM")
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAllWidgets(context: Context) {
            val appContext = context.applicationContext
            val appWidgetManager = AppWidgetManager.getInstance(appContext)
            val componentName = ComponentName(appContext, ExpenselessWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
            if (appWidgetIds.isNotEmpty()) {
                updateWidgetsInternal(appContext, appWidgetManager, appWidgetIds, null)
            }
        }

        private fun updateWidgetsInternal(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            pendingResult: PendingResult?
        ) {
            widgetScope.launch {
                try {
                    val db = AppDatabase.getInstance(context)
                    val dao = db.expenseDao()
                    val setting = dao.getCycleSettingOnce()
                    val startDay = setting?.startDay ?: 26
                    val budget = setting?.monthlyBudget ?: 2200.0

                    val cycleWindow = BillingCycleCalculator.calculateCycle(
                        referenceDate = LocalDate.now(),
                        startDay = startDay,
                        cycleOffset = 0
                    )

                    val transactions = dao.getTransactionsInRangeOnce(
                        cycleWindow.startEpochDay,
                        cycleWindow.endEpochDay
                    )

                    val summary = DashboardAnalytics.computeSummary(
                        cycleWindow = cycleWindow,
                        monthlyBudget = budget,
                        cycleTransactions = transactions
                    )

                    val prefs = context.getSharedPreferences(com.expenseless.app.data.PreferencesKeys.PREFS_NAME, Context.MODE_PRIVATE)
                    val themeStyle = AppThemeStyle.fromPref(prefs.getString(com.expenseless.app.data.PreferencesKeys.APP_THEME_STYLE, AppThemeStyle.WARM_LIGHT.name))
                    val currencySymbol = prefs.getString(com.expenseless.app.data.PreferencesKeys.CURRENCY_SYMBOL, "€") ?: "€"
                    val isPrivacyBlur = prefs.getBoolean(com.expenseless.app.data.PreferencesKeys.WIDGET_PRIVACY_BLUR_ENABLED, false)
                    val isNothing = themeStyle == AppThemeStyle.NOTHING

                    val cycleLabel = "${cycleWindow.startDate.format(dateFormatter)} – ${cycleWindow.endDate.format(dateFormatter)}"
                    val spentText = if (isPrivacyBlur) {
                        "•••• $currencySymbol"
                    } else {
                        String.format(Locale.US, "%.2f %s", summary.netSpend, currencySymbol)
                    }
                    val allowanceText = if (isPrivacyBlur) {
                        if (isNothing) "•••• $currencySymbol/DAY SAFE PACE" else "•••• $currencySymbol/day safe pace"
                    } else if (isNothing) {
                        String.format(Locale.US, "%.2f %s/DAY SAFE PACE", summary.recommendedDailyAllowance, currencySymbol)
                    } else {
                        String.format(Locale.US, "%.2f %s/day safe pace", summary.recommendedDailyAllowance, currencySymbol)
                    }
                    val statusText = if (isNothing) {
                        "${cycleWindow.daysRemaining}D LEFT • ${String.format(Locale.US, "%.0f%%", summary.budgetProgress * 100f)} OF BUDGET"
                    } else {
                        "${cycleWindow.daysRemaining}d left • ${String.format(Locale.US, "%.0f%%", summary.budgetProgress * 100f)} of budget"
                    }

                    val bgRes = when (themeStyle) {
                        AppThemeStyle.WARM_LIGHT -> R.drawable.widget_background_warm_light
                        AppThemeStyle.WARM_DARK -> R.drawable.widget_background_warm_dark
                        AppThemeStyle.NOTHING -> R.drawable.widget_background
                    }
                    val btnRes = if (isNothing) {
                        R.drawable.widget_button_background
                    } else {
                        R.drawable.widget_button_warm
                    }
                    val titleText = if (isNothing) "EXPENSELESS" else "Expenseless"
                    val spentCaptionText = if (isNothing) "SPENT THIS CYCLE" else "Spent this cycle"
                    val addText = if (isNothing) "ADD" else "Add"

                    val titleColor = Color.parseColor(if (isNothing) "#D71921" else "#FF6B6B")
                    val primaryTextColor = Color.parseColor(
                        when (themeStyle) {
                            AppThemeStyle.WARM_LIGHT -> "#1F1A24"
                            AppThemeStyle.WARM_DARK -> "#FAF5FF"
                            AppThemeStyle.NOTHING -> "#FFFFFF"
                        }
                    )
                    val secondaryTextColor = Color.parseColor(
                        when (themeStyle) {
                            AppThemeStyle.WARM_LIGHT -> "#78716C"
                            AppThemeStyle.WARM_DARK -> "#A89EC2"
                            AppThemeStyle.NOTHING -> "#9E9E9E"
                        }
                    )
                    val mutedTextColor = Color.parseColor(
                        when (themeStyle) {
                            AppThemeStyle.WARM_LIGHT -> "#78716C"
                            AppThemeStyle.WARM_DARK -> "#A89EC2"
                            AppThemeStyle.NOTHING -> "#757575"
                        }
                    )

                    // 1. Click on Widget Body -> Opens Dashboard
                    val openAppIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val openAppPendingIntent = PendingIntent.getActivity(
                        context,
                        0,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    // 2. Click on "+ ADD" -> Opens Add Transaction Sheet immediately
                    val quickAddIntent = Intent(context, MainActivity::class.java).apply {
                        action = ACTION_QUICK_ADD
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val quickAddPendingIntent = PendingIntent.getActivity(
                        context,
                        1,
                        quickAddIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    // 3. Inline Privacy Eye toggle broadcast
                    val privacyIntent = Intent(context, ExpenselessWidgetProvider::class.java).apply {
                        action = ACTION_TOGGLE_WIDGET_PRIVACY
                    }
                    val privacyPendingIntent = PendingIntent.getBroadcast(
                        context,
                        2,
                        privacyIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val ringBitmap = WidgetCanvasRenderer.renderProgressRing(
                        progress = summary.budgetProgress,
                        themeStyle = themeStyle
                    )

                    try {
                        for (widgetId in appWidgetIds) {
                            val views = RemoteViews(context.packageName, R.layout.widget_expenseless)

                            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
                            views.setInt(R.id.widget_btn_quick_add, "setBackgroundResource", btnRes)

                            views.setTextViewText(R.id.widget_txt_title, titleText)
                            views.setTextColor(R.id.widget_txt_title, titleColor)

                            views.setTextViewText(R.id.widget_txt_cycle_label, cycleLabel)
                            views.setTextColor(R.id.widget_txt_cycle_label, secondaryTextColor)

                            views.setTextViewText(R.id.widget_btn_privacy, if (isPrivacyBlur) "SHOW" else "HIDE")
                            views.setTextColor(R.id.widget_btn_privacy, secondaryTextColor)
                            views.setOnClickPendingIntent(R.id.widget_btn_privacy, privacyPendingIntent)

                            views.setImageViewBitmap(R.id.widget_img_progress_ring, ringBitmap)

                            views.setTextViewText(R.id.widget_txt_spent_caption, spentCaptionText)
                            views.setTextColor(R.id.widget_txt_spent_caption, secondaryTextColor)

                            views.setTextViewText(R.id.widget_txt_spent_amount, spentText)
                            views.setTextColor(R.id.widget_txt_spent_amount, primaryTextColor)

                            views.setTextViewText(R.id.widget_txt_daily_allowance, allowanceText)
                            views.setTextColor(R.id.widget_txt_daily_allowance, secondaryTextColor)

                            views.setTextViewText(R.id.widget_txt_cycle_status, statusText)
                            views.setTextColor(R.id.widget_txt_cycle_status, mutedTextColor)

                            views.setTextViewText(R.id.widget_txt_btn_add, addText)

                            views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)
                            views.setOnClickPendingIntent(R.id.widget_btn_quick_add, quickAddPendingIntent)

                            appWidgetManager.updateAppWidget(widgetId, views)
                        }
                    } finally {
                        if (!ringBitmap.isRecycled) ringBitmap.recycle()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    pendingResult?.finish()
                }
            }
        }
    }
}
