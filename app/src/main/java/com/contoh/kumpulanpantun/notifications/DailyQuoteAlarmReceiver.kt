package com.contoh.kumpulanpantun.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.contoh.kumpulanpantun.preferences.AppPreferences

class DailyQuoteAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (AppPreferences(context).isDailyReminderEnabled()) {
            DailyQuoteNotificationHelper.showDailyQuoteNotification(context)
            DailyQuoteNotificationHelper.scheduleDailyReminder(context)
        }
    }
}
