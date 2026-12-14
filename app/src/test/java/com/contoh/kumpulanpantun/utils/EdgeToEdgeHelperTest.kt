package com.contoh.kumpulanpantun.utils

import android.content.res.Configuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeToEdgeHelperTest {

    @Test
    fun `light mode uses dark system bar icons and night mode uses light system bar icons`() {
        assertTrue(EdgeToEdgeHelper.shouldUseLightSystemBarIcons(Configuration.UI_MODE_NIGHT_NO))
        assertTrue(EdgeToEdgeHelper.shouldUseLightSystemBarIcons(Configuration.UI_MODE_NIGHT_UNDEFINED))
        assertFalse(EdgeToEdgeHelper.shouldUseLightSystemBarIcons(Configuration.UI_MODE_NIGHT_YES))
    }

    @Test
    fun `fragment ime bottom padding subtracts bottom chrome safely without going negative`() {
        assertEquals(0, EdgeToEdgeHelper.computeFragmentImeBottomPadding(0, 180))
        assertEquals(0, EdgeToEdgeHelper.computeFragmentImeBottomPadding(120, 180))
        assertEquals(240, EdgeToEdgeHelper.computeFragmentImeBottomPadding(420, 180))
        assertEquals(300, EdgeToEdgeHelper.computeFragmentImeBottomPadding(300, -10))
    }
}
