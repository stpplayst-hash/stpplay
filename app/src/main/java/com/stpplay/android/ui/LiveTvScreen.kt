package com.stpplay.android.ui

import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.stpplay.android.R
import com.stpplay.android.data.Channel
import com.stpplay.android.database.EpgProgramEntity
import com.stpplay.android.ui.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun TvLiveTvScreen(
    favorites: Set<String>,
    viewModel: PlayerViewModel,
    onNavigate: (Screen) -> Unit
) {
    val layout = adaptiveLayout()
    val isCompactHeight = layout.isCompactHeight
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var categorySearch by remember { mutableStateOf("") }
    var channelSearch by remember { mutableStateOf("") }
    var isGridView by remember { mutableStateOf(false) }
    val lockedCategories by viewModel.lockedCategories.collectAsState()
    val shouldHideLocked by viewModel.shouldHideLockedCategories.collectAsState()
    val activeReminders by viewModel.activeReminders.collectAsState()
    val recentLiveChannels by viewModel.recentLiveChannels.collectAsState()
    val categoryOrder by viewModel.categoryOrder.collectAsState()
    val serverOrder = categoryOrder[com.stpplay.android.data.ContentType.LIVE].orEmpty()
    val favoriteChannels by viewModel.favoriteChannels.collectAsState()

    // Regra única de proteção: só aparecem categorias que têm algum canal permitido ao perfil
    val safeChannels by viewModel.safeChannels.collectAsState()
    val channels = remember(safeChannels) { safeChannels.filter { it.type == com.stpplay.android.data.ContentType.LIVE } }
    val allGroups = remember(channels, recentLiveChannels, favoriteChannels, serverOrder) {
        buildList {
            if (recentLiveChannels.isNotEmpty()) add(LIVE_GROUP_RECENT)
            if (favoriteChannels.any { it.type == com.stpplay.android.data.ContentType.LIVE }) add(LIVE_GROUP_FAVORITES)
            addAll(sortLiveGroups(channels.mapNotNull { it.group?.trim()?.takeIf { g -> g.isNotEmpty() } }, serverOrder))
        }
    }
    val recentLabel = stringResource(R.string.recent_category)
    val favoritesLabel = stringResource(R.string.favorites)
    val filteredGroups = remember(allGroups, categorySearch) {
        allGroups.filter {
            val label = when (it) { LIVE_GROUP_RECENT -> recentLabel; LIVE_GROUP_FAVORITES -> favoritesLabel; else -> it }
            label.contains(categorySearch, ignoreCase = true)
        }
    }

    var selectedGroup by remember { mutableStateOf("") }
    var groupToUnlock by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(allGroups) {
        if (selectedGroup.isEmpty() || !allGroups.contains(selectedGroup)) {
            selectedGroup = allGroups.firstOrNull() ?: ""
        }
    }

    val groupChannels = remember(channels, selectedGroup, recentLiveChannels, favoriteChannels) {
        when (selectedGroup) {
            LIVE_GROUP_RECENT -> recentLiveChannels
            LIVE_GROUP_FAVORITES -> favoriteChannels.filter { it.type == com.stpplay.android.data.ContentType.LIVE }
            else -> channels.filter { it.group?.trim() == selectedGroup }
        }
    }
    val filteredChannels = remember(groupChannels, channelSearch) {
        groupChannels.filter { it.name.contains(channelSearch, ignoreCase = true) }
    }
    val groupCounts = remember(channels) { channels.groupingBy { it.group }.eachCount() }

    var focusedChannel by remember { mutableStateOf(filteredChannels.firstOrNull()) }
    var selectedEpgProgram by remember { mutableStateOf<EpgProgramEntity?>(null) }
    val initialFocusRequester = remember { FocusRequester() }

    val isTv = layout.isTv
    LaunchedEffect(Unit) {
        if (!isTv) return@LaunchedEffect // foco automático só faz sentido com controle remoto
        delay(1000)
        try { initialFocusRequester.requestFocus() } catch (_: Exception) {}
    }

    val upcomingPrograms by remember(focusedChannel) {
        selectedEpgProgram = null
        val ch = focusedChannel
        if (ch?.streamId != null) viewModel.getUpcomingPrograms(ch.streamId, ch.epgChannelId)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    val focusedProgram by remember(focusedChannel) {
        val ch = focusedChannel
        if (ch?.streamId != null) viewModel.getCurrentProgramForChannel(ch.streamId, ch.epgChannelId)
        else kotlinx.coroutines.flow.flowOf(null)
    }.collectAsState(initial = null)

    // Prévia sem som. "Pronto" = primeiro quadro desenhado de verdade (antes era um atraso fixo de 1,5s).
    var isVideoReady by remember { mutableStateOf(false) }
    val previewPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            addListener(object : Player.Listener {
                override fun onRenderedFirstFrame() { isVideoReady = true }
            })
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) previewPlayer.pause()
            else if (event == Lifecycle.Event.ON_RESUME) previewPlayer.play()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            previewPlayer.release()
        }
    }

    LaunchedEffect(filteredChannels) {
        if (filteredChannels.isNotEmpty() && (focusedChannel == null || !filteredChannels.contains(focusedChannel))) {
            focusedChannel = filteredChannels.first()
        }
    }

    LaunchedEffect(focusedChannel) {
        isVideoReady = false
        previewPlayer.stop()
        focusedChannel?.let { channel ->
            viewModel.loadEpg(channel.streamId ?: "")
            // Espera o controle parar num canal antes de abrir o vídeo:
            // percorrer a lista não abre uma conexão por canal (a conta pode ter só 1 conexão)
            delay(600)
            previewPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(channel.url)))
            previewPlayer.prepare()
            previewPlayer.play()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(LiveInk)) {
        // Fundo: logo do canal em foco, bem desfocado
        AnimatedContent(targetState = focusedChannel?.logo, label = "bg") { logo ->
            if (logo != null) {
                AsyncImage(model = logo, contentDescription = null, modifier = Modifier.fillMaxSize().blur(60.dp), contentScale = ContentScale.Crop, alpha = 0.18f)
            }
        }
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, LiveInk.copy(alpha = 0.6f), LiveInk))))

        Row(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.width(layout.railReplacementWidth))

            Column(modifier = Modifier.fillMaxSize().padding(top = layout.contentTop, start = 12.dp, end = layout.edgeEnd(if (isCompactHeight) 16.dp else 32.dp))) {
                // Cabeçalho: título, total e alternância lista/guia
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = if (isCompactHeight) 8.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.nav_live), style = if (isCompactHeight) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium, color = Color.White)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.live_channels_count, channels.size), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
                    Spacer(Modifier.weight(1f))
                    LiveViewToggle(isGridView = isGridView, onToggle = { isGridView = !isGridView })
                }

                if (isGridView) {
                    TvEpgGrid(
                        channels = filteredChannels,
                        viewModel = viewModel,
                        onChannelClick = { viewModel.selectChannel(it) }
                    )
                } else {
                    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 12.dp else 24.dp)) {
                        // CATEGORIAS
                        Column(modifier = Modifier.weight(0.30f)) {
                            LiveSearchField(
                                value = categorySearch,
                                onValueChange = { categorySearch = it },
                                placeholder = stringResource(R.string.search_category),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                            )
                            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                                items(filteredGroups, key = { it }) { group ->
                                    val isLocked = lockedCategories.contains(group.trim())
                                    TvCategoryItem(
                                        label = liveGroupLabel(group),
                                        icon = if (isLocked) Icons.Default.Lock else liveGroupIcon(group),
                                        count = if (isLocked || group == LIVE_GROUP_RECENT || group == LIVE_GROUP_FAVORITES) null else groupCounts[group],
                                        selected = selectedGroup == group,
                                        onFocus = { if (!isLocked) selectedGroup = group },
                                        onClick = { if (isLocked) groupToUnlock = group else selectedGroup = group }
                                    )
                                }
                            }
                        }

                        // CANAIS
                        Column(modifier = Modifier.weight(0.40f)) {
                            LiveSearchField(
                                value = channelSearch,
                                onValueChange = { channelSearch = it },
                                placeholder = stringResource(R.string.live_search_hint),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                            )
                            if (filteredChannels.isEmpty()) {
                                Text(stringResource(R.string.no_channels_found), style = MaterialTheme.typography.bodyLarge, color = LiveMuted, modifier = Modifier.padding(16.dp))
                            }
                            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                                itemsIndexed(filteredChannels, key = { _, ch -> ch.streamId ?: ch.url }) { index, channel ->
                                    var isFocused by remember { mutableStateOf(false) }
                                    val program by remember(channel.streamId) {
                                        channel.streamId?.let { viewModel.getCurrentProgramForChannel(it, channel.epgChannelId) }
                                            ?: kotlinx.coroutines.flow.flowOf(null)
                                    }.collectAsState(initial = null)
                                    LiveChannelRow(
                                        channel = channel,
                                        program = program,
                                        isFavorite = favorites.contains(channel.streamId),
                                        focused = isFocused,
                                        highlight = focusedChannel?.streamId == channel.streamId,
                                        compact = isCompactHeight,
                                        onToggleFavorite = { viewModel.toggleFavorite(channel.streamId) },
                                        onClick = { viewModel.selectChannel(channel) },
                                        modifier = Modifier
                                            .then(if (index == 0) Modifier.focusRequester(initialFocusRequester) else Modifier)
                                            .onFocusChanged { isFocused = it.hasFocus; if (it.hasFocus) focusedChannel = channel }
                                    )
                                }
                            }
                        }

                        // PRÉVIA E PROGRAMAÇÃO
                        Column(modifier = Modifier.weight(0.45f)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16 / 9f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.Black)
                            ) {
                                AndroidView(factory = { PlayerView(it).apply { player = previewPlayer; useController = false } }, modifier = Modifier.fillMaxSize())

                                // Enquanto o vídeo não aparece, mostra o logo do canal
                                androidx.compose.animation.AnimatedVisibility(visible = !isVideoReady, enter = fadeIn(), exit = fadeOut(tween(500))) {
                                    Box(modifier = Modifier.fillMaxSize().background(LiveSurface), contentAlignment = Alignment.Center) {
                                        // Enquanto carrega, preenche o fundo com o logo (recortado) sob um véu, em vez de ficar vazio
                                        focusedChannel?.logo?.takeIf { it.isNotBlank() }?.let { logo ->
                                            AsyncImage(model = logo, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                            Box(Modifier.fillMaxSize().background(LiveSurface.copy(alpha = 0.80f)))
                                        }
                                        ChannelLogoTile(focusedChannel?.logo, Modifier.size(width = 140.dp, height = 96.dp))
                                    }
                                }

                                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(0.85f))))

                                // Selo AO VIVO
                                Row(
                                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                                        .clip(RoundedCornerShape(6.dp)).background(LiveRedDot).padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    LiveDot(6.dp)
                                    Text(stringResource(R.string.live_badge), style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }

                                Column(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp)) {
                                    Text(channelNameText(focusedChannel?.name ?: ""), style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    focusedProgram?.let { p ->
                                        Text(p.title, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 6.dp)) {
                                            Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(0.2f))) {
                                                Box(Modifier.fillMaxWidth(programProgress(p)).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                                            }
                                            Text(programTimeRange(p), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(0.75f))
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Text(stringResource(R.string.programming_label), style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Spacer(modifier = Modifier.height(8.dp))

                            if (upcomingPrograms.isEmpty()) {
                                Text(stringResource(R.string.no_epg), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
                            }
                            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                                items(upcomingPrograms) { program ->
                                    TvEpgProgramItem(
                                        program = program,
                                        isNow = System.currentTimeMillis() in program.startTimestamp until program.stopTimestamp,
                                        expanded = selectedEpgProgram == program,
                                        hasReminder = activeReminders.any { it.streamId == program.streamId && it.startTimestamp == program.startTimestamp },
                                        onToggleExpand = { selectedEpgProgram = if (selectedEpgProgram == program) null else program },
                                        onToggleReminder = { viewModel.toggleReminder(program, focusedChannel?.name ?: "") }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    groupToUnlock?.let { group ->
        ParentalPinDialog(
            onDismiss = { groupToUnlock = null },
            onVerify = { viewModel.verifyParentalPin(it) },
            onSuccess = {
                selectedGroup = group
                groupToUnlock = null
            },
            title = stringResource(R.string.unlock_category),
            description = stringResource(R.string.enter_pin_to_access, group)
        )
    }
}

/** Alternância entre lista de canais e guia em grade. Foco: pílula branca. */
@Composable
private fun LiveViewToggle(isGridView: Boolean, onToggle: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (focused) Color.White else LiveSurface)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val fg = if (focused) LiveInk else Color.White
        Icon(if (isGridView) Icons.AutoMirrored.Filled.List else Icons.Default.GridView, null, tint = fg, modifier = Modifier.size(18.dp))
        Text(stringResource(if (isGridView) R.string.mode_list else R.string.mode_grid), style = MaterialTheme.typography.labelMedium, color = fg)
    }
}

/** Categoria na coluna da esquerda. Selecionada: fundo sutil + ponto dourado. Em foco: pílula branca. */
@Composable
internal fun TvCategoryItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    count: Int?,
    selected: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        when { focused -> Color.White; selected -> LiveSurfaceHigh; else -> Color.Transparent }, label = "catBg"
    )
    val fg = if (focused) LiveInk else if (selected) Color.White else Color.White.copy(alpha = 0.75f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).then(if (focused) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier)
        )
        if (count != null) Text(count.toString(), style = MaterialTheme.typography.bodySmall, color = if (focused) LiveInk.copy(0.6f) else LiveMuted)
        if (selected && !focused) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        }
    }
}

/** Item da programação: horário, título; ao abrir mostra descrição e botão de lembrete. */
@Composable
private fun TvEpgProgramItem(
    program: EpgProgramEntity,
    isNow: Boolean,
    expanded: Boolean,
    hasReminder: Boolean,
    onToggleExpand: () -> Unit,
    onToggleReminder: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val time = remember(program) { programTimeRange(program) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (expanded && !focused) LiveSurfaceHigh else Color.Transparent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (focused) Color.White else Color.Transparent)
                .onFocusChanged { focused = it.isFocused }
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val fg = if (focused) LiveInk else Color.White
            Text(time, style = MaterialTheme.typography.bodySmall, color = if (focused) LiveInk.copy(0.65f) else LiveMuted, modifier = Modifier.width(92.dp))
            if (isNow) {
                Text(
                    stringResource(R.string.now_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (focused) LiveInk else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            Text(program.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (hasReminder) Icon(Icons.Default.NotificationsActive, null, tint = if (focused) LiveInk else MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        }

        if (expanded) {
            Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                Text(
                    text = program.description?.takeIf { it.isNotBlank() } ?: stringResource(R.string.no_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(0.7f),
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                )
                if (!isNow) {
                    var btnFocused by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (btnFocused) Color.White else Color.White.copy(alpha = 0.14f))
                            .onFocusChanged { btnFocused = it.isFocused }
                            .clickable(onClick = onToggleReminder)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val fg = if (btnFocused) LiveInk else Color.White
                        Icon(if (hasReminder) Icons.Default.NotificationsOff else Icons.Default.NotificationsActive, null, tint = fg, modifier = Modifier.size(16.dp))
                        Text(stringResource(if (hasReminder) R.string.remove_caps else R.string.reminder_label), style = MaterialTheme.typography.labelMedium, color = fg)
                    }
                }
            }
        }
    }
}
