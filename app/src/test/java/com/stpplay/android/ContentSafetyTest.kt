package com.stpplay.android

import com.stpplay.android.data.Channel
import com.stpplay.android.data.ContentSafety
import com.stpplay.android.data.ContentType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentSafetyTest {

    private fun ch(name: String, group: String?, type: ContentType = ContentType.LIVE) =
        Channel(url = "http://x/$name", name = name, group = group, type = type)

    private fun rules(
        isKids: Boolean = false,
        keywords: Set<String> = emptySet(),
        locked: Set<String> = emptySet(),
        hideLocked: Boolean = false
    ) = ContentSafety(isKids, keywords, locked, hideLocked)

    @Test
    fun adultProfile_withoutRules_seesEverything() {
        val r = rules()
        assertTrue(r.allows(ch("Globo", "Abertos")))
        assertTrue(r.allows(ch("Filme X", "Adultos", ContentType.MOVIE)))
    }

    @Test
    fun kidsProfile_onlySeesKidsContent_byGroupOrName() {
        val r = rules(isKids = true)
        assertTrue(r.allows(ch("Cartoon", "Infantil")))
        assertTrue(r.allows(ch("Kids Channel", "Variados")))
        assertFalse(r.allows(ch("Globo", "Abertos")))
        assertFalse(r.allows(ch("Filme", "Ação", ContentType.MOVIE)))
    }

    @Test
    fun kidsProfile_ignoresHideLockedSetting() {
        // Mesmo com "Ocultar bloqueados" desligado, o Kids nunca vê conteúdo adulto
        val r = rules(isKids = true, hideLocked = false)
        assertFalse(r.allows(ch("Canal Adulto", "Adultos")))
    }

    @Test
    fun keywordInTitle_isAlwaysHidden() {
        val r = rules(keywords = setOf("xxx"), hideLocked = false)
        assertFalse(r.allows(ch("Filme XXX", "Ação", ContentType.MOVIE)))
        assertTrue(r.allows(ch("Filme normal", "Ação", ContentType.MOVIE)))
    }

    @Test
    fun lockedCategory_hiddenOnlyWhenHideLockedIsOn() {
        val locked = setOf("Adultos")
        assertTrue(rules(locked = locked, hideLocked = false).allows(ch("Canal", "Adultos")))
        assertFalse(rules(locked = locked, hideLocked = true).allows(ch("Canal", "Adultos")))
        // espaços no nome da categoria não abrem brecha
        assertFalse(rules(locked = locked, hideLocked = true).allows(ch("Canal", " Adultos ")))
    }

    @Test
    fun keywordInCategory_countsAsLocked() {
        val r = rules(keywords = setOf("adult"), hideLocked = true)
        assertFalse(r.allows(ch("Canal", "ADULTOS 24H")))
        assertTrue(r.isLockedCategory("Adultos"))
        assertFalse(r.isLockedCategory("Esportes"))
    }

    @Test
    fun blankKeywords_doNotHideEverything() {
        val r = rules(keywords = setOf("", "  "), hideLocked = true)
        assertTrue(r.allows(ch("Globo", "Abertos")))
    }
}
