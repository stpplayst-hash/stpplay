package com.stpplay.android.data

/**
 * Versões do mesmo filme em qualidades diferentes, reconhecidas pelo nome.
 *
 * O painel Xtream entrega um arquivo por filme. Para oferecer uma qualidade menor no download,
 * o painel cadastra cópias com a qualidade no nome, por exemplo:
 *   "Duna (2021) [4K]", "Duna (2021) [FHD]", "Duna (2021) [SD]"
 * Marcas reconhecidas: 4K/UHD/2160p, FHD/1080p, HD/720p, SD/480p/360p.
 * Marcas de áudio (DUB, LEG) continuam fazendo parte do título: dublado e legendado
 * não são oferecidos como "qualidades" um do outro.
 */
object QualityVariants {

    enum class Quality(val rank: Int) { UHD(4), FHD(3), HD(2), SD(1) }

    private val qualityTag = Regex(
        "(?i)(?<![\\p{L}\\p{N}])(4k|uhd|2160p?|fhd|full ?hd|1080p?|hd|720p?|sd|480p?|360p?)(?![\\p{L}\\p{N}])"
    )

    fun qualityOf(name: String): Quality? {
        val tags = qualityTag.findAll(name).map { it.value.lowercase().replace(" ", "") }.toList()
        // Com várias marcas ("FHD 1080p"), vale a mais alta
        return tags.mapNotNull { tag ->
            when (tag) {
                "4k", "uhd", "2160", "2160p" -> Quality.UHD
                "fhd", "fullhd", "1080", "1080p" -> Quality.FHD
                "hd", "720", "720p" -> Quality.HD
                "sd", "480", "480p", "360", "360p" -> Quality.SD
                else -> null
            }
        }.maxByOrNull { it.rank }
    }

    /** Título sem a marca de qualidade, sem acentos e sem pontuação: chave para agrupar versões. */
    fun titleKey(name: String): String {
        val noTag = qualityTag.replace(name, " ")
        val clean = SearchText.normalize(noTag).replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        return clean.trim().replace(Regex("\\s+"), " ")
    }

    /**
     * Todas as versões de [target] (inclusive ele mesmo), da maior para a menor qualidade.
     * Só filmes; se ambos informam o ano, o ano precisa bater (remakes têm o mesmo título).
     */
    fun variantsOf(target: Channel, all: List<Channel>): List<Channel> {
        if (target.type != ContentType.MOVIE) return listOf(target)
        val key = titleKey(target.name)
        if (key.isEmpty()) return listOf(target)
        val year = target.year?.trim().orEmpty()
        val found = all.filter { c ->
            c.type == ContentType.MOVIE &&
                (c.url == target.url || (titleKey(c.name) == key && sameYear(year, c.year?.trim().orEmpty())))
        }.distinctBy { it.url }
        if (found.none { it.url == target.url }) return listOf(target)
        // Sem marca = arquivo original (normalmente o de maior qualidade): vem primeiro
        return found.sortedByDescending { qualityOf(it.name)?.rank ?: 5 }
    }

    private fun sameYear(a: String, b: String) = a.isEmpty() || b.isEmpty() || a == b
}
