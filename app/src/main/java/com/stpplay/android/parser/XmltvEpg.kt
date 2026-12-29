package com.stpplay.android.parser

import android.util.Log
import android.util.Xml
import com.stpplay.android.data.PlaylistCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Calendar
import java.util.TimeZone

/**
 * Guia de TV a partir do ficheiro XMLTV completo do painel (xmltv.php).
 *
 * Alguns painéis não respondem a get_short_epg ("epg cache not found") nem a get_simple_data_table,
 * mas entregam o xmltv.php. Aqui:
 * - o ficheiro é lido em streaming e guardado em memória durante 30 min;
 * - cada canal da lista liga-se ao guia pelo código do guia (epg_channel_id) e, se não houver
 *   programação atual por esse código, pelo nome ("BAND News FHD" ↔ "Band News HD");
 * - programas "falsos" (publicidade do painel repetida em muitos canais) são descartados.
 * É a mesma lógica do web player (server/index.js).
 */
object XmltvEpg {
    private const val TAG = "XmltvEpg"
    private const val TTL = 30 * 60_000L

    data class Program(val title: String, val desc: String, val start: Long, val end: Long)

    class Index(
        val byChannel: Map<String, List<Program>>,
        /** nome reduzido (channelKey) -> código do guia */
        val byName: Map<String, String>,
    ) {
        val isEmpty get() = byChannel.isEmpty()

        /** Programas de um canal: 1.º pelo código do guia, depois pelo nome do canal, depois pelo nome no código. */
        fun programsFor(epgChannelId: String?, channelName: String?, now: Long = System.currentTimeMillis()): List<Program> {
            fun upcoming(id: String?) = id?.let { byChannel[it] }.orEmpty().filter { it.end > now }
            var list = upcoming(epgChannelId)
            if (list.isEmpty() && !channelName.isNullOrBlank()) list = upcoming(byName[channelKey(channelName)])
            if (list.isEmpty() && !epgChannelId.isNullOrBlank()) list = upcoming(byName[epgIdKey(epgChannelId)])
            return list
        }
    }

    private val EMPTY = Index(emptyMap(), emptyMap())
    private val mutex = Mutex()
    private var cacheKey: String? = null
    private var cacheAt = 0L
    private var cache: Index = EMPTY

    suspend fun load(creds: PlaylistCredentials): Index = mutex.withLock {
        val url = creds.url.trim().removeSuffix("/")
        val key = "$url|${creds.user.trim()}"
        val ttl = if (cache.isEmpty) 2 * 60_000L else TTL // se falhou, tenta outra vez em 2 min
        if (key == cacheKey && System.currentTimeMillis() - cacheAt < ttl) return cache
        val fresh = withContext(Dispatchers.IO) { download(url, creds.user.trim(), creds.pass.trim()) }
        cacheKey = key
        cacheAt = System.currentTimeMillis()
        cache = fresh
        fresh
    }

    private fun download(server: String, user: String, pass: String): Index {
        return try {
            val enc = { s: String -> URLEncoder.encode(s, "UTF-8") }
            val conn = URL("$server/xmltv.php?username=${enc(user)}&password=${enc(pass)}").openConnection() as HttpURLConnection
            val device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".uppercase()
            conn.setRequestProperty("User-Agent", "STP-Play/1.2 ($device)")
            conn.connectTimeout = 15_000
            conn.readTimeout = 60_000
            if (conn.responseCode != 200) return EMPTY
            conn.inputStream.use { parse(it) }
        } catch (e: Exception) {
            Log.w(TAG, "Guia XMLTV indisponível: ${e.message?.substringBefore("username")}") // sem credenciais no log
            EMPTY
        }
    }

    private fun parse(input: java.io.InputStream): Index {
        val p = Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        p.setInput(input, null)
        val byChannel = HashMap<String, MutableList<Program>>()
        val names = HashMap<String, MutableList<String>>()
        var chId: String? = null
        var progCh: String? = null
        var start = 0L
        var end = 0L
        var title = ""
        var desc = ""
        var event = p.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (p.name) {
                    "channel" -> chId = p.getAttributeValue(null, "id")
                    "display-name" -> chId?.let { id -> names.getOrPut(id) { mutableListOf() }.add(p.nextText().trim()) }
                    "programme" -> {
                        progCh = p.getAttributeValue(null, "channel")
                        val st = p.getAttributeValue(null, "start_timestamp")?.toLongOrNull()
                        val et = p.getAttributeValue(null, "stop_timestamp")?.toLongOrNull()
                        start = if (st != null && st > 0) st * 1000 else parseDate(p.getAttributeValue(null, "start"))
                        end = if (et != null && et > 0) et * 1000 else parseDate(p.getAttributeValue(null, "stop"))
                        title = ""
                        desc = ""
                    }
                    "title" -> if (progCh != null) title = p.nextText().trim()
                    "desc" -> if (progCh != null) desc = p.nextText().trim()
                }
            } else if (event == XmlPullParser.END_TAG) {
                when (p.name) {
                    "channel" -> chId = null
                    "programme" -> {
                        val ch = progCh
                        if (ch != null && start > 0 && end > start) byChannel.getOrPut(ch) { mutableListOf() }.add(Program(title, desc, start, end))
                        progCh = null
                    }
                }
            }
            event = p.next()
        }
        byChannel.values.forEach { it.sortBy { prog -> prog.start } }

        // Programa "falso": canais inteiros só com esse título, repetido em 5 ou mais canais
        val onlyTitle = HashMap<String, Int>()
        byChannel.values.forEach { list ->
            val titles = list.map { it.title }.toSet()
            if (titles.size == 1) onlyTitle.merge(titles.first(), 1, Int::plus)
        }
        val fakes = onlyTitle.filterValues { it >= 5 }.keys
        val clean = HashMap<String, List<Program>>()
        byChannel.forEach { (id, list) ->
            val real = list.filter { !isPlaceholder(it.title) && it.title !in fakes }
            if (real.isNotEmpty()) clean[id] = real
        }

        // Índice por nome: para cada nome fica o canal do guia com mais programação ainda por vir
        val now = System.currentTimeMillis()
        val future = { id: String -> clean[id]?.count { it.end > now } ?: 0 }
        val byName = HashMap<String, String>()
        fun add(key: String, id: String) {
            if (key.length < 2) return
            val cur = byName[key]
            if (cur == null || future(id) > future(cur)) byName[key] = id
        }
        clean.keys.forEach { id ->
            names[id]?.forEach { add(channelKey(it), id) }
            add(epgIdKey(id), id)
        }
        Log.d(TAG, "Guia XMLTV: ${clean.size} canais com programação")
        return Index(clean, byName)
    }

    private val PLACEHOLDER = Regex(
        "p2player|melhor iptv|^(sem|no) (programa[cç][aã]o|information|program|epg)|^programa[cç][aã]o (indispon|n[aã]o dispon)|^to be announced$|^tba$",
        RegexOption.IGNORE_CASE,
    )

    fun isPlaceholder(title: String?): Boolean = title.isNullOrBlank() || PLACEHOLDER.containsMatchIn(title)

    /** "20261216213000 -0300" -> milissegundos UTC */
    private fun parseDate(v: String?): Long {
        val m = Regex("""^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})?\s*([+-]\d{4})?""").find(v.orEmpty()) ?: return 0
        val g = m.groupValues
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(g[1].toInt(), g[2].toInt() - 1, g[3].toInt(), g[4].toInt(), g[5].toInt(), g[6].ifEmpty { "0" }.toInt())
        var utc = cal.timeInMillis
        if (g[7].isNotEmpty()) {
            val sign = if (g[7][0] == '-') -1 else 1
            val off = sign * (g[7].substring(1, 3).toInt() * 60 + g[7].substring(3, 5).toInt())
            utc -= off * 60_000L
        }
        return utc
    }

    private val QUALITY = Regex("""\b(4k|uhd|fhd|fullhd|full hd|hd|sd|hq|lq|h\.?26[45]|hevc|1080p?|720p?|480p?|50fps|60fps|alt|backup|bkp)\b""")

    /** Nome do canal reduzido ao essencial, para ligar "BAND News FHD" ao "Band News HD" do guia. */
    fun channelKey(name: String?): String {
        var s = Normalizer.normalize(name.orEmpty().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        s = s.replace(Regex("[¹²³⁴⁵⁶⁷⁸⁹⁰]"), "")
            .replace(Regex("""\[[^\]]*]|\([^)]*\)"""), " ")
            .replace(Regex("""^\s*[a-z]{2,3}\s*[|:]\s*"""), "") // prefixo de país "BR: " / "PT | "
            .replace("&", " e ")
            .replace("+", " plus ") // "HBO+" não é o "HBO"
        s = QUALITY.replace(s, " ")
        return s.replace(Regex("[^\\p{L}\\p{N}]+"), "")
    }

    /** O código do guia também tem o nome: "AnimalPlanet.br@SD" -> "animalplanet" */
    fun epgIdKey(id: String?): String =
        channelKey(id.orEmpty().split('.', '@', '#').first().replace(Regex("([a-z])([A-Z])"), "$1 $2"))
}
