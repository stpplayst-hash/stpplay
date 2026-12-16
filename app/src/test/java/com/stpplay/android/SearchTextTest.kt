package com.stpplay.android

import com.stpplay.android.data.SearchText
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTextTest {

    @Test
    fun normalize_removesAccentsAndCase() {
        assertEquals("acao", SearchText.normalize("Ação"))
        assertEquals("noticias 24h", SearchText.normalize("NOTÍCIAS 24H"))
        assertEquals("espana", SearchText.normalize("España"))
    }

    @Test
    fun rank_prefersStartThenWordThenMiddle() {
        val q = SearchText.normalize("flix")
        assertEquals(0, SearchText.rank(SearchText.normalize("Flix Brasil"), q))
        assertEquals(1, SearchText.rank(SearchText.normalize("Canal Flix"), q))
        assertEquals(2, SearchText.rank(SearchText.normalize("Netflix"), q))
        assertEquals(-1, SearchText.rank(SearchText.normalize("Globo"), q))
    }

    @Test
    fun rank_accentInsensitive() {
        assertEquals(0, SearchText.rank(SearchText.normalize("Ação e Aventura"), SearchText.normalize("acao")))
    }
}
