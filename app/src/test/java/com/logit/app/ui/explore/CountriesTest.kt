package com.logit.app.ui.explore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CountriesTest {

    @Test
    fun testCountryToStringSame() {
        val c = Country("XX", "Testland", "Testland")
        assertEquals("Testland", c.toString())
    }

    @Test
    fun testCountryToStringDifferent() {
        val c = Country("KR", "South Korea", "대한민국")
        assertEquals("South Korea · 대한민국", c.toString())
    }

    @Test
    fun findsKoreaInEnglishKoreanAndByCode() {
        val korCode = Countries.byCode("kr")
        assertNotNull(korCode)
        assertEquals("South Korea", korCode?.english)

        val byKor = Countries.search("kor")
        assertTrue(byKor.any { it.code == "KR" })

        val bySouth = Countries.search("south")
        assertTrue(bySouth.any { it.code == "KR" })

        val byKorean = Countries.search("대한")
        assertTrue(byKorean.any { it.code == "KR" })

        val byCode = Countries.search("KR")
        assertTrue(byCode.any { it.code == "KR" })
    }

    @Test
    fun testSearchQueriesForKorea() {
        val bySouthKorea = Countries.search("South Korea")
        assertTrue(bySouthKorea.any { it.code == "KR" })

        val bySouthK = Countries.search("south k")
        assertTrue(bySouthK.any { it.code == "KR" })

        val byKorea = Countries.search("Korea")
        assertTrue(byKorea.any { it.code == "KR" })

        val byKR = Countries.search("KR")
        assertTrue(byKR.any { it.code == "KR" })
    }

    @Test
    fun findsThePhilippines() {
        val byPhil = Countries.search("phil")
        assertTrue(byPhil.any { it.code == "PH" })

        val byKoreanPhil = Countries.search("필리")
        assertTrue(byKoreanPhil.any { it.code == "PH" })
    }

    @Test
    fun emptyQueryReturnsEverything() {
        val results = Countries.search("")
        assertEquals(Countries.all.size, results.size)

        val blankResults = Countries.search("   ")
        assertEquals(Countries.all.size, blankResults.size)
    }
}
