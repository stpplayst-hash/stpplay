package com.stpplay.android.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import com.stpplay.android.R
import com.stpplay.android.ui.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun getGutter(): Dp = adaptiveLayout().gutter

@Composable
fun GlassySurface(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    blurRadius: Dp = 30.dp,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .border(
                border = BorderStroke(0.5.dp, Brush.verticalGradient(listOf(Color.White.copy(0.15f), Color.Transparent))),
                shape = shape
            ),
        color = Color.Black.copy(alpha = 0.8f), // Um pouco mais opaco para TV
        shape = shape,
        content = content
    )
}

@Composable
fun KenBurnsBackdrop(
    imageUrl: String?,
    modifier: Modifier = Modifier
) {
    // Na TV (boxes fracas) o fundo fica parado: um zoom sem fim obriga a redesenhar o ecrã
    // inteiro 60 vezes por segundo e tira fluidez ao comando
    val isTv = adaptiveLayout().isTv
    val scale = if (isTv) 1f else {
        val infiniteTransition = rememberInfiniteTransition(label = "ken_burns")
        val s by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(20000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scale"
        )
        s
    }
    // Só troca de imagem quando o foco assenta: a passar depressa pelos cartões não se carrega nada
    var shownUrl by remember { mutableStateOf(imageUrl) }
    LaunchedEffect(imageUrl) {
        if (shownUrl != null) kotlinx.coroutines.delay(if (isTv) 350 else 200)
        shownUrl = imageUrl
    }
    val context = androidx.compose.ui.platform.LocalContext.current

    // Brilho ambiente com a cor dominante da imagem (verde no Palmeiras, azul num filme de mar…)
    var ambient by remember { mutableStateOf<Color?>(null) }
    val ambientAnim by animateColorAsState(ambient ?: Color(0xFFFFC400), tween(1200), label = "ambient")
    val scope = rememberCoroutineScope()

    if (isTv) {
        TvBackdrop(shownUrl, modifier)
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = shownUrl,
            transitionSpec = { fadeIn(tween(1000)) togetherWith fadeOut(tween(1000)) },
            label = "backdrop_anim"
        ) { url ->
            AsyncImage(
                // Fundo escurecido: não precisa de resolução total
                model = remember(url) {
                    coil.request.ImageRequest.Builder(context).data(url).size(1280, 720).build()
                },
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = scale, scaleY = scale),
                contentScale = ContentScale.Crop,
                alpha = 0.6f,
                onSuccess = { state ->
                    val bmp = (state.result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                    if (bmp != null && url != null) scope.launch(kotlinx.coroutines.Dispatchers.Default) {
                        ambient = ambientColor(url, bmp)?.let { Color(it) }
                    }
                }
            )
        }

        // Premium Scrim (Refinado para máxima legibilidade e profundidade)
        Box(modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0.0f to Color.Black.copy(alpha = 0.1f),
                0.4f to Color.Black.copy(alpha = 0.6f),
                0.7f to Color.Black.copy(alpha = 0.9f),
                1.0f to Color.Black
            )
        ))
        Box(modifier = Modifier.fillMaxSize().background(
            Brush.horizontalGradient(
                0.0f to Color.Black.copy(alpha = 0.85f),
                0.3f to Color.Black.copy(alpha = 0.4f),
                0.7f to Color.Transparent
            )
        ))
        Box(modifier = Modifier.fillMaxSize().drawBehind {
            drawRect(
                Brush.radialGradient(
                    listOf(ambientAnim.copy(alpha = 0.24f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.18f, size.height * 0.9f),
                    radius = size.maxDimension * 0.55f,
                ),
            )
        })
    }
}

/**
 * Fundo da TV, feito para boxes fracas: cada camada de ecrã inteiro custa um "pintar" de 1920x1080
 * por fotograma. A imagem é desenhada opaca e já escurecida (sem transparência) e só onde se vê
 * (os 3/4 de cima); os degradês cobrem só essa área. O resultado visual é o mesmo do celular.
 */
@Composable
private fun TvBackdrop(url: String?, modifier: Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // Escurece a 60% sem alpha: um filtro de cor numa imagem opaca não obriga a misturar com o fundo
    val darken = remember {
        androidx.compose.ui.graphics.ColorFilter.colorMatrix(
            androidx.compose.ui.graphics.ColorMatrix().apply { setToScale(0.6f, 0.6f, 0.6f, 1f) }
        )
    }
    val scrim = remember {
        Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.1f),
            0.5f to Color.Black.copy(alpha = 0.6f),
            0.94f to StpBackground,
            1.0f to StpBackground,
        )
    }
    val side = remember {
        Brush.horizontalGradient(0.0f to Color.Black.copy(alpha = 0.85f), 0.43f to Color.Black.copy(alpha = 0.4f), 1f to Color.Transparent)
    }
    Box(modifier = modifier.fillMaxWidth().fillMaxHeight(0.78f)) {
        Crossfade(targetState = url, animationSpec = tween(400), label = "tvBackdrop") { u ->
            AsyncImage(
                model = remember(u) { coil.request.ImageRequest.Builder(context).data(u).size(960, 540).build() },
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                colorFilter = darken,
            )
        }
        Box(Modifier.fillMaxSize().drawBehind {
            // lateral primeiro: o degradê de baixo tem de acabar exatamente na cor do fundo (sem linha)
            drawRect(side, size = androidx.compose.ui.geometry.Size(size.width * 0.7f, size.height))
            drawRect(scrim)
        })
    }
}

@Composable
fun AnimatedLogo(size: androidx.compose.ui.unit.Dp) {
    // Entra uma vez com um leve zoom e fica parado (pulsar sem fim gastava a box a redesenhar)
    val appear = remember { Animatable(0.92f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
    val scale = appear.value
    val alpha = ((appear.value - 0.92f) / 0.08f).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer(scaleX = scale, scaleY = scale, alpha = alpha)
            // O logótipo é um mosaico de cantos redondos: não o cortar em círculo
            .shadow(elevation = 20.dp, shape = RoundedCornerShape(percent = 24))
            .clip(RoundedCornerShape(percent = 24))
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = "Logo",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
fun TvClock(modifier: Modifier = Modifier) {
    val viewModel: PlayerViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val showClock by viewModel.showClock.collectAsState()
    
    if (!showClock) return

    var time by remember { mutableStateOf("") }
    
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            // Formato exato da imagem: seg., jul. 13 18:33
            val sdf = SimpleDateFormat("EEE, MMM dd HH:mm", Locale.getDefault())
            time = sdf.format(now)
            delay(1000)
        }
    }
    
    Column(horizontalAlignment = Alignment.End, modifier = modifier) {
        Text(
            text = time.lowercase(), 
            color = Color.White.copy(alpha = 0.9f), 
            fontSize = 18.sp, 
            fontWeight = FontWeight.Medium
        )
    }
}

/** Assinatura do autor, mostrada no login e nas Definições. */
internal const val APP_CREDIT = "© 2026 José Loureiro"
