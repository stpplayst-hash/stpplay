package com.stpplay.android

import com.stpplay.android.data.DisplayName
import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayNameTest {
    @Test
    fun eventsGetTimeAndTimesSign() {
        val c = DisplayName.clean("16:30 | Crystal Palace x Sunderland")
        assertEquals("16:30", c.time)
        assertEquals("Crystal Palace × Sunderland", c.name)
    }

    @Test
    fun qualityBecomesTag() {
        assertEquals("BAND News", DisplayName.clean("BAND News FHD").name)
        assertEquals(listOf("FHD"), DisplayName.clean("BAND News FHD").tags)
        assertEquals(listOf("FHD"), DisplayName.clean("ESPN ᶠᴴᴰ").tags)
        assertEquals(listOf("LEG"), DisplayName.clean("HBO Family [LEG]").tags)
        assertEquals("Globo SP", DisplayName.clean("BR: Globo SP HD").name)
        assertEquals("AppleTV+ 1", DisplayName.clean("AppleTV+ 1").name)
    }

    @Test
    fun yearLeavesTitle() {
        val c = DisplayName.clean("Nosso Segredo (2026)")
        assertEquals("Nosso Segredo", c.name)
        assertEquals("2026", c.year)
    }

    @Test
    fun episodeTitles() {
        assertEquals("Eu Quero Presidir", DisplayName.episodeTitle("S1:E2 - A Reinvencao do Palmeiras - S01E02 - Episodio 2 - Eu Quero Presidir"))
        assertEquals("Halloween", DisplayName.episodeTitle("The Office - 2x05 - Halloween"))
        assertEquals("", DisplayName.episodeTitle("Ozark - S01E01"))
        assertEquals("", DisplayName.episodeTitle("Episodio 3"))
    }
}
