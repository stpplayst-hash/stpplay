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

    val lockedCategories by viewModel.lockedCategories.collectAsState()
    val posterSizeMultiplier by viewModel.posterSize.collectAsState()
    val profileId = viewModel.currentProfile.collectAsState().value?.id

    var selectedGroup by remember(type) { mutableStateOf(LIVE_GROUP_ALL) }
    var sort by remember { mutableStateOf(VodSort.ADDED) }

    // Categorias e contagens vêm de SQL (leve): não carrega o catálogo todo para a memória.
    val categories by remember(type) { viewModel.vodCategories(type) }.collectAsState(initial = emptyList())
    val totalCount by remember(type) { viewModel.vodTotalCount(type) }.collectAsState(initial = 0)
    val groups = remember(categories) {
        buildList {
            add(LIVE_GROUP_ALL)
            add(LIVE_GROUP_FAVORITES)
            addAll(categories.map { it.name })
        }
    }
    val groupCounts = remember(categories) { categories.associate { it.name to it.count } }

    // Grelha por páginas, direto da base de dados (a proteção é aplicada por página).
    val gridItems = remember(type, selectedGroup, sort, profileId) {
        val groupName = if (selectedGroup == LIVE_GROUP_ALL || selectedGroup == LIVE_GROUP_FAVORITES) null else selectedGroup
        viewModel.vodPaging(type, groupName, selectedGroup == LIVE_GROUP_FAVORITES, sort.key)
    }.collectAsLazyPagingItems()

    var userFocusedItem by remember { mutableStateOf<Channel?>(null) }
    var autoRotationIndex by remember { mutableIntStateOf(0) }
    // Ao trocar de categoria, recomeça o destaque (não fica preso num título da categoria anterior)
    LaunchedEffect(selectedGroup) { userFocusedItem = null; autoRotationIndex = 0 }

    // Destaque roda pelos primeiros títulos já carregados, quando nada está em foco
    val bannerPool = remember(gridItems.itemCount, selectedGroup) {
        gridItems.itemSnapshotList.items.filter { !it.logo.isNullOrBlank() }.take(15)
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
                        // Sem o título "Filmes"/"Séries" e o total: o menu de cima já diz onde estamos,
                        // e a categoria "Tudo" já mostra o total. Dá mais espaço à lista de categorias.
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            itemsIndexed(groups, key = { _, g -> g }) { index, group ->
                                val isLocked = lockedCategories.contains(group.trim())
                                val count = when (group) {
                                    LIVE_GROUP_ALL -> totalCount
                                    LIVE_GROUP_FAVORITES -> favorites.size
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

                    // 2. DESTAQUE (FIXO) + ORDENAÇÃO + GRADE
                    Column(modifier = Modifier.weight(0.74f)) {
                        // Destaque FIXO no topo: mostra sempre o filme em foco (nome, ano, classificação…)
                        // e NÃO sobe quando se percorrem os posters. Altura fixa para a grelha não saltar.
                        Box(
                            modifier = Modifier
                                .height(if (isCompactHeight) 128.dp else 168.dp)
                                .fillMaxWidth()
                        ) {
                            bannerItem?.let { item ->
                                FeaturedInfo(
                                    item = item,
                                    isExpanded = true,
                                    isSmallHeight = true,
                                    onShowDetail = onShowDetail,
                                    focusRequester = featuredFocusRequester,
                                    showDescription = false
                                )
                            }
                        }
                        // Ordenação FIXA
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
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
                        // GRADE só de posters (por páginas, direto da base de dados): rola por baixo do destaque fixo
                        val refreshing = gridItems.loadState.refresh is androidx.paging.LoadState.Loading
                        if (gridItems.itemCount == 0 && !refreshing) {
                            Text(stringResource(R.string.no_titles_found), style = MaterialTheme.typography.bodyLarge, color = LiveMuted, modifier = Modifier.padding(top = 16.dp))
                        } else {
                            // Rola por FILAS inteiras: ao mudar de fila, encosta a fila focada ao topo
                            // da grelha, para a fila focada aparecer sempre completa (sem posters cortados).
                            val hSpace = 14f
                            val posterW = (if (isCompactHeight) 96f else 130f) * posterSizeMultiplier
                            val gridState = rememberLazyGridState()
                            var focusedIndex by remember(type, selectedGroup, sort) { mutableIntStateOf(0) }
                            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                val columns = maxOf(1, ((maxWidth.value + hSpace) / (posterW + hSpace)).toInt())
                                LaunchedEffect(focusedIndex / columns, columns) {
                                    val firstOfRow = ((focusedIndex / columns) * columns)
                                        .coerceIn(0, maxOf(0, gridItems.itemCount - 1))
                                    gridState.animateScrollToItem(firstOfRow)
                                }
                                LazyVerticalGrid(
                                    state = gridState,
                                    columns = GridCells.Fixed(columns),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 24.dp),
                                    horizontalArrangement = Arrangement.spacedBy(hSpace.dp),
                                    verticalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    items(count = gridItems.itemCount, key = gridItems.itemKey { it.streamId ?: it.url }) { index ->
                                        val item = gridItems[index]
                                        if (item != null) {
                                            NetflixPosterItem(
                                                channel = item,
                                                posterSizeMultiplier = posterSizeMultiplier,
                                                modifier = Modifier.fillMaxWidth(),
                                                onFocus = {
                                                    focusedIndex = index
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
