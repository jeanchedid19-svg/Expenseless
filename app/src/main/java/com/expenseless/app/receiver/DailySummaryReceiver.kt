package com.expenseless.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.expenseless.app.service.DailySummaryScheduler
import com.expenseless.app.service.QuickNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DailySummaryReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val action = intent?.action ?: return

        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                DailySummaryScheduler.scheduleNext(appContext)
            }

            DailySummaryScheduler.ACTION_DAILY_SUMMARY_ALARM -> {
                DailySummaryScheduler.scheduleNext(appContext)
                val prefs = appContext.getSharedPreferences(
                    DailySummaryScheduler.PREFS_NAME,
                    Context.MODE_PRIVATE
                )
                if (!prefs.getBoolean(DailySummaryScheduler.PREF_DAILY_SUMMARY_ENABLED, true)) {
                    return
                }

                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        QuickNotificationManager.sendDailySummaryInternal(appContext)
                        QuickNotificationManager.postUpcomingSubscriptionRenewalAlerts(appContext)
                        QuickNotificationManager.postQuinzaineNudgeNotification(appContext)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
