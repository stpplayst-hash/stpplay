package com.stpplay.android.data

import java.text.Normalizer

/** Texto para pesquisa: minúsculas e sem acentos ("Ação" -> "acao"). */
object SearchText {
    private val diacritics = Regex("\\p{Mn}+")

    fun normalize(s: String): String =
        diacritics.replace(Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD), "")

    /**
     * Posição do resultado: 0 = o nome começa com a busca, 1 = uma palavra começa com ela,
     * 2 = contém no meio, -1 = não encontrado. [normalizedName] e [query] já normalizados.
     */
    fun rank(normalizedName: String, query: String): Int {
        val i = normalizedName.indexOf(query)
        return when {
            i < 0 -> -1
            i == 0 -> 0
            !normalizedName[i - 1].isLetterOrDigit() -> 1
            else -> 2
        }
    }
}

/** Item da pesquisa com o nome já normalizado (calculado uma vez, não a cada tecla). */
data class SearchEntry(val channel: Channel, val normalizedName: String)
