package com.contoh.kumpulanpantun.utils

import android.content.res.Configuration
import android.content.res.Resources
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.bottomsheet.BottomSheetDialog

object EdgeToEdgeHelper {

    internal fun shouldUseLightSystemBarIcons(uiMode: Int): Boolean {
        return (uiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES
    }

    internal fun computeFragmentImeBottomPadding(
        imeBottomInset: Int,
        bottomChromeHeight: Int
    ): Int {
        if (imeBottomInset <= 0) return 0
        return (imeBottomInset - bottomChromeHeight.coerceAtLeast(0)).coerceAtLeast(0)
    }

    fun syncSystemBarAppearance(window: Window, resources: Resources) {
        val useLightBars = shouldUseLightSystemBarIcons(resources.configuration.uiMode)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = useLightBars
            isAppearanceLightNavigationBars = useLightBars
        }
    }

    fun configureBottomSheetEdgeToEdge(
        dialog: BottomSheetDialog,
        contentRoot: View,
        scrollableContent: View? = null,
        includeIme: Boolean = false,
        applyTopInsetWhenExpanded: Boolean = false
    ) {
        dialog.window?.let { window ->
            WindowCompat.enableEdgeToEdge(window)
            syncSystemBarAppearance(window, contentRoot.resources)
        }

        val baseRootLeft = contentRoot.paddingLeft
        val baseRootTop = contentRoot.paddingTop
        val baseRootRight = contentRoot.paddingRight
        val baseRootBottom = contentRoot.paddingBottom

        val baseScrollLeft = scrollableContent?.paddingLeft ?: 0
        val baseScrollTop = scrollableContent?.paddingTop ?: 0
        val baseScrollRight = scrollableContent?.paddingRight ?: 0
        val baseScrollBottom = scrollableContent?.paddingBottom ?: 0

        if (scrollableContent is ViewGroup) {
            scrollableContent.clipToPadding = false
        }

        val targetTypes = if (includeIme) {
            WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or
                WindowInsetsCompat.Type.ime()
        } else {
            WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout()
        }

        ViewCompat.setOnApplyWindowInsetsListener(contentRoot) { _, windowInsets ->
            val horizontalInsets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val bottomInsets = windowInsets.getInsets(targetTypes)

            if (scrollableContent != null) {
                contentRoot.updatePadding(
                    left = baseRootLeft + horizontalInsets.left,
                    top = if (applyTopInsetWhenExpanded) baseRootTop + horizontalInsets.top else baseRootTop,
                    right = baseRootRight + horizontalInsets.right,
                    bottom = baseRootBottom
                )
                scrollableContent.updatePadding(
                    left = baseScrollLeft,
                    top = baseScrollTop,
                    right = baseScrollRight,
                    bottom = baseScrollBottom + bottomInsets.bottom
                )
            } else {
                contentRoot.updatePadding(
                    left = baseRootLeft + horizontalInsets.left,
                    top = if (applyTopInsetWhenExpanded) baseRootTop + horizontalInsets.top else baseRootTop,
                    right = baseRootRight + horizontalInsets.right,
                    bottom = baseRootBottom + bottomInsets.bottom
                )
            }
            windowInsets
        }

        contentRoot.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                ViewCompat.requestApplyInsets(v)
            }

            override fun onViewDetachedFromWindow(v: View) = Unit
        })
        if (contentRoot.isAttachedToWindow) {
            ViewCompat.requestApplyInsets(contentRoot)
        }
    }
}
