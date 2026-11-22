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
    fun testCountriesAllNonEmpty() {
        assertTrue(Countries.all.isNotEmpty())
        val southKorea = Countries.byCode("KR")
        assertNotNull(southKorea)
        assertEquals("South Korea", southKorea?.english)
        assertEquals("대한민국", southKorea?.korean)
    }

    @Test
    fun testByCodeIgnoreCase() {
        val kr1 = Countries.byCode("kr")
        val kr2 = Countries.byCode("KR")
        assertNotNull(kr1)
        assertEquals(kr1, kr2)
        assertEquals("KR", kr1?.code)
    }

    @Test
    fun testSearchQueries() {
        val searchResultsKor = Countries.search("kor")
        assertTrue(searchResultsKor.any { it.code == "KR" })

        val searchResultsSouth = Countries.search("south")
        assertTrue(searchResultsSouth.any { it.code == "KR" })

        val searchResultsDae = Countries.search("대한")
        assertTrue(searchResultsDae.any { it.code == "KR" })

        val searchResultsKR = Countries.search("KR")
        assertTrue(searchResultsKR.any { it.code == "KR" })

        val emptySearch = Countries.search("")
        assertEquals(Countries.all.size, emptySearch.size)
    }
}
