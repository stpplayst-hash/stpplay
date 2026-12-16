package com.stpplay.android.download

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.edit
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Requirements
import com.stpplay.android.data.AuthManager
import com.stpplay.android.data.Channel
import com.stpplay.android.data.ContentType
import com.stpplay.android.data.OfflinePolicy
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

/** Um filme ou episódio guardado para assistir sem internet. */
data class OfflineItem(
    val id: String,
    val channel: Channel,
    val seriesName: String?,
    val owner: String,
    val state: Int,
    val percent: Float,
    val bytes: Long
) {
    val isDone get() = state == Download.STATE_COMPLETED
    val isActive get() = state == Download.STATE_DOWNLOADING || state == Download.STATE_QUEUED || state == Download.STATE_RESTARTING
    val isFailed get() = state == Download.STATE_FAILED
}

/** O que mostrar antes de baixar: tamanho do arquivo, espaço livre e se está em dados móveis. */
data class DownloadCheck(
    val sizeBytes: Long?,      // null = o servidor não informou
    val freeBytes: Long,
    val onMobileData: Boolean
) {
    /** Sobra pelo menos 200 MB depois do download (o sistema precisa de folga). */
    val hasSpace: Boolean get() = sizeBytes == null || freeBytes - sizeBytes > 200L * 1024 * 1024
}

/**
 * Downloads de filmes e episódios (Media3). Os arquivos ficam na área privada do app
 * (outros apps e a galeria não os veem) e só tocam enquanto [OfflinePolicy] permitir.
 * Baixa por Wi-Fi ou dados móveis, um de cada vez (cada download ocupa uma conexão da conta).
 */
@OptIn(UnstableApi::class)
@Singleton
class OfflineDownloads @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authManager: AuthManager
) {
    private val prefs = context.getSharedPreferences("offline_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val databaseProvider by lazy { StandaloneDatabaseProvider(context) }

    /** Onde os vídeos baixados ficam (área privada do app). */
    val cache: SimpleCache by lazy {
        SimpleCache(File(context.filesDir, MEDIA_DIR), NoOpCacheEvictor(), databaseProvider)
    }

    private val _block = MutableStateFlow(OfflinePolicy.Block.NO_ACCOUNT)
    /** Motivo do bloqueio; [OfflinePolicy.Block.NONE] = pode baixar e assistir. */
    val block: StateFlow<OfflinePolicy.Block> = _block.asStateFlow()

    private val _items = MutableStateFlow<List<OfflineItem>>(emptyList())
    /** Downloads da conta atual (inclui os em andamento). */
    val items: StateFlow<List<OfflineItem>> = _items.asStateFlow()

    val downloadManager: DownloadManager by lazy {
        DownloadManager(context, databaseProvider, cache, httpFactory(), Executors.newFixedThreadPool(2)).apply {
            maxParallelDownloads = 1
            requirements = Requirements(Requirements.NETWORK) // Wi-Fi ou dados móveis
            addListener(object : DownloadManager.Listener {
                override fun onDownloadChanged(manager: DownloadManager, download: Download, finalException: Exception?) = reload()
                override fun onDownloadRemoved(manager: DownloadManager, download: Download) = reload()
                override fun onInitialized(manager: DownloadManager) = reload()
            })
            // Vale também quando o serviço é reaberto pelo sistema: vencida = nada baixa
            if (computeBlock() != OfflinePolicy.Block.NONE) pauseDownloads()
        }
    }

    private var progressJob: Job? = null

    init {
        scope.launch {
            downloadManager // cria no thread principal, como o Media3 exige
            refreshAccess()
            // A assinatura pode vencer com o app aberto: reavalia a cada minuto
            while (isActive) {
                delay(60_000)
                refreshAccess()
            }
        }
    }

    // ---------- Acesso ----------

    private fun computeBlock(): OfflinePolicy.Block {
        val now = OfflinePolicy.effectiveNow(System.currentTimeMillis(), prefs.getLong(KEY_LAST_SEEN, 0))
        prefs.edit { putLong(KEY_LAST_SEEN, now) }
        // Listas M3U não têm dados de assinatura: sem downloads
        if (authManager.getLoginType() != "XTREAM") return OfflinePolicy.Block.NO_ACCOUNT
        return OfflinePolicy.check(authManager.getUserInfo(), now)
    }

    /** Reavalia a regra; vencida/teste pausa os downloads, renovada retoma. */
    fun refreshAccess() {
        val b = computeBlock()
        _block.value = b
        if (b == OfflinePolicy.Block.NONE) downloadManager.resumeDownloads() else downloadManager.pauseDownloads()
        reload()
    }

    /**
     * O servidor acabou de responder com os dados da conta: o horário atual é confiável,
     * então reinicia a proteção contra relógio atrasado (evita bloqueio eterno se o
     * relógio já esteve adiantado).
     */
    fun onServerConfirmedAccount() {
        prefs.edit { putLong(KEY_LAST_SEEN, System.currentTimeMillis()) }
        refreshAccess()
    }

    val isAllowed: Boolean get() = _block.value == OfflinePolicy.Block.NONE

    // ---------- Downloads ----------

    fun start(channel: Channel, seriesName: String?) {
        if (computeBlock() != OfflinePolicy.Block.NONE) return
        val owner = currentOwner() ?: return
        val data = JSONObject()
            .put("name", channel.name)
            .put("logo", channel.logo)
            .put("type", channel.type.name)
            .put("streamId", channel.streamId)
            .put("url", channel.url)
            .put("group", channel.group)
            .put("year", channel.year)
            .put("duration", channel.duration)
            .put("series", seriesName)
            .put("owner", owner)
            .toString().toByteArray()
        val isHls = channel.url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
        val request = DownloadRequest.Builder(idFor(channel), Uri.parse(channel.url))
            .setData(data)
            .apply { if (isHls) setMimeType(MimeTypes.APPLICATION_M3U8) else setCustomCacheKey(idFor(channel)) }
            .build()
        DownloadService.sendAddDownload(context, StpDownloadService::class.java, request, false)
    }

    /**
     * Tamanho do arquivo sem baixá-lo: pede só o cabeçalho ao servidor (HEAD); se o servidor
     * recusar, pede 1 byte (Range) e lê o tamanho total da resposta.
     */
    suspend fun check(channel: Channel): DownloadCheck = withContext(Dispatchers.IO) {
        DownloadCheck(
            sizeBytes = fetchSize(channel.url, "HEAD") ?: fetchSize(channel.url, "GET"),
            freeBytes = context.filesDir.usableSpace,
            onMobileData = isOnMobileData()
        )
    }

    private fun fetchSize(url: String, method: String): Long? {
        var conn: java.net.HttpURLConnection? = null
        return try {
            conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = method
                instanceFollowRedirects = true
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", USER_AGENT)
                if (method == "GET") setRequestProperty("Range", "bytes=0-0")
            }
            val code = conn.responseCode
            when {
                code == 206 -> conn.getHeaderField("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                code in 200..299 -> conn.contentLengthLong.takeIf { it > 0 }
                else -> null
            }
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun isOnMobileData(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR)
    }

    fun remove(id: String) {
        downloadManager.removeDownload(id)
    }

    fun retry(item: OfflineItem) {
        remove(item.id)
        start(item.channel, item.seriesName)
    }

    /** Item baixado (ou em andamento) deste filme/episódio, da conta atual. */
    fun find(channel: Channel): OfflineItem? = _items.value.find { it.id == idFor(channel) }

    // ---------- Reprodução ----------

    /** MediaItem com a mesma chave do download: assim o player lê o arquivo guardado. */
    fun mediaItemFor(channel: Channel): MediaItem {
        val isVod = channel.type == ContentType.MOVIE || channel.type == ContentType.SERIES
        val isHls = channel.url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
        if (!isVod || isHls) return MediaItem.fromUri(Uri.parse(channel.url))
        return MediaItem.Builder().setUri(Uri.parse(channel.url)).setCustomCacheKey(idFor(channel)).build()
    }

    /**
     * Fonte de dados do player: lê os downloads quando permitido; com a assinatura vencida
     * ou de teste, o player nem enxerga os arquivos guardados.
     */
    fun playerDataSource(upstream: DataSource.Factory): DataSource.Factory =
        if (!isAllowed) upstream
        else CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstream)
            .setCacheWriteDataSinkFactory(null) // assistir online não enche o armazenamento
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    // ---------- Lista ----------

    private fun currentOwner(): String? = authManager.getCredentials().first?.takeIf { it.isNotBlank() }

    private fun reload() {
        scope.launch {
            val owner = currentOwner()
            val stored = withContext(Dispatchers.IO) {
                val list = mutableListOf<Download>()
                downloadManager.downloadIndex.getDownloads().use { c -> while (c.moveToNext()) list += c.download }
                list
            }
            // Os em andamento têm o progresso atualizado só em memória
            val live = downloadManager.currentDownloads.associateBy { it.request.id }
            _items.value = stored
                .map { live[it.request.id] ?: it }
                .mapNotNull { toItem(it) }
                .filter { it.owner == owner } // outra conta no mesmo aparelho não vê estes downloads
            watchProgress()
        }
    }

    private fun watchProgress() {
        val active = _items.value.any { it.isActive }
        if (active && progressJob?.isActive != true) {
            progressJob = scope.launch {
                while (isActive && _items.value.any { it.isActive }) {
                    delay(1_000)
                    val live = downloadManager.currentDownloads.associateBy { it.request.id }
                    _items.value = _items.value.map { item ->
                        live[item.id]?.let { d -> item.copy(state = d.state, percent = d.percentDownloaded.coerceAtLeast(0f), bytes = d.bytesDownloaded) } ?: item
                    }
                }
            }
        }
    }

    private fun toItem(d: Download): OfflineItem? = try {
        val j = JSONObject(String(d.request.data))
        val channel = Channel(
            url = j.getString("url"),
            name = j.getString("name"),
            logo = j.optString("logo").takeIf { it.isNotBlank() && it != "null" },
            group = j.optString("group").takeIf { it.isNotBlank() && it != "null" },
            type = runCatching { ContentType.valueOf(j.getString("type")) }.getOrDefault(ContentType.MOVIE),
            year = j.optString("year").takeIf { it.isNotBlank() && it != "null" },
            streamId = j.optString("streamId").takeIf { it.isNotBlank() && it != "null" },
            duration = j.optString("duration").takeIf { it.isNotBlank() && it != "null" }
        )
        OfflineItem(
            id = d.request.id,
            channel = channel,
            seriesName = j.optString("series").takeIf { it.isNotBlank() && it != "null" },
            owner = j.optString("owner"),
            state = d.state,
            percent = d.percentDownloaded.coerceAtLeast(0f),
            bytes = d.bytesDownloaded
        )
    } catch (e: Exception) {
        null
    }

    private fun httpFactory(): DataSource.Factory = DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(20_000)
        .setReadTimeoutMs(30_000)
        .setUserAgent(USER_AGENT)

    companion object {
        const val MEDIA_DIR = "offline_media"
        private const val KEY_LAST_SEEN = "last_seen_time"
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

        /** Chave do download: tipo + id do servidor (não muda se o endereço do servidor mudar). */
        fun idFor(channel: Channel): String = "${channel.type.name}:${channel.streamId ?: channel.url}"
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface OfflineEntryPoint {
    fun offlineDownloads(): OfflineDownloads
}
