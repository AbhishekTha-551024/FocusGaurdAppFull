package com.focusguard.app.ui.challenge

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString

internal object SentenceDiffUtils {
    fun target(text: String, prefix: Int, typedHighlight: Color): AnnotatedString = buildAnnotatedString {
        append(text)
        if (prefix > 0) addStyle(SpanStyle(background = typedHighlight), 0, prefix)
    }

    fun entry(typed: String, target: String, correct: Color, incorrect: Color): AnnotatedString =
        buildAnnotatedString {
            append(typed)
            var start = 0
            while (start < typed.length) {
                val matches = typed[start] == target.getOrNull(start)
                var end = start + 1
                while (end < typed.length && (typed[end] == target.getOrNull(end)) == matches) end++
                addStyle(SpanStyle(color = if (matches) correct else incorrect), start, end)
                start = end
            }
        }
}
