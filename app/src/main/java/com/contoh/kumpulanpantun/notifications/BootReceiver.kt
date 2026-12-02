package com.contoh.kumpulanpantun.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.contoh.kumpulanpantun.preferences.AppPreferences

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            if (AppPreferences(context).isDailyReminderEnabled()) {
                DailyQuoteNotificationHelper.scheduleDailyReminder(context)
            }
        }
    }
}
