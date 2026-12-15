package com.stpplay.android.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stpplay.android.R
import com.stpplay.android.data.Channel
import com.stpplay.android.data.ContentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import java.text.Normalizer

private enum class SearchFilter { ALL, LIVE, MOVIES, SERIES }

private data class SearchResults(
    val live: List<Channel> = emptyList(),
    val movies: List<Channel> = emptyList(),
    val series: List<Channel> = emptyList()
) {
    val total get() = live.size + movies.size + series.size
}

private val diacritics = Regex("\\p{Mn}+")

/** Minúsculas e sem acentos: "Ação" encontra "acao". */
private fun normalizeForSearch(s: String): String =
    diacritics.replace(Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD), "")

/** 0 = começa com a busca, 1 = uma palavra começa com ela, 2 = contém, -1 = não bate. */
private fun matchRank(name: String, q: String): Int {
    val n = normalizeForSearch(name)
    val i = n.indexOf(q)
    return when {
        i < 0 -> -1
        i == 0 -> 0
        !n[i - 1].isLetterOrDigit() -> 1
        else -> 2
    }
}

@Composable
fun SearchScreen(
    viewModel: PlayerViewModel,
    favorites: Set<String>,
    onNavigate: (Screen) -> Unit,
    onShowDetail: (Channel) -> Unit
) {
    val layout = adaptiveLayout()
    val channels by viewModel.channels.collectAsState()
    val lockedCategories by viewModel.lockedCategories.collectAsState()
    val shouldHideLocked by viewModel.shouldHideLockedCategories.collectAsState()
    val keywords by viewModel.keywordFilters.collectAsState()
    val currentProfile by viewModel.currentProfile.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState(initial = emptyList())
    val isKids = currentProfile?.isKids == true

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(SearchFilter.ALL) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    var showParentalDialog by remember { mutableStateOf(false) }
    var pendingChannel by remember { mutableStateOf<Channel?>(null) }
    var parentalAction by remember { mutableStateOf<((Channel) -> Unit)?>(null) }

    // Mesmos filtros das outras telas: perfil infantil, palavras bloqueadas e categorias ocultas
    val safeChannels = remember(channels, isKids, keywords, lockedCategories, shouldHideLocked) {
        channels.filter { ch ->
            val group = ch.group?.trim() ?: ""
            when {
                isKids -> Channel.isKidsContent(ch)
                shouldHideLocked -> keywords.none { group.contains(it, ignoreCase = true) } && !lockedCategories.contains(group)
                else -> true
            }
        }
    }

    // Busca fora da thread principal, com uma pequena pausa entre as teclas
    val results by produceState(SearchResults(), safeChannels, searchQuery) {
        val q = normalizeForSearch(searchQuery.trim())
        if (q.isEmpty()) { value = SearchResults(); return@produceState }
        delay(220)
        value = withContext(Dispatchers.Default) {
            val ranked = safeChannels.mapNotNull { ch -> matchRank(ch.name, q).takeIf { it >= 0 }?.let { ch to it } }
                .sortedWith(compareBy<Pair<Channel, Int>> { it.second }.thenBy { it.first.name.length })
                .map { it.first }
            SearchResults(
                live = ranked.filter { it.type == ContentType.LIVE },
                movies = ranked.filter { it.type == ContentType.MOVIE },
                series = ranked.filter { it.type == ContentType.SERIES }
            )
        }
    }

    LaunchedEffect(searchQuery) {
        if (searchQuery.trim().length >= 3) {
            delay(2000)
            viewModel.saveSearch(searchQuery.trim())
        }
    }
    LaunchedEffect(Unit) { try { focusRequester.requestFocus() } catch (_: Exception) {} }

    fun checkParentalAndExecute(channel: Channel, action: (Channel) -> Unit) {
        if (lockedCategories.contains(channel.group?.trim())) {
            pendingChannel = channel
            parentalAction = action
            showParentalDialog = true
        } else {
            action(channel)
        }
    }
    val openLive: (Channel) -> Unit = { checkParentalAndExecute(it) { ch -> viewModel.selectChannel(ch) } }
    val openVod: (Channel) -> Unit = { checkParentalAndExecute(it) { ch -> onShowDetail(ch) } }

    val sidePadding = if (layout.isWideLayout) layout.safeHorizontal else 16.dp
    val posterWidth = if (layout.isTv) 140.dp else 108.dp

    Box(modifier = Modifier.fillMaxSize().background(LiveInk)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (layout.isWideLayout) Modifier.padding(top = layout.contentTop) else Modifier.statusBarsPadding().padding(top = 16.dp))
        ) {
            Column(Modifier.padding(start = sidePadding, end = if (layout.isWideLayout) layout.edgeEnd(16.dp) else 16.dp)) {
                if (!layout.isWideLayout) {
                    Text(stringResource(R.string.search_title), style = MaterialTheme.typography.headlineMedium, color = Color.White, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
                }
                LiveSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = stringResource(R.string.search_placeholder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (layout.isWideLayout) Modifier.widthIn(max = 720.dp) else Modifier)
                        .focusRequester(focusRequester),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        if (searchQuery.isNotBlank()) viewModel.saveSearch(searchQuery.trim())
                        focusManager.clearFocus()
                    })
                )
                if (searchQuery.isNotBlank() && results.total > 0) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SearchFilterChip(stringResource(R.string.search_filter_all), results.total, filter == SearchFilter.ALL) { filter = SearchFilter.ALL }
                        if (results.live.isNotEmpty()) SearchFilterChip(stringResource(R.string.nav_live), results.live.size, filter == SearchFilter.LIVE) { filter = SearchFilter.LIVE }
                        if (results.movies.isNotEmpty()) SearchFilterChip(stringResource(R.string.movies_title), results.movies.size, filter == SearchFilter.MOVIES) { filter = SearchFilter.MOVIES }
                        if (results.series.isNotEmpty()) SearchFilterChip(stringResource(R.string.series_title), results.series.size, filter == SearchFilter.SERIES) { filter = SearchFilter.SERIES }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            // Filtro sem resultados (a busca mudou): volta para "Tudo"
            LaunchedEffect(results) {
                val empty = when (filter) {
                    SearchFilter.LIVE -> results.live.isEmpty()
                    SearchFilter.MOVIES -> results.movies.isEmpty()
                    SearchFilter.SERIES -> results.series.isEmpty()
                    SearchFilter.ALL -> false
                }
                if (empty) filter = SearchFilter.ALL
            }

            when {
                searchQuery.isBlank() -> SearchStart(
                    recent = recentSearches.map { it.query },
                    sidePadding = sidePadding,
                    onPick = { searchQuery = it },
                    onClear = { viewModel.clearSearchHistory() }
                )
                results.total == 0 -> SearchEmpty(
                    icon = Icons.Default.SearchOff,
                    title = stringResource(R.string.no_results_found, searchQuery.trim()),
                    text = stringResource(R.string.search_no_results_hint)
                )
                else -> {
                    val gridState = rememberLazyGridState()
                    val liveTitle = stringResource(R.string.live_channels)
                    val moviesTitle = stringResource(R.string.movies_title)
                    val seriesTitle = stringResource(R.string.series_title)
                    LaunchedEffect(filter, searchQuery) { gridState.scrollToItem(0) }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(posterWidth),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = sidePadding - 6.dp, end = if (layout.isWideLayout) layout.edgeEnd(16.dp) else 10.dp, bottom = if (layout.isWideLayout) 48.dp else 140.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (filter) {
                            SearchFilter.ALL -> {
                                if (results.live.isNotEmpty()) {
                                    sectionHeader(liveTitle, results.live.size, showSeeAll = results.live.size > 5) { filter = SearchFilter.LIVE }
                                    liveRows(results.live.take(5), favorites, viewModel, openLive)
                                }
                                if (results.movies.isNotEmpty()) {
                                    sectionHeader(moviesTitle, results.movies.size, showSeeAll = results.movies.size > 12) { filter = SearchFilter.MOVIES }
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        PosterStrip(results.movies.take(12), favorites, posterWidth, openVod)
                                    }
                                }
                                if (results.series.isNotEmpty()) {
                                    sectionHeader(seriesTitle, results.series.size, showSeeAll = results.series.size > 12) { filter = SearchFilter.SERIES }
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        PosterStrip(results.series.take(12), favorites, posterWidth, openVod)
                                    }
                                }
                            }
                            SearchFilter.LIVE -> liveRows(results.live, favorites, viewModel, openLive)
                            SearchFilter.MOVIES -> posterGrid(results.movies, favorites, openVod)
                            SearchFilter.SERIES -> posterGrid(results.series, favorites, openVod)
                        }
                    }
                }
            }
        }

        if (showParentalDialog) {
            ParentalPinDialog(
                onDismiss = { showParentalDialog = false },
                onVerify = { viewModel.verifyParentalPin(it) },
                onSuccess = {
                    showParentalDialog = false
                    pendingChannel?.let { parentalAction?.invoke(it) }
                },
                title = stringResource(R.string.restricted_access),
                description = stringResource(R.string.enter_pin_to_access, pendingChannel?.group ?: "")
            )
        }
    }
}

private fun LazyGridScope.sectionHeader(title: String, count: Int, showSeeAll: Boolean, onSeeAll: () -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Spacer(Modifier.width(8.dp))
            Text(count.toString(), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
            Spacer(Modifier.weight(1f))
            if (showSeeAll) {
                var focused by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (focused) Color.White else Color.Transparent)
                        .onFocusChanged { focused = it.isFocused }
                        .clickable(onClick = onSeeAll)
                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.search_see_all), style = MaterialTheme.typography.labelLarge, color = if (focused) LiveInk else LiveMuted)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = if (focused) LiveInk else LiveMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private fun LazyGridScope.liveRows(list: List<Channel>, favorites: Set<String>, viewModel: PlayerViewModel, onClick: (Channel) -> Unit) {
    items(list, key = { "live-" + (it.streamId ?: it.url) }, span = { GridItemSpan(maxLineSpan) }, contentType = { "live" }) { channel ->
        val program by remember(channel.streamId) {
            channel.streamId?.let { viewModel.getCurrentProgramForChannel(it, channel.epgChannelId) } ?: flowOf(null)
        }.collectAsState(initial = null)
        var focused by remember { mutableStateOf(false) }
        LiveChannelRow(
            channel = channel,
            program = program,
            isFavorite = favorites.contains(channel.streamId),
            focused = focused,
            highlight = false,
            onToggleFavorite = { viewModel.toggleFavorite(channel.streamId) },
            modifier = Modifier.onFocusChanged { focused = it.isFocused },
            onClick = { onClick(channel) }
        )
    }
}

private fun LazyGridScope.posterGrid(list: List<Channel>, favorites: Set<String>, onClick: (Channel) -> Unit) {
    items(list, key = { "vod-" + (it.streamId ?: it.url) }, contentType = { "poster" }) { item ->
        SearchPoster(item, favorites.contains(item.streamId)) { onClick(item) }
    }
}

@Composable
private fun PosterStrip(list: List<Channel>, favorites: Set<String>, posterWidth: androidx.compose.ui.unit.Dp, onClick: (Channel) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(list, key = { it.streamId ?: it.url }) { item ->
            Box(Modifier.width(posterWidth)) { SearchPoster(item, favorites.contains(item.streamId)) { onClick(item) } }
        }
    }
}

/** Pôster com anel de foco na TV. */
@Composable
private fun SearchPoster(item: Channel, isFavorite: Boolean, onClick: () -> Unit) {
    val isTv = adaptiveLayout().isTv
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .padding(4.dp)
            .tvFocusRing(focused, isTv, 12.dp)
            .onFocusChanged { focused = it.hasFocus }
    ) {
        VodGridPoster(item, isFavorite, onClick)
    }
}

@Composable
private fun SearchFilterChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        when { selected -> Color.White; focused -> LiveSurfaceHigh; else -> LiveSurface }, label = "filterBg"
    )
    val fg = if (selected) LiveInk else Color.White
    Row(
        modifier = Modifier
            .then(if (focused) Modifier.tvFocusRing(true, true, 999.dp) else Modifier)
            .height(36.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = fg)
        Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = if (selected) LiveInk.copy(alpha = 0.55f) else LiveMuted)
    }
}

/** Antes de digitar: buscas recentes em pílulas, ou uma dica. */
@Composable
private fun SearchStart(recent: List<String>, sidePadding: androidx.compose.ui.unit.Dp, onPick: (String) -> Unit, onClear: () -> Unit) {
    if (recent.isEmpty()) {
        SearchEmpty(icon = Icons.Default.Search, title = null, text = stringResource(R.string.search_empty_hint))
        return
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = sidePadding)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 4.dp)) {
            Text(stringResource(R.string.recent_searches), style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.weight(1f))
            var focused by remember { mutableStateOf(false) }
            Text(
                stringResource(R.string.clear_history),
                style = MaterialTheme.typography.labelLarge,
                color = if (focused) LiveInk else LiveMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (focused) Color.White else Color.Transparent)
                    .onFocusChanged { focused = it.isFocused }
                    .clickable(onClick = onClear)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            recent.forEach { q ->
                var focused by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (focused) Color.White else LiveSurface)
                        .onFocusChanged { focused = it.isFocused }
                        .clickable { onPick(q) }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.History, null, tint = if (focused) LiveInk else LiveMuted, modifier = Modifier.size(16.dp))
                    Text(q, style = MaterialTheme.typography.bodyMedium, color = if (focused) LiveInk else Color.White, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SearchEmpty(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String?, text: String) {
    Box(Modifier.fillMaxSize().padding(bottom = 120.dp, start = 32.dp, end = 32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(LiveSurface), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = LiveMuted, modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(16.dp))
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, color = LiveMuted, textAlign = TextAlign.Center)
        }
    }
}
