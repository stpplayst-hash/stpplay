package com.stpplay.android

import com.stpplay.android.parser.XmltvEpg
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XmltvEpgTest {
    @Test
    fun channelNamesMatchAcrossQuality() {
        assertEquals(XmltvEpg.channelKey("Band News HD"), XmltvEpg.channelKey("BAND News FHD"))
        assertEquals(XmltvEpg.channelKey("A&E"), XmltvEpg.channelKey("A&E 4K"))
        assertNotEquals(XmltvEpg.channelKey("HBO"), XmltvEpg.channelKey("HBO+"))
        assertEquals("animalplanet", XmltvEpg.epgIdKey("AnimalPlanet.br@SD"))
    }

    @Test
    fun placeholdersAreIgnored() {
        assertTrue(XmltvEpg.isPlaceholder("Sem programação"))
        assertTrue(XmltvEpg.isPlaceholder("Assine P2Player"))
        assertTrue(XmltvEpg.isPlaceholder(""))
    }

    @Test
    fun indexFindsByCodeThenByName() {
        val now = System.currentTimeMillis()
        val p = XmltvEpg.Program("Jornal", "", now - 60_000, now + 60_000)
        val idx = XmltvEpg.Index(mapOf("band.br" to listOf(p)), mapOf(XmltvEpg.channelKey("Band News") to "band.br"))
        assertEquals(listOf(p), idx.programsFor("band.br", null, now))
        assertEquals(listOf(p), idx.programsFor(null, "BAND News FHD", now))
        assertTrue(idx.programsFor("outro", "Outro Canal", now).isEmpty())
    }
}
