package com.logit.app.ui.explore

import org.junit.Assert.assertEquals
import org.junit.Test

class CountryDetectorTest {

    @Test
    fun geocodedCodeWinsWhenValid() {
        val result = CountryDetector.chooseCountry("US", "KR")
        assertEquals("US", result)
    }

    @Test
    fun geocodedCodeCaseInsensitive() {
        val result = CountryDetector.chooseCountry("us", "KR")
        assertEquals("US", result)
    }

    @Test
    fun regionUsedWhenGeocodedIsNull() {
        val result = CountryDetector.chooseCountry(null, "CA")
        assertEquals("CA", result)
    }

    @Test
    fun regionUsedWhenGeocodedIsBlank() {
        val result = CountryDetector.chooseCountry("   ", "JP")
        assertEquals("JP", result)
    }

    @Test
    fun unknownGeocodedSkippedWinsRegion() {
        val result = CountryDetector.chooseCountry("XX", "FR")
        assertEquals("FR", result)
    }

    @Test
    fun unknownGeocodedAndUnknownRegionFallsBackToKR() {
        val result = CountryDetector.chooseCountry("XX", "YY")
        assertEquals("KR", result)
    }

    @Test
    fun bothNullFallsBackToKR() {
        val result = CountryDetector.chooseCountry(null, null)
        assertEquals("KR", result)
    }

    @Test
    fun blankRegionFallsBackToKR() {
        val result = CountryDetector.chooseCountry("", "   ")
        assertEquals("KR", result)
    }
}
