package com.expenseless.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.expenseless.app.receiver.DailySummaryReceiver
import java.time.ZonedDateTime

object DailySummaryScheduler {

    const val PREFS_NAME = com.expenseless.app.data.PreferencesKeys.PREFS_NAME
    const val PREF_DAILY_SUMMARY_ENABLED = com.expenseless.app.data.PreferencesKeys.DAILY_SUMMARY_ENABLED
    const val PREF_DAILY_SUMMARY_HOUR = com.expenseless.app.data.PreferencesKeys.DAILY_SUMMARY_HOUR
    const val PREF_DAILY_SUMMARY_MINUTE = com.expenseless.app.data.PreferencesKeys.DAILY_SUMMARY_MINUTE
    const val PREF_DAILY_SUMMARY_EXCLUDE_FIXED = com.expenseless.app.data.PreferencesKeys.DAILY_SUMMARY_EXCLUDE_FIXED

    const val ACTION_DAILY_SUMMARY_ALARM = "com.expenseless.app.ACTION_DAILY_SUMMARY_ALARM"
    const val ACTION_OPEN_DAILY_SUMMARY = "com.expenseless.app.ACTION_OPEN_DAILY_SUMMARY"

    private const val ALARM_REQUEST_CODE = 5001

    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        var target = now
            .withHour(safeHour)
            .withMinute(safeMinute)
            .withSecond(0)
            .withNano(0)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return target.toInstant().toEpochMilli()
    }

    fun scheduleNext(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(PREF_DAILY_SUMMARY_ENABLED, true)
        if (!enabled) {
            cancel(appContext)
            return
        }

        val hour = prefs.getInt(PREF_DAILY_SUMMARY_HOUR, 21).coerceIn(0, 23)
        val minute = prefs.getInt(PREF_DAILY_SUMMARY_MINUTE, 0).coerceIn(0, 59)
        val triggerAtMillis = computeNextTriggerMillis(hour, minute)

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(appContext)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(appContext)
        alarmManager.cancel(pendingIntent)
    }

    private fun buildAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DailySummaryReceiver::class.java).apply {
            action = ACTION_DAILY_SUMMARY_ALARM
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
