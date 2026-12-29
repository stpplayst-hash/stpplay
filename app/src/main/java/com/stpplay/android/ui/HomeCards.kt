package com.stpplay.android.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stpplay.android.R
import com.stpplay.android.data.Channel
import com.stpplay.android.data.ChannelWithProgress

/** Cores dos cards novos: neutras, o dourado fica só para progresso e seleção. */
private val CardSurface = Color(0xFF1A1A1D)
private val TextSecondary = Color(0xFFA1A1AA)
private val LiveRed = Color(0xFFD92D20)

/**
 * Foco padrão Google TV: contorno branco afastado do card + leve ampliação.
 * No celular não desenha nada (toque não tem foco visível).
 */
@Composable
fun Modifier.tvFocusRing(isFocused: Boolean, isTv: Boolean, radius: Dp): Modifier {
    if (!isTv) return this
    val scale by animateFloatAsState(if (isFocused) 1.05f else 1f, label = "tvFocusScale")
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .border(3.dp, if (isFocused) Color.White else Color.Transparent, RoundedCornerShape(radius + 5.dp))
        .padding(5.dp)
}

/** "1h 05min" / "12 min" a partir de segundos. */
fun formatRemaining(seconds: Long): String {
    val totalMin = ((seconds + 59) / 60).coerceAtLeast(1)
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}h ${m.toString().padStart(2, '0')}min" else "$m min"
}

@Composable
private fun CardArtwork(url: String?, name: String, modifier: Modifier, contentScale: ContentScale = ContentScale.Crop) {
    if (url.isNullOrBlank()) {
        DynamicLogoPlaceholder(name, modifier)
    } else {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(true).build(),
            contentDescription = null,
            modifier = modifier,
            contentScale = contentScale,
            error = androidx.compose.ui.res.painterResource(R.drawable.logo_dark)
        )
    }
}

/* ------------------------------------------------------------------ */
/* Continuar assistindo: cards 16:9 com barra de progresso e tempo restante */
/* ------------------------------------------------------------------ */

@Composable
fun ContinueWatchingRow(
    title: String,
    items: List<ChannelWithProgress>,
    onShowDetail: (Channel) -> Unit,
    onFocus: (Channel) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        SectionHeader(title = title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = getGutter()),
            horizontalArrangement = Arrangement.spacedBy(if (adaptiveLayout().isTv) 14.dp else 12.dp)
        ) {
            items(items, key = { it.channel.streamId ?: it.channel.url }) { item ->
                ContinueWatchingCard(item, onFocus = { onFocus(item.channel) }, onClick = { onShowDetail(item.channel) })
            }
        }
    }
}

@Composable
fun ContinueWatchingCard(item: ChannelWithProgress, onFocus: () -> Unit, onClick: () -> Unit) {
    val layout = adaptiveLayout()
    val width = if (layout.isTv) 272.dp else 232.dp
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val channel = item.channel

    Column(modifier = Modifier.width(width + if (layout.isTv) 10.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .tvFocusRing(isFocused, layout.isTv, 12.dp)
                .fillMaxWidth()
                .aspectRatio(16 / 9f)
                .clip(shape)
                .background(CardSurface)
                .onFocusChanged { isFocused = it.isFocused; if (it.isFocused) onFocus() }
                .clickable { onClick() }
        ) {
            // A capa vertical vira fundo desfocado; a capa nítida fica à esquerda (o servidor não manda imagem horizontal)
            CardArtwork(channel.logo, channel.name, Modifier.fillMaxSize().blur(24.dp).graphicsLayer { alpha = 0.45f })
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color.Black.copy(0.55f), Color.Transparent))))
            CardArtwork(
                channel.logo, channel.name,
                Modifier.fillMaxHeight().aspectRatio(2 / 3f)
            )
            Box(
                modifier = Modifier.align(Alignment.Center).padding(start = width / 4).size(44.dp)
                    .clip(CircleShape).background(Color(0xFF0B0B0C).copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            if (item.progress > 0.01f) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(0.25f))) {
                    Box(Modifier.fillMaxWidth(item.progress).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                }
            }
        }
        Text(
            text = if (channel.type == com.stpplay.android.data.ContentType.LIVE) channelNameText(channel.name) else androidx.compose.ui.text.AnnotatedString(com.stpplay.android.data.DisplayName.name(channel.name)),
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = if (layout.isTv) 5.dp else 0.dp)
        )
        item.remainingSeconds?.takeIf { it > 0 }?.let {
            Text(
                text = stringResource(R.string.time_left, formatRemaining(it)),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = if (layout.isTv) 5.dp else 0.dp).offset(y = (-4).dp)
            )
        }
    }
}

/* ------------------------------------------------------------------ */
/* Ao vivo agora: logo do canal + programa atual (EPG) + progresso      */
/* ------------------------------------------------------------------ */

@Composable
fun LiveNowRow(
    title: String,
    channels: List<Channel>,
    viewModel: PlayerViewModel,
    onShowDetail: (Channel) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        SectionHeader(title = title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = getGutter()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(channels.take(15), key = { it.streamId ?: it.url }) { channel ->
                LiveNowCard(channel, viewModel, onClick = { onShowDetail(channel) })
            }
        }
    }
}

@Composable
fun LiveNowCard(channel: Channel, viewModel: PlayerViewModel, onClick: () -> Unit) {
    val layout = adaptiveLayout()
    val width = if (layout.isTv) 200.dp else 160.dp
    var isFocused by remember { mutableStateOf(false) }
    val program by remember(channel.streamId) {
        channel.streamId?.let { viewModel.getCurrentProgramForChannel(it, channel.epgChannelId) }
            ?: kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)
    val shape = RoundedCornerShape(12.dp)

    Column(modifier = Modifier.width(width + if (layout.isTv) 10.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .tvFocusRing(isFocused, layout.isTv, 12.dp)
                .fillMaxWidth()
                .aspectRatio(16 / 9f)
                .clip(shape)
                .background(CardSurface)
                .border(1.dp, Color.White.copy(alpha = 0.06f), shape)
                .onFocusChanged { isFocused = it.isFocused }
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            // Fundo preenchido com o próprio logótipo (recortado) sob um véu escuro: evita as bordas vazias
            if (!channel.logo.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current).data(channel.logo).crossfade(true).build(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(Modifier.fillMaxSize().background(CardSurface.copy(alpha = 0.72f)))
            }
            CardArtwork(channel.logo, channel.name, Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), ContentScale.Fit)
            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    .clip(RoundedCornerShape(6.dp)).background(LiveRed).padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                LiveDot(5.dp)
                Text(stringResource(R.string.live_badge), style = MaterialTheme.typography.labelSmall, fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.9f, color = Color.White)
            }
        }
        val pad = Modifier.padding(horizontal = if (layout.isTv) 5.dp else 0.dp)
        Text(
            text = program?.title ?: com.stpplay.android.data.DisplayName.name(channel.name),
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = pad
        )
        program?.let { p ->
            val now = System.currentTimeMillis()
            val total = (p.stopTimestamp - p.startTimestamp).coerceAtLeast(1)
            val progress = ((now - p.startTimestamp).toFloat() / total).coerceIn(0f, 1f)
            val time = remember(p) {
                val f = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                "${f.format(java.util.Date(p.startTimestamp))}–${f.format(java.util.Date(p.stopTimestamp))}"
            }
            Row(pad.offset(y = (-2).dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(0.18f))) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(Color(0xFFF4F4F5)))
                }
                Text(time, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        } ?: Text(
            // Sem EPG: o título acima é o nome do canal; aqui vai a categoria
            text = channel.group ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = pad.offset(y = (-4).dp)
        )
    }
}
