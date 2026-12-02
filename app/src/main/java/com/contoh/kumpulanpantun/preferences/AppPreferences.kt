package com.contoh.kumpulanpantun.preferences

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.contoh.kumpulanpantun.model.CardTheme
import com.contoh.kumpulanpantun.model.CategoryType

enum class ThemeMode(val nightMode: Int) {
    SYSTEM(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM),
    LIGHT(AppCompatDelegate.MODE_NIGHT_NO),
    DARK(AppCompatDelegate.MODE_NIGHT_YES);

    companion object {
        fun fromName(name: String?): ThemeMode {
            return entries.firstOrNull { it.name == name } ?: SYSTEM
        }
    }
}

enum class TextSizeOption(val textSizeSp: Float, val listTextSizeSp: Float) {
    SMALL(16f, 13.5f),
    MEDIUM(18f, 15f),
    LARGE(21f, 17.5f);

    companion object {
        fun fromName(name: String?): TextSizeOption {
            return entries.firstOrNull { it.name == name } ?: MEDIUM
        }
    }
}

class AppPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREF_NAME,
        Context.MODE_PRIVATE
    )

    fun getThemeMode(): ThemeMode {
        return ThemeMode.fromName(prefs.getString(KEY_THEME_MODE, null))
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        AppCompatDelegate.setDefaultNightMode(mode.nightMode)
    }

    fun applySavedThemeMode() {
        AppCompatDelegate.setDefaultNightMode(getThemeMode().nightMode)
    }

    fun getCardTheme(): CardTheme {
        return CardTheme.fromName(prefs.getString(KEY_CARD_THEME, null))
    }

    fun setCardTheme(theme: CardTheme) {
        prefs.edit().putString(KEY_CARD_THEME, theme.name).apply()
    }

    fun getTextSizeOption(): TextSizeOption {
        return TextSizeOption.fromName(prefs.getString(KEY_TEXT_SIZE, null))
    }

    fun setTextSizeOption(option: TextSizeOption) {
        prefs.edit().putString(KEY_TEXT_SIZE, option.name).apply()
    }

    fun isDailyReminderEnabled(): Boolean {
        return prefs.getBoolean(KEY_DAILY_REMINDER, false)
    }

    fun setDailyReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DAILY_REMINDER, enabled).apply()
    }

    fun getReminderHour(): Int {
        return prefs.getInt(KEY_REMINDER_HOUR, DEFAULT_REMINDER_HOUR).coerceIn(0, 23)
    }

    fun getReminderMinute(): Int {
        return prefs.getInt(KEY_REMINDER_MINUTE, DEFAULT_REMINDER_MINUTE).coerceIn(0, 59)
    }

    fun setReminderTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_REMINDER_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_REMINDER_MINUTE, minute.coerceIn(0, 59))
            .apply()
    }

    fun getFormattedReminderTime(): String {
        return String.format(java.util.Locale.getDefault(), "%02d:%02d", getReminderHour(), getReminderMinute())
    }

    fun getLastCategory(): CategoryType {
        return CategoryType.fromName(prefs.getString(KEY_LAST_CATEGORY, null))
    }

    fun setLastCategory(category: CategoryType) {
        prefs.edit().putString(KEY_LAST_CATEGORY, category.name).apply()
    }

    fun getLastQuoteId(category: CategoryType): Int {
        return prefs.getInt("${KEY_LAST_QUOTE_PREFIX}${category.name}", -1)
    }

    fun setLastQuoteId(category: CategoryType, quoteId: Int) {
        if (quoteId > 0) {
            prefs.edit().putInt("${KEY_LAST_QUOTE_PREFIX}${category.name}", quoteId).apply()
        }
    }

    fun getAuthorWatermark(): String {
        return prefs.getString(KEY_AUTHOR_WATERMARK, "").orEmpty()
    }

    fun setAuthorWatermark(name: String) {
        prefs.edit().putString(KEY_AUTHOR_WATERMARK, name.trim()).apply()
    }

    fun getImageAspectRatioName(): String {
        return prefs.getString(KEY_IMAGE_ASPECT_RATIO, "POST_4_5") ?: "POST_4_5"
    }

    fun setImageAspectRatioName(name: String) {
        prefs.edit().putString(KEY_IMAGE_ASPECT_RATIO, name).apply()
    }

    companion object {
        private const val PREF_NAME = "kumpulan_pantun_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_CARD_THEME = "card_theme"
        private const val KEY_TEXT_SIZE = "text_size_option"
        private const val KEY_DAILY_REMINDER = "daily_reminder_enabled"
        private const val KEY_REMINDER_HOUR = "daily_reminder_hour"
        private const val KEY_REMINDER_MINUTE = "daily_reminder_minute"
        private const val DEFAULT_REMINDER_HOUR = 8
        private const val DEFAULT_REMINDER_MINUTE = 0
        private const val KEY_LAST_CATEGORY = "last_viewed_category"
        private const val KEY_LAST_QUOTE_PREFIX = "last_quote_id_"
        private const val KEY_AUTHOR_WATERMARK = "author_watermark"
        private const val KEY_IMAGE_ASPECT_RATIO = "image_aspect_ratio"
    }
}
