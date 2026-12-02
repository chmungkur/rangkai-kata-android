package com.contoh.kumpulanpantun.utils

import android.os.Build
import android.text.Layout
import android.widget.TextView
import android.view.View

object QuoteTextFormatter {

    fun format(text: String): String {
        return text
            .replace(Regex("\\s+([,.;:!?])"), "$1")
            .replace(Regex("(?<=[\\p{L}])([,;:!?])(?=\\S)"), "$1 ")
            .replace(Regex("(?<=[\\p{L}])\\.(?=[\\p{L}])"), ". ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun applyTo(textView: TextView, text: String) {
        textView.text = format(text)
        textView.textAlignment = View.TEXT_ALIGNMENT_VIEW_START

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            textView.justificationMode = Layout.JUSTIFICATION_MODE_NONE
        }
    }
}
