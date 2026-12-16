package com.stpplay.android

import com.stpplay.android.data.Channel
import com.stpplay.android.data.ContentType
import com.stpplay.android.ui.sortLiveGroups
import com.stpplay.android.ui.sortVodGroups
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryOrderTest {

    private fun movie(name: String, group: String) =
        Channel(url = "http://x/$name", name = name, group = group, type = ContentType.MOVIE)

    private val items = listOf(
        movie("a", "Ação"), movie("b", "Lançamentos"), movie("c", "Comédia"),
        movie("d", "Zumbis"), movie("e", "Ação"), movie("f", "Avulsos")
    )

    @Test
    fun followsServerOrder() {
        val server = listOf("Lançamentos", "Comédia", "Ação", "Zumbis")
        // "Avulsos" não está na lista do servidor: vai para o fim
        assertEquals(listOf("Lançamentos", "Comédia", "Ação", "Zumbis", "Avulsos"), sortVodGroups(items, ContentType.MOVIE, server))
    }

    @Test
    fun ignoresServerCategoriesWithoutItems() {
        val server = listOf("Vazia", " Comédia ", "Ação")
        assertEquals("Comédia", sortVodGroups(items, ContentType.MOVIE, server).first())
    }

    @Test
    fun withoutServerOrder_listsEachCategoryOnce() {
        val groups = sortVodGroups(items, ContentType.MOVIE)
        assertEquals(5, groups.size)
        assertEquals(groups.toSet(), setOf("Ação", "Lançamentos", "Comédia", "Zumbis", "Avulsos"))
    }

    @Test
    fun liveFollowsServerOrder() {
        val groups = listOf("Globo", "Esportes", "Notícias", "Esportes", "Extra")
        val server = listOf("Notícias", "Globo", "Esportes")
        assertEquals(listOf("Notícias", "Globo", "Esportes", "Extra"), sortLiveGroups(groups, server))
    }
}
