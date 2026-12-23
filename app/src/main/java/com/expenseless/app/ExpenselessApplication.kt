package com.expenseless.app

import android.app.Application
import com.expenseless.app.data.AppContainer
import com.expenseless.app.data.AppDatabase
import com.expenseless.app.data.PreferencesKeys
import com.expenseless.app.service.DailySummaryScheduler
import com.expenseless.app.service.QuickNotificationManager
import com.expenseless.app.widget.ExpenselessWidgetProvider

class ExpenselessApplication : Application() {

    val container: AppContainer by lazy {
        AppContainer(this)
    }

    val database: AppDatabase
        get() = container.database

    override fun onCreate() {
        super.onCreate()
        QuickNotificationManager.createNotificationChannels(this)
        DailySummaryScheduler.scheduleNext(this)

        val isOngoingEnabled = container.preferences.getBoolean(
            PreferencesKeys.ONGOING_QUICK_ADD,
            false
        )
        if (isOngoingEnabled) {
            QuickNotificationManager.updateOngoingNotification(this, true)
        }

        ExpenselessWidgetProvider.updateAllWidgets(this)
    }
}
