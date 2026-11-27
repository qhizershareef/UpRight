package com.upright.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextFilterTest {

    private val filter = ContextFilter()

    @Test
    fun `landscape flag excludes sample as LANDSCAPE`() {
        val sample = ContextSample(
            gravity = GravityVector(gx = 0f, gy = 6.9f, gz = 6.9f),
            pitchDegrees = 45f,
            isLandscape = true
        )

        val result = filter.evaluate(sample)
        assertEquals(ContextEvaluation.Ignored(IgnoreReason.LANDSCAPE), result)
    }

    @Test
    fun `sideways gravity excludes sample as LANDSCAPE`() {
        val sample = ContextSample(
            gravity = GravityVector(gx = 9.2f, gy = 1.5f, gz = 3.0f),
            pitchDegrees = 9f,
            isLandscape = false
        )

        val result = filter.evaluate(sample)
        assertEquals(ContextEvaluation.Ignored(IgnoreReason.LANDSCAPE), result)
    }

    @Test
    fun `side-lying roll over 55 degrees with portrait lock is excluded as SIDE_LYING`() {
        val sample = ContextSample(
            gravity = GravityVector(gx = 8.4f, gy = 3.7f, gz = 3.2f),
            pitchDegrees = 23f,
            isLandscape = false
        )

        val result = filter.evaluate(sample)
        assertEquals(ContextEvaluation.Ignored(IgnoreReason.SIDE_LYING), result)
    }

    @Test
    fun `upside down or pocket gravity is excluded as INVERTED_OR_POCKET`() {
        val sample = ContextSample(
            gravity = GravityVector(gx = 0f, gy = -6.5f, gz = 7.3f),
            pitchDegrees = -41f,
            isLandscape = false
        )

        val result = filter.evaluate(sample)
        assertEquals(ContextEvaluation.Ignored(IgnoreReason.INVERTED_OR_POCKET), result)
    }

    @Test
    fun `flat on table with near zero movement excludes sample as FLAT_ON_TABLE`() {
        val sample = ContextSample(
            gravity = GravityVector(gx = 0.02f, gy = 0.1f, gz = 9.8f),
            pitchDegrees = 0.6f,
            isLandscape = false,
            movementDelta = 0.02f
        )

        val result = filter.evaluate(sample)
        assertEquals(ContextEvaluation.Ignored(IgnoreReason.FLAT_ON_TABLE), result)
    }

    @Test
    fun `sustained motionless tilt under 5 degrees for 3 samples is excluded as FLAT_ON_TABLE`() {
        val sample = ContextSample(
            gravity = GravityVector(gx = 0f, gy = 0.6f, gz = 9.8f),
            pitchDegrees = 3.5f,
            isLandscape = false,
            movementDelta = 0.01f,
            stationaryStreak = 3
        )

        val result = filter.evaluate(sample)
        assertEquals(ContextEvaluation.Ignored(IgnoreReason.FLAT_ON_TABLE), result)
    }

    @Test
    fun `flat pitch with active movement is not ignored as flat on table`() {
        val sample = ContextSample(
            gravity = GravityVector(gx = 0f, gy = 0.3f, gz = 9.8f),
            pitchDegrees = 1.8f,
            isLandscape = false,
            movementDelta = 0.8f
        )

        val result = filter.evaluate(sample)
        assertTrue(result is ContextEvaluation.Active)
    }

    @Test
    fun `two degree downward hand-held tilt is active rather than flat on table`() {
        val sample = ContextSample(
            gravity = GravityVector(gx = 0f, gy = 0.34f, gz = 9.8f),
            pitchDegrees = 2.0f,
            isLandscape = false,
            movementDelta = 0.03f,
            stationaryStreak = 1
        )

        val result = filter.evaluate(sample)
        assertTrue(result is ContextEvaluation.Active)
    }

    @Test
    fun `overhead or lying flat with gz below minus 5 is excluded`() {
        val sample = ContextSample(
            gravity = GravityVector(gx = 0f, gy = 3.0f, gz = -6.5f),
            pitchDegrees = 25f,
            isLandscape = false
        )

        val result = filter.evaluate(sample)
        assertEquals(ContextEvaluation.Ignored(IgnoreReason.OVERHEAD_OR_LYING_DOWN), result)
    }

    @Test
    fun `gz just above minus 5 is not excluded as overhead`() {
        val sample = ContextSample(
            gravity = GravityVector(gx = 0f, gy = 8.5f, gz = -4.9f),
            pitchDegrees = 60f,
            isLandscape = false
        )

        val result = filter.evaluate(sample)
        assertTrue(result is ContextEvaluation.Active)
    }

    @Test
    fun `normal portrait reading returns Active`() {
        val sample = ContextSample(
            gravity = GravityVector(gx = 0.2f, gy = 5.0f, gz = 8.4f),
            pitchDegrees = 30.7f,
            isLandscape = false,
            movementDelta = 0.4f
        )

        val result = filter.evaluate(sample)
        assertEquals(ContextEvaluation.Active, result)
    }
}
