package com.contoh.kumpulanpantun.preferences

import android.content.Context
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.model.CustomQuote
import com.contoh.kumpulanpantun.model.FavoriteItem
import org.json.JSONArray
import org.json.JSONObject

data class BackupImportResult(
    val isValid: Boolean,
    val addedFavorites: Int = 0,
    val addedCustomQuotes: Int = 0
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
    private const val KEY_CATEGORY = "category"
    private const val KEY_ID = "id"
    private const val KEY_TEXT = "text"
    private const val KEY_SAVED_AT = "saved_at"
    private const val KEY_UPDATED_AT = "updated_at"

    fun exportToJsonString(context: Context): String {
        val favorites = FavoriteManager(context).getAllFavorites()
        val customQuotes = CustomQuoteManager(context).getAllQuotes()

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

        val root = JSONObject().apply {
            put(KEY_APP, "Rangkai Kata")
            put(KEY_FORMAT_VERSION, BACKUP_FORMAT_VERSION)
            put(KEY_EXPORTED_AT, System.currentTimeMillis())
            put(KEY_FAVORITES, favArray)
            put(KEY_CUSTOM_QUOTES, customArray)
        }
        return root.toString(2)
    }

    fun importFromJsonString(context: Context, rawJson: String): BackupImportResult {
        return try {
            val root = JSONObject(rawJson)
            if (!root.has(KEY_FAVORITES) && !root.has(KEY_CUSTOM_QUOTES)) {
                return BackupImportResult(isValid = false)
            }

            val parsedFavorites = mutableListOf<FavoriteItem>()
            val favArray = root.optJSONArray(KEY_FAVORITES)
            if (favArray != null) {
                for (i in 0 until favArray.length()) {
                    val obj = favArray.optJSONObject(i) ?: continue
                    val id = obj.optInt(KEY_ID, -1)
                    val text = obj.optString(KEY_TEXT, "")
                    val category = CategoryType.fromName(obj.optString(KEY_CATEGORY))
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
                    val category = CategoryType.fromName(obj.optString(KEY_CATEGORY))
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

            BackupImportResult(
                isValid = true,
                addedFavorites = addedFavs,
                addedCustomQuotes = addedCustom
            )
        } catch (_: Exception) {
            BackupImportResult(isValid = false)
        }
    }
}
