package com.stpplay.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stpplay.android.R
import com.stpplay.android.data.Channel
import com.stpplay.android.data.ContentType
import kotlinx.coroutines.flow.flowOf

/**
 * Página Ao vivo no celular: tudo numa tela só.
 * Busca no topo, categorias em chips e a lista de canais com o programa que está passando agora.
 */
@Composable
fun MobileLiveScreen(
    viewModel: PlayerViewModel,
    favorites: Set<String>,
    onShowDetail: (Channel) -> Unit
) {
    val allChannels by viewModel.channels.collectAsState()
    val recent by viewModel.recentLiveChannels.collectAsState()
    val lockedCategories by viewModel.lockedCategories.collectAsState()
    val shouldHideLocked by viewModel.shouldHideLockedCategories.collectAsState()
    val keywords by viewModel.keywordFilters.collectAsState()
    val currentProfile by viewModel.currentProfile.collectAsState()
    val isKids = currentProfile?.isKids == true

    // Mesmos filtros de antes: perfil infantil, palavras bloqueadas e categorias com PIN
    val liveChannels = remember(allChannels, keywords, isKids, lockedCategories, shouldHideLocked) {
        val kidsWhitelist = listOf("Animação", "Infantil", "Kids", "Criança", "Desenho", "Biblic", "Bíblic", "Caminho da Fé", "Gospel")
        allChannels.asSequence()
            .filter { it.type == ContentType.LIVE }
            .filter { ch ->
                val group = ch.group?.trim() ?: ""
                when {
                    isKids -> kidsWhitelist.any { group.contains(it, ignoreCase = true) }
                    shouldHideLocked -> keywords.none { group.contains(it, ignoreCase = true) } && !lockedCategories.contains(group)
                    else -> true
                }
            }
            .toList()
    }

    val groups = remember(liveChannels, favorites, recent) {
        buildList {
            add(LIVE_GROUP_ALL)
            if (liveChannels.any { favorites.contains(it.streamId) }) add(LIVE_GROUP_FAVORITES)
            if (recent.isNotEmpty()) add(LIVE_GROUP_RECENT)
            addAll(sortLiveGroups(liveChannels.mapNotNull { it.group?.trim() }))
        }
    }

    var selectedGroup by rememberSaveable { mutableStateOf(LIVE_GROUP_ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var groupToUnlock by remember { mutableStateOf<String?>(null) }
    // Canal que vai tocar depois do PIN (categoria protegida)
    var channelAfterPin by remember { mutableStateOf<Channel?>(null) }

    // Toque no canal = tocar direto. Categoria protegida pede o PIN antes,
    // a menos que o chip dela já tenha sido desbloqueado.
    fun play(channel: Channel) {
        val group = channel.group?.trim()
        if (group != null && lockedCategories.contains(group) && selectedGroup != group) {
            channelAfterPin = channel
            groupToUnlock = group
        } else {
            viewModel.selectChannel(channel)
        }
    }
    LaunchedEffect(groups) { if (selectedGroup !in groups) selectedGroup = LIVE_GROUP_ALL }

    val visible = remember(liveChannels, recent, favorites, selectedGroup, query) {
        val base = when (selectedGroup) {
            LIVE_GROUP_ALL -> liveChannels
            LIVE_GROUP_FAVORITES -> liveChannels.filter { favorites.contains(it.streamId) }
            LIVE_GROUP_RECENT -> recent
            else -> liveChannels.filter { it.group?.trim() == selectedGroup }
        }
        if (query.isBlank()) base else base.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(selectedGroup, query) { listState.scrollToItem(0) }

    Column(modifier = Modifier.fillMaxSize().background(LiveInk).statusBarsPadding()) {
        // Cabeçalho
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(R.string.nav_live), style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Text(
                stringResource(R.string.live_channels_count, liveChannels.size),
                style = MaterialTheme.typography.bodyMedium,
                color = LiveMuted,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        LiveSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.live_search_hint),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(groups, key = { it }) { group ->
                val locked = lockedCategories.contains(group)
                LiveCategoryChip(group = group, selected = selectedGroup == group, locked = locked) {
                    if (locked && selectedGroup != group) { channelAfterPin = null; groupToUnlock = group } else selectedGroup = group
                }
            }
        }

        if (visible.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 64.dp, start = 32.dp, end = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Outlined.Tv, null, tint = LiveMuted, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.no_channels_found), style = MaterialTheme.typography.bodyLarge, color = LiveMuted, textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                // Espaço no fim para a barra de navegação flutuante
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(visible, key = { it.streamId ?: it.url }) { channel ->
                    val program by remember(channel.streamId) {
                        channel.streamId?.let { viewModel.getCurrentProgramForChannel(it, channel.epgChannelId) } ?: flowOf(null)
                    }.collectAsState(initial = null)
                    LiveChannelRow(
                        channel = channel,
                        program = program,
                        isFavorite = favorites.contains(channel.streamId),
                        focused = false,
                        highlight = false,
                        onToggleFavorite = { viewModel.toggleFavorite(channel.streamId) },
                        onClick = { play(channel) }
                    )
                }
            }
        }
    }

    groupToUnlock?.let { group ->
        ParentalPinDialog(
            onDismiss = { groupToUnlock = null; channelAfterPin = null },
            onVerify = { viewModel.verifyParentalPin(it) },
            onSuccess = {
                val pending = channelAfterPin
                if (pending != null) viewModel.selectChannel(pending) else selectedGroup = group
                channelAfterPin = null
                groupToUnlock = null
            },
            title = stringResource(R.string.unlock_category),
            description = stringResource(R.string.enter_pin_to_access, group)
        )
    }
}
