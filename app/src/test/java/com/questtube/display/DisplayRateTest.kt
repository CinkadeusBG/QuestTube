package com.questtube.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayRateTest {
    @Test fun commonFrameRates() {
        assertEquals(72f, DisplayRate.forFrameRate(24f))
        assertEquals(72f, DisplayRate.forFrameRate(23.976f))
        assertEquals(100f, DisplayRate.forFrameRate(25f))
        assertEquals(90f, DisplayRate.forFrameRate(30f))
        assertEquals(90f, DisplayRate.forFrameRate(29.97f))
        assertEquals(96f, DisplayRate.forFrameRate(48f))
        assertEquals(100f, DisplayRate.forFrameRate(50f))
        assertEquals(120f, DisplayRate.forFrameRate(60f))
        assertEquals(120f, DisplayRate.forFrameRate(59.94f))
    }

    @Test fun fallbacksStayOnAdvertisedRates() {
        assertNull(DisplayRate.fallbackFor(25f))
        assertNull(DisplayRate.fallbackFor(50f))
        assertNull(DisplayRate.fallbackFor(48f))
        assertEquals(72f, DisplayRate.fallbackFor(24f))
        assertEquals(120f, DisplayRate.fallbackFor(60f))
    }

    @Test fun unknownOrOddRatesHaveNoMatch() {
        assertNull(DisplayRate.forFrameRate(null))
        assertNull(DisplayRate.forFrameRate(-1f))
        assertNull(DisplayRate.forFrameRate(144f))
        assertNull(DisplayRate.forFrameRate(15.5f))
    }
}
