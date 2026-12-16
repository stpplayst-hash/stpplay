package com.stpplay.android.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import com.stpplay.android.R
import com.stpplay.android.data.Channel
import com.stpplay.android.data.ContentType
import com.stpplay.android.data.ChannelWithProgress
import com.stpplay.android.database.EpgProgramEntity
import com.stpplay.android.ui.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun TvVodScreen(
    favorites: Set<String>,
    viewModel: PlayerViewModel,
    screenTitle: String,
    onNavigate: (Screen) -> Unit,
    onShowDetail: (Channel) -> Unit
) {
    val context = LocalContext.current
    val layout = adaptiveLayout()
    val isCompactHeight = layout.isCompactHeight
    val type = if (screenTitle.contains("Filmes", true) || screenTitle.contains("Movies", true)) ContentType.MOVIE else ContentType.SERIES

    // Mesmo catálogo filtrado do celular: respeita perfil infantil, palavras e categorias bloqueadas
    val safeItems = rememberSafeVod(viewModel, type)
    val lockedCategories by viewModel.lockedCategories.collectAsState()
    val posterSizeMultiplier by viewModel.posterSize.collectAsState()

    val categoryOrder by viewModel.categoryOrder.collectAsState()
    // Categorias na mesma ordem do servidor (Filmes e Séries)
    val serverOrder = categoryOrder[type].orEmpty()
    val groups = remember(safeItems, type, serverOrder) {
        buildList {
            add(LIVE_GROUP_ALL)
            add(LIVE_GROUP_FAVORITES)
            addAll(sortVodGroups(safeItems, type, serverOrder))
        }
    }
    val groupCounts = remember(safeItems) { safeItems.groupingBy { it.group?.trim() }.eachCount() }

    var selectedGroup by remember(type) { mutableStateOf(LIVE_GROUP_ALL) }
    var sort by remember { mutableStateOf(VodSort.ADDED) }

    val gridItems = remember(safeItems, favorites, selectedGroup, sort) {
        val base = when (selectedGroup) {
            LIVE_GROUP_ALL -> safeItems
            LIVE_GROUP_FAVORITES -> safeItems.filter { favorites.contains(it.streamId) }
            else -> safeItems.filter { it.group?.trim() == selectedGroup }
        }
        sortVod(base, sort)
    }

    var userFocusedItem by remember { mutableStateOf<Channel?>(null) }
    var autoRotationIndex by remember { mutableIntStateOf(0) }

    // Destaque: em "Tudo" prioriza lançamentos; senão, a própria categoria
    val bannerPool = remember(safeItems, selectedGroup, favorites) {
        val pool = when (selectedGroup) {
            LIVE_GROUP_ALL -> {
                val releases = safeItems.filter { channel ->
                    val group = (channel.group ?: "").uppercase()
                    group.contains("LANÇAMENTO") || group.contains("ESTREIA") || group.contains("NEW")
                }
                if (releases.isNotEmpty()) releases else safeItems
            }
            LIVE_GROUP_FAVORITES -> safeItems.filter { favorites.contains(it.streamId) }
            else -> safeItems.filter { it.group?.trim() == selectedGroup }
        }
        pool.filter { !it.logo.isNullOrBlank() }.take(15)
    }
    val currentBannerPool by rememberUpdatedState(bannerPool)

    LaunchedEffect(userFocusedItem) {
        if (userFocusedItem == null) {
            while (true) {
                delay(8000)
                val pool = currentBannerPool
                if (pool.isNotEmpty()) autoRotationIndex = (autoRotationIndex + 1) % pool.size
            }
        }
    }

    val bannerItem = remember(userFocusedItem, autoRotationIndex, bannerPool) {
        userFocusedItem ?: bannerPool.takeIf { it.isNotEmpty() }?.let { it[autoRotationIndex % it.size] }
    }
    LaunchedEffect(bannerItem) { bannerItem?.let { viewModel.prefetchChannelData(it) } }

    var groupToUnlock by remember { mutableStateOf<String?>(null) }
    var itemAfterPin by remember { mutableStateOf<Channel?>(null) }

    val featuredFocusRequester = remember { FocusRequester() }
    val sidebarFocusRequester = remember { FocusRequester() }
    val sortRowFocusRequester = remember { FocusRequester() }

    val isTv = layout.isTv
    LaunchedEffect(Unit) {
        if (!isTv) return@LaunchedEffect // foco automático só faz sentido com controle remoto
        delay(800)
        try { sidebarFocusRequester.requestFocus() } catch (_: Exception) {}
    }

    Box(modifier = Modifier.fillMaxSize().background(LiveInk)) {
        KenBurnsBackdrop(imageUrl = bannerItem?.logo)

        Row(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.width(layout.railReplacementWidth))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, top = layout.contentTop, end = layout.edgeEnd(24.dp))
            ) {
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 16.dp else 24.dp)) {
                    // 1. CATEGORIAS
                    Column(modifier = Modifier.weight(0.26f)) {
                        Text(
                            text = stringResource(if (type == ContentType.MOVIE) R.string.movies_title else R.string.series_title),
                            style = if (isCompactHeight) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = stringResource(if (type == ContentType.MOVIE) R.string.vod_movies_count else R.string.vod_series_count, safeItems.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiveMuted,
                            modifier = Modifier.padding(top = 2.dp, bottom = if (isCompactHeight) 10.dp else 16.dp)
                        )

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            itemsIndexed(groups, key = { _, g -> g }) { index, group ->
                                val isLocked = lockedCategories.contains(group.trim())
                                val count = when (group) {
                                    LIVE_GROUP_ALL -> safeItems.size
                                    LIVE_GROUP_FAVORITES -> safeItems.count { favorites.contains(it.streamId) }
                                    else -> groupCounts[group] ?: 0
                                }
                                // Trocar de categoria só depois de parar nela um instante (evita recalcular a grade a cada passo)
                                var focusedHere by remember { mutableStateOf(false) }
                                LaunchedEffect(focusedHere) {
                                    if (focusedHere && !isLocked && selectedGroup != group) {
                                        delay(300)
                                        selectedGroup = group
                                    }
                                }
                                Box(
                                    Modifier
                                        .then(if (index == 0) Modifier.focusRequester(sidebarFocusRequester) else Modifier)
                                        .onFocusChanged { focusedHere = it.hasFocus }
                                ) {
                                    TvCategoryItem(
                                        label = liveGroupLabel(group),
                                        icon = if (isLocked) Icons.Default.Lock else liveGroupIcon(group),
                                        count = if (isLocked || count == 0) null else count,
                                        selected = selectedGroup == group,
                                        onFocus = {},
                                        onClick = { if (isLocked) { itemAfterPin = null; groupToUnlock = group } else selectedGroup = group }
                                    )
                                }
                            }
                        }
                    }

                    // 2. DESTAQUE + ORDENAÇÃO + GRADE
                    Column(modifier = Modifier.weight(0.74f)) {
                        Box(modifier = Modifier.height(if (isCompactHeight) 200.dp else 250.dp).fillMaxWidth()) {
                            bannerItem?.let { item ->
                                FeaturedInfo(
                                    item = item,
                                    isExpanded = true,
                                    isSmallHeight = isCompactHeight,
                                    onShowDetail = onShowDetail,
                                    focusRequester = featuredFocusRequester
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VodSort.entries.forEachIndexed { index, option ->
                                TvSortChip(
                                    label = stringResource(option.labelRes),
                                    selected = sort == option,
                                    modifier = if (index == 0) Modifier.focusRequester(sortRowFocusRequester) else Modifier,
                                    onClick = { sort = option }
                                )
                            }
                        }

                        if (gridItems.isEmpty()) {
                            Text(stringResource(R.string.no_titles_found), style = MaterialTheme.typography.bodyLarge, color = LiveMuted, modifier = Modifier.padding(top = 16.dp))
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(if (isCompactHeight) (96 * posterSizeMultiplier).dp else (130 * posterSizeMultiplier).dp),
                            modifier = Modifier.focusProperties { up = sortRowFocusRequester },
                            contentPadding = PaddingValues(top = 6.dp, bottom = 48.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            itemsIndexed(gridItems, key = { _, it -> it.streamId ?: it.url }) { index, item ->
                                // Pré-carrega as próximas capas para a rolagem ficar fluida
                                LaunchedEffect(index) {
                                    for (i in 1..10) {
                                        gridItems.getOrNull(index + i)?.logo?.let { logo ->
                                            coil.Coil.imageLoader(context).enqueue(
                                                coil.request.ImageRequest.Builder(context).data(logo).build()
                                            )
                                        }
                                    }
                                }
                                NetflixPosterItem(
                                    channel = item,
                                    posterSizeMultiplier = posterSizeMultiplier,
                                    modifier = Modifier.fillMaxWidth(),
                                    onFocus = {
                                        userFocusedItem = item
                                        viewModel.onItemFocused(item)
                                    },
                                    onClick = {
                                        val group = item.group?.trim()
                                        if (group != null && lockedCategories.contains(group) && selectedGroup != group) {
                                            itemAfterPin = item
                                            groupToUnlock = group
                                        } else {
                                            onShowDetail(item)
                                        }
                                    }
                                )
                            }
                        }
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
}
