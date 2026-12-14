package com.contoh.kumpulanpantun.utils

import com.contoh.kumpulanpantun.data.ContentRepository
import com.contoh.kumpulanpantun.model.CategoryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentAndFormattingTest {

    @Test
    fun `all 4 categories contain 500 unique positive-id non-blank quotes totaling 2000`() {
        assertEquals(2000, ContentRepository.getTotalCount())
        CategoryType.entries.forEach { category ->
            val items = ContentRepository.getItemsByCategory(category)
            assertEquals(500, items.size)
            assertEquals(500, items.map { it.id }.toSet().size)
            assertTrue(items.all { it.id > 0 && it.text.isNotBlank() })
        }
    }

    @Test
    fun `daily quote lookup handles zero positive and negative offsets safely`() {
        val zero = ContentRepository.getDailyQuoteItem(0)
        val next = ContentRepository.getDailyQuoteItem(1)
        val neg = ContentRepository.getDailyQuoteItem(-1)
        val wrap = ContentRepository.getDailyQuoteItem(2000)

        assertTrue(zero.item.id > 0)
        assertTrue(next.item.id > 0)
        assertTrue(neg.item.id > 0)
        assertEquals(zero, wrap)
    }

    @Test
    fun `quote formatter preserves explicit stanza newlines and trims whitespace`() {
        val raw = "  Baris satu,  \r\n\r\n Baris dua.\n\n\nBaris tiga, \nBaris empat.  "
        val formatted = QuoteTextFormatter.format(raw)
        assertEquals("Baris satu,\n\nBaris dua.\n\nBaris tiga,\nBaris empat.", formatted)
    }

    @Test
    fun `four-line pantun stanza detector matches all 500 pantuns and rejects single or double-spaced text`() {
        val pantunItems = ContentRepository.getItemsByCategory(CategoryType.PANTUN)
        assertTrue(
            pantunItems.all { item ->
                QuoteTextFormatter.isFourLinePantunStructure(QuoteTextFormatter.format(item.text))
            }
        )
        assertFalse(QuoteTextFormatter.isFourLinePantunStructure(""))
        assertFalse(QuoteTextFormatter.isFourLinePantunStructure("Satu baris kata bijak."))
        assertFalse(QuoteTextFormatter.isFourLinePantunStructure("Baris 1\nBaris 2\n\nBaris 3\nBaris 4"))
    }

    @Test
    fun `studio renderer initial font size scales cleanly by length and aspect ratio`() {
        val shortPost = QuoteImageRenderer.computeInitialFontSize(45, 1, isStory = false)
        val mediumPost = QuoteImageRenderer.computeInitialFontSize(96, 4, isStory = false)
        val longPost = QuoteImageRenderer.computeInitialFontSize(145, 4, isStory = false)
        val shortStory = QuoteImageRenderer.computeInitialFontSize(45, 1, isStory = true)

        assertTrue(shortPost > mediumPost)
        assertTrue(mediumPost > longPost)
        assertTrue(shortStory > shortPost)
    }

    @Test
    fun `studio badge label applies classic uppercase and preserves casing for other styles`() {
        assertEquals("KATA MUTIARA", QuoteImageRenderer.formatBadgeLabel(" Kata Mutiara ", StudioStyle.CLASSIC))
        assertEquals("Kata Mutiara", QuoteImageRenderer.formatBadgeLabel(" Kata Mutiara ", StudioStyle.ELEGANT))
        assertEquals("Pantun", QuoteImageRenderer.formatBadgeLabel("Pantun", StudioStyle.ROMANTIC))
    }

    @Test
    fun `studio effect config bitmask preserves all 5 visual effect toggles`() {
        val config = StudioEffectConfig(
            style = StudioStyle.ROMANTIC,
            softGlow = true,
            borderFrame = false,
            vignetteAndTexture = true,
            ornaments = false,
            textDepth = true,
            intensityPercent = 80
        )
        val mask = config.toMask()
        assertEquals(0b10101, mask)
    }

    @Test
    fun `studio visible line computation uses actual line bottoms and clamps to minimum one line`() {
        val bottoms = intArrayOf(60, 120, 165, 225, 285)
        assertEquals(3, QuoteImageRenderer.computeMaxVisibleLines(bottoms, availableHeight = 180))
        assertEquals(5, QuoteImageRenderer.computeMaxVisibleLines(bottoms, availableHeight = 300))
        assertEquals(1, QuoteImageRenderer.computeMaxVisibleLines(bottoms, availableHeight = 40))
        assertEquals(1, QuoteImageRenderer.computeMaxVisibleLines(intArrayOf(), availableHeight = 100))
    }
}
