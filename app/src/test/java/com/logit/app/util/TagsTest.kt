package com.logit.app.util

import com.logit.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TagsTest {

    @Test
    fun testNormalizeKoreanTags() {
        assertEquals("Food", Tags.normalizeTag("음식"))
        assertEquals("Cafe", Tags.normalizeTag("카페"))
        assertEquals("Nature", Tags.normalizeTag("자연"))
        assertEquals("Heritage", Tags.normalizeTag("문화유산"))
        assertEquals("Heritage", Tags.normalizeTag("유적"))
        assertEquals("Night", Tags.normalizeTag("야경"))
        assertEquals("Night", Tags.normalizeTag("밤"))
        assertEquals("Rainy day", Tags.normalizeTag("비 오는 날"))
    }

    @Test
    fun testNormalizeEnglishKeysAndVariations() {
        assertEquals("Food", Tags.normalizeTag("Food"))
        assertEquals("Food", Tags.normalizeTag("food"))
        assertEquals("Cafe", Tags.normalizeTag("Cafe"))
        assertEquals("Nature", Tags.normalizeTag("Nature"))
        assertEquals("Heritage", Tags.normalizeTag("Heritage"))
        assertEquals("Night", Tags.normalizeTag("Night"))
        assertEquals("Rainy day", Tags.normalizeTag("Rainy day"))
        assertEquals("Rainy day", Tags.normalizeTag("rainy day"))
    }

    @Test
    fun testNormalizeUnknownTags() {
        assertEquals("beach", Tags.normalizeTag("beach"))
        assertEquals("sunset", Tags.normalizeTag("sunset"))
    }

    @Test
    fun testGetLabelRes() {
        assertEquals(R.string.tag_food, Tags.getLabelRes("Food") as Int)
        assertEquals(R.string.tag_food, Tags.getLabelRes("음식") as Int)
        assertEquals(R.string.tag_cafe, Tags.getLabelRes("Cafe") as Int)
        assertEquals(R.string.tag_nature, Tags.getLabelRes("Nature") as Int)
        assertEquals(R.string.tag_nature, Tags.getLabelRes("자연") as Int)
        assertEquals(R.string.tag_heritage, Tags.getLabelRes("Heritage") as Int)
        assertEquals(R.string.tag_heritage, Tags.getLabelRes("유적") as Int)
        assertEquals(R.string.tag_night, Tags.getLabelRes("Night") as Int)
        assertEquals(R.string.tag_rainy_day, Tags.getLabelRes("Rainy day") as Int)
        assertNull(Tags.getLabelRes("unknown_tag"))
    }

    @Test
    fun testAllKeysList() {
        val expected = listOf("Food", "Cafe", "Nature", "Heritage", "Night", "Rainy day")
        assertEquals(expected, Tags.ALL_KEYS)
    }
}
