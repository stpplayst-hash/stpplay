package com.stpplay.android.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stpplay.android.R
import com.stpplay.android.data.Channel
import com.stpplay.android.database.EpgProgramEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* Paleta neutra da página Ao vivo (o dourado fica só para progresso e seleção). */
internal val LiveInk = Color(0xFF0B0B0C)
internal val LiveSurface = Color(0xFF1A1A1D)
internal val LiveSurfaceHigh = Color(0xFF26262A)
internal val LiveMuted = Color(0xFFA1A1AA)
internal val LiveRedDot = Color(0xFFD92D20)

/** Chaves internas das categorias especiais (o texto mostrado vem das traduções). */
internal const val LIVE_GROUP_ALL = "__all__"
internal const val LIVE_GROUP_FAVORITES = "__favorites__"
internal const val LIVE_GROUP_RECENT = "__recent__"

@Composable
internal fun liveGroupLabel(group: String): String = when (group) {
    LIVE_GROUP_ALL -> stringResource(R.string.all)
    LIVE_GROUP_FAVORITES -> stringResource(R.string.favorites)
    LIVE_GROUP_RECENT -> stringResource(R.string.recent_category)
    else -> group
}

internal fun liveGroupIcon(group: String): ImageVector? = when (group) {
    LIVE_GROUP_FAVORITES -> Icons.Default.Favorite
    LIVE_GROUP_RECENT -> Icons.Default.History
    else -> null
}

/** Ordena as categorias do servidor: as mais procuradas primeiro, depois em ordem alfabética. */
/**
 * Categorias na ordem do servidor ([serverOrder], como o painel entrega). As que o servidor
 * não listou vão para o fim, em ordem alfabética. Usada em Ao vivo, Filmes e Séries.
 */
internal fun orderByServer(groups: Sequence<String>, serverOrder: List<String>): List<String> {
    val position = serverOrder.withIndex().associate { (i, name) -> name.trim() to i }
    return groups
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .sortedWith(compareBy<String> { position[it] ?: Int.MAX_VALUE }.thenBy { it })
        .toList()
}

/** Ordem do servidor quando existir; sem ela (ex.: lista M3U), as mais procuradas primeiro e depois alfabética. */
internal fun sortLiveGroups(groups: Collection<String>, serverOrder: List<String> = emptyList()): List<String> {
    if (serverOrder.isNotEmpty()) return orderByServer(groups.asSequence(), serverOrder)
    val priority = listOf("jogos do dia", "infantil", "globo sudeste", "record", "portugal", "portugal esportes", "hbo", "filmes e series")
    return groups.asSequence()
        .filter { it.isNotBlank() }
        .distinct()
        .sortedWith(compareBy<String> { g ->
            val n = g.trim().lowercase().replace("é", "e").replace("á", "a").replace("ã", "a")
            priority.indexOfFirst { n.contains(it) }.let { if (it == -1) Int.MAX_VALUE else it }
        }.thenBy { it })
        .toList()
}

internal fun programProgress(p: EpgProgramEntity, now: Long = System.currentTimeMillis()): Float =
    if (p.stopTimestamp > p.startTimestamp) ((now - p.startTimestamp).toFloat() / (p.stopTimestamp - p.startTimestamp)).coerceIn(0f, 1f) else 0f

internal fun programTimeRange(p: EpgProgramEntity): String {
    val f = SimpleDateFormat("HH:mm", Locale.getDefault())
    return "${f.format(Date(p.startTimestamp))}–${f.format(Date(p.stopTimestamp))}"
}

/** Logo do canal num bloco escuro, sem cortar (logos têm proporções variadas). */
@Composable
internal fun ChannelLogoTile(logo: String?, modifier: Modifier = Modifier) {
    // Logo recortado ao conteúdo; se tem uma caixa de cor, o mosaico inteiro fica dessa cor
    var solid by remember(logo) { mutableStateOf(logo?.let { LogoTiles.solid[it] }) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val request = remember(logo) {
        coil.request.ImageRequest.Builder(context).data(logo)
            .apply { if (logo != null) transformations(LogoCrop(logo)) }
            .build()
    }
    Box(
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(solid?.let { Color(it) } ?: LiveSurfaceHigh),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            modifier = Modifier.fillMaxSize().padding(if (solid != null) 2.dp else 6.dp),
            contentScale = ContentScale.Fit,
            error = painterResource(R.drawable.logo_dark),
            fallback = painterResource(R.drawable.logo_dark),
            onSuccess = { solid = logo?.let { LogoTiles.solid[it] } }
        )
    }
}

/** Ponto branco a pulsar nos selos AO VIVO. */
@Composable
internal fun LiveDot(size: androidx.compose.ui.unit.Dp = 6.dp) {
    if (adaptiveLayout().isTv) { // na TV fixo: cada animação sem fim obriga a redesenhar sempre
        Box(Modifier.size(size).clip(CircleShape).background(Color.White))
        return
    }
    val t = rememberInfiniteTransition(label = "liveDot")
    val a by t.animateFloat(1f, 0.3f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "liveDotAlpha")
    Box(Modifier.size(size).graphicsLayer { alpha = a; scaleX = 0.7f + 0.3f * a; scaleY = 0.7f + 0.3f * a }.clip(CircleShape).background(Color.White))
}

/** Busca em formato de pílula, sem borda. */
@Composable
internal fun LiveSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions = androidx.compose.foundation.text.KeyboardActions.Default
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (focused) LiveSurfaceHigh else LiveSurface, label = "searchBg")
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(bg)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = LiveMuted, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = LiveMuted, maxLines = 1)
                    inner()
                }
                if (value.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.clear_search),
                        tint = LiveMuted,
                        modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onValueChange("") }.padding(6.dp)
                    )
                }
            }
        }
    )
}

/** Chip de categoria. Selecionado: branco com texto escuro. */
@Composable
internal fun LiveCategoryChip(group: String, selected: Boolean, locked: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Color.White else LiveSurface, label = "chipBg")
    val fg = if (selected) LiveInk else Color.White
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val icon = if (locked) Icons.Default.Lock else liveGroupIcon(group)
        if (icon != null) Icon(icon, null, tint = if (locked && !selected) Color(0xFFFF6B5E) else fg, modifier = Modifier.size(15.dp))
        Text(liveGroupLabel(group), style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
    }
}

/**
 * Linha de canal: logo, nome, programa atual com barra de andamento e horário, e coração de favorito.
 * [highlight] = canal ativo (ex.: o da prévia na TV). [focused] = foco do controle remoto: fundo branco.
 */
@Composable
internal fun LiveChannelRow(
    channel: Channel,
    program: EpgProgramEntity?,
    isFavorite: Boolean,
    focused: Boolean,
    highlight: Boolean,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val bg by animateColorAsState(
        when {
            focused -> Color.White
            highlight -> LiveSurfaceHigh
            else -> Color.Transparent
        }, label = "rowBg"
    )
    val title = if (focused) LiveInk else Color.White
    val sub = if (focused) LiveInk.copy(alpha = 0.65f) else LiveMuted

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChannelLogoTile(channel.logo, Modifier.size(width = if (compact) 56.dp else 64.dp, height = if (compact) 42.dp else 48.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(channelNameText(channel.name), style = MaterialTheme.typography.titleSmall, color = title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = if (focused) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier)
            if (program != null) {
                Text(program.title, style = MaterialTheme.typography.bodySmall, color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = if (focused) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp)) {
                    Box(Modifier.width(72.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (focused) LiveInk.copy(0.15f) else Color.White.copy(0.15f))) {
                        Box(Modifier.fillMaxWidth(programProgress(program)).fillMaxHeight().background(if (focused) LiveInk else MaterialTheme.colorScheme.primary))
                    }
                    Text(programTimeRange(program), style = MaterialTheme.typography.bodySmall, color = sub, maxLines = 1)
                }
            } else if (!channel.group.isNullOrBlank()) {
                Text(channel.group, style = MaterialTheme.typography.bodySmall, color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(
            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            contentDescription = stringResource(if (isFavorite) R.string.remove_from_favorites else R.string.add_to_favorites),
            tint = when {
                isFavorite -> Color(0xFFFF453A)
                focused -> LiveInk.copy(alpha = 0.5f)
                else -> Color.White.copy(alpha = 0.35f)
            },
            modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onToggleFavorite).padding(10.dp)
        )
    }
}
