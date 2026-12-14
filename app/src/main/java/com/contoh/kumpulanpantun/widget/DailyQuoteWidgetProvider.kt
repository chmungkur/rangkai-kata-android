package com.contoh.kumpulanpantun.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.contoh.kumpulanpantun.MainActivity
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.data.ContentRepository
import com.contoh.kumpulanpantun.utils.QuoteTextFormatter

class DailyQuoteWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_QUOTE) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val todaySeed = currentDaySeed()
            val savedSeed = prefs.getInt(KEY_DAY_SEED, -1)
            val currentOffset = if (savedSeed == todaySeed) prefs.getInt(KEY_OFFSET, 0) else 0
            prefs.edit()
                .putInt(KEY_DAY_SEED, todaySeed)
                .putInt(KEY_OFFSET, currentOffset + 1)
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, DailyQuoteWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(componentName)
            for (appWidgetId in ids) {
                updateAppWidget(context, manager, appWidgetId)
            }
        }
    }

    companion object {
        private const val ACTION_REFRESH_QUOTE = "com.gplonly.rangkaikata.widget.ACTION_REFRESH_QUOTE"
        private const val PREFS_NAME = "kumpulan_pantun_widget_prefs"
        private const val KEY_OFFSET = "widget_quote_offset"
        private const val KEY_DAY_SEED = "widget_day_seed"

        private fun currentDaySeed(): Int {
            val cal = java.util.Calendar.getInstance()
            return cal.get(java.util.Calendar.YEAR) * 366 + cal.get(java.util.Calendar.DAY_OF_YEAR)
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val todaySeed = currentDaySeed()
            val savedSeed = prefs.getInt(KEY_DAY_SEED, -1)
            val offset = if (savedSeed == todaySeed) {
                prefs.getInt(KEY_OFFSET, 0)
            } else {
                prefs.edit()
                    .putInt(KEY_DAY_SEED, todaySeed)
                    .putInt(KEY_OFFSET, 0)
                    .apply()
                0
            }
            val dailyQuote = ContentRepository.getDailyQuoteItem(offset)

            val views = RemoteViews(context.packageName, R.layout.widget_daily_quote).apply {
                setTextViewText(R.id.tvWidgetCategory, dailyQuote.category.displayName)
                setTextViewText(R.id.tvWidgetQuoteText, QuoteTextFormatter.format(dailyQuote.item.text))
            }

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_QUOTE_CATEGORY, dailyQuote.category.name)
                putExtra(MainActivity.EXTRA_QUOTE_ID, dailyQuote.item.id)
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetRoot, openAppPendingIntent)

            val refreshIntent = Intent(context, DailyQuoteWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_QUOTE
                setPackage(context.packageName)
            }
            val refreshPendingIntent = PendingIntent.getBroadcast(
                context,
                10000 + appWidgetId,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btnWidgetRefresh, refreshPendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
