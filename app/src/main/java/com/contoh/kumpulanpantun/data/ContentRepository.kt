package com.contoh.kumpulanpantun.data

import com.contoh.kumpulanpantun.model.CategoryType
import com.contoh.kumpulanpantun.model.ContentItem
import com.contoh.kumpulanpantun.model.QuoteSearchItem
import java.util.Calendar
import java.util.Random

object ContentRepository {

    fun getItemsByCategory(category: CategoryType): List<ContentItem> {
        return when (category) {
            CategoryType.PANTUN -> PantunData.items
            CategoryType.GOMBAL -> GombalData.items
            CategoryType.KATA_MUTIARA -> KataMutiaraData.items
            CategoryType.KATA_BIJAK -> KataBijakData.items
        }
    }

    private val cachedAllSearchItems: List<QuoteSearchItem> by lazy {
        CategoryType.entries.flatMap { category ->
            getItemsByCategory(category).map { item ->
                QuoteSearchItem(category = category, item = item)
            }
        }
    }

    private val cachedInspirationCandidates: List<QuoteSearchItem> by lazy {
        listOf(CategoryType.KATA_BIJAK, CategoryType.KATA_MUTIARA).flatMap { category ->
            getItemsByCategory(category).map { item ->
                QuoteSearchItem(category = category, item = item)
            }
        }
    }

    fun getAllSearchItems(): List<QuoteSearchItem> = cachedAllSearchItems

    fun getDailyQuoteItem(offset: Int = 0): QuoteSearchItem {
        val allItems = cachedAllSearchItems
        if (allItems.isEmpty()) {
            return QuoteSearchItem(CategoryType.PANTUN, ContentItem(0, ""))
        }
        val calendar = Calendar.getInstance()
        val daySeed = calendar.get(Calendar.YEAR) * 366 + calendar.get(Calendar.DAY_OF_YEAR)
        val index = Math.floorMod(daySeed + offset, allItems.size)
        return allItems[index]
    }

    fun getDailyInspirationItem(): QuoteSearchItem {
        val candidates = cachedInspirationCandidates
        if (candidates.isEmpty()) {
            return QuoteSearchItem(CategoryType.KATA_BIJAK, ContentItem(0, ""))
        }

        val calendar = Calendar.getInstance()
        val daySeed = calendar.get(Calendar.YEAR) * 366 +
            calendar.get(Calendar.DAY_OF_YEAR)

        val random = Random(daySeed.toLong())
        return candidates[random.nextInt(candidates.size)]
    }

    fun getTotalCount(): Int {
        return CategoryType.entries.sumOf { getItemsByCategory(it).size }
    }
}
