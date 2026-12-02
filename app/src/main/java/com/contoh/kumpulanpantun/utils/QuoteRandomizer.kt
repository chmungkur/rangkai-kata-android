package com.contoh.kumpulanpantun.utils

import com.contoh.kumpulanpantun.data.ContentRepository
import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.model.ContentItem

class QuoteRandomizer {

    private val shuffledQueues: MutableMap<CategoryType, ArrayDeque<ContentItem>> = mutableMapOf()
    private val historyLists: MutableMap<CategoryType, MutableList<ContentItem>> = mutableMapOf()
    private val historyIndices: MutableMap<CategoryType, Int> = mutableMapOf()
    private val roundShownCounts: MutableMap<CategoryType, Int> = mutableMapOf()

    fun nextItem(category: CategoryType): ContentItem {
        val allItems = ContentRepository.getItemsByCategory(category)
        if (allItems.isEmpty()) {
            return ContentItem(0, "")
        }

        val history = historyLists.getOrPut(category) { mutableListOf() }
        val currentIdx = historyIndices[category] ?: -1

        if (currentIdx + 1 < history.size) {
            val nextIdx = currentIdx + 1
            historyIndices[category] = nextIdx
            return history[nextIdx]
        }

        val queue = shuffledQueues.getOrPut(category) { ArrayDeque() }
        if (queue.isEmpty()) {
            refillAndShuffleQueue(category, allItems, queue)
            roundShownCounts[category] = 0
        }

        val next = queue.removeFirst()
        history.add(next)
        if (history.size > MAX_HISTORY_SIZE) {
            history.removeAt(0)
        }
        historyIndices[category] = history.lastIndex
        roundShownCounts[category] = (roundShownCounts[category] ?: 0) + 1
        return next
    }

    fun randomItem(category: CategoryType): ContentItem {
        val allItems = ContentRepository.getItemsByCategory(category)
        if (allItems.isEmpty()) {
            return ContentItem(0, "")
        }

        val history = historyLists.getOrPut(category) { mutableListOf() }
        val currentIdx = historyIndices[category] ?: -1

        // Hapus riwayat maju agar pilihan acak menjadi posisi terbaru.
        if (currentIdx >= 0 && currentIdx < history.lastIndex) {
            history.subList(currentIdx + 1, history.size).clear()
        }

        val queue = shuffledQueues.getOrPut(category) { ArrayDeque() }
        if (queue.isEmpty()) {
            refillAndShuffleQueue(category, allItems, queue)
            roundShownCounts[category] = 0
        }

        val next = queue.removeFirst()
        history.add(next)

        if (history.size > MAX_HISTORY_SIZE) {
            history.removeAt(0)
        }

        historyIndices[category] = history.lastIndex
        roundShownCounts[category] = (roundShownCounts[category] ?: 0) + 1

        return next
    }

    fun previousItem(category: CategoryType): ContentItem? {
        val history = historyLists[category] ?: return null
        val currentIdx = historyIndices[category] ?: return null
        if (currentIdx <= 0) return null

        val prevIdx = currentIdx - 1
        historyIndices[category] = prevIdx
        return history[prevIdx]
    }

    fun canGoPrevious(category: CategoryType): Boolean {
        val currentIdx = historyIndices[category] ?: 0
        return currentIdx > 0
    }

    fun selectSpecificItem(category: CategoryType, item: ContentItem): ContentItem {
        val history = historyLists.getOrPut(category) { mutableListOf() }
        val currentIdx = historyIndices[category] ?: -1
        if (currentIdx >= 0 && currentIdx < history.lastIndex) {
            history.subList(currentIdx + 1, history.size).clear()
        }
        if (history.lastOrNull()?.id != item.id) {
            history.add(item)
            if (history.size > MAX_HISTORY_SIZE) {
                history.removeAt(0)
            }
        }
        historyIndices[category] = history.lastIndex
        return item
    }

    fun getCurrentOrNext(category: CategoryType): ContentItem {
        val history = historyLists[category]
        val idx = historyIndices[category]
        if (history != null && idx != null && idx in history.indices) {
            return history[idx]
        }
        return nextItem(category)
    }

    fun getRoundProgress(category: CategoryType): Pair<Int, Int> {
        val total = ContentRepository.getItemsByCategory(category).size
        val current = (roundShownCounts[category] ?: 1).coerceIn(1, total.coerceAtLeast(1))
        return current to total
    }

    fun restoreCurrentItem(category: CategoryType, itemId: Int) {
        val item = ContentRepository.getItemsByCategory(category).firstOrNull { it.id == itemId }
        if (item != null) {
            val history = historyLists.getOrPut(category) { mutableListOf() }
            if (history.isEmpty()) {
                history.add(item)
                historyIndices[category] = 0
                roundShownCounts[category] = 1
            } else {
                val existingIndex = history.indexOfLast { it.id == itemId }
                if (existingIndex >= 0) {
                    historyIndices[category] = existingIndex
                } else {
                    history.add(item)
                    historyIndices[category] = history.lastIndex
                }
            }
        }
    }

    private fun refillAndShuffleQueue(
        category: CategoryType,
        allItems: List<ContentItem>,
        queue: ArrayDeque<ContentItem>
    ) {
        val shuffled = allItems.shuffled().toMutableList()
        val lastItem = historyLists[category]?.lastOrNull()

        if (lastItem != null && shuffled.size > 1 && shuffled.first().id == lastItem.id) {
            val swapIndex = (1 until shuffled.size).random()
            val temp = shuffled[0]
            shuffled[0] = shuffled[swapIndex]
            shuffled[swapIndex] = temp
        }

        queue.clear()
        queue.addAll(shuffled)
    }

    companion object {
        private const val MAX_HISTORY_SIZE = 500
    }
}
