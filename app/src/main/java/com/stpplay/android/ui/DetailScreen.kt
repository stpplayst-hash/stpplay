package com.stpplay.android.ui

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stpplay.android.R
import com.stpplay.android.data.Channel
import com.stpplay.android.data.ChannelWithProgress
import com.stpplay.android.data.ContentType
import com.stpplay.android.database.EpgProgramEntity
import kotlinx.coroutines.delay

/**
 * Tela de detalhes de filme, série ou canal.
 * Celular: capa grande no topo, ações e conteúdo abaixo. TV/telas largas: capa à esquerda e informações ao lado.
 */
@Composable
fun ContentDetailScreen(
    channel: Channel,
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    onPlay: (Channel) -> Unit,
    onShowDetail: (Channel) -> Unit
) {
    val layout = adaptiveLayout()
    val isWide = layout.isWideLayout
    val context = LocalContext.current

    val allChannels by viewModel.channels.collectAsState()

    // Downloads: só para filmes/episódios e assinaturas pagas em dia
    val offlineItems by viewModel.offlineItems.collectAsState()
    val offlineBlock by viewModel.offlineBlock.collectAsState()
    val canDownload = offlineBlock == com.stpplay.android.data.OfflinePolicy.Block.NONE
    // Versões do mesmo filme em outras qualidades (ex.: "[SD]"), para escolher no download
    val safeAll by viewModel.safeChannels.collectAsState()
    val movieVariants by produceState(listOf(channel), channel, safeAll) {
        value = if (channel.type == ContentType.MOVIE) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            com.stpplay.android.data.QualityVariants.variantsOf(channel, safeAll)
        } else listOf(channel)
    }
    // Baixado em qualquer qualidade conta como baixado
    val movieDownload = offlineItems.find { item -> movieVariants.any { com.stpplay.android.download.OfflineDownloads.idFor(it) == item.id } }
    val showMovieDownload = channel.type == ContentType.MOVIE && channel.streamId != null && (canDownload || movieDownload != null)
    var downloadToDelete by remember { mutableStateOf<com.stpplay.android.download.OfflineItem?>(null) }
    var downloadToConfirm by remember { mutableStateOf<Channel?>(null) }
    val downloadStarted = stringResource(R.string.dl_started)
    val onDownloadClick: (Channel, com.stpplay.android.download.OfflineItem?) -> Unit = { target, item ->
        when {
            item == null -> if (canDownload) downloadToConfirm = target // mostra o tamanho antes

            item.isFailed -> viewModel.retryDownload(item)
            else -> downloadToDelete = item // baixado: apagar; em andamento: cancelar
        }
    }
    val episodesWithProgress by viewModel.episodesWithProgress.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val episodesFailed by viewModel.episodesFailed.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val trailerUrl by viewModel.currentTrailerUrl.collectAsState()
    val fetchedDuration by viewModel.currentDuration.collectAsState()
    val isLargeText by viewModel.largeTextMode.collectAsState()
    val isFavorite = favorites.contains(channel.streamId)

    val similarContent = remember(allChannels, channel) {
        allChannels.filter {
            (it.categoryId == channel.categoryId || it.group == channel.group) &&
                it.type == channel.type && it.streamId != channel.streamId
        }.shuffled().take(15)
    }

    val upcomingPrograms by remember(channel) {
        if (channel.type == ContentType.LIVE && channel.streamId != null) viewModel.getUpcomingPrograms(channel.streamId, channel.epgChannelId)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    LaunchedEffect(channel) {
        if (channel.type == ContentType.SERIES) viewModel.loadSeriesDetails(channel)
        channel.streamId?.let {
            if (channel.type == ContentType.LIVE) viewModel.loadEpg(it)
            viewModel.loadTrailer(channel)
        }
    }

    val cleanName = remember(channel.name) { channel.name.replace(Regex("\\(\\d{4}\\)"), "").trim() }

    // Temporadas e "próximo episódio": continua de onde parou, ou começa pelo primeiro
    val seasons = remember(episodesWithProgress) { episodesWithProgress.groupBy { it.channel.group ?: "1" } }
    val nextEpisode = remember(episodesWithProgress) {
        val lastIdx = episodesWithProgress.indexOfLast { it.progress > 0.05f }
        when {
            lastIdx == -1 -> episodesWithProgress.firstOrNull()
            episodesWithProgress[lastIdx].progress > 0.92f -> episodesWithProgress.getOrNull(lastIdx + 1) ?: episodesWithProgress[lastIdx]
            else -> episodesWithProgress[lastIdx]
        }
    }
    val nextEpisodeCode = nextEpisode?.let { ep ->
        val seasonEps = seasons[ep.channel.group ?: "1"].orEmpty()
        stringResource(R.string.episode_code, seasonNumber(ep.channel.group), (seasonEps.indexOf(ep) + 1).toString())
    }
    val isResume = channel.type == ContentType.SERIES && episodesWithProgress.any { it.progress > 0.05f }

    val primaryLabel = when {
        channel.type == ContentType.SERIES && isResume && nextEpisodeCode != null -> "${stringResource(R.string.continue_label)}  $nextEpisodeCode"
        channel.type == ContentType.SERIES && nextEpisodeCode != null -> "${stringResource(R.string.watch)}  $nextEpisodeCode"
        else -> stringResource(R.string.watch)
    }
    val onPrimary = {
        if (channel.type == ContentType.SERIES) nextEpisode?.let { onPlay(it.channel) } else onPlay(channel)
        Unit
    }
    val openTrailer: (() -> Unit)? = trailerUrl?.takeIf { it.isNotBlank() }?.let { url ->
        {
            try {
                context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
            } catch (e: Exception) {
                Toast.makeText(context, context.getString(R.string.could_not_open_link), Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Só mostra o que o servidor mandou (nada de ano ou gênero inventado)
    val meta = listOfNotNull(
        channel.year?.take(4)?.takeIf { y -> y.isNotBlank() && y != "0" },
        if (channel.type == ContentType.MOVIE) formatDuration(channel.duration ?: fetchedDuration) else null,
        channel.genre?.split(',', '/')?.firstOrNull()?.trim()?.takeIf { g -> g.isNotEmpty() },
        channel.rating?.takeIf { r -> r.isNotBlank() && r != "0" && r != "0.0" }?.let { r -> "IMDb ${r.replace('.', ',')}" }
    )
    val seasonsText = if (channel.type == ContentType.SERIES && seasons.isNotEmpty()) pluralStringResource(R.plurals.seasons_count, seasons.size, seasons.size) else null
    val metaLine = (meta + listOfNotNull(seasonsText)).joinToString("  ·  ")

    val kicker = when (channel.type) {
        ContentType.SERIES -> stringResource(R.string.type_series)
        ContentType.LIVE -> stringResource(R.string.live_badge)
        else -> stringResource(R.string.type_movie)
    }.uppercase()

    val primaryFocus = remember { FocusRequester() }
    LaunchedEffect(channel) {
        if (layout.isTv) { delay(400); try { primaryFocus.requestFocus() } catch (_: Exception) {} }
    }

    Box(modifier = Modifier.fillMaxSize().background(LiveInk)) {
        // Fundo: a própria capa, ampliada e desfocada
        AsyncImage(
            model = channel.logo,
            contentDescription = null,
            modifier = Modifier.fillMaxSize().blur(40.dp).graphicsLayer { alpha = 0.35f },
            contentScale = ContentScale.Crop
        )
        Box(
            Modifier.fillMaxSize().background(
                if (isWide) Brush.horizontalGradient(0f to LiveInk.copy(0.55f), 0.6f to LiveInk.copy(0.85f), 1f to LiveInk)
                else Brush.verticalGradient(0f to LiveInk.copy(0.2f), 0.45f to LiveInk.copy(0.75f), 0.7f to LiveInk)
            )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .then(if (isWide) Modifier.padding(start = layout.edgeEnd(32.dp), end = layout.edgeEnd(32.dp), top = layout.edgeVertical(20.dp)) else Modifier.statusBarsPadding())
        ) {
            // Voltar (+ relógio na TV)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = if (isWide) 0.dp else 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DetailIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_label_short), onBack)
                Spacer(Modifier.weight(1f))
                if (isWide) TvClock()
            }

            if (isWide) {
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                    DetailPoster(channel.logo, Modifier.width(if (layout.isCompactHeight) 150.dp else 200.dp))
                    Spacer(Modifier.width(36.dp))
                    Column(Modifier.weight(1f).widthIn(max = 720.dp)) {
                        DetailInfo(kicker, cleanName, metaLine, channel, isLargeText, wide = true)
                        Spacer(Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            HeroButton(text = primaryLabel, icon = Icons.Default.PlayArrow, primary = true, isTv = layout.isTv, modifier = Modifier.focusRequester(primaryFocus), onClick = onPrimary)
                            if (channel.type != ContentType.LIVE && channel.streamId != null) {
                                HeroButton(text = stringResource(R.string.my_list), icon = if (isFavorite) Icons.Default.Check else Icons.Default.Add, primary = false, isTv = layout.isTv, onClick = { viewModel.toggleFavorite(channel.streamId) })
                            }
                            openTrailer?.let { HeroButton(text = stringResource(R.string.trailer_label), icon = Icons.Outlined.Movie, primary = false, isTv = layout.isTv, onClick = it) }
                            if (showMovieDownload) {
                                val (label, icon) = downloadButtonState(movieDownload)
                                HeroButton(text = label, icon = icon, primary = false, isTv = layout.isTv, onClick = { onDownloadClick(channel, movieDownload) })
                            }
                        }
                    }
                }
            } else {
                // Celular: capa em destaque, centralizada
                Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                    DetailPoster(channel.logo, Modifier.width(176.dp))
                }
                Column(Modifier.padding(horizontal = 20.dp).padding(top = 24.dp)) {
                    DetailInfo(kicker, cleanName, metaLine, channel, isLargeText, wide = false)
                    Spacer(Modifier.height(18.dp))
                    DetailWideButton(primaryLabel, Icons.Default.PlayArrow, onPrimary)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        if (channel.type != ContentType.LIVE && channel.streamId != null) {
                            DetailTextAction(if (isFavorite) Icons.Default.Check else Icons.Default.Add, stringResource(R.string.my_list)) { viewModel.toggleFavorite(channel.streamId) }
                        }
                        openTrailer?.let { DetailTextAction(Icons.Outlined.Movie, stringResource(R.string.trailer_label), it) }
                        if (showMovieDownload) {
                            val (label, icon) = downloadButtonState(movieDownload)
                            DetailTextAction(icon, label) { onDownloadClick(channel, movieDownload) }
                        }
                    }
                }
            }

            val sectionPad = if (isWide) 0.dp else 20.dp
            Spacer(Modifier.height(32.dp))

            // Episódios
            if (channel.type == ContentType.SERIES) {
                if (isLoading && episodesWithProgress.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else if (seasons.isNotEmpty()) {
                    var selectedSeason by remember(seasons) { mutableStateOf((nextEpisode?.channel?.group ?: "1").takeIf { it in seasons } ?: seasons.keys.first()) }
                    Text(stringResource(R.string.episodes_label), style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.padding(horizontal = sectionPad))
                    if (seasons.size > 1) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = sectionPad, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(seasons.keys.toList()) { season ->
                                if (isWide) {
                                    TvSortChip(label = seasonLabel(season), selected = selectedSeason == season, onClick = { selectedSeason = season })
                                } else {
                                    LiveCategoryChip(group = seasonLabel(season), selected = selectedSeason == season, locked = false) { selectedSeason = season }
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.height(12.dp))
                    }
                    val eps = seasons[selectedSeason].orEmpty()
                    if (isWide) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                            itemsIndexed(eps, key = { _, e -> e.channel.streamId ?: e.channel.url }) { i, ep ->
                                EpisodeCardTv(ep, i + 1, channel.logo, isNext = ep == nextEpisode) { onPlay(ep.channel) }
                            }
                        }
                    } else {
                        Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            eps.forEachIndexed { i, ep ->
                                val epDownload = offlineItems.find { it.id == com.stpplay.android.download.OfflineDownloads.idFor(ep.channel) }
                                EpisodeRowPhone(
                                    ep, i + 1, channel.logo, isNext = ep == nextEpisode,
                                    download = epDownload,
                                    showDownload = canDownload || epDownload != null,
                                    onDownloadClick = { onDownloadClick(ep.channel, epDownload) }
                                ) { onPlay(ep.channel) }
                            }
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                } else if (episodesFailed) {
                    // Falhou ao buscar os episódios: avisa e deixa tentar de novo
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = sectionPad + 4.dp, vertical = 8.dp),
                        horizontalAlignment = if (isWide) Alignment.Start else Alignment.CenterHorizontally
                    ) {
                        Text(stringResource(R.string.err_episodes), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
                        Spacer(Modifier.height(12.dp))
                        HeroButton(
                            text = stringResource(R.string.try_again),
                            icon = Icons.Default.Refresh,
                            primary = false,
                            isTv = isWide
                        ) { viewModel.loadSeriesDetails(channel) }
                    }
                    Spacer(Modifier.height(28.dp))
                }
            }

            // Programação do canal
            if (channel.type == ContentType.LIVE) {
                DetailEpg(upcomingPrograms, viewModel, channel.name, Modifier.padding(horizontal = if (isWide) 0.dp else 12.dp))
                Spacer(Modifier.height(28.dp))
            }

            // Semelhantes
            if (channel.type != ContentType.LIVE && similarContent.isNotEmpty()) {
                Text(
                    text = stringResource(if (channel.type == ContentType.MOVIE) R.string.similar_movies else R.string.similar_series),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = sectionPad)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = sectionPad, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(similarContent, key = { it.streamId ?: it.url }) { item ->
                        NetflixPosterItem(channel = item, onClick = { onShowDetail(item) })
                    }
                }
            }
            Spacer(Modifier.height(if (isWide) 48.dp else 40.dp))
            if (!isWide) Spacer(Modifier.navigationBarsPadding())
        }
    }

    downloadToConfirm?.let { target ->
        DownloadConfirmDialog(
            variants = if (target.type == ContentType.MOVIE) movieVariants else listOf(target),
            initial = target,
            viewModel = viewModel,
            onConfirm = { chosen ->
                viewModel.startDownload(chosen, if (chosen.type == ContentType.SERIES) channel.name else null)
                android.widget.Toast.makeText(context, downloadStarted, android.widget.Toast.LENGTH_SHORT).show()
                downloadToConfirm = null
            },
            onDismiss = { downloadToConfirm = null }
        )
    }

    downloadToDelete?.let { item ->
        DownloadDeleteDialog(
            item = item,
            onConfirm = { viewModel.removeDownload(item.id); downloadToDelete = null },
            onDismiss = { downloadToDelete = null }
        )
    }
}

/* ---------- Peças da tela ---------- */

private fun seasonNumber(group: String?): String = group?.filter { it.isDigit() }?.takeIf { it.isNotEmpty() } ?: "1"

@Composable
private fun seasonLabel(group: String): String {
    // Nomes vindos do servidor ("Temporada 2", "Season 2") ficam como estão; número solto vira "Temporada N"
    return if (group.all { it.isDigit() }) "${stringResource(R.string.seasons).removeSuffix("s").removeSuffix("S")} $group" else group
}

@Composable
private fun DetailPoster(logo: String?, modifier: Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(2 / 3f)
            .shadow(24.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(LiveSurface)
    ) {
        AsyncImage(model = logo, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop, error = painterResource(R.drawable.logo))
    }
}

@Composable
private fun DetailInfo(kicker: String, title: String, meta: String, channel: Channel, isLargeText: Boolean, wide: Boolean) {
    var expanded by remember(channel) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(kicker, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
        Text(
            title,
            style = if (wide) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
            color = Color.White,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.78f))

        val description = channel.description?.takeIf { it.isNotBlank() }
        if (description != null) {
            val bodyStyle = if (isLargeText) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium
            Column(
                Modifier
                    .animateContentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
            ) {
                Text(
                    description,
                    style = bodyStyle,
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = if (expanded) Int.MAX_VALUE else if (wide) 4 else 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (description.length > 140) {
                    Text(
                        stringResource(if (expanded) R.string.show_less else R.string.show_more),
                        style = bodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
        val credits = listOfNotNull(
            channel.genre?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.genre_label) to it },
            channel.director?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.director_label) to it },
            channel.cast?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.cast_label) to it }
        )
        credits.forEach { (label, value) ->
            Text(
                "$label: $value",
                style = MaterialTheme.typography.bodySmall,
                color = LiveMuted,
                maxLines = if (expanded) 4 else 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Botão principal do celular: branco, largura total. */
@Composable
private fun DetailWideButton(text: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .clickable(onClick = onClick)
            .semantics { role = Role.Button },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = LiveInk, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, fontSize = MaterialTheme.typography.titleSmall.fontSize, color = LiveInk)
    }
}

/** Ação secundária do celular: ícone com texto embaixo (Minha lista, Trailer). */
@Composable
private fun DetailTextAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = LiveMuted)
    }
}

/** Botão redondo translúcido (voltar). Na TV, foco = fundo branco. */
@Composable
private fun DetailIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (focused) Color.White else LiveInk.copy(alpha = 0.5f))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick, onClickLabel = label),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (focused) LiveInk else Color.White, modifier = Modifier.size(22.dp))
    }
}

/** Episódio no celular: miniatura 16:9 com progresso, número, nome e duração. */
@Composable
private fun EpisodeRowPhone(
    ep: ChannelWithProgress,
    number: Int,
    seriesLogo: String?,
    isNext: Boolean,
    download: com.stpplay.android.download.OfflineItem? = null,
    showDownload: Boolean = false,
    onDownloadClick: () -> Unit = {},
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isNext) LiveSurface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EpisodeThumb(ep, seriesLogo, Modifier.width(132.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("$number. ${episodeTitle(ep.channel.name, number)}", style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            formatDuration(ep.channel.duration)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = LiveMuted) }
            if (download != null && !download.isDone) {
                Text(downloadButtonState(download).first, style = MaterialTheme.typography.labelSmall, color = if (download.isFailed) DestructiveRed else MaterialTheme.colorScheme.primary)
            }
        }
        if (showDownload) {
            val (label, icon) = downloadButtonState(download)
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDownloadClick, onClickLabel = label),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = if (download == null) stringResource(R.string.dl_download_episode) else label,
                    tint = if (download?.isDone == true) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/** Episódio na TV: card 16:9 com foco Google TV. */
@Composable
private fun EpisodeCardTv(ep: ChannelWithProgress, number: Int, seriesLogo: String?, isNext: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val isTv = adaptiveLayout().isTv
    Column(Modifier.width(250.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EpisodeThumb(
            ep, seriesLogo,
            Modifier
                .tvFocusRing(focused, isTv, 10.dp)
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .clickable(onClick = onClick)
        )
        Text(
            "$number. ${episodeTitle(ep.channel.name, number)}",
            style = MaterialTheme.typography.titleSmall,
            color = if (focused || isNext) Color.White else Color.White.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = if (isTv) 5.dp else 0.dp)
        )
    }
}

@Composable
private fun EpisodeThumb(ep: ChannelWithProgress, seriesLogo: String?, modifier: Modifier) {
    Box(modifier.aspectRatio(16 / 9f).clip(RoundedCornerShape(10.dp)).background(LiveSurfaceHigh)) {
        AsyncImage(
            model = ep.channel.logo?.takeIf { it.isNotBlank() } ?: seriesLogo,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            error = painterResource(R.drawable.logo)
        )
        Box(Modifier.align(Alignment.Center).size(34.dp).clip(CircleShape).background(LiveInk.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        if (ep.progress > 0.01f) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(0.25f))) {
                Box(Modifier.fillMaxWidth(ep.progress).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}

/** Tira do nome do episódio o nome da série e o código "S01E02", quando o servidor manda tudo junto. */
private fun episodeTitle(raw: String, number: Int): String {
    val cleaned = raw
        .substringAfterLast(" - ", raw)
        .replace(Regex("(?i)\\bS\\d{1,2}\\s?E\\d{1,3}\\b"), "")
        .trim(' ', '-', '.', ':')
    return cleaned.ifBlank { raw }
}

/** Programação do canal na tela de detalhes, com lembrete em cada programa futuro. */
@Composable
private fun DetailEpg(programs: List<EpgProgramEntity>, viewModel: PlayerViewModel, channelName: String, modifier: Modifier) {
    val reminders by viewModel.activeReminders.collectAsState()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.epg_guide), style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp))
        if (programs.isEmpty()) {
            Text(stringResource(R.string.no_epg), style = MaterialTheme.typography.bodyMedium, color = LiveMuted, modifier = Modifier.padding(horizontal = 8.dp))
        }
        val now = System.currentTimeMillis()
        programs.forEach { p ->
            val isNow = now in p.startTimestamp until p.stopTimestamp
            val hasReminder = reminders.any { it.streamId == p.streamId && it.startTimestamp == p.startTimestamp }
            var focused by remember { mutableStateOf(false) }
            val bg by animateColorAsState(if (focused) Color.White else if (isNow) LiveSurface else Color.Transparent, label = "epgBg")
            val fg = if (focused) LiveInk else Color.White
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg)
                    .onFocusChanged { focused = it.isFocused }
                    .clickable(enabled = !isNow) { viewModel.toggleReminder(p, channelName) }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(programTimeRange(p), style = MaterialTheme.typography.bodySmall, color = if (focused) LiveInk.copy(0.65f) else LiveMuted, modifier = Modifier.width(92.dp))
                Column(Modifier.weight(1f)) {
                    if (isNow) Text(stringResource(R.string.now_label), style = MaterialTheme.typography.labelSmall, color = if (focused) LiveInk else MaterialTheme.colorScheme.primary)
                    Text(p.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (isNow) {
                        Box(Modifier.padding(top = 6.dp).fillMaxWidth(0.6f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(fg.copy(0.15f))) {
                            Box(Modifier.fillMaxWidth(programProgress(p, now)).fillMaxHeight().background(if (focused) LiveInk else MaterialTheme.colorScheme.primary))
                        }
                    }
                }
                if (!isNow) {
                    Icon(
                        if (hasReminder) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                        contentDescription = stringResource(if (hasReminder) R.string.remove_caps else R.string.reminder_label),
                        tint = if (focused) LiveInk else if (hasReminder) MaterialTheme.colorScheme.primary else LiveMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
