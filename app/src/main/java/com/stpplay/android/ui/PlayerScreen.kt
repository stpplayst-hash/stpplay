package com.stpplay.android.ui

import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Settings
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.stpplay.android.data.Channel
import com.stpplay.android.data.ContentType
import com.stpplay.android.ui.theme.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.key.*

sealed class Screen(val icon: ImageVector, val label: String) {
    object Search : Screen(Icons.Default.Search, "Busca Inteligente")
    object Home : Screen(Icons.Default.Home, "Home")
    object Live : Screen(Icons.Default.Tv, "Live TV")
    object Movies : Screen(Icons.Default.Movie, "Filmes")
    object Series : Screen(Icons.Default.VideoLibrary, "Séries")
    object Settings : Screen(Icons.Default.Settings, "Definições")
    object Profile : Screen(Icons.Default.Person, "Perfil")
    object Downloads : Screen(Icons.Default.DownloadForOffline, "Downloads")
}

@Composable
fun PlayerApp() {
    val viewModel: PlayerViewModel = hiltViewModel()
    val channels by viewModel.channels.collectAsState()
    val selectedChannel by viewModel.selectedChannel.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val isAutoLoggingIn by viewModel.isAutoLoggingIn.collectAsState()
    val isInitializing by viewModel.isInitializing.collectAsState()
    val isDataEmpty by viewModel.isDataEmpty.collectAsState()
    val isSubscriptionValid by viewModel.isSubscriptionValid.collectAsState()
    val updateInfo by viewModel.updateInfo.collectAsState()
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

    if (updateInfo != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissUpdate() },
            title = { Text("Nova Versão Disponível!", color = Color.White) },
            text = { 
                Column {
                    Text("Uma nova versão (${updateInfo!!.tagName}) do STP PLAY está disponível.", color = Color.White.copy(alpha = 0.7f))
                    if (!updateInfo!!.releaseNotes.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Novidades:", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(updateInfo!!.releaseNotes!!, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { 
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(updateInfo!!.downloadUrl))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Não foi possível abrir o link", Toast.LENGTH_SHORT).show()
                        }
                        viewModel.dismissUpdate()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("ATUALIZAR AGORA", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissUpdate() }) {
                    Text("MAIS TARDE", color = Color.White.copy(alpha = 0.5f))
                }
            },
            containerColor = StpSurface,
            shape = RoundedCornerShape(24.dp)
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
            // Sem fundo: a janela já pinta a mesma cor; menos uma camada de ecrã inteiro por fotograma
            Box(modifier = Modifier.fillMaxSize()) {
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
                        Screen.Downloads -> DownloadsScreen(viewModel, onBack = { currentScreen = Screen.Settings }, onPlay = { viewModel.selectChannel(it) })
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
                            Screen.Downloads -> Box(modifier = contentModifier) { DownloadsScreen(viewModel, onBack = { currentScreen = Screen.Settings }, onPlay = { viewModel.selectChannel(it) }) }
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
