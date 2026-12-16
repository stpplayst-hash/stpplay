package com.stpplay.android

import com.stpplay.android.data.Channel
import com.stpplay.android.data.ContentType
import com.stpplay.android.data.QualityVariants
import com.stpplay.android.data.QualityVariants.Quality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QualityVariantsTest {

    private fun movie(name: String, year: String? = null) =
        Channel(url = "http://x/${name.hashCode()}.mp4", name = name, type = ContentType.MOVIE, year = year)

    @Test
    fun recognizesQualityTags() {
        assertEquals(Quality.UHD, QualityVariants.qualityOf("Duna [4K]"))
        assertEquals(Quality.FHD, QualityVariants.qualityOf("Duna - 1080p"))
        assertEquals(Quality.HD, QualityVariants.qualityOf("Duna (HD)"))
        assertEquals(Quality.SD, QualityVariants.qualityOf("Duna SD"))
        assertNull(QualityVariants.qualityOf("Duna"))
        // "hd" dentro de uma palavra não conta
        assertNull(QualityVariants.qualityOf("Shdow Hunter"))
    }

    @Test
    fun groupsVersionsOfSameMovie_bestFirst() {
        val sd = movie("Duna (2021) [SD]")
        val hd = movie("Duna (2021) [HD]")
        val uhd = movie("Duna (2021) [4K]")
        val other = movie("Duna 2 (2024)")
        val all = listOf(sd, other, hd, uhd)
        assertEquals(listOf(uhd, hd, sd), QualityVariants.variantsOf(sd, all))
    }

    @Test
    fun originalWithoutTagComesFirst() {
        val original = movie("Ação Total")
        val sd = movie("Acao Total [SD]")
        assertEquals(listOf(original, sd), QualityVariants.variantsOf(sd, listOf(sd, original)))
    }

    @Test
    fun dubbedAndSubtitledAreNotQualities() {
        val dub = movie("Duna [DUB] [HD]")
        val leg = movie("Duna [LEG] [SD]")
        assertEquals(listOf(dub), QualityVariants.variantsOf(dub, listOf(dub, leg)))
    }

    @Test
    fun remakesWithDifferentYearAreSeparate() {
        val a = movie("Duna [HD]", year = "1984")
        val b = movie("Duna [SD]", year = "2021")
        assertEquals(listOf(a), QualityVariants.variantsOf(a, listOf(a, b)))
    }
}
