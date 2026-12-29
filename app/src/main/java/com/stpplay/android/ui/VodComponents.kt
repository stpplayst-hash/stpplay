package com.stpplay.android.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stpplay.android.R
import com.stpplay.android.data.Channel
import com.stpplay.android.data.ContentType

/** Ordenações (mesmos valores internos que o banco já usava). */
enum class VodSort(val key: String, val labelRes: Int) {
    ADDED("Adicionado", R.string.sort_added),
    NAME("Nome", R.string.sort_name),
    RATING("IMDb", R.string.sort_imdb),
    YEAR("Ano", R.string.sort_year)
}

/** Mesma ordem do banco: recém adicionados = streamId maior primeiro; empate por nome. */
fun sortVod(items: List<Channel>, sort: VodSort): List<Channel> = when (sort) {
    VodSort.ADDED -> items.sortedWith(compareByDescending<Channel> { it.streamId?.toLongOrNull() ?: Long.MIN_VALUE }.thenBy { it.name })
    VodSort.NAME -> items.sortedBy { it.name.lowercase() }
    VodSort.RATING -> items.sortedWith(compareByDescending<Channel> { it.rating?.replace(',', '.')?.toFloatOrNull() ?: -1f }.thenBy { it.name })
    VodSort.YEAR -> items.sortedWith(compareByDescending<Channel> { it.year?.take(4)?.toIntOrNull() ?: -1 }.thenBy { it.name })
}

/**
 * Catálogo de filmes ou séries já filtrado para o perfil:
 * perfil infantil só vê conteúdo infantil; palavras bloqueadas e categorias com PIN somem
 * quando a opção "ocultar bloqueados" está ligada (desligada, o PIN protege o acesso).
 */
@Composable
fun rememberSafeVod(viewModel: PlayerViewModel, type: ContentType): List<Channel> {
    // Regra única de proteção (Kids, palavras-chave, bloqueados) vem pronta do ViewModel
    val safeChannels by viewModel.safeChannels.collectAsState()
    return remember(safeChannels, type) { safeChannels.filter { it.type == type } }
}

/**
 * Categorias na ordem do servidor ([serverOrder], como o painel entrega). Categorias que o servidor
 * não listou vão para o fim, em ordem alfabética. Sem ordem guardada (ex.: lista M3U), usa a
 * regra antiga: as mais procuradas primeiro, depois alfabética.
 */
fun sortVodGroups(items: List<Channel>, type: ContentType, serverOrder: List<String> = emptyList()): List<String> {
    if (serverOrder.isNotEmpty()) return orderByServer(items.asSequence().mapNotNull { it.group }, serverOrder)
    return sortVodGroupsByPopularity(items, type)
}

private fun sortVodGroupsByPopularity(items: List<Channel>, type: ContentType): List<String> {
    val priority = if (type == ContentType.MOVIE) listOf("lançamentos", "recém adicionados", "q.cinema", "4k")
    else listOf("lançamentos", "recém adicionados", "netflix", "globoplay", "hbo")
    return items.asSequence()
        .mapNotNull { it.group?.trim()?.takeIf { g -> g.isNotEmpty() } }
        .distinct()
        .sortedWith(compareBy<String> { g ->
            val n = g.lowercase()
            priority.indexOfFirst { n.contains(it) }.let { if (it == -1) Int.MAX_VALUE else it }
        }.thenBy { it })
        .toList()
}

/** Ordena só NOMES de categorias (barra lateral vinda de SQL), com a mesma regra de [sortVodGroups]. */
fun orderVodCategoryNames(names: Collection<String>, type: ContentType, serverOrder: List<String> = emptyList()): List<String> {
    val clean = names.mapNotNull { it.trim().takeIf { g -> g.isNotEmpty() } }.distinct()
    if (serverOrder.isNotEmpty()) return orderByServer(clean.asSequence(), serverOrder)
    val priority = if (type == ContentType.MOVIE) listOf("lançamentos", "recém adicionados", "q.cinema", "4k")
    else listOf("lançamentos", "recém adicionados", "netflix", "globoplay", "hbo")
    return clean.sortedWith(compareBy<String> { g ->
        val n = g.lowercase()
        priority.indexOfFirst { n.contains(it) }.let { if (it == -1) Int.MAX_VALUE else it }
    }.thenBy { it })
}

/** Linha "2024 · ★ 7,1" abaixo do pôster. Só mostra o que existe. */
fun vodMeta(item: Channel): String = listOfNotNull(
    item.year?.take(4)?.takeIf { it.isNotBlank() && it != "0" },
    item.rating?.takeIf { it.isNotBlank() && it != "0" && it != "0.0" }?.let { "★ ${it.replace('.', ',')}" }
).joinToString("  ·  ")

/**
 * Pôster da grade (celular): capa 2:3 sem borda, título e ano/nota embaixo.
 * Favorito aparece como um pequeno selo no canto, só quando o título está na lista.
 */
@Composable
fun VodGridPoster(item: Channel, isFavorite: Boolean, onClick: () -> Unit) {
    val vm: PlayerViewModel = hiltViewModel()
    val watchedIds by vm.watchedIds.collectAsState()
    val isWatched = item.type != ContentType.LIVE && item.streamId != null && item.streamId in watchedIds
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2 / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(LiveSurface)
        ) {
            if (item.logo.isNullOrBlank()) {
                DynamicLogoPlaceholder(item.name, Modifier.fillMaxSize())
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current).data(item.logo).crossfade(true).build(),
                    contentDescription = item.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    error = painterResource(R.drawable.logo_dark)
                )
            }
            if (isFavorite) {
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp)
                        .clip(CircleShape).background(LiveInk.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Favorite, null, tint = Color(0xFFFF453A), modifier = Modifier.size(14.dp))
                }
            }
            if (isWatched) {
                WatchedBadge(Modifier.align(Alignment.TopStart).padding(6.dp))
            }
        }
        Column(Modifier.padding(horizontal = 2.dp)) {
            Text(com.stpplay.android.data.DisplayName.name(item.name), style = MaterialTheme.typography.bodySmall, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val meta = vodMeta(item)
            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = LiveMuted, maxLines = 1)
        }
    }
}

/** Chip de ordenação da TV. Em foco: branco. Selecionado: fundo sutil + ponto dourado. */
@Composable
fun TvSortChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "sortScale")
    val bg by animateColorAsState(
        when { focused -> Color.White; selected -> LiveSurfaceHigh; else -> Color.Transparent }, label = "sortBg"
    )
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .height(36.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (focused) LiveInk else if (selected) Color.White else LiveMuted)
        if (selected && !focused) Box(Modifier.size(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    }
}
