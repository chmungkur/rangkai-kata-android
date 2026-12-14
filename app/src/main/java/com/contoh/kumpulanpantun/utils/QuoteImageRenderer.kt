package com.contoh.kumpulanpantun.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.contoh.kumpulanpantun.R
import com.contoh.kumpulanpantun.model.CardTheme
import com.contoh.kumpulanpantun.preferences.AppPreferences
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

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

enum class StudioStyle {
    ROMANTIC,
    CLASSIC,
    ELEGANT,
    MINIMALIST,
    ARTISTIC;

    companion object {
        fun fromName(name: String?): StudioStyle {
            return entries.firstOrNull { it.name == name } ?: ELEGANT
        }
    }
}

data class StudioEffectConfig(
    val style: StudioStyle = StudioStyle.ELEGANT,
    val softGlow: Boolean = true,
    val borderFrame: Boolean = true,
    val vignetteAndTexture: Boolean = true,
    val ornaments: Boolean = true,
    val textDepth: Boolean = true,
    val intensityPercent: Int = AppPreferences.DEFAULT_STUDIO_INTENSITY
) {
    fun toMask(): Int {
        var mask = 0
        if (softGlow) mask = mask or BIT_GLOW
        if (borderFrame) mask = mask or BIT_FRAME
        if (vignetteAndTexture) mask = mask or BIT_TEXTURE
        if (ornaments) mask = mask or BIT_ORNAMENT
        if (textDepth) mask = mask or BIT_TEXT_DEPTH
        return mask
    }

    companion object {
        private const val BIT_GLOW = 1 shl 0
        private const val BIT_FRAME = 1 shl 1
        private const val BIT_TEXTURE = 1 shl 2
        private const val BIT_ORNAMENT = 1 shl 3
        private const val BIT_TEXT_DEPTH = 1 shl 4

        fun fromPreferences(prefs: AppPreferences): StudioEffectConfig {
            val mask = prefs.getStudioEffectsMask()
            return StudioEffectConfig(
                style = StudioStyle.fromName(prefs.getStudioStyleName()),
                softGlow = (mask and BIT_GLOW) != 0,
                borderFrame = (mask and BIT_FRAME) != 0,
                vignetteAndTexture = (mask and BIT_TEXTURE) != 0,
                ornaments = (mask and BIT_ORNAMENT) != 0,
                textDepth = (mask and BIT_TEXT_DEPTH) != 0,
                intensityPercent = prefs.getStudioEffectIntensity()
            )
        }
    }
}

object QuoteImageRenderer {

    private const val EXPORT_JPEG_QUALITY = 94
    private const val MIN_QUOTE_FONT_SIZE = 22f

    @Volatile
    private var cachedGrainTile: Bitmap? = null
    private val grainLock = Any()

    internal fun computeInitialFontSize(charCount: Int, lineCount: Int, isStory: Boolean): Float {
        return when {
            charCount <= 60 && lineCount <= 2 -> if (isStory) 62f else 58f
            charCount <= 115 && lineCount <= 4 -> if (isStory) 54f else 50f
            else -> if (isStory) 48f else 44f
        }
    }

    internal fun formatBadgeLabel(categoryTitle: String, style: StudioStyle): String {
        val clean = categoryTitle.trim()
        return if (style == StudioStyle.CLASSIC) {
            clean.uppercase(Locale.getDefault())
        } else {
            clean
        }
    }

    internal fun computeMaxVisibleLines(lineBottoms: IntArray, availableHeight: Int): Int {
        if (lineBottoms.isEmpty()) return 1
        var fitting = 0
        for (bottom in lineBottoms) {
            if (bottom <= availableHeight) {
                fitting++
            } else {
                break
            }
        }
        return max(1, fitting)
    }

    @SuppressLint("WrongConstant")
    private fun StaticLayout.Builder.applyCleanBreakStrategy(): StaticLayout.Builder {
        val strategy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            LineBreaker.BREAK_STRATEGY_HIGH_QUALITY
        } else {
            Layout.BREAK_STRATEGY_HIGH_QUALITY
        }
        return setBreakStrategy(strategy)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
    }

    fun renderPreviewBitmap(
        context: Context,
        categoryTitle: String,
        quoteText: String,
        cardTheme: CardTheme,
        aspectRatio: CardAspectRatio = CardAspectRatio.POST_4_5,
        authorName: String = "",
        effectConfig: StudioEffectConfig = StudioEffectConfig()
    ): Bitmap {
        return renderBitmap(
            context = context,
            categoryTitle = categoryTitle,
            quoteText = quoteText,
            cardTheme = cardTheme,
            aspectRatio = aspectRatio,
            authorName = authorName,
            effectConfig = effectConfig,
            scale = 0.5f
        )
    }

    fun renderAndSaveShareUri(
        context: Context,
        categoryTitle: String,
        quoteText: String,
        cardTheme: CardTheme,
        aspectRatio: CardAspectRatio = CardAspectRatio.POST_4_5,
        authorName: String = "",
        effectConfig: StudioEffectConfig = StudioEffectConfig()
    ): Uri? {
        val bitmap = renderBitmap(
            context = context,
            categoryTitle = categoryTitle,
            quoteText = quoteText,
            cardTheme = cardTheme,
            aspectRatio = aspectRatio,
            authorName = authorName,
            effectConfig = effectConfig
        )
        return try {
            val dir = File(context.cacheDir, "shared_cards").apply {
                if (!exists()) mkdirs()
            }
            val file = File(dir, "kartu_kutipan.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, EXPORT_JPEG_QUALITY, out)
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
        authorName: String = "",
        effectConfig: StudioEffectConfig = StudioEffectConfig()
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

        val bitmap = renderBitmap(
            context = context,
            categoryTitle = categoryTitle,
            quoteText = quoteText,
            cardTheme = cardTheme,
            aspectRatio = aspectRatio,
            authorName = authorName,
            effectConfig = effectConfig
        )
        val fileName = "RangkaiKata_${System.currentTimeMillis()}.jpg"

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/Rangkai Kata"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return SaveGalleryResult.ERROR

                try {
                    val compressed = resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, EXPORT_JPEG_QUALITY, out)
                    } ?: false

                    if (!compressed) {
                        resolver.delete(uri, null, null)
                        return SaveGalleryResult.ERROR
                    }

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
                val compressed = FileOutputStream(targetFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, EXPORT_JPEG_QUALITY, out)
                }
                if (!compressed) {
                    targetFile.delete()
                    return SaveGalleryResult.ERROR
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(targetFile.absolutePath),
                    arrayOf("image/jpeg"),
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
        authorName: String,
        effectConfig: StudioEffectConfig,
        scale: Float = 1f
    ): Bitmap {
        val plainFormatted = QuoteTextFormatter.format(quoteText)
        val displayQuoteText = QuoteTextFormatter.buildStyledQuoteText(quoteText, emphasizeStanzas = true)
        val width = aspectRatio.width
        val height = aspectRatio.height
        val bitmapWidth = max(1, (width * scale).roundToInt())
        val bitmapHeight = max(1, (height * scale).roundToInt())
        val isStory = aspectRatio == CardAspectRatio.STORY_9_16
        val intensity = effectConfig.intensityPercent.coerceIn(0, 100) / 100f

        val jakartaFont = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.DEFAULT
        val playfairFont = ResourcesCompat.getFont(context, R.font.playfair_display) ?: Typeface.SERIF
        val loraFont = ResourcesCompat.getFont(context, R.font.lora) ?: Typeface.SERIF
        val montserratFont = ResourcesCompat.getFont(context, R.font.montserrat) ?: jakartaFont

        val quoteTypeface = when (effectConfig.style) {
            StudioStyle.CLASSIC -> createWeightedTypeface(playfairFont, weight = 700, italic = false)
            StudioStyle.ROMANTIC -> createWeightedTypeface(loraFont, weight = 700, italic = true)
            StudioStyle.MINIMALIST -> createWeightedTypeface(montserratFont, weight = 700, italic = false)
            StudioStyle.ARTISTIC -> createWeightedTypeface(playfairFont, weight = 700, italic = false)
            StudioStyle.ELEGANT -> createWeightedTypeface(jakartaFont, weight = 700, italic = false)
        }
        val uiBoldTypeface = createWeightedTypeface(jakartaFont, weight = 700, italic = false)
        val uiSemiBoldTypeface = createWeightedTypeface(jakartaFont, weight = 600, italic = false)

        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (scale != 1f) {
            canvas.scale(scale, scale)
        }

        drawBaseBackground(canvas, width, height, cardTheme, effectConfig.style)

        if (effectConfig.softGlow && intensity > 0f) {
            drawSoftLightingAndGlow(canvas, width, height, cardTheme, effectConfig.style, intensity)
        }

        if (effectConfig.vignetteAndTexture && intensity > 0f) {
            drawVignetteAndGrain(canvas, width, height, cardTheme, intensity)
        }

        val cardMargin = if (effectConfig.style == StudioStyle.MINIMALIST) 100f else 84f
        val topMargin = if (isStory) 260f else 124f
        val bottomMargin = if (isStory) 290f else 156f
        val cornerRadius = when (effectConfig.style) {
            StudioStyle.CLASSIC -> 26f
            StudioStyle.MINIMALIST -> 34f
            StudioStyle.ROMANTIC -> 64f
            StudioStyle.ELEGANT, StudioStyle.ARTISTIC -> 52f
        }

        val innerCardRect = RectF(
            cardMargin,
            topMargin,
            width - cardMargin,
            height - bottomMargin
        )

        if (effectConfig.softGlow && intensity > 0f) {
            drawCardHalo(canvas, innerCardRect, cornerRadius, cardTheme, intensity)
        }

        val innerFillAlpha = when (effectConfig.style) {
            StudioStyle.MINIMALIST -> if (cardTheme.usesDarkText) 196 else 96
            StudioStyle.CLASSIC -> if (cardTheme.usesDarkText) 174 else 86
            else -> if (cardTheme.usesDarkText) 158 else 78
        }
        val innerCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (cardTheme.usesDarkText) {
                Color.argb(innerFillAlpha, 255, 255, 255)
            } else {
                Color.argb(innerFillAlpha, 14, 11, 34)
            }
        }
        canvas.drawRoundRect(innerCardRect, cornerRadius, cornerRadius, innerCardPaint)

        if (effectConfig.borderFrame) {
            drawCardFrame(canvas, innerCardRect, cornerRadius, cardTheme, effectConfig.style, intensity)
        }

        if (effectConfig.ornaments && intensity > 0f && effectConfig.style != StudioStyle.MINIMALIST) {
            drawStyleOrnaments(canvas, innerCardRect, cardTheme, effectConfig.style, intensity)
        }

        // Category pill with automatic horizontal clamping so long labels never collide with ornaments
        val badgeLabel = formatBadgeLabel(categoryTitle, effectConfig.style)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardTheme.badgeBgColor
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardTheme.badgeTextColor
            textSize = if (effectConfig.style == StudioStyle.CLASSIC) 32f else 34f
            typeface = uiBoldTypeface
            letterSpacing = if (effectConfig.style == StudioStyle.CLASSIC) 0.09f else 0.03f
            textAlign = Paint.Align.CENTER
        }
        val maxBadgeWidth = innerCardRect.width() - 150f
        while (badgeTextPaint.measureText(badgeLabel) + 84f > maxBadgeWidth && badgeTextPaint.textSize > 22f) {
            badgeTextPaint.textSize -= 2f
        }
        val badgeTextWidth = badgeTextPaint.measureText(badgeLabel)
        val badgeWidth = (badgeTextWidth + 88f).coerceAtMost(maxBadgeWidth)
        val badgeHeight = 72f
        val badgeLeft = (width - badgeWidth) / 2f
        val badgeTop = innerCardRect.top + 64f
        val badgeRect = RectF(badgeLeft, badgeTop, badgeLeft + badgeWidth, badgeTop + badgeHeight)
        val badgeRadius = if (effectConfig.style == StudioStyle.CLASSIC) 16f else 36f
        canvas.drawRoundRect(badgeRect, badgeRadius, badgeRadius, badgePaint)

        val badgeFontMetrics = badgeTextPaint.fontMetrics
        val badgeTextY = badgeRect.centerY() - (badgeFontMetrics.ascent + badgeFontMetrics.descent) / 2f
        canvas.drawText(badgeLabel, width / 2f, badgeTextY, badgeTextPaint)

        // Subtle editorial divider below category pill
        val dividerY = badgeRect.bottom + 34f
        drawHeaderDivider(canvas, width / 2f, dividerY, cardTheme, effectConfig, intensity)

        val cleanAuthor = authorName.trim()
        val textColor = if (cardTheme.usesDarkText) {
            Color.parseColor("#1F1D36")
        } else {
            Color.parseColor("#F6F4FF")
        }

        val textAreaTop = dividerY + 38f
        val textAreaBottom = if (cleanAuthor.isNotEmpty()) {
            innerCardRect.bottom - 134f
        } else {
            innerCardRect.bottom - 68f
        }
        val horizontalTextInset = if (effectConfig.style == StudioStyle.MINIMALIST) 98f else 84f
        val availableTextWidth = (innerCardRect.width() - horizontalTextInset * 2f).toInt().coerceAtLeast(240)
        val availableTextHeight = (textAreaBottom - textAreaTop).toInt().coerceAtLeast(160)

        val lineSpacingMult = when (effectConfig.style) {
            StudioStyle.MINIMALIST, StudioStyle.ELEGANT -> 1.28f
            StudioStyle.CLASSIC, StudioStyle.ROMANTIC, StudioStyle.ARTISTIC -> 1.25f
        }
        val quoteLetterSpacing = when (effectConfig.style) {
            StudioStyle.MINIMALIST -> 0.012f
            StudioStyle.ELEGANT, StudioStyle.ROMANTIC -> 0.008f
            StudioStyle.CLASSIC, StudioStyle.ARTISTIC -> 0.01f
        }

        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            typeface = quoteTypeface
            letterSpacing = quoteLetterSpacing
            if (effectConfig.textDepth && intensity > 0f) {
                val shadowAlpha = when (effectConfig.style) {
                    StudioStyle.ARTISTIC -> (105 * intensity).roundToInt().coerceIn(16, 120)
                    else -> (72 * intensity).roundToInt().coerceIn(10, 90)
                }
                val shadowColor = if (cardTheme.usesDarkText) {
                    Color.argb(shadowAlpha, 60, 50, 120)
                } else {
                    Color.argb(shadowAlpha, 5, 4, 18)
                }
                val blurRadius = (6f * (0.4f + intensity)).coerceAtLeast(2f)
                val dy = if (effectConfig.style == StudioStyle.ARTISTIC) 4f + 2f * intensity else 2.5f + 1.5f * intensity
                setShadowLayer(blurRadius, 0f, dy, shadowColor)
            }
        }

        var fontSize = computeInitialFontSize(
            charCount = plainFormatted.length,
            lineCount = plainFormatted.count { it == '\n' } + 1,
            isStory = isStory
        )
        var layout: StaticLayout

        while (true) {
            quotePaint.textSize = fontSize
            layout = StaticLayout.Builder.obtain(
                displayQuoteText,
                0,
                displayQuoteText.length,
                quotePaint,
                availableTextWidth
            )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, lineSpacingMult)
                .applyCleanBreakStrategy()
                .setIncludePad(false)
                .build()

            if (layout.height <= availableTextHeight || fontSize <= MIN_QUOTE_FONT_SIZE) {
                break
            }
            fontSize -= 2f
        }

        if (layout.height > availableTextHeight) {
            val lineBottoms = IntArray(layout.lineCount) { i -> layout.getLineBottom(i) }
            val maxVisibleLines = computeMaxVisibleLines(lineBottoms, availableTextHeight)
            layout = StaticLayout.Builder.obtain(
                displayQuoteText,
                0,
                displayQuoteText.length,
                quotePaint,
                availableTextWidth
            )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, lineSpacingMult)
                .applyCleanBreakStrategy()
                .setIncludePad(false)
                .setMaxLines(maxVisibleLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
        }

        val startY = textAreaTop + ((textAreaBottom - textAreaTop - layout.height) / 2f).coerceAtLeast(0f)

        canvas.save()
        canvas.translate((width - availableTextWidth) / 2f, startY)
        layout.draw(canvas)
        canvas.restore()

        if (cleanAuthor.isNotEmpty()) {
            drawAuthorSignature(
                canvas = canvas,
                centerX = width / 2f,
                innerCardBottom = innerCardRect.bottom,
                maxWidth = (innerCardRect.width() - 120f).coerceAtLeast(240f),
                authorName = cleanAuthor,
                cardTheme = cardTheme,
                typeface = if (effectConfig.style == StudioStyle.ROMANTIC || effectConfig.style == StudioStyle.CLASSIC) {
                    createWeightedTypeface(loraFont, weight = 600, italic = true)
                } else {
                    uiSemiBoldTypeface
                }
            )
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (cardTheme.usesDarkText) Color.parseColor("#5B577A") else Color.parseColor("#CFC9F5")
            alpha = 205
            textSize = 27f
            letterSpacing = 0.04f
            textAlign = Paint.Align.CENTER
            typeface = uiSemiBoldTypeface
        }
        val appTitle = context.getString(R.string.app_short_title)
        val footerText = "$appTitle  •  100% Offline"
        val footerY = if (isStory) height - 155f else height - 76f
        canvas.drawText(footerText, width / 2f, footerY, footerPaint)

        return bitmap
    }

    private fun createWeightedTypeface(base: Typeface, weight: Int, italic: Boolean): Typeface {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(base, weight, italic)
        } else {
            val style = when {
                weight >= 600 && italic -> Typeface.BOLD_ITALIC
                weight >= 600 -> Typeface.BOLD
                italic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            Typeface.create(base, style)
        }
    }

    private fun drawCardHalo(
        canvas: Canvas,
        cardRect: RectF,
        cornerRadius: Float,
        cardTheme: CardTheme,
        intensity: Float
    ) {
        val baseRgb = if (cardTheme.usesDarkText) {
            Triple(107, 92, 231)
        } else {
            Triple(160, 145, 255)
        }
        val maxAlpha = (if (cardTheme.usesDarkText) 26f else 44f) * intensity
        for (layer in 3 downTo 1) {
            val spread = layer * 9f * (0.5f + 0.5f * intensity)
            val layerAlpha = (maxAlpha / (layer * 1.4f)).roundToInt().coerceIn(0, 60)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(layerAlpha, baseRgb.first, baseRgb.second, baseRgb.third)
            }
            val expanded = RectF(
                cardRect.left - spread,
                cardRect.top - spread * 0.7f,
                cardRect.right + spread,
                cardRect.bottom + spread * 1.15f
            )
            canvas.drawRoundRect(expanded, cornerRadius + spread, cornerRadius + spread, paint)
        }
    }

    private fun drawHeaderDivider(
        canvas: Canvas,
        centerX: Float,
        y: Float,
        cardTheme: CardTheme,
        effectConfig: StudioEffectConfig,
        intensity: Float
    ) {
        val dividerAlpha = if (effectConfig.ornaments) {
            ((if (cardTheme.usesDarkText) 85 else 110) * (0.4f + 0.6f * intensity)).roundToInt().coerceIn(28, 130)
        } else {
            if (cardTheme.usesDarkText) 45 else 60
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardTheme.badgeTextColor
            alpha = dividerAlpha
            strokeWidth = 2.4f
            strokeCap = Paint.Cap.ROUND
        }

        if (effectConfig.style == StudioStyle.MINIMALIST || !effectConfig.ornaments) {
            canvas.drawLine(centerX - 32f, y, centerX + 32f, y, linePaint)
            return
        }

        canvas.drawLine(centerX - 66f, y, centerX - 14f, y, linePaint)
        canvas.drawLine(centerX + 14f, y, centerX + 66f, y, linePaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardTheme.badgeTextColor
            alpha = dividerAlpha
            this.style = Paint.Style.FILL
        }
        if (effectConfig.style == StudioStyle.CLASSIC || effectConfig.style == StudioStyle.ELEGANT) {
            val diamond = Path().apply {
                moveTo(centerX, y - 5.5f)
                lineTo(centerX + 5.5f, y)
                lineTo(centerX, y + 5.5f)
                lineTo(centerX - 5.5f, y)
                close()
            }
            canvas.drawPath(diamond, dotPaint)
        } else {
            canvas.drawCircle(centerX, y, 4.2f, dotPaint)
        }
    }

    private fun drawAuthorSignature(
        canvas: Canvas,
        centerX: Float,
        innerCardBottom: Float,
        maxWidth: Float,
        authorName: String,
        cardTheme: CardTheme,
        typeface: Typeface
    ) {
        val ruleY = innerCardBottom - 102f
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardTheme.badgeTextColor
            alpha = if (cardTheme.usesDarkText) 65 else 85
            strokeWidth = 2f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(centerX - 42f, ruleY, centerX + 42f, ruleY, rulePaint)

        val signatureText = "— $authorName"
        val authorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (cardTheme.usesDarkText) Color.parseColor("#474366") else Color.parseColor("#DFDAFF")
            textSize = 31f
            letterSpacing = 0.02f
            textAlign = Paint.Align.CENTER
            this.typeface = typeface
        }
        while (authorPaint.measureText(signatureText) > maxWidth && authorPaint.textSize > 20f) {
            authorPaint.textSize -= 1f
        }
        val renderedText = if (authorPaint.measureText(signatureText) > maxWidth) {
            TextUtils.ellipsize(
                signatureText,
                TextPaint(authorPaint),
                maxWidth,
                TextUtils.TruncateAt.END
            ).toString()
        } else {
            signatureText
        }
        canvas.drawText(renderedText, centerX, innerCardBottom - 56f, authorPaint)
    }

    private fun drawBaseBackground(
        canvas: Canvas,
        width: Int,
        height: Int,
        cardTheme: CardTheme,
        style: StudioStyle
    ) {
        val (x0, y0, x1, y1) = when (style) {
            StudioStyle.CLASSIC -> floatArrayOf(0f, 0f, 0f, height.toFloat())
            StudioStyle.ROMANTIC -> floatArrayOf(width * 0.15f, 0f, width * 0.85f, height.toFloat())
            else -> floatArrayOf(0f, 0f, width.toFloat(), height.toFloat())
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                x0, y0, x1, y1,
                intArrayOf(cardTheme.startColor, cardTheme.centerColor, cardTheme.endColor),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
    }

    private fun drawSoftLightingAndGlow(
        canvas: Canvas,
        width: Int,
        height: Int,
        cardTheme: CardTheme,
        style: StudioStyle,
        intensity: Float
    ) {
        val accentOrbColor = when (style) {
            StudioStyle.ROMANTIC -> Color.rgb(255, 165, 196)
            StudioStyle.ARTISTIC -> Color.rgb(122, 168, 255)
            else -> if (cardTheme.usesDarkText) cardTheme.badgeTextColor else Color.WHITE
        }
        val orbAlpha = ((if (cardTheme.usesDarkText) 48 else 42) * intensity).roundToInt().coerceIn(0, 85)
        val topOrbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.84f,
                height * 0.16f,
                width * 0.48f,
                intArrayOf(
                    Color.argb(orbAlpha, Color.red(accentOrbColor), Color.green(accentOrbColor), Color.blue(accentOrbColor)),
                    Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(width * 0.84f, height * 0.16f, width * 0.48f, topOrbPaint)

        val bottomOrbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.16f,
                height * 0.84f,
                width * 0.52f,
                intArrayOf(
                    Color.argb((orbAlpha * 0.9f).roundToInt(), Color.red(cardTheme.badgeTextColor), Color.green(cardTheme.badgeTextColor), Color.blue(cardTheme.badgeTextColor)),
                    Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(width * 0.16f, height * 0.84f, width * 0.52f, bottomOrbPaint)
    }

    private fun drawVignetteAndGrain(
        canvas: Canvas,
        width: Int,
        height: Int,
        cardTheme: CardTheme,
        intensity: Float
    ) {
        val vignetteAlpha = ((if (cardTheme.usesDarkText) 30 else 84) * intensity).roundToInt()
        val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width / 2f,
                height / 2f,
                max(width, height) * 0.72f,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb(vignetteAlpha, 18, 14, 40)
                ),
                floatArrayOf(0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vignettePaint)

        val grainBitmap = getOrCreateGrainTile()
        val grainAlpha = (12 * intensity).roundToInt().coerceIn(2, 16)
        val grainPaint = Paint().apply {
            shader = BitmapShader(grainBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            alpha = grainAlpha
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), grainPaint)
    }

    private fun drawCardFrame(
        canvas: Canvas,
        cardRect: RectF,
        cornerRadius: Float,
        cardTheme: CardTheme,
        style: StudioStyle,
        intensity: Float
    ) {
        val alphaFactor = 0.45f + 0.55f * intensity
        val baseColor = if (cardTheme.usesDarkText) Color.rgb(107, 92, 231) else Color.rgb(190, 180, 255)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = when (style) {
                StudioStyle.MINIMALIST -> 2f
                StudioStyle.CLASSIC -> 3.4f
                else -> 2.8f
            }
            color = Color.argb(
                ((if (cardTheme.usesDarkText) 72 else 96) * alphaFactor).roundToInt().coerceIn(20, 140),
                Color.red(baseColor),
                Color.green(baseColor),
                Color.blue(baseColor)
            )
        }
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, strokePaint)

        if (style == StudioStyle.CLASSIC || style == StudioStyle.ELEGANT) {
            val inset = 18f
            val innerFrame = RectF(
                cardRect.left + inset,
                cardRect.top + inset,
                cardRect.right - inset,
                cardRect.bottom - inset
            )
            val innerStrokePaint = Paint(strokePaint).apply {
                strokeWidth = 1.6f
                alpha = (strokePaint.alpha * 0.6f).roundToInt()
            }
            canvas.drawRoundRect(
                innerFrame,
                (cornerRadius - 10f).coerceAtLeast(10f),
                (cornerRadius - 10f).coerceAtLeast(10f),
                innerStrokePaint
            )
        }
    }

    private fun drawStyleOrnaments(
        canvas: Canvas,
        cardRect: RectF,
        cardTheme: CardTheme,
        style: StudioStyle,
        intensity: Float
    ) {
        val alphaVal = ((if (cardTheme.usesDarkText) 95 else 115) * (0.4f + 0.6f * intensity))
            .roundToInt()
            .coerceIn(24, 150)
        val ornamentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardTheme.badgeTextColor
            alpha = alphaVal
            this.style = Paint.Style.STROKE
            strokeWidth = 2.6f
            strokeCap = Paint.Cap.ROUND
        }

        val pad = 42f
        val left = cardRect.left + pad
        val top = cardRect.top + pad
        val right = cardRect.right - pad
        val bottom = cardRect.bottom - pad
        val arm = 34f

        when (style) {
            StudioStyle.CLASSIC -> {
                val path = Path().apply {
                    moveTo(left, top + arm); lineTo(left, top); lineTo(left + arm, top)
                    moveTo(right - arm, top); lineTo(right, top); lineTo(right, top + arm)
                    moveTo(left, bottom - arm); lineTo(left, bottom); lineTo(left + arm, bottom)
                    moveTo(right - arm, bottom); lineTo(right, bottom); lineTo(right, bottom - arm)
                }
                canvas.drawPath(path, ornamentPaint)
            }
            StudioStyle.ROMANTIC -> {
                val arcRect = 26f
                canvas.drawArc(left, top, left + arcRect * 2, top + arcRect * 2, 180f, 90f, false, ornamentPaint)
                canvas.drawArc(right - arcRect * 2, top, right, top + arcRect * 2, 270f, 90f, false, ornamentPaint)
                canvas.drawArc(left, bottom - arcRect * 2, left + arcRect * 2, bottom, 90f, 90f, false, ornamentPaint)
                canvas.drawArc(right - arcRect * 2, bottom - arcRect * 2, right, bottom, 0f, 90f, false, ornamentPaint)
            }
            StudioStyle.ELEGANT, StudioStyle.ARTISTIC -> {
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cardTheme.badgeTextColor
                    alpha = alphaVal
                    this.style = Paint.Style.FILL
                }
                val r = 5.5f
                canvas.drawCircle(left, top, r, fillPaint)
                canvas.drawCircle(right, top, r, fillPaint)
                canvas.drawCircle(left, bottom, r, fillPaint)
                canvas.drawCircle(right, bottom, r, fillPaint)
                canvas.drawLine(left + 18f, top, left + 52f, top, ornamentPaint)
                canvas.drawLine(right - 52f, bottom, right - 18f, bottom, ornamentPaint)
            }
            StudioStyle.MINIMALIST -> Unit
        }
    }

    private fun getOrCreateGrainTile(): Bitmap {
        cachedGrainTile?.let { existing ->
            if (!existing.isRecycled) return existing
        }
        synchronized(grainLock) {
            cachedGrainTile?.let { existing ->
                if (!existing.isRecycled) return existing
            }
            val size = 64
            val tile = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            var seed = 0x5DEECE66DL
            val pixels = IntArray(size * size)
            for (i in pixels.indices) {
                seed = (seed * 25214903917L + 11L) and 0xFFFFFFFFFFFFL
                val luma = ((seed ushr 16) and 0xFF).toInt()
                pixels[i] = Color.argb(180, luma, luma, luma)
            }
            tile.setPixels(pixels, 0, size, 0, 0, size, size)
            cachedGrainTile = tile
            return tile
        }
    }
}
