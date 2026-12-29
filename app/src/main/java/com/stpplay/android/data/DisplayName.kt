package com.stpplay.android.data

import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/**
 * Nomes limpos para mostrar no ecrã (a mesma regra do web player, src/lib/names.ts).
 * Os fornecedores escrevem "16:30 | Crystal Palace x Sunderland", "BAND News ᶠᴴᴰ",
 * "Nosso Segredo (2026)" ou "Série - S01E02 - Episodio 2 - Nome": aqui separa-se o título
 * da informação (hora, qualidade, legendado, ano), que passa a selos.
 * Só para mostrar: pesquisa, favoritos e guia continuam a usar o nome original.
 */
data class CleanName(
    val name: String,
    /** hora do evento ("16:30"), para jogos e eventos ao vivo */
    val time: String? = null,
    /** selos: FHD, 4K, LEG… */
    val tags: List<String> = emptyList(),
    /** ano que estava no fim do nome */
    val year: String? = null,
)

object DisplayName {
    private val cache = ConcurrentHashMap<String, CleanName>()

    private val SUPERSCRIPT = listOf(
        "ᶠᴴᴰ" to " FHD ", "ᵁᴴᴰ" to " UHD ", "ᴴᴰ" to " HD ", "ˢᴰ" to " SD ", "⁴ᴷ" to " 4K ", "ᴴᴱⱽᶜ" to " HEVC ",
    )
    private val OTHER_SUPER = Regex("[¹²³⁰⁴⁵⁶⁷⁸⁹ᴬ-ᵡ]+")

    private val TAG_MAP = mapOf(
        "4k" to "4K", "uhd" to "4K", "fhd" to "FHD", "full hd" to "FHD", "fullhd" to "FHD", "hd" to "HD", "sd" to "SD",
        "hevc" to "HEVC", "h265" to "HEVC", "h.265" to "HEVC", "60fps" to "60 FPS", "50fps" to "50 FPS",
        "leg" to "LEG", "legendado" to "LEG", "dub" to "DUB", "dublado" to "DUB", "dual" to "DUAL", "alt" to "ALT",
    )
    private val TAG_RE = Regex(
        """(^|[\s\[(|/-])(4k|uhd|fhd|full ?hd|hd|sd|hevc|h\.?265|60fps|50fps|leg|legendado|dub|dublado|dual|alt)(?=$|[\s\])|/-])""",
        RegexOption.IGNORE_CASE,
    )
    private val TIME_RE = Regex("""^\s*(\d{1,2})[h:](\d{2})\s*[|:\-–]\s*""") // nunca "[:" no início de um conjunto: no Android é [:propriedade:]
    private val COUNTRY_RE = Regex("""^\s*[A-Z]{2,3}\s*[|:]\s+""")
    private val YEAR_RE = Regex("""\s*[(\[]((?:19|20)\d{2})[)\]]\s*$""")

    fun clean(raw: String?): CleanName {
        val key = raw.orEmpty()
        cache[key]?.let { return it }
        var s = key
        SUPERSCRIPT.forEach { (from, to) -> s = s.replace(from, to) }
        s = OTHER_SUPER.replace(s, " ")

        var time: String? = null
        TIME_RE.find(s)?.let { m ->
            time = "${m.groupValues[1].padStart(2, '0')}:${m.groupValues[2]}"
            s = s.substring(m.range.last + 1)
        }
        s = COUNTRY_RE.replace(s, "")

        var year: String? = null
        YEAR_RE.find(s)?.let { m ->
            year = m.groupValues[1]
            s = s.substring(0, m.range.first)
        }

        val tags = mutableListOf<String>()
        s = TAG_RE.replace(s) { m ->
            val tok = m.groupValues[2].lowercase()
            val tag = TAG_MAP[tok.replace(Regex("\\s+"), " ")] ?: TAG_MAP[tok.replace(Regex("\\s+"), "")]
            if (tag != null && tag !in tags) tags.add(tag)
            val lead = m.groupValues[1]
            if (lead == "[" || lead == "(") lead else " "
        }
        s = s.replace(Regex("""[\[(]\s*[\])]"""), " ")
            .replace(Regex("\\s{2,}"), " ")
            .replace(Regex("""^[\s|·:–-]+|[\s|·:–-]+$"""), "")
            .trim()
        if (time != null) s = s.replace(Regex("""\s+[xX]\s+"""), " × ")
        val out = CleanName(s.ifEmpty { key.trim() }, time, tags, year)
        if (cache.size > 20_000) cache.clear()
        cache[key] = out
        return out
    }

    /** Só o nome, sem selos. */
    fun name(raw: String?): String = clean(raw).name

    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

    /**
     * Nome do episódio sem o nome da série nem "S01E02 - Episodio 2".
     * Devolve "" quando o fornecedor não deu nome (quem chama mostra "Episódio N").
     */
    fun episodeTitle(raw: String?, series: String? = null): String {
        var s = raw.orEmpty()
        // O parser do app grava "S1:E2 - Título": tira esse prefixo
        s = s.replace(Regex("""^\s*S\d+\s*:\s*E\d+\s*-\s*""", RegexOption.IGNORE_CASE), "")
        // "Série - S01E02 - Título": o que vem antes do código do episódio é o nome da série
        Regex("""\b(S\d{1,2}\s*[ .]?\s*E\d{1,3}|\d{1,2}x\d{1,3})\b""", RegexOption.IGNORE_CASE).find(s)?.let { m ->
            if (m.range.first > 0) s = s.substring(m.range.first)
        }
        val sn = norm(name(series))
        if (sn.isNotEmpty()) {
            val words = s.split(Regex("(?<=\\s)|(?=\\s)"))
            val acc = StringBuilder()
            for (i in words.indices) {
                acc.append(words[i])
                val n = norm(acc.toString())
                if (n == sn) {
                    s = words.drop(i + 1).joinToString("")
                    break
                }
                if (!sn.startsWith(n)) break
            }
        }
        s = s.replace(Regex("""\s*[(\[]?(?:19|20)\d{2}[)\]]?(?=\s*[-–|:]\s)"""), " ")
            .replace(Regex("""\bS\d{1,2}\s*[ .]?\s*E\d{1,3}\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\b\d{1,2}x\d{1,3}\b"""), " ")
            .replace(Regex("""\b(?:epis[oó]dio|episode|ep)\.?\s*\d+\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\s*[-–|:·]\s*(?=[-–|:·])"""), "")
            .replace(Regex("\\s{2,}"), " ")
            .replace(Regex("""^[\s|·:–.-]+|[\s|·:–.-]+$"""), "")
            .trim()
        return if (s.all { it.isDigit() }) "" else s
    }
}
