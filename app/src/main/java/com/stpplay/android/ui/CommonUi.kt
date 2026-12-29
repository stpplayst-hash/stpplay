package com.stpplay.android.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import coil.compose.AsyncImage
import com.stpplay.android.R
import com.stpplay.android.data.Channel
import com.stpplay.android.data.ContentType
import com.stpplay.android.ui.theme.*

@Composable
fun ParentalPinDialog(
    onDismiss: () -> Unit,
    onVerify: (String) -> Boolean,
    onSuccess: () -> Unit,
    title: String = "Área Protegida",
    description: String? = null
) {
    var pinValue by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                if (description != null) {
                    Text(description, color = StpOnSurfaceVariant, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(16.dp))
                }
                OutlinedTextField(
                    value = pinValue,
                    onValueChange = { input -> 
                        if (input.length <= 4 && input.all { char -> char.isDigit() }) {
                            pinValue = input
                            if (pinError) pinError = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Digite o PIN de 4 dígitos") },
                    isError = pinError,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)
                )
                if (pinError) {
                    Text(
                        text = "PIN incorreto. Tente novamente.",
                        color = StpRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { 
                    if (onVerify(pinValue)) {
                        pinError = false
                        onSuccess()
                    } else {
                        pinError = true
                        pinValue = ""
                    }
                }, 
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text("DESBLOQUEAR", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCELAR", color = Color.White) }
        },
        containerColor = StpSurface,
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun SectionHeader(
    title: String, 
    modifier: Modifier = Modifier,
    showIndicator: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = getGutter(), vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showIndicator) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Text(
            text = title, 
            color = Color.White, 
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
fun AnimatedExitDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sad_emoji")
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rotation"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "😢",
                    fontSize = 60.sp,
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationZ = rotation
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Deseja fechar o app?",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = StpRed),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.width(100.dp)
            ) {
                Text("SIM", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.width(100.dp)
            ) {
                Text("NÃO", color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Bold)
            }
        },
        containerColor = StpSurface,
        shape = RoundedCornerShape(28.dp)
    )
}

fun formatDuration(duration: String?): String? {
    if (duration.isNullOrBlank() || duration == "0" || duration == "00:00:00" || duration == "00:00") return null
    
    if (duration.contains(":")) {
        val parts = duration.split(":")
        return when (parts.size) {
            3 -> {
                val h = parts[0].toIntOrNull() ?: 0
                val m = parts[1].toIntOrNull() ?: 0
                if (h == 0 && m == 0) null
                else if (h > 0) "${h}h ${m}min" else "$m min"
            }
            2 -> {
                val m = parts[0].toIntOrNull() ?: 0
                if (m == 0) null else "$m min"
            }
            else -> duration
        }
    }
    
    val num = duration.toLongOrNull() ?: return null
    if (num <= 0) return null
    
    val totalMinutes = if (num < 600) num else num / 60
    
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    
    return when {
        hours > 0 -> "${hours}h ${minutes}min"
        else -> "$minutes min"
    }
}

@Composable
fun FeaturedInfo(
    item: Channel,
    isExpanded: Boolean,
    isSmallHeight: Boolean,
    onShowDetail: (Channel) -> Unit,
    focusRequester: FocusRequester,
    showDescription: Boolean = true
) {
    val viewModel: PlayerViewModel = hiltViewModel()
    val fetchedDuration by viewModel.currentDuration.collectAsState()
    val isLargeText by viewModel.largeTextMode.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val isInList = item.streamId != null && favorites.contains(item.streamId)
    val isTv = adaptiveLayout().isTv

    // Metadados numa linha discreta: "2026 · 1h 34min · Ação · IMDb 7,8". Só mostra o que o servidor mandou.
    val meta = listOfNotNull(
        item.year?.takeIf { it.isNotBlank() },
        formatDuration(item.duration ?: fetchedDuration),
        item.genre?.split(',', '/')?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() },
        item.rating?.takeIf { it.isNotBlank() && it != "0" }?.let { "IMDb ${it.replace('.', ',')}" }
    ).joinToString("  ·  ")

    val kicker = when (item.type) {
        ContentType.SERIES -> stringResource(R.string.series_title)
        ContentType.LIVE -> stringResource(R.string.live_tv_title)
        else -> stringResource(R.string.movies_title)
    }

    Column(
        modifier = Modifier.fillMaxWidth(if (isExpanded) 0.9f else 1f),
        verticalArrangement = Arrangement.spacedBy(if (isSmallHeight) 8.dp else 12.dp)
    ) {
        Text(
            text = kicker.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f)
        )
        Text(
            text = com.stpplay.android.data.DisplayName.name(item.name),
            style = when {
                !isExpanded -> MaterialTheme.typography.headlineMedium
                isSmallHeight -> MaterialTheme.typography.headlineSmall
                isLargeText -> MaterialTheme.typography.displayMedium
                else -> MaterialTheme.typography.displaySmall
            },
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (meta.isNotEmpty()) {
            Text(
                text = meta,
                style = if (isLargeText) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!item.description.isNullOrBlank() && showDescription) {
            Text(
                text = item.description,
                style = if (isLargeText) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.84f),
                maxLines = if (isLargeText || isSmallHeight) 2 else 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 4.dp)
        ) {
            HeroButton(
                text = stringResource(R.string.watch),
                icon = Icons.Default.PlayArrow,
                primary = true,
                isTv = isTv,
                modifier = Modifier.focusRequester(focusRequester),
                onClick = { onShowDetail(item) }
            )
            if (item.type != ContentType.LIVE && item.streamId != null) {
                HeroButton(
                    text = stringResource(R.string.my_list),
                    icon = if (isInList) Icons.Default.Check else Icons.Default.Add,
                    primary = false,
                    isTv = isTv,
                    onClick = { viewModel.toggleFavorite(item.streamId) }
                )
            }
        }
    }
}

/**
 * Botões do destaque. Principal: fundo branco, texto escuro. Secundário: vidro translúcido.
 * Na TV, o foco aparece como contorno branco afastado + leve ampliação (padrão Google TV).
 */
@Composable
fun HeroButton(
    text: String,
    icon: ImageVector,
    primary: Boolean,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (isFocused && isTv) 1.06f else 1f, label = "heroButtonScale")
    val shape = RoundedCornerShape(12.dp)
    val focusedGlass = isFocused && !primary
    val container = when {
        primary -> Color.White
        focusedGlass -> Color.White
        else -> Color.White.copy(alpha = 0.14f)
    }
    val content = if (primary || focusedGlass) Color(0xFF0B0B0C) else Color.White

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(
                if (isFocused && primary) Modifier.border(3.dp, Color.White, RoundedCornerShape(16.dp)).padding(5.dp)
                else Modifier.padding(if (isTv) 5.dp else 0.dp)
            )
    ) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = container,
            border = if (!primary && !focusedGlass) BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)) else null,
            modifier = Modifier
                .height(if (isTv) 52.dp else 48.dp)
                .onFocusChanged { isFocused = it.isFocused }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
                Text(text = text, color = content, style = MaterialTheme.typography.labelLarge, fontSize = 16.sp)
            }
        }
    }
}

@Composable
fun NetflixCategoryRow(
    title: String, 
    items: List<Channel>, 
    posterSizeMultiplier: Float = 1.0f,
    onShowDetail: (Channel) -> Unit, 
    onFocus: (Channel) -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        SectionHeader(title = title)
        LazyRow(contentPadding = PaddingValues(horizontal = getGutter()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.streamId ?: it.url }) { channel -> 
                NetflixPosterItem(
                    channel = channel, 
                    posterSizeMultiplier = posterSizeMultiplier,
                    onFocus = { onFocus(channel) },
                    onClick = { onShowDetail(channel) }
                ) 
            }
        }
    }
}

@Composable
fun Top10CategoryRow(
    title: String,
    items: List<Channel>,
    posterSizeMultiplier: Float = 1.0f,
    onShowDetail: (Channel) -> Unit,
    onFocus: (Channel) -> Unit
) {
    val isTv = adaptiveLayout().isTv
    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        SectionHeader(title = title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = getGutter()),
            horizontalArrangement = Arrangement.spacedBy(if (isTv) 12.dp else 4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            itemsIndexed(items.take(10), key = { _, item -> item.streamId ?: item.url }) { index, channel ->
                Row(verticalAlignment = Alignment.Bottom) {
                    // Número vazado (só contorno), atrás do pôster
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = (if (isTv) 120 else 104).sp,
                            lineHeight = (if (isTv) 96 else 84).sp,
                            letterSpacing = (-6).sp,
                            color = Color.White.copy(alpha = 0.6f),
                            drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f)
                        ),
                        modifier = Modifier.offset(x = 14.dp).padding(bottom = if (isTv) 5.dp else 0.dp)
                    )
                    NetflixPosterItem(
                        channel = channel,
                        posterSizeMultiplier = posterSizeMultiplier * 0.95f,
                        onFocus = { onFocus(channel) },
                        onClick = { onShowDetail(channel) }
                    )
                }
            }
        }
    }
}

/** Carimbo verde "Assistido" para filmes/séries vistos até ao fim. */
@Composable
fun WatchedBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(Color(0xFF30D158)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.Check,
            contentDescription = "Assistido",
            tint = Color(0xFF06230F),
            modifier = Modifier.size(15.dp)
        )
    }
}

/**
 * Pôster 2:3 sem borda. Na TV, o foco é o contorno branco afastado + leve ampliação (padrão Google TV).
 */
@Composable
fun NetflixPosterItem(
    channel: Channel,
    modifier: Modifier = Modifier,
    posterSizeMultiplier: Float = 1.0f,
    progress: Float? = null,
    onFocus: () -> Unit = {},
    onClick: () -> Unit
) {
    val viewModel: PlayerViewModel = hiltViewModel()
    val lastFocusedId by viewModel.lastFocusedStreamId.collectAsState()
    val focusRequester = remember { FocusRequester() }
    val isTv = adaptiveLayout().isTv
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(lastFocusedId) {
        if (lastFocusedId == channel.streamId) {
            try { focusRequester.requestFocus() } catch (_: Exception) {}
        }
    }

    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .tvFocusRing(isFocused, isTv, 10.dp)
            .width((if (isTv) 130 else 112).dp * posterSizeMultiplier)
            .aspectRatio(2 / 3f)
            .clip(shape)
            .background(Color(0xFF1A1A1D))
            .focusRequester(focusRequester)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocus()
            }
            .clickable { onClick() }
    ) {
        if (channel.logo.isNullOrBlank()) {
            DynamicLogoPlaceholder(channel.name, Modifier.fillMaxSize())
        } else {
            AsyncImage(
                model = coil.request.ImageRequest.Builder(LocalContext.current)
                    .data(channel.logo)
                    .crossfade(true)
                    .build(),
                contentDescription = channel.name,
                modifier = Modifier.fillMaxSize(),
                // Crop em vez de FillBounds: não deforma capas com proporção diferente
                contentScale = ContentScale.Crop,
                error = painterResource(id = R.drawable.logo_dark)
            )
        }

        // Selo de classificação (IMDb) no canto superior do poster, só quando existe
        val ratingText = channel.rating?.takeIf { it.isNotBlank() && it != "0" && it != "0.0" }?.replace('.', ',')
        if (ratingText != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.66f))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFC107), modifier = Modifier.size(11.dp))
                Text(ratingText, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
            }
        }

        val watchedIds by viewModel.watchedIds.collectAsState()
        if (channel.type != ContentType.LIVE && channel.streamId != null && channel.streamId in watchedIds) {
            WatchedBadge(Modifier.align(Alignment.TopStart).padding(6.dp))
        }

        if (progress != null && progress > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .align(Alignment.BottomStart)
                    .background(Color.White.copy(alpha = 0.25f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
fun NetflixTopBar(onSearchClick: () -> Unit, onProfileClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(
                0.0f to Color.Black.copy(alpha = 0.95f),
                0.6f to Color.Black.copy(alpha = 0.7f),
                1.0f to Color.Transparent
            ))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 6.dp), 
        horizontalArrangement = Arrangement.SpaceBetween, 
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(id = R.drawable.logo), 
            contentDescription = null, 
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(percent = 24)).clickable { onProfileClick() }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            IconButton(onClick = onSearchClick) { Icon(Icons.Default.Search, null, tint = Color.White) }
            IconButton(onClick = onProfileClick) { Icon(Icons.Default.Person, null, tint = Color.White) }
        }
    }
}

fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}
