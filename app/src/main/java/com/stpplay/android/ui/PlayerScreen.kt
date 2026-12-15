package com.stpplay.android.ui

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.res.stringResource
import com.stpplay.android.R
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.content.Context
import android.media.AudioManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.stpplay.android.data.Channel
import com.stpplay.android.data.ContentType
import com.stpplay.android.database.EpgProgramEntity
import com.stpplay.android.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Locale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.graphics.nativeCanvas


sealed class Screen(val icon: ImageVector, val label: String) {
    object Search : Screen(Icons.Default.Search, "Busca Inteligente")
    object Home : Screen(Icons.Default.Home, "Home")
    object Live : Screen(Icons.Default.Tv, "Live TV")
    object Movies : Screen(Icons.Default.Movie, "Filmes")
    object Series : Screen(Icons.Default.VideoLibrary, "Séries")
    object Settings : Screen(Icons.Default.Settings, "Definições")
    object Profile : Screen(Icons.Default.Person, "Perfil")
}

@Composable
fun PlayerApp() {
    val viewModel: PlayerViewModel = hiltViewModel()
    val channels by viewModel.channels.collectAsState()
    val selectedChannel by viewModel.selectedChannel.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.errorMessage.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val isAutoLoggingIn by viewModel.isAutoLoggingIn.collectAsState()
    val isInitializing by viewModel.isInitializing.collectAsState()
    val isDataEmpty by viewModel.isDataEmpty.collectAsState()
    val isSubscriptionValid by viewModel.isSubscriptionValid.collectAsState()
    val currentProfile by viewModel.currentProfile.collectAsState()
    val profiles by viewModel.profiles.collectAsState(initial = emptyList())
    val hasParentalPin by viewModel.hasParentalPin.collectAsState()

    var currentScreen by remember { mutableStateOf<Screen>(Screen.Home) }
    var detailChannel by remember { mutableStateOf<Channel?>(null) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val activity = context.findActivity()

    val configuration = LocalConfiguration.current
    val isLandscape = adaptiveLayout().isLandscape
    val isWideScreen = adaptiveLayout().isLargeScreen
    val isTVLayout = adaptiveLayout().isWideLayout

    LaunchedEffect(currentScreen) { selectedGroup = null }

    val backHandlerEnabled = selectedChannel == null && (detailChannel != null || selectedGroup != null || currentScreen != Screen.Home)
    
    BackHandler(enabled = backHandlerEnabled) {
        when {
            detailChannel != null -> detailChannel = null
            selectedGroup != null -> {
                // Se estiver no modo TV e o grupo for limpo, pode haver necessidade de reajustar foco
                selectedGroup = null
            }
            currentScreen != Screen.Home -> currentScreen = Screen.Home
        }
    }

    // BackHandler para fechar o app
    BackHandler(enabled = !backHandlerEnabled && selectedChannel == null) {
        showExitConfirmDialog = true
    }

    if (showExitConfirmDialog) {
        AnimatedExitDialog(
            onDismiss = { showExitConfirmDialog = false },
            onConfirm = { activity?.finish() }
        )
    }

    if (selectedChannel != null) {
        PremiumPlayerScreen(
            channel = selectedChannel!!,
            viewModel = viewModel,
            onBack = { viewModel.clearSelected() }
        )
    } else if (detailChannel != null) {
        ContentDetailScreen(
            channel = detailChannel!!,
            viewModel = viewModel,
            onBack = { detailChannel = null },
            onPlay = { 
                viewModel.selectChannel(it)
                // detailChannel = null // Comentado para permitir voltar aos detalhes após fechar o player
            },
            onShowDetail = { detailChannel = it }
        )
    } else if (isInitializing || isAutoLoggingIn) {
        SplashScreen()
    } else if (isDataEmpty || !isSubscriptionValid) {
        SetupScreen(viewModel, isLoading, error)
    } else if (currentProfile == null) {
        ProfileSelectionScreen(
            profiles = profiles,
            hasParentalPin = hasParentalPin,
            onVerifyPin = { viewModel.verifyParentalPin(it) },
            onSelect = { viewModel.selectProfile(it) },
            onCreate = { name, isKids, color -> viewModel.createProfile(name, isKids, color) },
            onUpdate = { viewModel.updateProfile(it) },
            onDelete = { viewModel.deleteProfile(it) }
        )
    } else {
        if (isTVLayout) {
            // LAYOUT PARA SMART TV (Menu Lateral Integrado nas Telas)
            Box(modifier = Modifier.fillMaxSize().background(StpBackground)) {
                // Conteúdo Principal com Transição Animada
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(400, easing = LinearOutSlowInEasing)) + 
                         slideInHorizontally(animationSpec = tween(400, easing = LinearOutSlowInEasing), initialOffsetX = { 20 }))
                        .togetherWith(
                            fadeOut(animationSpec = tween(300)) + 
                            slideOutHorizontally(animationSpec = tween(300), targetOffsetX = { -20 })
                        )
                    },
                    label = "screen_transition"
                ) { targetScreen ->
                    when (targetScreen) {
                        Screen.Search -> SearchScreen(viewModel, favorites, onNavigate = { currentScreen = it }, onShowDetail = { detailChannel = it })
                        Screen.Home -> HomeScreen(
                            favorites = favorites,
                            viewModel = viewModel,
                            onNavigate = { currentScreen = it },
                            onShowDetail = { detailChannel = it },
                            onProfileClick = { currentScreen = Screen.Profile }
                        )
                        Screen.Live -> {
                            TvLiveTvScreen(favorites, viewModel, onNavigate = { currentScreen = it })
                        }
                        Screen.Movies -> {
                            TvVodScreen(favorites, viewModel, "Filmes", onNavigate = { currentScreen = it }, onShowDetail = { detailChannel = it })
                        }
                        Screen.Series -> {
                            TvVodScreen(favorites, viewModel, "Séries", onNavigate = { currentScreen = it }, onShowDetail = { detailChannel = it })
                        }
                        Screen.Settings -> SettingsScreen(viewModel, onNavigate = { currentScreen = it })
                        Screen.Profile -> ProfileScreen(viewModel, onNavigate = { currentScreen = it })
                    }
                }

                // Abas no topo (substitui o menu lateral), por cima do conteúdo
                TvTopNavigation(
                    currentScreen = currentScreen,
                    onNavigate = { currentScreen = it }
                )
            }
        } else {
            // LAYOUT PARA SMARTPHONE (Menu Inferior Imersivo)
            Scaffold(
                containerColor = Color.Transparent, // Essencial para o efeito vidro funcionar
                bottomBar = {
                    PremiumBottomNavigation(
                        currentScreen = currentScreen,
                        onScreenSelected = { currentScreen = it }
                    )
                }
            ) { paddingValues ->
                // O conteúdo agora preenche toda a tela, ignorando os paddings do Scaffold.
                // Usamos o padding bottom apenas para o container de conteúdo das telas
                // para que a imagem do background flua por trás de tudo.
                Box(modifier = Modifier.fillMaxSize()) {
                    val contentModifier = Modifier.padding(bottom = paddingValues.calculateBottomPadding())
                    
                    AnimatedContent(
                        targetState = currentScreen,
                        transitionSpec = {
                            fadeIn(tween(300)) togetherWith fadeOut(tween(250))
                        },
                        label = "mobile_transition"
                    ) { targetScreen ->
                        when (targetScreen) {
                            Screen.Search -> Box(modifier = contentModifier) { SearchScreen(viewModel, favorites, onNavigate = { currentScreen = it }, onShowDetail = { detailChannel = it }) }
                            Screen.Home -> HomeScreen(
                                favorites = favorites,
                                viewModel = viewModel,
                                onNavigate = { currentScreen = it },
                                onShowDetail = { detailChannel = it },
                                onProfileClick = { currentScreen = Screen.Profile }
                            )
                            Screen.Live -> {
                                MobileLiveScreen(viewModel, favorites, onShowDetail = { detailChannel = it })
                            }
                            Screen.Movies -> {
                                MobileVodScreen(viewModel, favorites, ContentType.MOVIE, onShowDetail = { detailChannel = it })
                            }
                            Screen.Series -> {
                                MobileVodScreen(viewModel, favorites, ContentType.SERIES, onShowDetail = { detailChannel = it })
                            }
                            Screen.Settings -> Box(modifier = contentModifier) { SettingsScreen(viewModel, onNavigate = { currentScreen = it }) }
                            Screen.Profile -> Box(modifier = contentModifier) { ProfileScreen(viewModel, onNavigate = { currentScreen = it }) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Barra de navegação flutuante do celular: pílula escura translúcida, afastada das bordas.
 * Item ativo: ícone preenchido e texto brancos + ponto dourado. Inativos: ícone de contorno, cinza.
 */
@Composable
fun PremiumBottomNavigation(currentScreen: Screen, onScreenSelected: (Screen) -> Unit) {
    val items = listOf(
        Triple(Screen.Home, stringResource(R.string.nav_home), Icons.Outlined.Home),
        Triple(Screen.Live, stringResource(R.string.nav_live), Icons.Outlined.Tv),
        Triple(Screen.Movies, stringResource(R.string.movies_title), Icons.Outlined.Movie),
        Triple(Screen.Series, stringResource(R.string.series_title), Icons.Outlined.VideoLibrary),
        Triple(Screen.Settings, stringResource(R.string.settings_title), Icons.Outlined.Settings)
    )
    val navLabel = stringResource(R.string.nav_main)
    val pill = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .shadow(24.dp, pill, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(pill)
                .background(Color(0xFF1C1C1F).copy(alpha = 0.94f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), pill)
                .padding(horizontal = 6.dp)
                .semantics { contentDescription = navLabel },
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (screen, label, outlinedIcon) ->
                val selected = currentScreen == screen
                val tint by animateColorAsState(
                    if (selected) Color.White else Color(0xFFA1A1AA), label = "navTint"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .selectable(
                            selected = selected,
                            role = androidx.compose.ui.semantics.Role.Tab,
                            onClick = { onScreenSelected(screen) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) screen.icon else outlinedIcon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = label,
                        color = tint,
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun PremiumPlayerScreen(channel: Channel, viewModel: PlayerViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = context.findActivity()
    
    // Garantir modo imersivo total durante a reprodução
    LaunchedEffect(Unit) {
        activity?.window?.let { window ->
            androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                hide(androidx.core.view.WindowInsetsCompat.Type.navigationBars())
                systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val currentProgram by viewModel.currentProgram.collectAsState()
    val isInPipMode by viewModel.isInPipMode.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    
    val configuration = LocalConfiguration.current
    val isLandscape = adaptiveLayout().isLandscape
    val isWideScreen = adaptiveLayout().isLargeScreen
    val isTVLayout = adaptiveLayout().isWideLayout
    val isCompactHeight = adaptiveLayout().isCompactHeight

    val bufferSize by viewModel.bufferSize.collectAsState()
    val decodingMode by viewModel.decodingMode.collectAsState()
    val customUA by viewModel.customUserAgent.collectAsState()

    val player = remember(bufferSize, decodingMode, customUA) {
        val userAgent = if (customUA.isNullOrBlank()) "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36" else customUA
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20000)
            .setReadTimeoutMs(20000)
            .setUserAgent(userAgent!!)
            
        val mediaSourceFactory = DefaultMediaSourceFactory(context).setDataSourceFactory(httpDataSourceFactory)
        
        // BUFFER CONFIG OTIMIZADA PARA REPRODUÇÃO INSTANTÂNEA
        val minBuffer = if (bufferSize == 0) 15000 else 35000
        val maxBuffer = if (bufferSize == 0) 50000 else 80000
        val bufferForPlayback = if (bufferSize == 0) 1000 else 2500
        val bufferForPlaybackAfterRebuffer = if (bufferSize == 0) 2500 else 5000
        
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                minBuffer, 
                maxBuffer, 
                bufferForPlayback, 
                bufferForPlaybackAfterRebuffer
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
            
        // DECODING CONFIG
        val renderersFactory = androidx.media3.exoplayer.DefaultRenderersFactory(context).apply {
            setExtensionRendererMode(if (decodingMode == 0) 
                androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON 
                else androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
            setEnableDecoderFallback(true)
        }
            
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setRenderersFactory(renderersFactory)
            .build()
    }

    val displayList by viewModel.quickList.collectAsState()

    LaunchedEffect(player, channel.streamId) {
        viewModel.loadQuickList(channel)
        if (channel.type == ContentType.LIVE) channel.streamId?.let { viewModel.loadEpg(it) }
        player.setMediaItem(MediaItem.fromUri(Uri.parse(channel.url)))
        player.prepare()
        player.playWhenReady = true
    }

    var currentTime by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }
    var isPlaying by remember { mutableStateOf(value = true) }
    var showControls by remember { mutableStateOf(value = true) }
    var showExitDialog by remember { mutableStateOf(value = false) }
    var showResumeDialog by remember { mutableStateOf(value = false) }
    var savedPosition by remember { mutableStateOf(0L) }
    var lastInteraction by remember { mutableStateOf(System.currentTimeMillis()) }
    val defaultResizeMode by viewModel.defaultResizeMode.collectAsState()
    var resizeMode by remember(defaultResizeMode) { mutableStateOf(defaultResizeMode) }
    var showTrackDialog by remember { mutableStateOf(false) }
    var trackTypeToSelect by remember { mutableStateOf(androidx.media3.common.C.TRACK_TYPE_TEXT) }
    var showQuickMenu by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableStateOf(1.0f) }
    var showBingeOverlay by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var isBuffering by remember { mutableStateOf(true) }
    // Retorno visual do toque duplo (avançar/voltar 10s)
    var seekFeedbackKey by remember { mutableIntStateOf(0) }
    var seekFeedbackForward by remember { mutableStateOf(true) }

    val playPauseFocusRequester = remember { FocusRequester() }
    val progressFocusRequester = remember { FocusRequester() }
    val rootFocusRequester = remember { FocusRequester() }

    // Gesture States
    var showGestureFeedback by remember { mutableStateOf(false) }
    var gestureIcon by remember { mutableStateOf(Icons.AutoMirrored.Filled.VolumeUp) }
    var gestureText by remember { mutableStateOf("") }
    var gestureProgress by remember { mutableStateOf(0f) }

    LaunchedEffect(lastInteraction) { 
        showControls = true
        delay(4500)
        if (!showQuickMenu && !showTrackDialog) showControls = false 
    }

    LaunchedEffect(showControls) {
        if (showControls) {
            if (!showQuickMenu && !showTrackDialog) {
                delay(100)
                try { playPauseFocusRequester.requestFocus() } catch (_: Exception) {}
            }
        } else {
            try { rootFocusRequester.requestFocus() } catch (_: Exception) {}
        }
    }

    // Initial focus
    LaunchedEffect(Unit) {
        delay(500)
        try { rootFocusRequester.requestFocus() } catch (_: Exception) {}
    }
    
    LaunchedEffect(player) { 
        if (channel.type != ContentType.LIVE) { 
            savedPosition = viewModel.getPlaybackPosition(channel.streamId)
            if (savedPosition > 5000) showResumeDialog = true 
        } 
    }

    // Gerenciamento robusto do botão voltar no Player
    BackHandler(enabled = !isInPipMode) {
        when {
            showQuickMenu -> showQuickMenu = false
            showTrackDialog -> showTrackDialog = false
            showControls -> showControls = false
            showExitDialog -> showExitDialog = false
            else -> showExitDialog = true
        }
    }

    // Use rememberUpdatedState para evitar problemas de captura no observer do ciclo de vida
    val currentIsInPipMode by rememberUpdatedState(isInPipMode)

    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event -> 
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                val act = context.findActivity()
                val isActivityInPip = act?.isInPictureInPictureMode ?: false
                
                // Só pausa se não estiver em PiP (tanto detectado pelo sistema quanto pelo ViewModel)
                if (!isActivityInPip && !currentIsInPipMode) {
                    player.pause() 
                }
            }
        }
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) { 
                isBuffering = state == Player.STATE_BUFFERING || state == Player.STATE_IDLE
                if (state == Player.STATE_READY) {
                    duration = player.duration
                    playbackError = null
                }
                if (state == Player.STATE_BUFFERING) {
                    playbackError = null
                }
                if (state == Player.STATE_ENDED) { 
                    viewModel.deletePlaybackPosition(channel.streamId)
                    if (channel.type == ContentType.SERIES) { 
                        val next = viewModel.playNextEpisode()
                        if (next != null) { 
                            player.setMediaItem(MediaItem.fromUri(Uri.parse(next.url)))
                            player.prepare()
                            player.play() 
                        } else onBack() 
                    } else onBack() 
                } 
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                android.util.Log.e("PlayerError", "Erro ExoPlayer: ${error.errorCodeName} (${error.errorCode})")
                playbackError = when (error.errorCode) {
                    androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> context.getString(R.string.player_err_internet)
                    androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                    androidx.media3.common.PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE -> context.getString(R.string.player_err_offline)
                    androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FAILED -> context.getString(R.string.player_err_format)
                    else -> context.getString(R.string.player_err_generic)
                }
            }
            override fun onPlayWhenReadyChanged(p: Boolean, r: Int) { 
                isPlaying = p 
                viewModel.setPlaybackActive(p)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        player.addListener(listener)
        onDispose { 
            if (channel.type != ContentType.LIVE) {
                val pos = player.currentPosition
                val dur = player.duration
                if (dur > 0 && pos > dur * 0.95) {
                    viewModel.deletePlaybackPosition(channel.streamId)
                } else {
                    viewModel.savePlaybackPosition(channel.streamId, pos, channel.parentId)
                }
            }
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release() 
            viewModel.setPlaybackActive(false)
        }
    }

    LaunchedEffect(isPlaying) { 
        while (isPlaying) { 
            currentTime = player.currentPosition
            
            // Lógica Binge-Watch: Aparece 20s antes do fim em Séries/Filmes
            if (channel.type != ContentType.LIVE && duration > 60000) {
                val remaining = duration - currentTime
                showBingeOverlay = remaining in 1000..20000
            }
            
            delay(1000) 
        } 
    }
    LaunchedEffect(playbackSpeed) { player.setPlaybackSpeed(playbackSpeed) }

    fun formatTime(ms: Long): String { 
        val totalSecs = ms / 1000
        val h = totalSecs / 3600
        val m = (totalSecs % 3600) / 60
        val s = totalSecs % 60
        return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s) 
    }

    val layout = adaptiveLayout()
    val isLive = channel.type == ContentType.LIVE
    val progressFraction = if (duration > 0) (currentTime.toFloat() / duration).coerceIn(0f, 1f) else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onKeyEvent false
                if (keyEvent.key == Key.Back) return@onKeyEvent false

                lastInteraction = System.currentTimeMillis()

                // Controles escondidos: qualquer tecla (menos Voltar) mostra os controles
                if (!showControls && !showQuickMenu && !showTrackDialog) {
                    showControls = true
                    when (keyEvent.key) {
                        Key.DirectionCenter, Key.Enter -> { if (player.isPlaying) player.pause() else player.play() }
                        Key.DirectionUp -> viewModel.playPreviousEpisode()
                        Key.DirectionDown -> viewModel.playNextEpisode()
                    }
                    return@onKeyEvent true
                }

                if (keyEvent.key == Key.Escape) {
                    showQuickMenu = false
                    showTrackDialog = false
                    showControls = false
                    return@onKeyEvent true
                }
                false
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        if (!isInPipMode) {
                            if (showQuickMenu) showQuickMenu = false
                            else if (showTrackDialog) showTrackDialog = false
                            else if (showControls) showControls = false
                            else lastInteraction = System.currentTimeMillis()
                        }
                    },
                    onDoubleTap = { offset ->
                        if (!isLive) {
                            val isRightSide = offset.x > size.width / 2
                            player.seekTo((player.currentPosition + if (isRightSide) 10000 else -10000).coerceAtLeast(0))
                            seekFeedbackForward = isRightSide
                            seekFeedbackKey++
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { showGestureFeedback = true },
                    onDragEnd = { showGestureFeedback = false },
                    onVerticalDrag = { change, dragAmount ->
                        val isRightSide = change.position.x > size.width / 2
                        if (isRightSide) {
                            // VOLUME
                            val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            val delta = -(dragAmount / 50).toInt()
                            val newVol = (currentVol + delta).coerceIn(0, maxVol)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
                            gestureIcon = if (newVol == 0) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp
                            gestureText = context.getString(R.string.player_volume)
                            gestureProgress = newVol.toFloat() / maxVol
                        } else {
                            // BRILHO
                            activity?.let { act ->
                                val params = act.window.attributes
                                val currentBrightness = if (params.screenBrightness < 0) 0.5f else params.screenBrightness
                                val newBrightness = (currentBrightness - dragAmount / 1000f).coerceIn(0.01f, 1.0f)
                                params.screenBrightness = newBrightness
                                act.window.attributes = params
                                gestureIcon = Icons.Default.Brightness6
                                gestureText = context.getString(R.string.player_brightness)
                                gestureProgress = newBrightness
                            }
                        }
                    }
                )
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    keepScreenOn = true
                    this.resizeMode = resizeMode
                    // Impedir que o PlayerView roube o foco do Compose no Android TV
                    isFocusable = false
                    isFocusableInTouchMode = false
                }
            },
            update = { view -> view.resizeMode = resizeMode },
            modifier = Modifier.fillMaxSize()
        )

        // Carregando (só quando os controles estão escondidos, para não brigar com o botão central)
        if (isBuffering && playbackError == null && !showControls && !isInPipMode) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center).size(48.dp)
            )
        }

        // Toque duplo: retorno visual de 10 s à esquerda ou à direita
        if (seekFeedbackKey > 0) {
            var visible by remember { mutableStateOf(false) }
            LaunchedEffect(seekFeedbackKey) { visible = true; delay(650); visible = false }
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(300)),
                modifier = Modifier.align(if (seekFeedbackForward) Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal = 56.dp)
            ) {
                Column(
                    modifier = Modifier.size(96.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(if (seekFeedbackForward) Icons.Default.FastForward else Icons.Default.FastRewind, null, tint = Color.White, modifier = Modifier.size(30.dp))
                    Text(stringResource(R.string.player_seek, 10), style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
            }
        }

        // Volume / brilho
        AnimatedVisibility(
            visible = showGestureFeedback,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .width(220.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(gestureIcon, contentDescription = gestureText, tint = Color.White, modifier = Modifier.size(22.dp))
                Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxWidth(gestureProgress.coerceIn(0f, 1f)).fillMaxHeight().background(Color.White))
                }
            }
        }

        // CONTROLES
        AnimatedVisibility(
            visible = showControls && !isInPipMode,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(250))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.75f),
                            0.28f to Color.Black.copy(alpha = 0.15f),
                            0.6f to Color.Black.copy(alpha = 0.15f),
                            1f to Color.Black.copy(alpha = 0.85f)
                        )
                    )
            ) {
                // Topo: voltar, título e ajuste de tela
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = layout.edgeEnd(16.dp), vertical = layout.edgeVertical(if (isCompactHeight) 8.dp else 14.dp)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerRoundButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_label), onTouch = { lastInteraction = System.currentTimeMillis() }) { showExitDialog = true }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(channel.name, style = if (isCompactHeight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val subtitle = if (isLive) currentProgram?.title else channel.group
                        if (!subtitle.isNullOrBlank()) {
                            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    PlayerRoundButton(
                        if (resizeMode == androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT) Icons.Default.Fullscreen else Icons.Default.FullscreenExit,
                        stringResource(R.string.player_resize),
                        onTouch = { lastInteraction = System.currentTimeMillis() }
                    ) {
                        resizeMode = when (resizeMode) {
                            androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
                            else -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                        lastInteraction = System.currentTimeMillis()
                    }
                }

                // Centro: anterior, -10s, play/pause, +10s, próximo
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 14.dp else 22.dp)
                ) {
                    val touch = { lastInteraction = System.currentTimeMillis() }
                    PlayerRoundButton(
                        if (isLive) Icons.Default.KeyboardArrowUp else Icons.Default.SkipPrevious,
                        stringResource(R.string.player_previous), size = 48.dp, onTouch = touch
                    ) { touch(); viewModel.playPreviousEpisode() }
                    if (!isLive) {
                        PlayerRoundButton(Icons.Default.Replay10, stringResource(R.string.player_rewind), size = 52.dp, onTouch = touch) {
                            touch(); player.seekTo((player.currentPosition - 10000).coerceAtLeast(0))
                        }
                    }
                    PlayPauseButton(
                        isPlaying = isPlaying,
                        isBuffering = isBuffering && playbackError == null,
                        size = if (isCompactHeight) 64.dp else 76.dp,
                        focusRequester = playPauseFocusRequester,
                        onFocus = touch
                    ) { touch(); if (player.isPlaying) player.pause() else player.play() }
                    if (!isLive) {
                        PlayerRoundButton(Icons.Default.Forward10, stringResource(R.string.player_forward), size = 52.dp, onTouch = touch) {
                            touch(); player.seekTo(player.currentPosition + 10000)
                        }
                    }
                    PlayerRoundButton(
                        if (isLive) Icons.Default.KeyboardArrowDown else Icons.Default.SkipNext,
                        stringResource(R.string.player_next), size = 48.dp, onTouch = touch
                    ) { touch(); viewModel.playNextEpisode() }
                }

                // Base: progresso e funções
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = layout.edgeEnd(24.dp))
                        .padding(bottom = layout.edgeVertical(if (isCompactHeight) 8.dp else 18.dp))
                ) {
                    if (!isLive) {
                        var isProgressFocused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .focusRequester(progressFocusRequester)
                                .onFocusChanged {
                                    isProgressFocused = it.isFocused
                                    if (it.isFocused) lastInteraction = System.currentTimeMillis()
                                }
                                .focusable()
                                .onKeyEvent { keyEvent ->
                                    if (keyEvent.type == KeyEventType.KeyDown) {
                                        when (keyEvent.key) {
                                            Key.DirectionLeft -> { player.seekTo((player.currentPosition - 10000).coerceAtLeast(0)); currentTime = player.currentPosition; lastInteraction = System.currentTimeMillis(); true }
                                            Key.DirectionRight -> { player.seekTo((player.currentPosition + 10000).coerceAtMost(player.duration)); currentTime = player.currentPosition; lastInteraction = System.currentTimeMillis(); true }
                                            else -> false
                                        }
                                    } else false
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            val trackHeight = if (isProgressFocused) 6.dp else 4.dp
                            Box(Modifier.fillMaxWidth().height(trackHeight).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
                                Box(Modifier.fillMaxWidth(progressFraction).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                            }
                            // Bolinha de posição (sempre no toque; na TV só com foco)
                            if (!layout.isTv || isProgressFocused) {
                                Box(Modifier.fillMaxWidth(progressFraction)) {
                                    Box(
                                        Modifier
                                            .align(Alignment.CenterEnd)
                                            .offset(x = 7.dp)
                                            .size(if (isProgressFocused) 16.dp else 14.dp)
                                            .shadow(4.dp, CircleShape)
                                            .background(Color.White, CircleShape)
                                    )
                                }
                            }
                            // Slider invisível por cima: arrastar com o dedo
                            Slider(
                                value = progressFraction,
                                onValueChange = {
                                    lastInteraction = System.currentTimeMillis()
                                    currentTime = (it * duration).toLong()
                                    player.seekTo((it * duration).toLong())
                                },
                                modifier = Modifier.fillMaxWidth().alpha(0f)
                            )
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                            Text(formatTime(currentTime), style = MaterialTheme.typography.labelMedium, color = Color.White)
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (duration > 0) "-" + formatTime((duration - currentTime).coerceAtLeast(0)) else "--:--",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(LiveRedDot).padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White))
                                Text(stringResource(R.string.live_badge), style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                            val p = currentProgram
                            if (p != null) {
                                Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
                                    Box(Modifier.fillMaxWidth(programProgress(p)).fillMaxHeight().background(Color.White))
                                }
                                Text(programTimeRange(p), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    Spacer(Modifier.height(if (isCompactHeight) 8.dp else 14.dp))

                    // Funções em pílulas
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, if (layout.isTv) Alignment.CenterHorizontally else Alignment.Start)
                    ) {
                        PlayerFunctionButton(stringResource(R.string.player_audio), Icons.Default.Audiotrack) { trackTypeToSelect = androidx.media3.common.C.TRACK_TYPE_AUDIO; showTrackDialog = true }
                        val isSubDisabled = player.trackSelectionParameters.disabledTrackTypes.contains(androidx.media3.common.C.TRACK_TYPE_TEXT)
                        PlayerFunctionButton(stringResource(R.string.player_subtitles), if (isSubDisabled) Icons.Default.SubtitlesOff else Icons.Default.Subtitles, active = !isSubDisabled) {
                            trackTypeToSelect = androidx.media3.common.C.TRACK_TYPE_TEXT; showTrackDialog = true
                        }
                        if (!isLive) {
                            PlayerFunctionButton(stringResource(R.string.player_speed, playbackSpeed.toString().removeSuffix(".0").replace('.', ',')), Icons.Default.Speed, active = playbackSpeed != 1.0f) {
                                playbackSpeed = when (playbackSpeed) { 1.0f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2.0f; else -> 1.0f }
                            }
                        }
                        PlayerFunctionButton(stringResource(R.string.player_quality), Icons.Default.HighQuality) {
                            trackTypeToSelect = androidx.media3.common.C.TRACK_TYPE_VIDEO; showTrackDialog = true
                        }
                        PlayerFunctionButton(
                            stringResource(if (channel.type == ContentType.SERIES) R.string.player_episodes else R.string.player_channels),
                            Icons.AutoMirrored.Filled.List,
                            active = showQuickMenu
                        ) { showQuickMenu = !showQuickMenu }
                    }
                }
            }
        }

        // Lista lateral (canais ou episódios)
        AnimatedVisibility(
            visible = showQuickMenu && !isInPipMode,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(if (isCompactHeight) 280.dp else 340.dp)
                    .background(LiveInk.copy(alpha = 0.94f))
                    .padding(end = layout.safeHorizontal.coerceAtMost(24.dp))
                    .statusBarsPadding()
                    .padding(top = layout.edgeVertical(12.dp))
            ) {
                Text(
                    text = if (channel.type == ContentType.SERIES) stringResource(R.string.player_episodes) else (channel.group ?: stringResource(R.string.player_channels)),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(displayList, key = { it.streamId ?: it.url }) { item ->
                        val isCurrent = item.streamId == channel.streamId
                        var focused by remember { mutableStateOf(false) }
                        val bg by animateColorAsState(if (focused) Color.White else if (isCurrent) LiveSurfaceHigh else Color.Transparent, label = "qmBg")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(bg)
                                .onFocusChanged { focused = it.isFocused }
                                .clickable {
                                    viewModel.selectChannel(item)
                                    showQuickMenu = false
                                }
                                .padding(horizontal = 10.dp, vertical = if (isCompactHeight) 6.dp else 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChannelLogoTile(item.logo, Modifier.size(width = 52.dp, height = 38.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isCurrent || focused) FontWeight.Bold else FontWeight.Medium,
                                color = if (focused) LiveInk else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isCurrent && !focused) Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                        }
                    }
                }
            }
        }

        if (showResumeDialog) {
            PlayerDialog(
                title = stringResource(R.string.player_resume_title),
                text = stringResource(R.string.player_resume_text, formatTime(savedPosition)),
                confirm = stringResource(R.string.player_resume_yes),
                dismiss = stringResource(R.string.player_resume_no),
                onConfirm = { player.seekTo(savedPosition); showResumeDialog = false },
                onDismiss = { showResumeDialog = false }
            )
        }
        if (showExitDialog) {
            PlayerDialog(
                title = stringResource(R.string.player_exit_title),
                text = stringResource(R.string.player_exit_text),
                confirm = stringResource(R.string.player_exit_yes),
                dismiss = stringResource(R.string.player_cancel),
                onConfirm = { onBack() },
                onDismiss = { showExitDialog = false },
                focusConfirm = false // Parar exige escolha consciente
            )
        }
        if (showTrackDialog) TrackSelectionDialog(player = player, trackType = trackTypeToSelect, onDismiss = { showTrackDialog = false })

        // ERRO
        AnimatedVisibility(
            visible = playbackError != null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(LiveInk.copy(alpha = 0.92f)).padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 460.dp)) {
                    Icon(Icons.Default.ErrorOutline, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(20.dp))
                    Text(stringResource(R.string.playback_error), style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text(playbackError ?: "", style = MaterialTheme.typography.bodyLarge, color = LiveMuted, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(28.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HeroButton(text = stringResource(R.string.try_again), icon = Icons.Default.Refresh, primary = true, isTv = layout.isTv) {
                            playbackError = null
                            player.prepare()
                            player.play()
                        }
                        HeroButton(text = stringResource(R.string.back_label), icon = Icons.AutoMirrored.Filled.ArrowBack, primary = false, isTv = layout.isTv, onClick = onBack)
                    }
                }
            }
        }

        // A SEGUIR (séries e filmes, nos últimos 20s)
        AnimatedVisibility(
            visible = showBingeOverlay && !showControls && !isInPipMode,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = layout.edgeEnd(32.dp), bottom = layout.edgeVertical(32.dp))
        ) {
            BingeNextOverlay(
                onPlayNext = {
                    showBingeOverlay = false
                    viewModel.playNextEpisode()
                },
                onCancel = { showBingeOverlay = false }
            )
        }
    }
}

/** Botão redondo translúcido do player. Foco (TV): fundo branco, ícone escuro, leve ampliação. */
@Composable
private fun PlayerRoundButton(
    icon: ImageVector,
    label: String,
    size: androidx.compose.ui.unit.Dp = 44.dp,
    onTouch: () -> Unit = {},
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.1f else 1f, label = "prbScale")
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(size)
            .clip(CircleShape)
            .background(if (focused) Color.White else Color.Black.copy(alpha = 0.35f))
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onTouch() }
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (focused) LiveInk else Color.White, modifier = Modifier.size(size * 0.55f))
    }
}

/** Play/pause central: círculo branco com ícone escuro. Foco (TV): anel branco afastado. */
@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    size: androidx.compose.ui.unit.Dp,
    focusRequester: FocusRequester,
    onFocus: () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "ppScale")
    val label = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play)
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .border(3.dp, if (focused) Color.White else Color.Transparent, CircleShape)
            .padding(5.dp)
            .size(size)
            .clip(CircleShape)
            .background(Color.White)
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() }
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isBuffering) {
            CircularProgressIndicator(color = LiveInk, strokeWidth = 3.dp, modifier = Modifier.size(size * 0.45f))
        } else {
            Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = label, tint = LiveInk, modifier = Modifier.size(size * 0.55f))
        }
    }
}

/** Diálogo simples do player, no visual do app. */
@Composable
private fun PlayerDialog(title: String, text: String, confirm: String, dismiss: String, onConfirm: () -> Unit, onDismiss: () -> Unit, focusConfirm: Boolean = true) {
    val isTv = adaptiveLayout().isTv
    val confirmFocus = remember { FocusRequester() }
    val dismissFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(150); try { (if (focusConfirm) confirmFocus else dismissFocus).requestFocus() } catch (_: Exception) {} }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(LiveSurface)
                .padding(24.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
            Spacer(Modifier.height(8.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                HeroButton(text = dismiss, icon = Icons.Default.Close, primary = false, isTv = isTv, modifier = Modifier.focusRequester(dismissFocus), onClick = onDismiss)
                HeroButton(text = confirm, icon = Icons.Default.Check, primary = true, isTv = isTv, modifier = Modifier.focusRequester(confirmFocus), onClick = onConfirm)
            }
        }
    }
}

@Composable
fun BingeNextOverlay(onPlayNext: () -> Unit, onCancel: () -> Unit) {
    val isTv = adaptiveLayout().isTv
    Column(
        modifier = Modifier
            .width(320.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(LiveInk.copy(alpha = 0.9f))
            .padding(18.dp)
    ) {
        Text(stringResource(R.string.player_up_next).uppercase(), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.player_up_next_text), style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            HeroButton(text = stringResource(R.string.watch_now), icon = Icons.Default.PlayArrow, primary = true, isTv = isTv, onClick = onPlayNext)
            PlayerRoundButton(Icons.Default.Close, stringResource(R.string.player_close), onClick = onCancel)
        }
    }
}

/** Função do player em pílula (Áudio, Legendas...). Ativa: ícone dourado. Foco: branco. */
@Composable
fun PlayerFunctionButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val layout = adaptiveLayout()
    var isFocused by remember { mutableStateOf(false) }
    val height = when { layout.isTv -> 46.dp; layout.isCompactHeight -> 36.dp; else -> 40.dp }
    val bg by animateColorAsState(if (isFocused) Color.White else Color.White.copy(alpha = 0.14f), label = "pfbBg")
    val fg = if (isFocused) LiveInk else Color.White
    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = if (layout.isTv) 18.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (active && !isFocused) MaterialTheme.colorScheme.primary else fg, modifier = Modifier.size(if (layout.isTv) 20.dp else 18.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, fontSize = if (layout.isTv) 15.sp else 13.sp, color = fg, maxLines = 1)
    }
}

@OptIn(UnstableApi::class)
@Composable
fun TrackSelectionDialog(player: Player, trackType: Int, onDismiss: () -> Unit) {
    val tracks = player.currentTracks
    val groups = tracks.groups.filter { it.type == trackType }

    val title = stringResource(
        when (trackType) {
            androidx.media3.common.C.TRACK_TYPE_TEXT -> R.string.player_track_subtitles
            androidx.media3.common.C.TRACK_TYPE_AUDIO -> R.string.player_track_audio
            else -> R.string.player_track_quality
        }
    )
    val isVideo = trackType == androidx.media3.common.C.TRACK_TYPE_VIDEO
    val isAutoSelected = player.trackSelectionParameters.disabledTrackTypes.contains(trackType) ||
        (isVideo && !player.trackSelectionParameters.overrides.containsKey(groups.firstOrNull()?.mediaTrackGroup))

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(LiveSurface)
                .padding(vertical = 20.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.padding(horizontal = 24.dp))
            Spacer(Modifier.height(10.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
                TrackOption(
                    label = stringResource(if (isVideo) R.string.player_track_auto else R.string.player_track_off),
                    selected = isAutoSelected
                ) {
                    player.trackSelectionParameters = if (isVideo) {
                        player.trackSelectionParameters.buildUpon().clearOverridesOfType(trackType).setTrackTypeDisabled(trackType, false).build()
                    } else {
                        player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(trackType, true).build()
                    }
                    onDismiss()
                }
                groups.forEach { group ->
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val label = if (isVideo) {
                            val res = if (format.width > 0 && format.height > 0) "${format.height}p" else ""
                            val bitrate = if (format.bitrate > 0) "  ·  ${format.bitrate / 1000} kbps" else ""
                            if (res.isEmpty()) stringResource(R.string.player_quality_n, i + 1) + bitrate else res + bitrate
                        } else {
                            format.label
                                ?: format.language?.let { code ->
                                    java.util.Locale.forLanguageTag(code).getDisplayLanguage(java.util.Locale.getDefault())
                                        .replaceFirstChar { c -> c.titlecase() }.ifBlank { code }
                                }
                                ?: stringResource(R.string.player_track_n, i + 1)
                        }
                        TrackOption(
                            label = label,
                            selected = group.isTrackSelected(i) && !player.trackSelectionParameters.disabledTrackTypes.contains(trackType) && !(isVideo && isAutoSelected)
                        ) {
                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(trackType, false)
                                .setOverrideForType(androidx.media3.common.TrackSelectionOverride(group.mediaTrackGroup, i))
                                .build()
                            onDismiss()
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp), contentAlignment = Alignment.CenterEnd) {
                HeroButton(text = stringResource(R.string.player_close), icon = Icons.Default.Close, primary = false, isTv = adaptiveLayout().isTv, onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun TrackOption(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (focused) Color.White else Color.Transparent, label = "trackBg")
    val fg = if (focused) LiveInk else Color.White
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = fg, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Default.Check, null, tint = if (focused) LiveInk else MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    }
}
