package com.torn.efficient.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class DetentionTest {

    @Test
    fun `classifies hospital`() {
        assertEquals(DetentionKind.HOSPITAL, Detention.classify("Hospitalized by Bob"))
        assertEquals(DetentionKind.HOSPITAL, Detention.classify("In the hospital"))
        assertEquals(DetentionKind.HOSPITAL, Detention.classify("HOSPITALIZED"))
    }

    @Test
    fun `classifies jail`() {
        assertEquals(DetentionKind.JAIL, Detention.classify("Jailed by the police"))
        assertEquals(DetentionKind.JAIL, Detention.classify("Busted"))
        assertEquals(DetentionKind.JAIL, Detention.classify("jailed"))
    }

    @Test
    fun `classifies none`() {
        assertEquals(DetentionKind.NONE, Detention.classify("OK"))
        assertEquals(DetentionKind.NONE, Detention.classify("Working at the bank"))
        assertEquals(DetentionKind.NONE, Detention.classify(null))
        assertEquals(DetentionKind.NONE, Detention.classify(""))
    }
}