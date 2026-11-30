package com.logit.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoCompressorTest {

    @Test
    fun testTargetSize_noScalingNeeded() {
        val (w, h) = PhotoCompressor.targetSize(800, 600, 1600)
        assertEquals(800, w)
        assertEquals(600, h)
    }

    @Test
    fun testTargetSize_scaleLandscape() {
        val (w, h) = PhotoCompressor.targetSize(3200, 2400, 1600)
        assertEquals(1600, w)
        assertEquals(1200, h)
    }

    @Test
    fun testTargetSize_scalePortrait() {
        val (w, h) = PhotoCompressor.targetSize(1200, 4800, 1600)
        assertEquals(400, w)
        assertEquals(1600, h)
    }

    @Test
    fun testTargetSize_square() {
        val (w, h) = PhotoCompressor.targetSize(3000, 3000, 1600)
        assertEquals(1600, w)
        assertEquals(1600, h)
    }

    @Test
    fun testTargetSize_customMax() {
        val (w, h) = PhotoCompressor.targetSize(800, 400, 400)
        assertEquals(400, w)
        assertEquals(200, h)
    }
}
