package com.contoh.kumpulanpantun.utils

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import com.contoh.kumpulanpantun.MainActivity
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.databinding.BottomSheetShareOptionsBinding
import com.contoh.kumpulanpantun.databinding.DialogImagePreviewBinding
import com.contoh.kumpulanpantun.model.CardTheme
import com.contoh.kumpulanpantun.preferences.AppPreferences
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

object ShareCopyHelper {

    fun copyToClipboard(
        context: Context,
        rootView: View?,
        text: String,
        snackbarAnchor: View? = null
    ) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(context.getString(R.string.share_clip_label), text)
        clipboard.setPrimaryClip(clip)

        if (rootView != null && rootView.isAttachedToWindow) {
            Snackbar.make(rootView, R.string.msg_copied, Snackbar.LENGTH_SHORT).apply {
                if (snackbarAnchor != null && snackbarAnchor.isAttachedToWindow) {
                    anchorView = snackbarAnchor
                }
            }.show()
        } else {
            Toast.makeText(context, R.string.msg_copied, Toast.LENGTH_SHORT).show()
        }
    }

    fun showShareOptionsSheet(
        context: Context,
        categoryTitle: String,
        text: String,
        rootView: View? = null,
        snackbarAnchor: View? = null
    ) {
        val dialog = BottomSheetDialog(context)
        val sheetBinding = BottomSheetShareOptionsBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(sheetBinding.root)
        EdgeToEdgeHelper.configureBottomSheetEdgeToEdge(
            dialog = dialog,
            contentRoot = sheetBinding.root
        )

        sheetBinding.optionShareText.setOnClickListener {
            dialog.dismiss()
            shareText(context, categoryTitle, text)
        }

        sheetBinding.optionShareImage.setOnClickListener {
            dialog.dismiss()
            showImagePreviewSheet(context, categoryTitle, text, rootView, snackbarAnchor)
        }

        dialog.show()
    }

    fun showImagePreviewSheet(
        context: Context,
        categoryTitle: String,
        text: String,
        rootView: View? = null,
        snackbarAnchor: View? = null
    ) {
        val dialog = BottomSheetDialog(context)
        val previewBinding = DialogImagePreviewBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(previewBinding.root)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        EdgeToEdgeHelper.configureBottomSheetEdgeToEdge(
            dialog = dialog,
            contentRoot = previewBinding.root,
            includeIme = true,
            applyTopInsetWhenExpanded = !dialog.edgeToEdgeEnabled
        )

        val appPrefs = AppPreferences(context)
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        var selectedTheme = appPrefs.getCardTheme()
        var selectedRatio = CardAspectRatio.fromName(appPrefs.getImageAspectRatioName())
        var authorName = appPrefs.getAuthorWatermark()
        var effectConfig = StudioEffectConfig.fromPreferences(appPrefs)
        var currentBitmap: Bitmap? = null
        var renderJob: Job? = null
        var debounceJob: Job? = null
        var isExportBusy = false

        previewBinding.etPreviewAuthor.setText(authorName)
        previewBinding.sliderEffectIntensity.value = effectConfig.intensityPercent.toFloat()

        fun persistEffectConfig() {
            appPrefs.setStudioStyleName(effectConfig.style.name)
            appPrefs.setStudioEffectsMask(effectConfig.toMask())
            appPrefs.setStudioEffectIntensity(effectConfig.intensityPercent)
        }

        fun updateSelectionUi() {
            val activeText = ContextCompat.getColor(context, R.color.card_text_light)
            val inactiveText = ContextCompat.getColor(context, R.color.text_secondary)

            listOf(
                CardAspectRatio.POST_4_5 to previewBinding.btnRatioPost,
                CardAspectRatio.STORY_9_16 to previewBinding.btnRatioStory
            ).forEach { (ratio, btn) ->
                if (ratio == selectedRatio) {
                    btn.setBackgroundResource(R.drawable.bg_category_active)
                    btn.setTextColor(activeText)
                } else {
                    btn.setBackgroundResource(R.drawable.bg_category_inactive)
                    btn.setTextColor(inactiveText)
                }
            }

            listOf(
                StudioStyle.ROMANTIC to previewBinding.btnStyleRomantic,
                StudioStyle.CLASSIC to previewBinding.btnStyleClassic,
                StudioStyle.ELEGANT to previewBinding.btnStyleElegant,
                StudioStyle.MINIMALIST to previewBinding.btnStyleMinimalist,
                StudioStyle.ARTISTIC to previewBinding.btnStyleArtistic
            ).forEach { (style, btn) ->
                if (style == effectConfig.style) {
                    btn.setBackgroundResource(R.drawable.bg_category_active)
                    btn.setTextColor(activeText)
                } else {
                    btn.setBackgroundResource(R.drawable.bg_category_inactive)
                    btn.setTextColor(inactiveText)
                }
            }

            listOf(
                effectConfig.softGlow to previewBinding.btnEffectGlow,
                effectConfig.borderFrame to previewBinding.btnEffectFrame,
                effectConfig.vignetteAndTexture to previewBinding.btnEffectTexture,
                effectConfig.ornaments to previewBinding.btnEffectOrnament,
                effectConfig.textDepth to previewBinding.btnEffectTextDepth
            ).forEach { (enabled, btn) ->
                if (enabled) {
                    btn.setBackgroundResource(R.drawable.bg_category_active)
                    btn.setTextColor(activeText)
                } else {
                    btn.setBackgroundResource(R.drawable.bg_category_inactive)
                    btn.setTextColor(inactiveText)
                }
            }

            previewBinding.tvIntensityValue.text = context.getString(
                R.string.studio_intensity_format,
                effectConfig.intensityPercent
            )

            val options: List<Triple<CardTheme, LinearLayout, TextView>> = listOf(
                Triple(CardTheme.LAVENDER, previewBinding.btnPreviewLavender, previewBinding.tvPreviewLavender),
                Triple(CardTheme.SUNSET, previewBinding.btnPreviewSunset, previewBinding.tvPreviewSunset),
                Triple(CardTheme.OCEAN, previewBinding.btnPreviewOcean, previewBinding.tvPreviewOcean),
                Triple(CardTheme.MIDNIGHT, previewBinding.btnPreviewMidnight, previewBinding.tvPreviewMidnight)
            )
            options.forEach { (theme, container, label) ->
                if (theme == selectedTheme) {
                    container.setBackgroundResource(R.drawable.bg_category_active)
                    label.setTextColor(activeText)
                } else {
                    container.setBackgroundResource(R.drawable.bg_category_inactive)
                    label.setTextColor(inactiveText)
                }
            }
        }

        fun renderPreview() {
            updateSelectionUi()
            val themeSnapshot = selectedTheme
            val ratioSnapshot = selectedRatio
            val authorSnapshot = authorName
            val effectSnapshot = effectConfig

            renderJob?.cancel()
            renderJob = scope.launch {
                val newBitmap = withContext(Dispatchers.Default) {
                    QuoteImageRenderer.renderPreviewBitmap(
                        context = appContext,
                        categoryTitle = categoryTitle,
                        quoteText = text,
                        cardTheme = themeSnapshot,
                        aspectRatio = ratioSnapshot,
                        authorName = authorSnapshot,
                        effectConfig = effectSnapshot
                    )
                }
                if (!dialog.isShowing) {
                    newBitmap.recycle()
                    return@launch
                }
                val oldBitmap = currentBitmap
                currentBitmap = newBitmap
                previewBinding.ivPreviewCard.setImageBitmap(newBitmap)
                oldBitmap?.recycle()
            }
        }

        fun scheduleDebouncedPreview(delayMs: Long) {
            updateSelectionUi()
            debounceJob?.cancel()
            debounceJob = scope.launch {
                delay(delayMs)
                renderPreview()
            }
        }

        fun performSaveToGallery() {
            if (isExportBusy) return
            isExportBusy = true
            previewBinding.btnSaveImageGallery.isEnabled = false
            previewBinding.btnShareImageNow.isEnabled = false

            val themeSnapshot = selectedTheme
            val ratioSnapshot = selectedRatio
            val authorSnapshot = authorName
            val effectSnapshot = effectConfig

            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    QuoteImageRenderer.saveToGallery(
                        context = appContext,
                        categoryTitle = categoryTitle,
                        quoteText = text,
                        cardTheme = themeSnapshot,
                        aspectRatio = ratioSnapshot,
                        authorName = authorSnapshot,
                        effectConfig = effectSnapshot
                    )
                }
                isExportBusy = false
                if (dialog.isShowing) {
                    previewBinding.btnSaveImageGallery.isEnabled = true
                    previewBinding.btnShareImageNow.isEnabled = true
                }
                when (result) {
                    SaveGalleryResult.SUCCESS -> {
                        if (dialog.isShowing) dialog.dismiss()
                        showFeedback(context, rootView, snackbarAnchor, R.string.msg_saved_gallery)
                    }
                    SaveGalleryResult.PERMISSION_REQUIRED -> {
                        val hostActivity = findActivity(context)
                        if (hostActivity is MainActivity) {
                            hostActivity.requestLegacyStoragePermission { granted ->
                                if (granted) {
                                    performSaveToGallery()
                                } else {
                                    Toast.makeText(
                                        context,
                                        R.string.msg_storage_permission_required,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        } else {
                            if (hostActivity != null) {
                                ActivityCompat.requestPermissions(
                                    hostActivity,
                                    arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                                    REQ_WRITE_STORAGE
                                )
                            }
                            Toast.makeText(
                                context,
                                R.string.msg_storage_permission_required,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    SaveGalleryResult.ERROR -> {
                        Toast.makeText(
                            context,
                            R.string.msg_save_gallery_error,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }

        previewBinding.btnRatioPost.setOnClickListener {
            selectedRatio = CardAspectRatio.POST_4_5
            appPrefs.setImageAspectRatioName(selectedRatio.name)
            renderPreview()
        }
        previewBinding.btnRatioStory.setOnClickListener {
            selectedRatio = CardAspectRatio.STORY_9_16
            appPrefs.setImageAspectRatioName(selectedRatio.name)
            renderPreview()
        }

        listOf(
            previewBinding.btnStyleRomantic to StudioStyle.ROMANTIC,
            previewBinding.btnStyleClassic to StudioStyle.CLASSIC,
            previewBinding.btnStyleElegant to StudioStyle.ELEGANT,
            previewBinding.btnStyleMinimalist to StudioStyle.MINIMALIST,
            previewBinding.btnStyleArtistic to StudioStyle.ARTISTIC
        ).forEach { (btn, style) ->
            btn.setOnClickListener {
                if (effectConfig.style != style) {
                    effectConfig = effectConfig.copy(style = style)
                    persistEffectConfig()
                    renderPreview()
                }
            }
        }

        previewBinding.btnEffectGlow.setOnClickListener {
            effectConfig = effectConfig.copy(softGlow = !effectConfig.softGlow)
            persistEffectConfig()
            renderPreview()
        }
        previewBinding.btnEffectFrame.setOnClickListener {
            effectConfig = effectConfig.copy(borderFrame = !effectConfig.borderFrame)
            persistEffectConfig()
            renderPreview()
        }
        previewBinding.btnEffectTexture.setOnClickListener {
            effectConfig = effectConfig.copy(vignetteAndTexture = !effectConfig.vignetteAndTexture)
            persistEffectConfig()
            renderPreview()
        }
        previewBinding.btnEffectOrnament.setOnClickListener {
            effectConfig = effectConfig.copy(ornaments = !effectConfig.ornaments)
            persistEffectConfig()
            renderPreview()
        }
        previewBinding.btnEffectTextDepth.setOnClickListener {
            effectConfig = effectConfig.copy(textDepth = !effectConfig.textDepth)
            persistEffectConfig()
            renderPreview()
        }

        previewBinding.sliderEffectIntensity.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            val updated = value.roundToInt().coerceIn(0, 100)
            if (updated != effectConfig.intensityPercent) {
                effectConfig = effectConfig.copy(intensityPercent = updated)
                persistEffectConfig()
                scheduleDebouncedPreview(75L)
            }
        }

        previewBinding.btnPreviewLavender.setOnClickListener {
            selectedTheme = CardTheme.LAVENDER
            renderPreview()
        }
        previewBinding.btnPreviewSunset.setOnClickListener {
            selectedTheme = CardTheme.SUNSET
            renderPreview()
        }
        previewBinding.btnPreviewOcean.setOnClickListener {
            selectedTheme = CardTheme.OCEAN
            renderPreview()
        }
        previewBinding.btnPreviewMidnight.setOnClickListener {
            selectedTheme = CardTheme.MIDNIGHT
            renderPreview()
        }

        previewBinding.etPreviewAuthor.doAfterTextChanged { editable ->
            val updated = editable?.toString().orEmpty()
            if (updated == authorName) return@doAfterTextChanged
            authorName = updated
            appPrefs.setAuthorWatermark(authorName)
            scheduleDebouncedPreview(180L)
        }

        previewBinding.btnSaveImageGallery.setOnClickListener {
            performSaveToGallery()
        }

        previewBinding.btnShareImageNow.setOnClickListener {
            if (isExportBusy) return@setOnClickListener
            isExportBusy = true
            previewBinding.btnSaveImageGallery.isEnabled = false
            previewBinding.btnShareImageNow.isEnabled = false

            val themeSnapshot = selectedTheme
            val ratioSnapshot = selectedRatio
            val authorSnapshot = authorName
            val effectSnapshot = effectConfig

            scope.launch {
                val uri = withContext(Dispatchers.IO) {
                    QuoteImageRenderer.renderAndSaveShareUri(
                        context = appContext,
                        categoryTitle = categoryTitle,
                        quoteText = text,
                        cardTheme = themeSnapshot,
                        aspectRatio = ratioSnapshot,
                        authorName = authorSnapshot,
                        effectConfig = effectSnapshot
                    )
                }
                isExportBusy = false
                if (dialog.isShowing) {
                    dialog.dismiss()
                }
                launchImageShareChooser(context, uri, text, rootView, snackbarAnchor)
            }
        }

        dialog.setOnDismissListener {
            debounceJob?.cancel()
            renderJob?.cancel()
            scope.cancel()
            previewBinding.ivPreviewCard.setImageDrawable(null)
            currentBitmap?.recycle()
            currentBitmap = null
        }

        dialog.show()
        renderPreview()
    }

    fun shareText(context: Context, categoryTitle: String, text: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, categoryTitle)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(
            shareIntent,
            context.getString(R.string.msg_share_chooser)
        )
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.msg_share_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchImageShareChooser(
        context: Context,
        uri: android.net.Uri?,
        text: String,
        rootView: View?,
        snackbarAnchor: View?
    ) {
        val hostActivity = findActivity(context)
        if (hostActivity != null && (hostActivity.isFinishing || hostActivity.isDestroyed)) {
            return
        }
        if (uri == null) {
            showFeedback(context, rootView, snackbarAnchor, R.string.msg_share_image_error)
            return
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(
            shareIntent,
            context.getString(R.string.msg_share_image_chooser)
        )
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            showFeedback(context, rootView, snackbarAnchor, R.string.msg_share_error)
        }
    }

    private tailrec fun findActivity(context: Context?): Activity? {
        return when (context) {
            is Activity -> context
            is ContextWrapper -> findActivity(context.baseContext)
            else -> null
        }
    }

    private fun showFeedback(
        context: Context,
        rootView: View?,
        snackbarAnchor: View?,
        messageRes: Int
    ) {
        if (rootView != null && rootView.isAttachedToWindow) {
            Snackbar.make(rootView, messageRes, Snackbar.LENGTH_SHORT).apply {
                if (snackbarAnchor != null && snackbarAnchor.isAttachedToWindow) {
                    anchorView = snackbarAnchor
                }
            }.show()
        } else {
            Toast.makeText(context, messageRes, Toast.LENGTH_SHORT).show()
        }
    }

    private const val REQ_WRITE_STORAGE = 204
}
