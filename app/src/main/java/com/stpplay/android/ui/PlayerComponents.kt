package com.stpplay.android.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stpplay.android.ui.theme.StpSurfaceHigh
import com.stpplay.android.ui.theme.StpSurfaceHighest
import java.util.Calendar
import java.util.Locale

@Composable
fun GlassySurface(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(0.dp),
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = Color.Black.copy(alpha = 0.7f),
        tonalElevation = 8.dp,
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.1f))
    ) {
        content()
    }
}

@Composable
fun DynamicLogoPlaceholder(name: String, modifier: Modifier = Modifier) {
    // Iniciais das palavras ("Nosso Segredo" -> "NS") sobre uma cor própria de cada título
    val clean = remember(name) { com.stpplay.android.data.DisplayName.name(name) }
    val initials = remember(clean) {
        val words = clean.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() && it.lowercase() !in setOf("o", "a", "os", "as", "de", "da", "do", "the", "e", "and", "of") }
        (if (words.size > 1) "${words[0].first()}${words[1].first()}" else words.firstOrNull()?.take(2) ?: "").uppercase()
    }
    val hue = remember(clean) { (clean.hashCode().toLong() and 0xffffffffL) % 360 }.toFloat()
    Box(
        modifier = modifier
            .background(Brush.linearGradient(listOf(Color.hsl(hue, 0.45f, 0.26f), Color.hsl((hue + 40f) % 360f, 0.35f, 0.10f))))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(8.dp)) {
            Text(
                text = initials,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp,
                textAlign = TextAlign.Center
            )
            Text(
                text = clean,
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun TvClock() {
    var currentTime by remember { mutableStateOf(Calendar.getInstance().time) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = Calendar.getInstance().time
            kotlinx.coroutines.delay(1000L)
        }
    }
    val sdf = java.text.SimpleDateFormat("HH:mm", Locale.getDefault())
    Text(
        text = sdf.format(currentTime),
        color = Color.White.copy(alpha = 0.6f),
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold
    )
}
