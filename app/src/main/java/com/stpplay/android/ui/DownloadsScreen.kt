package com.stpplay.android.ui

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.offline.Download
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import coil.compose.AsyncImage
import com.stpplay.android.R
import com.stpplay.android.data.Channel
import com.stpplay.android.data.OfflinePolicy
import com.stpplay.android.download.OfflineItem

/** Filmes e episódios guardados para assistir sem internet. */
@Composable
fun DownloadsScreen(viewModel: PlayerViewModel, onBack: () -> Unit, onPlay: (Channel) -> Unit) {
    val items by viewModel.offlineItems.collectAsState()
    val block by viewModel.offlineBlock.collectAsState()
    val layout = adaptiveLayout()
    val context = LocalContext.current
    var toDelete by remember { mutableStateOf<OfflineItem?>(null) }
    val allowed = block == OfflinePolicy.Block.NONE
    val usedBytes = items.sumOf { it.bytes }

    Box(Modifier.fillMaxSize().background(LiveInk), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .then(if (layout.isWideLayout) Modifier else Modifier.statusBarsPadding()),
            contentPadding = PaddingValues(
                start = if (layout.isWideLayout) layout.railReplacementWidth + 16.dp else 16.dp,
                end = layout.edgeEnd(16.dp),
                top = if (layout.isWideLayout) layout.contentTop else 12.dp,
                bottom = 120.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                    DownloadIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_label), onClick = onBack)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(stringResource(R.string.dl_title), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Text(
                            if (usedBytes > 0) stringResource(R.string.dl_storage, Formatter.formatShortFileSize(context, usedBytes))
                            else stringResource(R.string.dl_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = LiveMuted
                        )
                    }
                }
            }
            if (!allowed) {
                item { BlockedBanner(block) }
            }
            if (items.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Outlined.DownloadForOffline, null, tint = LiveMuted, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.height(14.dp))
                        Text(
                            stringResource(R.string.dl_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiveMuted,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.widthIn(max = 360.dp)
                        )
                    }
                }
            }
            items(items, key = { it.id }) { item ->
                DownloadRow(
                    item = item,
                    allowed = allowed,
                    onPlay = { if (allowed && item.isDone) onPlay(item.channel) },
                    onRetry = { viewModel.retryDownload(item) },
                    onDelete = { toDelete = item }
                )
            }
        }
    }

    toDelete?.let { item ->
        DownloadDeleteDialog(
            item = item,
            onConfirm = { viewModel.removeDownload(item.id); toDelete = null },
            onDismiss = { toDelete = null }
        )
    }
}

/** Aviso do motivo do bloqueio (teste, vencida, sem conta). */
@Composable
internal fun BlockedBanner(block: OfflinePolicy.Block) {
    val text = when (block) {
        OfflinePolicy.Block.TRIAL -> stringResource(R.string.dl_blocked_trial)
        OfflinePolicy.Block.EXPIRED -> stringResource(R.string.dl_blocked_expired)
        else -> stringResource(R.string.dl_blocked_account)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LiveSurface)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Color.White)
    }
}

@Composable
private fun DownloadRow(item: OfflineItem, allowed: Boolean, onPlay: () -> Unit, onRetry: () -> Unit, onDelete: () -> Unit) {
    val isTv = adaptiveLayout().isTv
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val canPlay = allowed && item.isDone
    val title = item.seriesName ?: item.channel.name
    val episode = if (item.seriesName != null) item.channel.name else null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusRing(focused, isTv, 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) Color.White else LiveSurface)
            .onFocusChanged { focused = it.isFocused }
            .clickable(enabled = canPlay || item.isFailed) { if (item.isFailed) onRetry() else onPlay() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(56.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(LiveSurfaceHigh),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(model = item.channel.logo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (canPlay) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(LiveInk.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            } else if (!allowed && item.isDone) {
                Icon(Icons.Default.Lock, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val main = if (focused) LiveInk else Color.White
            val muted = if (focused) LiveInk.copy(alpha = 0.6f) else LiveMuted
            Text(title, style = MaterialTheme.typography.titleSmall, color = main, maxLines = 1, overflow = TextOverflow.Ellipsis)
            episode?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            val size = if (item.bytes > 0) " · " + Formatter.formatShortFileSize(context, item.bytes) else ""
            val status = when {
                item.isDone -> stringResource(R.string.dl_done) + size
                item.isFailed -> stringResource(R.string.dl_failed) + " · " + stringResource(R.string.dl_retry)
                item.state == Download.STATE_DOWNLOADING -> stringResource(R.string.dl_downloading, item.percent.toInt())
                item.state == Download.STATE_STOPPED -> stringResource(R.string.dl_paused)
                else -> stringResource(R.string.dl_queued)
            }
            Text(
                status,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    item.isFailed -> DestructiveRed
                    item.isDone -> muted
                    else -> if (focused) LiveInk else MaterialTheme.colorScheme.primary
                }
            )
            if (item.isActive) {
                LinearProgressIndicator(
                    progress = { (item.percent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White.copy(alpha = 0.12f)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        DownloadIconButton(Icons.Default.DeleteOutline, stringResource(R.string.dl_delete), onClick = onDelete)
    }
}

@Composable
internal fun DownloadDeleteDialog(item: OfflineItem, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val name = item.seriesName?.let { "$it — ${item.channel.name}" } ?: item.channel.name
    if (!item.isDone && !item.isFailed) {
        ActiveDownloadDialog(item, name, onCancelDownload = onConfirm, onKeep = onDismiss)
        return
    }
    StpDialog(
        title = stringResource(R.string.dl_delete_title),
        onDismiss = onDismiss,
        confirm = stringResource(R.string.dl_delete),
        onConfirm = onConfirm,
        dismiss = stringResource(R.string.cancel),
        confirmDestructive = true
    ) {
        Text(stringResource(R.string.dl_delete_text, name), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
    }
}

/**
 * Download em andamento. Para não cancelar sem querer:
 * - a ação principal (botão branco, em destaque e com o foco na TV) é CONTINUAR;
 * - cancelar é um botão de texto vermelho, separado e com o aviso de que apaga o que já baixou;
 * - tocar fora da janela ou em Voltar também continua o download.
 */
@Composable
private fun ActiveDownloadDialog(item: OfflineItem, name: String, onCancelDownload: () -> Unit, onKeep: () -> Unit) {
    val isTv = adaptiveLayout().isTv
    val keepFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { keepFocus.requestFocus() } }
    androidx.compose.ui.window.Dialog(onDismissRequest = onKeep) {
        Column(
            Modifier
                .widthIn(max = 440.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(LiveSurface)
                .padding(24.dp)
        ) {
            Text(stringResource(R.string.dl_active_title), style = MaterialTheme.typography.titleLarge, color = Color.White)
            Spacer(Modifier.height(10.dp))
            Text(name, style = MaterialTheme.typography.bodyMedium, color = LiveMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(16.dp))
            val pct = item.percent.toInt()
            Text(
                if (item.state == Download.STATE_DOWNLOADING) stringResource(R.string.dl_downloading, pct) else stringResource(R.string.dl_queued),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (item.percent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.12f)
            )
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.dl_active_text), style = MaterialTheme.typography.bodySmall, color = LiveMuted)
            Spacer(Modifier.height(22.dp))
            HeroButton(
                text = stringResource(R.string.dl_keep_downloading),
                icon = Icons.Default.Download,
                primary = true,
                isTv = isTv,
                modifier = Modifier.fillMaxWidth().focusRequester(keepFocus),
                onClick = onKeep
            )
            Spacer(Modifier.height(12.dp))
            var focused by remember { mutableStateOf(false) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (focused) DestructiveRed.copy(alpha = 0.18f) else Color.Transparent)
                    .onFocusChanged { focused = it.isFocused }
                    .clickable(onClick = onCancelDownload)
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Close, null, tint = DestructiveRed, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.dl_cancel_and_delete), style = MaterialTheme.typography.labelLarge, color = DestructiveRed)
            }
        }
    }
}

/**
 * Confirmação antes de baixar: tamanho do arquivo, espaço livre e aviso de dados móveis.
 * Se o painel tem o mesmo filme em mais de uma qualidade ([variants]), deixa escolher —
 * cada opção com o tamanho, para o cliente baixar uma versão menor.
 * Sem espaço suficiente para a opção escolhida, não deixa começar.
 */
@Composable
internal fun DownloadConfirmDialog(
    variants: List<Channel>,
    initial: Channel,
    viewModel: PlayerViewModel,
    onConfirm: (Channel) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val options = variants.ifEmpty { listOf(initial) }
    // Tamanho de cada versão, consultado em paralelo
    val checks by produceState<Map<String, com.stpplay.android.download.DownloadCheck>?>(null, options) {
        value = kotlinx.coroutines.coroutineScope {
            options.map { ch -> async { ch.url to viewModel.checkDownload(ch) } }.awaitAll().toMap()
        }
    }
    var selected by remember(options) { mutableStateOf(options.firstOrNull { it.url == initial.url } ?: options.first()) }
    val c = checks?.get(selected.url)
    val noSpace = c != null && !c.hasSpace
    StpDialog(
        title = initial.name,
        onDismiss = onDismiss,
        confirm = stringResource(if (noSpace) R.string.ok else R.string.dl_download),
        onConfirm = { if (c == null) Unit else if (noSpace) onDismiss() else onConfirm(selected) },
        dismiss = if (noSpace) null else stringResource(R.string.cancel)
    ) {
        if (checks == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.dl_checking_size), style = MaterialTheme.typography.bodyMedium, color = LiveMuted)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (options.size > 1) {
                    Text(stringResource(R.string.dl_choose_quality), style = MaterialTheme.typography.labelLarge, color = Color.White)
                    options.forEach { ch ->
                        QualityOption(
                            label = qualityLabel(com.stpplay.android.data.QualityVariants.qualityOf(ch.name)),
                            size = checks?.get(ch.url)?.sizeBytes?.let { Formatter.formatShortFileSize(context, it) },
                            selected = ch.url == selected.url,
                            onClick = { selected = ch }
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                } else {
                    InfoLine(
                        Icons.Default.Download,
                        c?.sizeBytes?.let { stringResource(R.string.dl_size, Formatter.formatShortFileSize(context, it)) }
                            ?: stringResource(R.string.dl_size_unknown)
                    )
                }
                c?.let { InfoLine(Icons.Default.SdStorage, stringResource(R.string.dl_free_space, Formatter.formatShortFileSize(context, it.freeBytes))) }
                if (noSpace) {
                    InfoLine(Icons.Default.ErrorOutline, stringResource(R.string.dl_no_space), DestructiveRed)
                } else if (c?.onMobileData == true) {
                    InfoLine(Icons.Default.SignalCellularAlt, stringResource(R.string.dl_mobile_warning), MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun qualityLabel(q: com.stpplay.android.data.QualityVariants.Quality?): String = when (q) {
    com.stpplay.android.data.QualityVariants.Quality.UHD -> "4K"
    com.stpplay.android.data.QualityVariants.Quality.FHD -> "Full HD (1080p)"
    com.stpplay.android.data.QualityVariants.Quality.HD -> "HD (720p)"
    com.stpplay.android.data.QualityVariants.Quality.SD -> stringResource(R.string.dl_quality_sd)
    null -> stringResource(R.string.dl_quality_original)
}

/** Uma opção de qualidade: rótulo, tamanho e marcação. Na TV, foco = fundo branco. */
@Composable
private fun QualityOption(label: String, size: String?, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val main = if (focused) LiveInk else Color.White
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    focused -> Color.White
                    selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else -> LiveSurfaceHigh
                }
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (selected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
            null,
            tint = if (focused) LiveInk else if (selected) MaterialTheme.colorScheme.primary else LiveMuted,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = main, modifier = Modifier.weight(1f))
        Text(size ?: "—", style = MaterialTheme.typography.labelLarge, color = if (focused) LiveInk.copy(alpha = 0.7f) else LiveMuted)
    }
}

@Composable
private fun InfoLine(icon: ImageVector, text: String, color: Color = Color.White) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

/** Botão redondo (voltar, apagar). Na TV, foco = fundo branco. */
@Composable
private fun DownloadIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(if (focused) Color.White else LiveSurfaceHigh)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick, onClickLabel = label),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (focused) LiveInk else Color.White, modifier = Modifier.size(22.dp))
    }
}

/** Texto e ícone do botão de download de um filme/episódio, conforme o estado. */
@Composable
internal fun downloadButtonState(item: OfflineItem?): Pair<String, ImageVector> = when {
    item == null -> stringResource(R.string.dl_download) to Icons.Default.Download
    item.isDone -> stringResource(R.string.dl_done) to Icons.Default.DownloadDone
    item.isFailed -> stringResource(R.string.dl_retry) to Icons.Default.ErrorOutline
    item.state == Download.STATE_DOWNLOADING -> stringResource(R.string.dl_downloading, item.percent.toInt()) to Icons.Default.Downloading
    else -> stringResource(R.string.dl_queued) to Icons.Default.Schedule
}
