package com.contoh.kumpulanpantun.utils

import com.contoh.kumpulanpantun.data.ContentRepository
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.model.ContentItem

interface ReadingHistoryStorage {
    fun getLastCategory(): CategoryType
    fun setLastCategory(category: CategoryType)
    fun getLastQuoteId(category: CategoryType): Int
    fun setLastQuoteId(category: CategoryType, quoteId: Int)
    fun getLastQuoteIndex(category: CategoryType): Int
    fun setLastQuoteIndex(category: CategoryType, index: Int)
}

class ReadingHistoryNavigator(
    private val storage: ReadingHistoryStorage,
    private val itemsProvider: (CategoryType) -> List<ContentItem> = ContentRepository::getItemsByCategory
) {

    private val cachedIndices: MutableMap<CategoryType, Int> = mutableMapOf()

    fun activateCategory(category: CategoryType): ContentItem {
        val items = itemsProvider(category)
        if (items.isEmpty()) return ContentItem(0, "")

        val index = resolveIndex(category, items)
        val item = items[index]
        persistPosition(category, index, item.id)
        return item
    }

    fun getCurrentItem(category: CategoryType): ContentItem {
        val items = itemsProvider(category)
        if (items.isEmpty()) return ContentItem(0, "")
        val index = resolveIndex(category, items)
        return items[index]
    }

    fun nextItem(category: CategoryType): ContentItem {
        val items = itemsProvider(category)
        if (items.isEmpty()) return ContentItem(0, "")

        val currentIdx = resolveIndex(category, items)
        val nextIdx = (currentIdx + 1) % items.size
        cachedIndices[category] = nextIdx
        val item = items[nextIdx]
        persistPosition(category, nextIdx, item.id)
        return item
    }

    fun previousItem(category: CategoryType): ContentItem? {
        val items = itemsProvider(category)
        if (items.isEmpty()) return null

        val currentIdx = resolveIndex(category, items)
        if (currentIdx <= 0) return null

        val prevIdx = currentIdx - 1
        cachedIndices[category] = prevIdx
        val item = items[prevIdx]
        persistPosition(category, prevIdx, item.id)
        return item
    }

    fun canGoPrevious(category: CategoryType): Boolean {
        val items = itemsProvider(category)
        if (items.isEmpty()) return false
        return resolveIndex(category, items) > 0
    }

    fun selectSpecificItem(category: CategoryType, itemId: Int): ContentItem? {
        if (itemId <= 0) return null
        val items = itemsProvider(category)
        val targetIndex = items.indexOfFirst { it.id == itemId }
        if (targetIndex < 0) return null

        cachedIndices[category] = targetIndex
        val item = items[targetIndex]
        persistPosition(category, targetIndex, item.id)
        return item
    }

    fun reloadCategoryFromStorage(category: CategoryType): ContentItem {
        cachedIndices.remove(category)
        val items = itemsProvider(category)
        if (items.isEmpty()) return ContentItem(0, "")
        val index = resolveIndex(category, items)
        return items[index]
    }

    fun clearCache() {
        cachedIndices.clear()
    }

    fun getProgress(category: CategoryType): Pair<Int, Int> {
        val items = itemsProvider(category)
        if (items.isEmpty()) return 0 to 0
        val index = resolveIndex(category, items)
        return (index + 1) to items.size
    }

    private fun resolveIndex(category: CategoryType, items: List<ContentItem>): Int {
        val cached = cachedIndices[category]
        if (cached != null && cached in items.indices) {
            return cached
        }

        val savedId = storage.getLastQuoteId(category)
        if (savedId > 0) {
            val foundById = items.indexOfFirst { it.id == savedId }
            if (foundById >= 0) {
                cachedIndices[category] = foundById
                return foundById
            }
        }

        val savedIndex = storage.getLastQuoteIndex(category)
        val fallbackIndex = if (savedIndex >= 0) {
            savedIndex.coerceIn(0, items.lastIndex)
        } else {
            0
        }
        cachedIndices[category] = fallbackIndex
        return fallbackIndex
    }

    private fun persistPosition(category: CategoryType, index: Int, quoteId: Int) {
        storage.setLastCategory(category)
        storage.setLastQuoteId(category, quoteId)
        storage.setLastQuoteIndex(category, index)
    }
}
