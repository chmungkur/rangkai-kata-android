package com.contoh.kumpulanpantun.preferences

import android.content.Context
import com.contoh.kumpulanpantun.data.ContentRepository
import com.contoh.kumpulanpantun.model.CardTheme
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.model.CustomQuote
import com.contoh.kumpulanpantun.model.FavoriteItem
import org.json.JSONArray
import org.json.JSONObject

data class BackupImportResult(
    val isValid: Boolean,
    val addedFavorites: Int = 0,
    val addedCustomQuotes: Int = 0,
    val restoredSettings: Boolean = false
) {
    val totalAdded: Int get() = addedFavorites + addedCustomQuotes
}

object BackupManager {

    private const val BACKUP_FORMAT_VERSION = 1
    private const val KEY_APP = "app"
    private const val KEY_FORMAT_VERSION = "format_version"
    private const val KEY_EXPORTED_AT = "exported_at"
    private const val KEY_FAVORITES = "favorites"
    private const val KEY_CUSTOM_QUOTES = "custom_quotes"
    private const val KEY_SETTINGS = "settings"
    private const val KEY_CATEGORY = "category"
    private const val KEY_ID = "id"
    private const val KEY_TEXT = "text"
    private const val KEY_SAVED_AT = "saved_at"
    private const val KEY_UPDATED_AT = "updated_at"

    private const val KEY_SET_THEME = "theme_mode"
    private const val KEY_SET_CARD_THEME = "card_theme"
    private const val KEY_SET_TEXT_SIZE = "text_size"
    private const val KEY_SET_REMINDER_ENABLED = "reminder_enabled"
    private const val KEY_SET_REMINDER_HOUR = "reminder_hour"
    private const val KEY_SET_REMINDER_MINUTE = "reminder_minute"
    private const val KEY_SET_LAST_CATEGORY = "last_category"
    private const val KEY_SET_LAST_QUOTE_IDS = "last_quote_ids"
    private const val KEY_SET_AUTHOR_WATERMARK = "author_watermark"
    private const val KEY_SET_IMAGE_RATIO = "image_aspect_ratio"
    private const val KEY_SET_STUDIO_STYLE = "studio_style"
    private const val KEY_SET_STUDIO_MASK = "studio_effects_mask"
    private const val KEY_SET_STUDIO_INTENSITY = "studio_intensity"

    internal fun parseStrictCategory(rawName: String?): CategoryType? {
        if (rawName.isNullOrBlank()) return null
        return CategoryType.entries.firstOrNull { it.name == rawName }
    }

    internal fun isSupportedBackupVersion(version: Int): Boolean {
        return version in 1..BACKUP_FORMAT_VERSION
    }

    fun exportToJsonString(context: Context): String {
        val favorites = FavoriteManager(context).getAllFavorites()
        val customQuotes = CustomQuoteManager(context).getAllQuotes()
        val prefs = AppPreferences(context)

        val favArray = JSONArray()
        favorites.forEach { fav ->
            favArray.put(
                JSONObject().apply {
                    put(KEY_CATEGORY, fav.category.name)
                    put(KEY_ID, fav.id)
                    put(KEY_TEXT, fav.text)
                    put(KEY_SAVED_AT, fav.savedAt)
                }
            )
        }

        val customArray = JSONArray()
        customQuotes.forEach { quote ->
            customArray.put(
                JSONObject().apply {
                    put(KEY_ID, quote.id)
                    put(KEY_CATEGORY, quote.category.name)
                    put(KEY_TEXT, quote.text)
                    put(KEY_UPDATED_AT, quote.updatedAt)
                }
            )
        }

        val historyIdsJson = JSONObject().apply {
            CategoryType.entries.forEach { category ->
                val savedId = prefs.getLastQuoteId(category)
                if (savedId > 0) {
                    put(category.name, savedId)
                }
            }
        }

        val settingsJson = JSONObject().apply {
            put(KEY_SET_THEME, prefs.getThemeMode().name)
            put(KEY_SET_CARD_THEME, prefs.getCardTheme().name)
            put(KEY_SET_TEXT_SIZE, prefs.getTextSizeOption().name)
            put(KEY_SET_REMINDER_ENABLED, prefs.isDailyReminderEnabled())
            put(KEY_SET_REMINDER_HOUR, prefs.getReminderHour())
            put(KEY_SET_REMINDER_MINUTE, prefs.getReminderMinute())
            put(KEY_SET_LAST_CATEGORY, prefs.getLastCategory().name)
            put(KEY_SET_LAST_QUOTE_IDS, historyIdsJson)
            put(KEY_SET_AUTHOR_WATERMARK, prefs.getAuthorWatermark())
            put(KEY_SET_IMAGE_RATIO, prefs.getImageAspectRatioName())
            put(KEY_SET_STUDIO_STYLE, prefs.getStudioStyleName())
            put(KEY_SET_STUDIO_MASK, prefs.getStudioEffectsMask())
            put(KEY_SET_STUDIO_INTENSITY, prefs.getStudioEffectIntensity())
        }

        val root = JSONObject().apply {
            put(KEY_APP, "Rangkai Kata")
            put(KEY_FORMAT_VERSION, BACKUP_FORMAT_VERSION)
            put(KEY_EXPORTED_AT, System.currentTimeMillis())
            put(KEY_FAVORITES, favArray)
            put(KEY_CUSTOM_QUOTES, customArray)
            put(KEY_SETTINGS, settingsJson)
        }
        return root.toString(2)
    }

    private const val MAX_BACKUP_JSON_LENGTH = 5 * 1024 * 1024

    fun importFromJsonString(context: Context, rawJson: String): BackupImportResult {
        if (rawJson.isBlank() || rawJson.length > MAX_BACKUP_JSON_LENGTH) {
            return BackupImportResult(isValid = false)
        }
        return try {
            val root = JSONObject(rawJson)
            if (root.has(KEY_FORMAT_VERSION)) {
                val version = root.optInt(KEY_FORMAT_VERSION, -1)
                if (!isSupportedBackupVersion(version)) {
                    return BackupImportResult(isValid = false)
                }
            }
            val hasFav = root.has(KEY_FAVORITES)
            val hasCustom = root.has(KEY_CUSTOM_QUOTES)
            val hasSettings = root.has(KEY_SETTINGS)
            if (!hasFav && !hasCustom && !hasSettings) {
                return BackupImportResult(isValid = false)
            }
            if (hasFav && root.optJSONArray(KEY_FAVORITES) == null) {
                return BackupImportResult(isValid = false)
            }
            if (hasCustom && root.optJSONArray(KEY_CUSTOM_QUOTES) == null) {
                return BackupImportResult(isValid = false)
            }
            if (hasSettings && root.optJSONObject(KEY_SETTINGS) == null) {
                return BackupImportResult(isValid = false)
            }

            val parsedFavorites = mutableListOf<FavoriteItem>()
            val favArray = root.optJSONArray(KEY_FAVORITES)
            if (favArray != null) {
                for (i in 0 until favArray.length()) {
                    val obj = favArray.optJSONObject(i) ?: continue
                    val id = obj.optInt(KEY_ID, -1)
                    val text = obj.optString(KEY_TEXT, "")
                    val category = parseStrictCategory(obj.optString(KEY_CATEGORY, "")) ?: continue
                    val savedAt = obj.optLong(KEY_SAVED_AT, System.currentTimeMillis())
                    if (id > 0 && text.isNotBlank()) {
                        parsedFavorites.add(
                            FavoriteItem(
                                category = category,
                                id = id,
                                text = text,
                                savedAt = savedAt
                            )
                        )
                    }
                }
            }

            val parsedCustomQuotes = mutableListOf<CustomQuote>()
            val customArray = root.optJSONArray(KEY_CUSTOM_QUOTES)
            if (customArray != null) {
                for (i in 0 until customArray.length()) {
                    val obj = customArray.optJSONObject(i) ?: continue
                    val id = obj.optLong(KEY_ID, 0L)
                    val text = obj.optString(KEY_TEXT, "")
                    val category = parseStrictCategory(obj.optString(KEY_CATEGORY, "")) ?: continue
                    val updatedAt = obj.optLong(KEY_UPDATED_AT, System.currentTimeMillis())
                    if (text.isNotBlank()) {
                        parsedCustomQuotes.add(
                            CustomQuote(
                                id = id,
                                category = category,
                                text = text,
                                updatedAt = updatedAt
                            )
                        )
                    }
                }
            }

            val addedFavs = FavoriteManager(context).importFavorites(parsedFavorites)
            val addedCustom = CustomQuoteManager(context).importQuotes(parsedCustomQuotes)
            val restoredSettings = restoreSettingsIfPresent(context, root.optJSONObject(KEY_SETTINGS))

            BackupImportResult(
                isValid = true,
                addedFavorites = addedFavs,
                addedCustomQuotes = addedCustom,
                restoredSettings = restoredSettings
            )
        } catch (_: Exception) {
            BackupImportResult(isValid = false)
        }
    }

    private fun restoreSettingsIfPresent(context: Context, settingsJson: JSONObject?): Boolean {
        if (settingsJson == null) return false
        val prefs = AppPreferences(context)

        if (settingsJson.has(KEY_SET_THEME)) {
            prefs.setThemeMode(ThemeMode.fromName(settingsJson.optString(KEY_SET_THEME)))
        }
        if (settingsJson.has(KEY_SET_CARD_THEME)) {
            prefs.setCardTheme(CardTheme.fromName(settingsJson.optString(KEY_SET_CARD_THEME)))
        }
        if (settingsJson.has(KEY_SET_TEXT_SIZE)) {
            prefs.setTextSizeOption(TextSizeOption.fromName(settingsJson.optString(KEY_SET_TEXT_SIZE)))
        }
        if (settingsJson.has(KEY_SET_REMINDER_HOUR) && settingsJson.has(KEY_SET_REMINDER_MINUTE)) {
            prefs.setReminderTime(
                settingsJson.optInt(KEY_SET_REMINDER_HOUR, 8),
                settingsJson.optInt(KEY_SET_REMINDER_MINUTE, 0)
            )
        }
        if (settingsJson.has(KEY_SET_REMINDER_ENABLED)) {
            prefs.setDailyReminderEnabled(settingsJson.optBoolean(KEY_SET_REMINDER_ENABLED, false))
        }
        if (settingsJson.has(KEY_SET_LAST_CATEGORY)) {
            parseStrictCategory(settingsJson.optString(KEY_SET_LAST_CATEGORY))?.let {
                prefs.setLastCategory(it)
            }
        }
        val historyIdsJson = settingsJson.optJSONObject(KEY_SET_LAST_QUOTE_IDS)
        if (historyIdsJson != null) {
            CategoryType.entries.forEach { category ->
                val savedId = historyIdsJson.optInt(category.name, -1)
                if (savedId > 0) {
                    prefs.setLastQuoteId(category, savedId)
                    val resolvedIndex = ContentRepository.getItemsByCategory(category)
                        .indexOfFirst { it.id == savedId }
                    if (resolvedIndex >= 0) {
                        prefs.setLastQuoteIndex(category, resolvedIndex)
                    }
                }
            }
        }
        if (settingsJson.has(KEY_SET_AUTHOR_WATERMARK)) {
            prefs.setAuthorWatermark(settingsJson.optString(KEY_SET_AUTHOR_WATERMARK, ""))
        }
        if (settingsJson.has(KEY_SET_IMAGE_RATIO)) {
            prefs.setImageAspectRatioName(settingsJson.optString(KEY_SET_IMAGE_RATIO, "POST_4_5"))
        }
        if (settingsJson.has(KEY_SET_STUDIO_STYLE)) {
            prefs.setStudioStyleName(settingsJson.optString(KEY_SET_STUDIO_STYLE, "ELEGANT"))
        }
        if (settingsJson.has(KEY_SET_STUDIO_MASK)) {
            prefs.setStudioEffectsMask(
                settingsJson.optInt(KEY_SET_STUDIO_MASK, AppPreferences.DEFAULT_STUDIO_EFFECTS_MASK)
            )
        }
        if (settingsJson.has(KEY_SET_STUDIO_INTENSITY)) {
            prefs.setStudioEffectIntensity(
                settingsJson.optInt(KEY_SET_STUDIO_INTENSITY, AppPreferences.DEFAULT_STUDIO_INTENSITY)
            )
        }
        return true
    }
}
