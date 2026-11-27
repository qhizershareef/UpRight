package com.upright.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ErgonomicInsightsTest {

    @Test
    fun `upright phone pitch maps to low cervical strain`() {
        val estimate = ErgonomicInsights.estimateFromPhonePitch(75f)
        assertEquals(0, estimate.estimatedFlexionDegrees)
        assertEquals(11, estimate.approximateLoadLbs)
    }

    @Test
    fun `downward phone tilt maps to higher cervical load`() {
        val mild = ErgonomicInsights.estimateFromPhonePitch(45f)
        val steep = ErgonomicInsights.estimateFromPhonePitch(15f)
        assertTrue(steep.approximateLoadLbs > mild.approximateLoadLbs)
        assertEquals(60, steep.estimatedFlexionDegrees)
        assertEquals(60, steep.approximateLoadLbs)
    }
}
