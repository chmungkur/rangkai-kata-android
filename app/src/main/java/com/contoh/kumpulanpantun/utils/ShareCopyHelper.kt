package com.contoh.kumpulanpantun.utils

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.databinding.BottomSheetShareOptionsBinding
import com.contoh.kumpulanpantun.databinding.DialogImagePreviewBinding
import com.contoh.kumpulanpantun.model.CardTheme
import com.contoh.kumpulanpantun.preferences.AppPreferences
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.snackbar.Snackbar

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

        if (rootView != null) {
            Snackbar.make(rootView, R.string.msg_copied, Snackbar.LENGTH_SHORT).apply {
                if (snackbarAnchor != null) {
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
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED

        val appPrefs = AppPreferences(context)
        var selectedTheme = appPrefs.getCardTheme()
        var selectedRatio = CardAspectRatio.fromName(appPrefs.getImageAspectRatioName())
        var authorName = appPrefs.getAuthorWatermark()
        var currentBitmap: Bitmap? = null

        previewBinding.etPreviewAuthor.setText(authorName)

        fun renderPreview() {
            val oldBitmap = currentBitmap
            val newBitmap = QuoteImageRenderer.renderPreviewBitmap(
                context = context,
                categoryTitle = categoryTitle,
                quoteText = text,
                cardTheme = selectedTheme,
                aspectRatio = selectedRatio,
                authorName = authorName
            )
            currentBitmap = newBitmap
            previewBinding.ivPreviewCard.setImageBitmap(newBitmap)
            oldBitmap?.recycle()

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
            authorName = editable?.toString().orEmpty()
            appPrefs.setAuthorWatermark(authorName)
            renderPreview()
        }

        previewBinding.btnSaveImageGallery.setOnClickListener {
            val result = QuoteImageRenderer.saveToGallery(
                context = context,
                categoryTitle = categoryTitle,
                quoteText = text,
                cardTheme = selectedTheme,
                aspectRatio = selectedRatio,
                authorName = authorName
            )
            when (result) {
                SaveGalleryResult.SUCCESS -> {
                    dialog.dismiss()
                    showFeedback(context, rootView, snackbarAnchor, R.string.msg_saved_gallery)
                }
                SaveGalleryResult.PERMISSION_REQUIRED -> {
                    if (context is Activity) {
                        ActivityCompat.requestPermissions(
                            context,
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
                SaveGalleryResult.ERROR -> {
                    Toast.makeText(
                        context,
                        R.string.msg_save_gallery_error,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        previewBinding.btnShareImageNow.setOnClickListener {
            dialog.dismiss()
            shareAsImage(
                context = context,
                categoryTitle = categoryTitle,
                text = text,
                cardTheme = selectedTheme,
                aspectRatio = selectedRatio,
                authorName = authorName,
                rootView = rootView,
                snackbarAnchor = snackbarAnchor
            )
        }

        dialog.setOnDismissListener {
            previewBinding.ivPreviewCard.setImageDrawable(null)
            currentBitmap?.recycle()
            currentBitmap = null
        }

        renderPreview()
        dialog.show()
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
        context.startActivity(chooser)
    }

    fun shareAsImage(
        context: Context,
        categoryTitle: String,
        text: String,
        cardTheme: CardTheme = AppPreferences(context).getCardTheme(),
        aspectRatio: CardAspectRatio = CardAspectRatio.fromName(AppPreferences(context).getImageAspectRatioName()),
        authorName: String = AppPreferences(context).getAuthorWatermark(),
        rootView: View? = null,
        snackbarAnchor: View? = null
    ) {
        val uri = QuoteImageRenderer.renderAndSaveShareUri(
            context = context,
            categoryTitle = categoryTitle,
            quoteText = text,
            cardTheme = cardTheme,
            aspectRatio = aspectRatio,
            authorName = authorName
        )

        if (uri == null) {
            if (rootView != null) {
                Snackbar.make(rootView, R.string.msg_share_image_error, Snackbar.LENGTH_SHORT).apply {
                    if (snackbarAnchor != null) {
                        anchorView = snackbarAnchor
                    }
                }.show()
            } else {
                Toast.makeText(context, R.string.msg_share_image_error, Toast.LENGTH_SHORT).show()
            }
            return
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(
            shareIntent,
            context.getString(R.string.msg_share_image_chooser)
        )
        context.startActivity(chooser)
    }

    private fun showFeedback(
        context: Context,
        rootView: View?,
        snackbarAnchor: View?,
        messageRes: Int
    ) {
        if (rootView != null) {
            Snackbar.make(rootView, messageRes, Snackbar.LENGTH_SHORT).apply {
                if (snackbarAnchor != null) {
                    anchorView = snackbarAnchor
                }
            }.show()
        } else {
            Toast.makeText(context, messageRes, Toast.LENGTH_SHORT).show()
        }
    }

    private const val REQ_WRITE_STORAGE = 204
}
