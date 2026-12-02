package com.contoh.kumpulanpantun.utils

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.content.FileProvider
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.model.CardTheme
import com.contoh.kumpulanpantun.utils.QuoteTextFormatter
import java.io.File
import java.io.FileOutputStream

enum class SaveGalleryResult {
    SUCCESS,
    PERMISSION_REQUIRED,
    ERROR
}

enum class CardAspectRatio(val width: Int, val height: Int) {
    POST_4_5(1080, 1350),
    STORY_9_16(1080, 1920);

    companion object {
        fun fromName(name: String?): CardAspectRatio {
            return entries.firstOrNull { it.name == name } ?: POST_4_5
        }
    }
}

object QuoteImageRenderer {

    fun renderPreviewBitmap(
        context: Context,
        categoryTitle: String,
        quoteText: String,
        cardTheme: CardTheme,
        aspectRatio: CardAspectRatio = CardAspectRatio.POST_4_5,
        authorName: String = ""
    ): Bitmap {
        return renderBitmap(context, categoryTitle, quoteText, cardTheme, aspectRatio, authorName)
    }

    fun renderAndSaveShareUri(
        context: Context,
        categoryTitle: String,
        quoteText: String,
        cardTheme: CardTheme,
        aspectRatio: CardAspectRatio = CardAspectRatio.POST_4_5,
        authorName: String = ""
    ): Uri? {
        val bitmap = renderBitmap(context, categoryTitle, quoteText, cardTheme, aspectRatio, authorName)
        return try {
            val dir = File(context.cacheDir, "shared_cards").apply {
                if (!exists()) mkdirs()
            }
            val file = File(dir, "kartu_kutipan.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        } catch (_: Exception) {
            null
        } finally {
            bitmap.recycle()
        }
    }

    fun saveToGallery(
        context: Context,
        categoryTitle: String,
        quoteText: String,
        cardTheme: CardTheme,
        aspectRatio: CardAspectRatio = CardAspectRatio.POST_4_5,
        authorName: String = ""
    ): SaveGalleryResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) {
                return SaveGalleryResult.PERMISSION_REQUIRED
            }
        }

        val bitmap = renderBitmap(context, categoryTitle, quoteText, cardTheme, aspectRatio, authorName)
        val fileName = "RangkaiKata_${System.currentTimeMillis()}.png"

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/Rangkai Kata"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return SaveGalleryResult.ERROR

                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            return SaveGalleryResult.ERROR
                        }
                    } ?: return SaveGalleryResult.ERROR

                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    SaveGalleryResult.SUCCESS
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    throw e
                }
            } else {
                @Suppress("DEPRECATION")
                val picturesDir = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_PICTURES
                )
                val targetDir = File(picturesDir, "Rangkai Kata").apply {
                    if (!exists()) mkdirs()
                }
                val targetFile = File(targetDir, fileName)
                FileOutputStream(targetFile).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        return SaveGalleryResult.ERROR
                    }
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(targetFile.absolutePath),
                    arrayOf("image/png"),
                    null
                )
                SaveGalleryResult.SUCCESS
            }
        } catch (_: Exception) {
            SaveGalleryResult.ERROR
        } finally {
            bitmap.recycle()
        }
    }

    private fun renderBitmap(
        context: Context,
        categoryTitle: String,
        quoteText: String,
        cardTheme: CardTheme,
        aspectRatio: CardAspectRatio,
        authorName: String
    ): Bitmap {
        val displayQuoteText = QuoteTextFormatter.format(quoteText)
        val width = aspectRatio.width
        val height = aspectRatio.height
        val isStory = aspectRatio == CardAspectRatio.STORY_9_16

        val baseTypeface = ResourcesCompat.getFont(
            context,
            R.font.plus_jakarta_sans
        ) ?: Typeface.DEFAULT

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                width.toFloat(),
                height.toFloat(),
                intArrayOf(cardTheme.startColor, cardTheme.centerColor, cardTheme.endColor),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val decorAlpha = if (cardTheme.usesDarkText) 28 else 22
        val decorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (cardTheme.usesDarkText) cardTheme.badgeTextColor else Color.WHITE
            alpha = decorAlpha
        }
        canvas.drawCircle(width * 0.88f, height * 0.14f, 220f, decorPaint)
        canvas.drawCircle(width * 0.12f, height * 0.85f, 260f, decorPaint)

        val cardMargin = 84f
        val topMargin = if (isStory) 270f else 130f
        val bottomMargin = if (isStory) 300f else 165f
        val innerCardRect = RectF(
            cardMargin,
            topMargin,
            width - cardMargin,
            height - bottomMargin
        )

        val innerCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (cardTheme.usesDarkText) Color.argb(145, 255, 255, 255) else Color.argb(70, 12, 10, 30)
        }
        canvas.drawRoundRect(innerCardRect, 56f, 56f, innerCardPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = if (cardTheme.usesDarkText) Color.argb(60, 107, 92, 231) else Color.argb(80, 180, 170, 255)
        }
        canvas.drawRoundRect(innerCardRect, 56f, 56f, strokePaint)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardTheme.badgeBgColor
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardTheme.badgeTextColor
            textSize = 36f
            typeface = Typeface.create(baseTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val badgeTextWidth = badgeTextPaint.measureText(categoryTitle)
        val badgeWidth = badgeTextWidth + 84f
        val badgeHeight = 76f
        val badgeLeft = (width - badgeWidth) / 2f
        val badgeTop = innerCardRect.top + 68f
        val badgeRect = RectF(badgeLeft, badgeTop, badgeLeft + badgeWidth, badgeTop + badgeHeight)
        canvas.drawRoundRect(badgeRect, 38f, 38f, badgePaint)

        val badgeFontMetrics = badgeTextPaint.fontMetrics
        val badgeTextY = badgeRect.centerY() - (badgeFontMetrics.ascent + badgeFontMetrics.descent) / 2f
        canvas.drawText(categoryTitle, width / 2f, badgeTextY, badgeTextPaint)

        val textColor = if (cardTheme.usesDarkText) {
            Color.parseColor("#1F1D36")
        } else {
            Color.parseColor("#F6F4FF")
        }
        val availableTextWidth = (innerCardRect.width() - 120f).toInt()
        val availableTextHeight = (innerCardRect.bottom - (badgeRect.bottom + 80f) - 90f).toInt()

        var fontSize = if (isStory) 56f else 52f
        var layout: StaticLayout
        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            typeface = Typeface.create(baseTypeface, Typeface.BOLD)
        }

        while (true) {
            quotePaint.textSize = fontSize
            val layoutBuilder = StaticLayout.Builder.obtain(
                displayQuoteText,
                0,
                displayQuoteText.length,
                quotePaint,
                availableTextWidth
            )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(16f, 1.15f)
                .setIncludePad(false)

            layout = layoutBuilder.build()

            if (layout.height <= availableTextHeight || fontSize <= 30f) {
                break
            }
            fontSize -= 3f
        }

        val textAreaTop = badgeRect.bottom + 40f
        val textAreaBottom = innerCardRect.bottom - 50f
        val startY = textAreaTop + ((textAreaBottom - textAreaTop - layout.height) / 2f).coerceAtLeast(0f)

        canvas.save()
        canvas.translate((width - availableTextWidth) / 2f, startY)
        layout.draw(canvas)
        canvas.restore()

        val cleanAuthor = authorName.trim()
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (cardTheme.usesDarkText) Color.parseColor("#5B577A") else Color.parseColor("#CFC9F5")
            textSize = 30f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(baseTypeface, Typeface.BOLD)
        }
        val appTitle = context.getString(R.string.app_short_title)
        val footerText = if (cleanAuthor.isNotEmpty()) {
            "— $cleanAuthor  •  $appTitle"
        } else {
            "$appTitle • 100% Offline"
        }
        val footerY = if (isStory) height - 165f else height - 82f
        canvas.drawText(footerText, width / 2f, footerY, footerPaint)

        return bitmap
    }
}
