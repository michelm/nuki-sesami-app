package com.example.nuki_sesami_app.ui.misc

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration

class LinkedAnnotatedString(
    private val source: String,
    private val segment: String,
    private val link: String
) {
    companion object {
        const val LINK_TAG_URL = "ANNOTATION_TAG_URL"
    }

    @Composable
    fun create(): AnnotatedString {
        val tagStart = source.indexOf(segment) // start of span marked by 'segment'
        val tagEnd = tagStart + segment.length // end of span marked by 'segment'
        val builder = AnnotatedString.Builder()
        builder.append(source) // load current text into the builder

        // prefix
        builder.addStyle(
            SpanStyle(color = MaterialTheme.colorScheme.onSurface),
            0,
            tagStart
        )

        // segment
        builder.addStyle(
            SpanStyle(
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline
            ),
            tagStart,
            tagEnd
        )

        // postfix
        builder.addStyle(
            SpanStyle(color = MaterialTheme.colorScheme.onSurface),
            tagEnd,
            source.length
        )

        // link can be accessed using LINK_TAG_URL
        builder.addStringAnnotation(
            LINK_TAG_URL,
            link,
            tagStart,
            tagEnd
        )

        return builder.toAnnotatedString()
    }
}
