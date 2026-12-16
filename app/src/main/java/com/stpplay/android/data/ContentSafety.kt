package com.stpplay.android.data

/**
 * Regra única de proteção de conteúdo. Todas as telas (Início, Ao vivo, Filmes, Séries,
 * Pesquisa, TV) usam esta mesma decisão, para não haver brechas entre elas.
 *
 * - Perfil Kids: só conteúdo infantil ([Channel.isKidsContent], pela categoria ou pelo nome).
 * - Palavra-chave no nome do título: sempre escondido.
 * - Categoria bloqueada (ou com palavra-chave): escondida quando "Ocultar bloqueados" está ligado;
 *   senão aparece e pede o PIN ao abrir.
 */
data class ContentSafety(
    val isKids: Boolean,
    val keywords: Set<String>,
    val lockedCategories: Set<String>,
    val hideLocked: Boolean
) {
    private val activeKeywords = keywords.map { it.trim() }.filter { it.isNotEmpty() }

    fun allows(channel: Channel): Boolean {
        if (isKids && !Channel.isKidsContent(channel)) return false
        if (activeKeywords.any { channel.name.contains(it, ignoreCase = true) }) return false
        if (hideLocked && isLockedCategory(channel.group)) return false
        return true
    }

    /** Categoria protegida por PIN: bloqueada manualmente ou com palavra-chave. */
    fun isLockedCategory(group: String?): Boolean {
        val g = group?.trim().orEmpty()
        if (g.isEmpty()) return false
        return lockedCategories.contains(g) || activeKeywords.any { g.contains(it, ignoreCase = true) }
    }
}
