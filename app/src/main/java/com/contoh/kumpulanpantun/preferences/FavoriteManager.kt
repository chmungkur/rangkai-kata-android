package com.contoh.kumpulanpantun.preferences

import android.content.Context
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.model.ContentItem
import com.contoh.kumpulanpantun.model.FavoriteItem
import org.json.JSONArray
import org.json.JSONObject

class FavoriteManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREF_NAME,
        Context.MODE_PRIVATE
    )

    fun isFavorite(category: CategoryType, id: Int): Boolean {
        val targetKey = "${category.name}_$id"
        synchronized(cacheLock) {
            ensureCacheLoaded()
            return cachedKeySet!!.contains(targetKey)
        }
    }

    fun toggleFavorite(category: CategoryType, item: ContentItem): Boolean {
        synchronized(cacheLock) {
            val currentList = ensureCacheLoaded().toMutableList()
            val targetKey = "${category.name}_${item.id}"
            val existingIndex = currentList.indexOfFirst { it.uniqueKey() == targetKey }

            return if (existingIndex >= 0) {
                currentList.removeAt(existingIndex)
                saveFavorites(currentList)
                false
            } else {
                val newItem = FavoriteItem(
                    category = category,
                    id = item.id,
                    text = item.text,
                    savedAt = System.currentTimeMillis()
                )
                currentList.add(0, newItem)
                saveFavorites(currentList)
                true
            }
        }
    }

    fun removeFavorite(category: CategoryType, id: Int) {
        synchronized(cacheLock) {
            val currentList = ensureCacheLoaded().toMutableList()
            val targetKey = "${category.name}_$id"
            val removed = currentList.removeAll { it.uniqueKey() == targetKey }
            if (removed) {
                saveFavorites(currentList)
            }
        }
    }

    fun restoreFavorite(item: FavoriteItem) {
        synchronized(cacheLock) {
            val currentList = ensureCacheLoaded().toMutableList()
            val targetKey = item.uniqueKey()
            if (currentList.none { it.uniqueKey() == targetKey }) {
                currentList.add(0, item)
                saveFavorites(currentList)
            }
        }
    }

    fun clearAllFavorites() {
        synchronized(cacheLock) {
            cachedFavorites = emptyList()
            cachedKeySet = emptySet()
            prefs.edit().remove(KEY_FAVORITES_JSON).apply()
        }
    }

    fun getAllFavorites(): List<FavoriteItem> {
        synchronized(cacheLock) {
            return ensureCacheLoaded().sortedByDescending { it.savedAt }
        }
    }

    fun importFavorites(incoming: List<FavoriteItem>): Int {
        if (incoming.isEmpty()) return 0
        synchronized(cacheLock) {
            val currentList = ensureCacheLoaded().toMutableList()
            val existingKeys = currentList.map { it.uniqueKey() }.toMutableSet()
            var addedCount = 0

            incoming.forEach { item ->
                val key = item.uniqueKey()
                if (item.id > 0 && item.text.isNotBlank() && existingKeys.add(key)) {
                    currentList.add(item)
                    addedCount++
                }
            }

            if (addedCount > 0) {
                saveFavorites(currentList)
            }
            return addedCount
        }
    }

    private fun ensureCacheLoaded(): List<FavoriteItem> {
        val cached = cachedFavorites
        if (cached != null) return cached
        val loaded = loadFavorites()
        cachedFavorites = loaded
        cachedKeySet = loaded.mapTo(HashSet(loaded.size)) { it.uniqueKey() }
        return loaded
    }

    private fun loadFavorites(): List<FavoriteItem> {
        val rawJson = prefs.getString(KEY_FAVORITES_JSON, null) ?: return emptyList()
        val result = mutableListOf<FavoriteItem>()
        try {
            val jsonArray = JSONArray(rawJson)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.optJSONObject(i) ?: continue
                val category = CategoryType.fromName(obj.optString(JSON_CATEGORY))
                val id = obj.optInt(JSON_ID, -1)
                val text = obj.optString(JSON_TEXT, "")
                val savedAt = obj.optLong(JSON_SAVED_AT, 0L)
                if (id > 0 && text.isNotBlank()) {
                    result.add(
                        FavoriteItem(
                            category = category,
                            id = id,
                            text = text,
                            savedAt = savedAt
                        )
                    )
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return result
    }

    private fun saveFavorites(items: List<FavoriteItem>) {
        val snapshot = items.toList()
        cachedFavorites = snapshot
        cachedKeySet = snapshot.mapTo(HashSet(snapshot.size)) { it.uniqueKey() }

        val jsonArray = JSONArray()
        snapshot.forEach { item ->
            val obj = JSONObject().apply {
                put(JSON_CATEGORY, item.category.name)
                put(JSON_ID, item.id)
                put(JSON_TEXT, item.text)
                put(JSON_SAVED_AT, item.savedAt)
            }
            jsonArray.put(obj)
        }
        prefs.edit().putString(KEY_FAVORITES_JSON, jsonArray.toString()).apply()
    }

    companion object {
        private const val PREF_NAME = "kumpulan_pantun_prefs"
        private const val KEY_FAVORITES_JSON = "favorites_json"
        private const val JSON_CATEGORY = "category"
        private const val JSON_ID = "id"
        private const val JSON_TEXT = "text"
        private const val JSON_SAVED_AT = "saved_at"

        private val cacheLock = Any()
        @Volatile
        private var cachedFavorites: List<FavoriteItem>? = null
        @Volatile
        private var cachedKeySet: Set<String>? = null
    }
}
