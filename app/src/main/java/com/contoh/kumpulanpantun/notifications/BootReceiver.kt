package com.contoh.kumpulanpantun.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.contoh.kumpulanpantun.preferences.AppPreferences

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            if (AppPreferences(context).isDailyReminderEnabled() &&
                DailyQuoteNotificationHelper.hasNotificationPermission(context)
            ) {
                DailyQuoteNotificationHelper.scheduleDailyReminder(context)
            }
        }
    }
}
