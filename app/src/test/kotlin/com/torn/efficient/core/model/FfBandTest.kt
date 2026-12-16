package com.torn.efficient.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The FairFight badge bands (ADR-009): blue = easy target, red = think twice. */
class FfBandTest {

    @Test
    fun `unknown ratio has no band`() {
        assertNull(fairFightBand(null))
    }

    @Test
    fun `below 1_5 is low`() {
        assertEquals(FfBand.LOW, fairFightBand(0.5))
        assertEquals(FfBand.LOW, fairFightBand(1.49))
    }

    @Test
    fun `1_5 up to 3 is fair`() {
        assertEquals(FfBand.FAIR, fairFightBand(1.5))
        assertEquals(FfBand.FAIR, fairFightBand(2.67))
        assertEquals(FfBand.FAIR, fairFightBand(2.99))
    }

    @Test
    fun `3 up to 4 is moderate`() {
        assertEquals(FfBand.MODERATE, fairFightBand(3.0))
        assertEquals(FfBand.MODERATE, fairFightBand(3.5))
        assertEquals(FfBand.MODERATE, fairFightBand(3.99))
    }

    @Test
    fun `4 up to and including 5 is high`() {
        assertEquals(FfBand.HIGH, fairFightBand(4.0))
        assertEquals(FfBand.HIGH, fairFightBand(4.5))
        assertEquals(FfBand.HIGH, fairFightBand(5.0))
    }

    @Test
    fun `above 5 is extreme`() {
        assertEquals(FfBand.EXTREME, fairFightBand(5.01))
        assertEquals(FfBand.EXTREME, fairFightBand(12.0))
    }
}
