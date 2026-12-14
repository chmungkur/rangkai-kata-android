package com.contoh.kumpulanpantun.utils

import android.annotation.SuppressLint
import android.graphics.text.LineBreaker
import android.os.Build
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.view.View
import android.widget.TextView

object QuoteTextFormatter {

    private const val PANTUN_STANZA_GAP_SCALE = 0.46f

    fun format(text: String): String {
        val normalizedNewlines = text
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()

        if (normalizedNewlines.isEmpty()) return ""

        return normalizedNewlines
            .split('\n')
            .joinToString("\n") { rawLine ->
                rawLine
                    .replace(Regex("[ \\t]+([,.;:!?])"), "$1")
                    .replace(Regex("(?<=[\\p{L}])([,;:!?])(?=[^\\s\\d])"), "$1 ")
                    .replace(Regex("(?<=[\\p{L}])\\.(?=[\\p{L}])"), ". ")
                    .replace(Regex("[ \\t]+"), " ")
                    .trim()
            }
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun isFourLinePantunStructure(formattedText: String): Boolean {
        if (formattedText.isEmpty() || formattedText.contains("\n\n")) return false
        val lines = formattedText.split('\n')
        return lines.size == 4 && lines.all { it.isNotBlank() }
    }

    fun buildStyledQuoteText(
        text: String,
        emphasizeStanzas: Boolean = true
    ): CharSequence {
        val formatted = format(text)
        if (!emphasizeStanzas || !isFourLinePantunStructure(formatted)) {
            return formatted
        }

        val lines = formatted.split('\n')
        return SpannableStringBuilder().apply {
            append(lines[0])
            append('\n')
            append(lines[1])
            append('\n')
            val gapStart = length
            append('\n')
            setSpan(
                RelativeSizeSpan(PANTUN_STANZA_GAP_SCALE),
                gapStart,
                gapStart + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            append(lines[2])
            append('\n')
            append(lines[3])
        }
    }

    fun applyTo(
        textView: TextView,
        text: String,
        alignment: Int = View.TEXT_ALIGNMENT_VIEW_START,
        emphasizeStanzas: Boolean = true
    ) {
        textView.text = buildStyledQuoteText(text, emphasizeStanzas)
        textView.textAlignment = alignment
        configureLineBreaking(textView)
    }

    @SuppressLint("WrongConstant")
    fun configureLineBreaking(textView: TextView) {
        textView.breakStrategy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            LineBreaker.BREAK_STRATEGY_HIGH_QUALITY
        } else {
            Layout.BREAK_STRATEGY_HIGH_QUALITY
        }
        textView.hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            textView.justificationMode = LineBreaker.JUSTIFICATION_MODE_NONE
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            textView.justificationMode = Layout.JUSTIFICATION_MODE_NONE
        }
    }
}
