package com.stpplay.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stpplay.android.R
import com.stpplay.android.data.Channel
import com.stpplay.android.data.ContentType

/**
 * Página de Filmes (ou Séries) no celular, numa tela só:
 * busca, categorias em chips, ordenação e grade de pôsteres com título e ano/nota.
 */
@Composable
fun MobileVodScreen(
    viewModel: PlayerViewModel,
    favorites: Set<String>,
    type: ContentType,
    onShowDetail: (Channel) -> Unit
) {
    val items = rememberSafeVod(viewModel, type)
    val lockedCategories by viewModel.lockedCategories.collectAsState()

    val categoryOrder by viewModel.categoryOrder.collectAsState()
    // Categorias na mesma ordem do servidor (Filmes e Séries)
    val serverOrder = categoryOrder[type].orEmpty()
    val groups = remember(items, favorites, serverOrder) {
        buildList {
            add(LIVE_GROUP_ALL)
            if (items.any { favorites.contains(it.streamId) }) add(LIVE_GROUP_FAVORITES)
            addAll(sortVodGroups(items, type, serverOrder))
        }
    }

    var selectedGroup by rememberSaveable(type) { mutableStateOf(LIVE_GROUP_ALL) }
    var query by rememberSaveable(type) { mutableStateOf("") }
    var sort by rememberSaveable(type) { mutableStateOf(VodSort.ADDED) }
    var showSortMenu by remember { mutableStateOf(false) }
    var groupToUnlock by remember { mutableStateOf<String?>(null) }
    var itemAfterPin by remember { mutableStateOf<Channel?>(null) }
    LaunchedEffect(groups) { if (selectedGroup !in groups) selectedGroup = LIVE_GROUP_ALL }

    val visible = remember(items, favorites, selectedGroup, query, sort) {
        val base = when (selectedGroup) {
            LIVE_GROUP_ALL -> items
            LIVE_GROUP_FAVORITES -> items.filter { favorites.contains(it.streamId) }
            else -> items.filter { it.group?.trim() == selectedGroup }
        }
        val searched = if (query.isBlank()) base else base.filter { it.name.contains(query.trim(), ignoreCase = true) }
        sortVod(searched, sort)
    }

    val gridState = rememberLazyGridState()
    LaunchedEffect(selectedGroup, query, sort) { gridState.scrollToItem(0) }

    // Categoria protegida: pede o PIN antes de abrir (a menos que o chip dela já esteja desbloqueado)
    fun open(item: Channel) {
        val group = item.group?.trim()
        if (group != null && lockedCategories.contains(group) && selectedGroup != group) {
            itemAfterPin = item
            groupToUnlock = group
        } else onShowDetail(item)
    }

    val title = stringResource(if (type == ContentType.MOVIE) R.string.movies_title else R.string.series_title)
    val countText = stringResource(if (type == ContentType.MOVIE) R.string.vod_movies_count else R.string.vod_series_count, items.size)

    Column(modifier = Modifier.fillMaxSize().background(LiveInk).statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Text(countText, style = MaterialTheme.typography.bodyMedium, color = LiveMuted, modifier = Modifier.padding(bottom = 4.dp))
        }

        LiveSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.vod_search_hint),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(groups, key = { it }) { group ->
                val locked = lockedCategories.contains(group)
                LiveCategoryChip(group = group, selected = selectedGroup == group, locked = locked) {
                    if (locked && selectedGroup != group) { itemAfterPin = null; groupToUnlock = group } else selectedGroup = group
                }
            }
        }

        // Ordenação: um botão discreto com menu
        Box(Modifier.padding(start = 12.dp)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { showSortMenu = true }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Sort, null, tint = LiveMuted, modifier = Modifier.size(18.dp))
                Text(stringResource(sort.labelRes), style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }, containerColor = LiveSurfaceHigh) {
                VodSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource(option.labelRes), color = Color.White) },
                        trailingIcon = { if (option == sort) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = { sort = option; showSortMenu = false }
                    )
                }
            }
        }

        if (visible.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 64.dp, start = 32.dp, end = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(if (type == ContentType.SERIES) Icons.Outlined.VideoLibrary else Icons.Outlined.Movie, null, tint = LiveMuted, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.no_titles_found), style = MaterialTheme.typography.bodyLarge, color = LiveMuted, textAlign = TextAlign.Center)
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier.fillMaxSize(),
                // Espaço no fim para a barra de navegação flutuante
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 140.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(visible, key = { it.streamId ?: it.url }) { item ->
                    VodGridPoster(item = item, isFavorite = favorites.contains(item.streamId), onClick = { open(item) })
                }
            }
        }
    }

    groupToUnlock?.let { group ->
        ParentalPinDialog(
            onDismiss = { groupToUnlock = null; itemAfterPin = null },
            onVerify = { viewModel.verifyParentalPin(it) },
            onSuccess = {
                val pending = itemAfterPin
                if (pending != null) onShowDetail(pending) else selectedGroup = group
                itemAfterPin = null
                groupToUnlock = null
            },
            title = stringResource(R.string.unlock_category),
            description = stringResource(R.string.enter_pin_to_access, group)
        )
    }
}
