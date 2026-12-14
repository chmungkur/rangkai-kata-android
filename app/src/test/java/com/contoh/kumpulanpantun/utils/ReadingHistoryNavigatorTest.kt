package com.contoh.kumpulanpantun.utils

import com.contoh.kumpulanpantun.data.ContentRepository
import com.contoh.kumpulanpantun.model.CategoryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingHistoryNavigatorTest {

    private class InMemoryReadingHistoryStorage : ReadingHistoryStorage {
        private var activeCategory: CategoryType = CategoryType.PANTUN
        private val quoteIds = mutableMapOf<CategoryType, Int>()
        private val quoteIndices = mutableMapOf<CategoryType, Int>()

        override fun getLastCategory(): CategoryType = activeCategory

        override fun setLastCategory(category: CategoryType) {
            activeCategory = category
        }

        override fun getLastQuoteId(category: CategoryType): Int = quoteIds[category] ?: -1

        override fun setLastQuoteId(category: CategoryType, quoteId: Int) {
            quoteIds[category] = quoteId
        }

        override fun getLastQuoteIndex(category: CategoryType): Int = quoteIndices[category] ?: -1

        override fun setLastQuoteIndex(category: CategoryType, index: Int) {
            quoteIndices[category] = index
        }
    }

    @Test
    fun `initial read starts sequentially at 1 and navigates deterministically without randomizing`() {
        val storage = InMemoryReadingHistoryStorage()
        val navigator = ReadingHistoryNavigator(storage)

        val first = navigator.activateCategory(CategoryType.PANTUN)
        assertEquals(1, first.id)
        assertEquals(1 to 500, navigator.getProgress(CategoryType.PANTUN))
        assertFalse(navigator.canGoPrevious(CategoryType.PANTUN))
        assertNull(navigator.previousItem(CategoryType.PANTUN))

        val second = navigator.nextItem(CategoryType.PANTUN)
        val third = navigator.nextItem(CategoryType.PANTUN)
        assertEquals(2, second.id)
        assertEquals(3, third.id)
        assertEquals(3 to 500, navigator.getProgress(CategoryType.PANTUN))
        assertTrue(navigator.canGoPrevious(CategoryType.PANTUN))

        val backToSecond = navigator.previousItem(CategoryType.PANTUN)
        assertEquals(2, backToSecond?.id)
        assertEquals(2 to 500, navigator.getProgress(CategoryType.PANTUN))
    }

    @Test
    fun `per-category history persists independently across category switches and app restarts`() {
        val storage = InMemoryReadingHistoryStorage()
        val navigatorSession1 = ReadingHistoryNavigator(storage)

        // Pantun ke #100
        navigatorSession1.activateCategory(CategoryType.PANTUN)
        repeat(99) { navigatorSession1.nextItem(CategoryType.PANTUN) }
        assertEquals(100 to 500, navigatorSession1.getProgress(CategoryType.PANTUN))
        assertEquals(100, navigatorSession1.getCurrentItem(CategoryType.PANTUN).id)

        // Gombal ke #35
        val gombalStart = navigatorSession1.activateCategory(CategoryType.GOMBAL)
        assertEquals(1, gombalStart.id)
        repeat(34) { navigatorSession1.nextItem(CategoryType.GOMBAL) }
        assertEquals(35 to 500, navigatorSession1.getProgress(CategoryType.GOMBAL))

        // Kata Mutiara ke #75
        navigatorSession1.activateCategory(CategoryType.KATA_MUTIARA)
        repeat(74) { navigatorSession1.nextItem(CategoryType.KATA_MUTIARA) }
        assertEquals(75 to 500, navigatorSession1.getProgress(CategoryType.KATA_MUTIARA))

        // Kembali ke Pantun tetap di #100 tanpa acak atau reset ke #1
        val pantunResumed = navigatorSession1.activateCategory(CategoryType.PANTUN)
        assertEquals(100, pantunResumed.id)
        assertEquals(100 to 500, navigatorSession1.getProgress(CategoryType.PANTUN))

        // Simulasi aplikasi ditutup penuh & dibuka kembali
        val navigatorSession2 = ReadingHistoryNavigator(storage)
        assertEquals(CategoryType.PANTUN, storage.getLastCategory())
        assertEquals(100, navigatorSession2.activateCategory(CategoryType.PANTUN).id)
        assertEquals(35, navigatorSession2.activateCategory(CategoryType.GOMBAL).id)
        assertEquals(75, navigatorSession2.activateCategory(CategoryType.KATA_MUTIARA).id)
        assertEquals(1, navigatorSession2.activateCategory(CategoryType.KATA_BIJAK).id)
    }

    @Test
    fun `missing saved id safely falls back to clamped saved index without crashing`() {
        val storage = InMemoryReadingHistoryStorage().apply {
            setLastQuoteId(CategoryType.KATA_BIJAK, 99999)
            setLastQuoteIndex(CategoryType.KATA_BIJAK, 19)
        }
        val navigator = ReadingHistoryNavigator(storage)

        val item = navigator.activateCategory(CategoryType.KATA_BIJAK)
        val expected = ContentRepository.getItemsByCategory(CategoryType.KATA_BIJAK)[19]
        assertEquals(expected.id, item.id)
        assertEquals(20 to 500, navigator.getProgress(CategoryType.KATA_BIJAK))
    }

    @Test
    fun `selecting specific item from search updates only target category position`() {
        val storage = InMemoryReadingHistoryStorage()
        val navigator = ReadingHistoryNavigator(storage)

        navigator.activateCategory(CategoryType.PANTUN)
        repeat(9) { navigator.nextItem(CategoryType.PANTUN) } // #10

        val selected = navigator.selectSpecificItem(CategoryType.GOMBAL, 42)
        assertEquals(42, selected?.id)
        assertEquals(42 to 500, navigator.getProgress(CategoryType.GOMBAL))
        // Pantun tidak ikut berubah
        assertEquals(10 to 500, navigator.getProgress(CategoryType.PANTUN))
    }

    @Test
    fun `clearCache forces reading updated storage state after backup restore`() {
        val storage = InMemoryReadingHistoryStorage()
        val navigator = ReadingHistoryNavigator(storage)

        navigator.activateCategory(CategoryType.PANTUN)
        repeat(4) { navigator.nextItem(CategoryType.PANTUN) } // #5
        assertEquals(5 to 500, navigator.getProgress(CategoryType.PANTUN))

        // Simulasikan restore cadangan ke storage di belakang navigator yang aktif
        storage.setLastCategory(CategoryType.GOMBAL)
        storage.setLastQuoteId(CategoryType.PANTUN, 88)
        storage.setLastQuoteIndex(CategoryType.PANTUN, 87)

        navigator.clearCache()
        val restoredItem = navigator.activateCategory(CategoryType.PANTUN)
        assertEquals(88, restoredItem.id)
        assertEquals(88 to 500, navigator.getProgress(CategoryType.PANTUN))
    }
}
