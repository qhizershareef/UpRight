package com.upright.domain

import kotlin.math.roundToInt

/**
 * Pure Kotlin ergonomic estimate relating phone pitch angle to approximate cervical load,
 * informed by Hansraj (2014) neck flexion reference points. Intended strictly for habit
 * awareness and never as a medical diagnostic.
 */
object ErgonomicInsights {

    data class NeckLoadEstimate(
        val estimatedFlexionDegrees: Int,
        val approximateLoadLbs: Int,
        val guidanceLabel: String
    )

    /**
     * Approximates neck flexion from upright phone pitch (90 deg phone -> ~0 deg flexion,
     * 30 deg phone -> ~45 deg flexion, <15 deg phone -> ~60 deg flexion) and interpolates
     * Hansraj reference loads: 0->11 lbs, 15->27 lbs, 30->40 lbs, 45->49 lbs, 60->60 lbs.
     */
    fun estimateFromPhonePitch(phonePitchDegrees: Float): NeckLoadEstimate {
        val clampedPitch = phonePitchDegrees.coerceIn(0f, 90f)
        val flexion = ((75f - clampedPitch).coerceIn(0f, 60f)).roundToInt()
        val loadLbs = when {
            flexion <= 15 -> lerp(11f, 27f, flexion / 15f)
            flexion <= 30 -> lerp(27f, 40f, (flexion - 15f) / 15f)
            flexion <= 45 -> lerp(40f, 49f, (flexion - 30f) / 15f)
            else -> lerp(49f, 60f, (flexion - 45f) / 15f)
        }.roundToInt()

        val label = when {
            flexion <= 15 -> "Low strain (near neutral)"
            flexion <= 30 -> "Moderate forward tilt"
            flexion <= 45 -> "Elevated neck load"
            else -> "Heavy downward strain"
        }

        return NeckLoadEstimate(
            estimatedFlexionDegrees = flexion,
            approximateLoadLbs = loadLbs,
            guidanceLabel = label
        )
    }

    private fun lerp(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction.coerceIn(0f, 1f)
}
