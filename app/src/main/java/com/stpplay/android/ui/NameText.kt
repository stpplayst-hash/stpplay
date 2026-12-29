package com.stpplay.android.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import com.stpplay.android.data.DisplayName

/**
 * Nome limpo com a hora do jogo destacada e os selos de qualidade (FHD, 4K, LEG…) em pequeno:
 * "16:30 | Crystal Palace x Sunderland" -> "16:30  Crystal Palace × Sunderland",
 * "BAND News FHD" -> "BAND News  FHD".
 */
fun channelNameText(raw: String, tags: Boolean = true): AnnotatedString {
    val c = DisplayName.clean(raw)
    return buildAnnotatedString {
        c.time?.let {
            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, background = Color.White.copy(alpha = 0.16f))) { append(" $it ") }
            append("  ")
        }
        append(c.name)
        if (tags) c.tags.forEach { tag ->
            append("  ")
            withStyle(
                SpanStyle(
                    fontSize = 0.68.em,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White.copy(alpha = 0.62f),
                    letterSpacing = 0.04.em,
                    baselineShift = BaselineShift(0.12f),
                ),
            ) { append(tag) }
        }
    }
}
