package com.contoh.kumpulanpantun.preferences

import android.content.Context
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.model.CustomQuote
import org.json.JSONArray
import org.json.JSONObject

class CustomQuoteManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREF_NAME,
        Context.MODE_PRIVATE
    )

    fun getAllQuotes(): List<CustomQuote> {
        return loadQuotes().sortedByDescending { it.updatedAt }
    }

    fun addQuote(category: CategoryType, text: String) {
        val current = loadQuotes().toMutableList()
        val now = System.currentTimeMillis()
        var uniqueId = now
        val existingIds = current.map { it.id }.toSet()
        while (existingIds.contains(uniqueId)) {
            uniqueId++
        }
        current.add(
            0,
            CustomQuote(
                id = uniqueId,
                category = category,
                text = text.trim(),
                updatedAt = now
            )
        )
        saveQuotes(current)
    }

    fun updateQuote(id: Long, category: CategoryType, text: String) {
        val current = loadQuotes().toMutableList()
        val index = current.indexOfFirst { it.id == id }
        if (index >= 0) {
            current[index] = CustomQuote(
                id = id,
                category = category,
                text = text.trim(),
                updatedAt = System.currentTimeMillis()
            )
            saveQuotes(current)
        }
    }

    fun deleteQuote(id: Long) {
        val current = loadQuotes().toMutableList()
        if (current.removeAll { it.id == id }) {
            saveQuotes(current)
        }
    }

    fun restoreQuote(quote: CustomQuote) {
        val current = loadQuotes().toMutableList()
        if (current.none { it.id == quote.id }) {
            current.add(0, quote)
            saveQuotes(current)
        }
    }

    fun importQuotes(incoming: List<CustomQuote>): Int {
        if (incoming.isEmpty()) return 0
        val current = loadQuotes().toMutableList()
        val existingSignatures = current.map { "${it.category.name}::${it.text.trim()}" }.toMutableSet()
        val existingIds = current.map { it.id }.toMutableSet()
        var addedCount = 0

        incoming.forEach { quote ->
            val cleanText = quote.text.trim()
            val signature = "${quote.category.name}::$cleanText"
            if (cleanText.isNotBlank() && existingSignatures.add(signature)) {
                var assignedId = if (quote.id > 0L) quote.id else System.currentTimeMillis()
                while (!existingIds.add(assignedId)) {
                    assignedId++
                }
                val updatedAt = if (quote.updatedAt > 0L) quote.updatedAt else assignedId
                current.add(
                    CustomQuote(
                        id = assignedId,
                        category = quote.category,
                        text = cleanText,
                        updatedAt = updatedAt
                    )
                )
                addedCount++
            }
        }

        if (addedCount > 0) {
            saveQuotes(current)
        }
        return addedCount
    }

    private fun loadQuotes(): List<CustomQuote> {
        val rawJson = prefs.getString(KEY_CUSTOM_QUOTES_JSON, null) ?: return emptyList()
        val result = mutableListOf<CustomQuote>()
        try {
            val array = JSONArray(rawJson)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optLong(JSON_ID, 0L)
                val category = CategoryType.fromName(obj.optString(JSON_CATEGORY))
                val text = obj.optString(JSON_TEXT, "")
                val updatedAt = obj.optLong(JSON_UPDATED_AT, 0L)
                if (id > 0L && text.isNotBlank()) {
                    result.add(
                        CustomQuote(
                            id = id,
                            category = category,
                            text = text,
                            updatedAt = updatedAt
                        )
                    )
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return result
    }

    private fun saveQuotes(items: List<CustomQuote>) {
        val array = JSONArray()
        items.forEach { quote ->
            val obj = JSONObject().apply {
                put(JSON_ID, quote.id)
                put(JSON_CATEGORY, quote.category.name)
                put(JSON_TEXT, quote.text)
                put(JSON_UPDATED_AT, quote.updatedAt)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_CUSTOM_QUOTES_JSON, array.toString()).apply()
    }

    companion object {
        private const val PREF_NAME = "kumpulan_pantun_prefs"
        private const val KEY_CUSTOM_QUOTES_JSON = "custom_quotes_json"
        private const val JSON_ID = "id"
        private const val JSON_CATEGORY = "category"
        private const val JSON_TEXT = "text"
        private const val JSON_UPDATED_AT = "updated_at"
    }
}
