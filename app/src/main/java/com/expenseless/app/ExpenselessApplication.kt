package com.expenseless.app

import android.app.Application
import android.content.Context
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.service.DailySummaryScheduler
import com.expenseless.app.service.QuickNotificationManager
import com.expenseless.app.widget.ExpenselessWidgetProvider

class ExpenselessApplication : Application() {

    val database: AppDatabase by lazy {
        AppDatabase.getInstance(this)
    }

    override fun onCreate() {
        super.onCreate()
        QuickNotificationManager.createNotificationChannels(this)
        DailySummaryScheduler.scheduleNext(this)

        val prefs = getSharedPreferences("expenseless_preferences", Context.MODE_PRIVATE)
        val isOngoingEnabled = prefs.getBoolean("pref_ongoing_quick_add", false)
        if (isOngoingEnabled) {
            QuickNotificationManager.updateOngoingNotification(this, true)
        }

        ExpenselessWidgetProvider.updateAllWidgets(this)
    }
}
