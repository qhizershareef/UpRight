package com.upright.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Reason why a sensor sample is excluded from posture evaluation.
 */
enum class IgnoreReason {
    LANDSCAPE,
    FLAT_ON_TABLE,
    OVERHEAD_OR_LYING_DOWN,
    SIDE_LYING,
    INVERTED_OR_POCKET
}

/**
 * Thresholds governing context-aware sample exclusions.
 */
data class ContextFilterConfig(
    val overheadGzThreshold: Float = -5.0f,
    val flatImmediatePitchToleranceDegrees: Float = 1.5f,
    val flatImmediateMaxMovementDelta: Float = 0.04f,
    val flatSustainedPitchToleranceDegrees: Float = 5.0f,
    val flatSustainedMaxMovementDelta: Float = 0.03f,
    val flatSustainedMinStreak: Int = 3,
    val landscapeGxThreshold: Float = 7.5f,
    val landscapeGyMaxThreshold: Float = 3.5f,
    val sideLyingRollThresholdDegrees: Float = 55.0f,
    val invertedGyThreshold: Float = -2.0f
)

/**
 * Inputs evaluated by [ContextFilter] for a single sensor reading.
 */
data class ContextSample(
    val gravity: GravityVector,
    val pitchDegrees: Float,
    val isLandscape: Boolean = false,
    val movementDelta: Float? = null,
    val stationaryStreak: Int = 0
)

/**
 * Result of context filtering for a sample.
 */
sealed interface ContextEvaluation {
    data object Active : ContextEvaluation
    data class Ignored(val reason: IgnoreReason) : ContextEvaluation
}

/**
 * Pure Kotlin context filter that excludes landscape viewing, flat-on-table resting,
 * overhead / lying-flat usage, side-lying roll, inverted/pocket holds, and sharp
 * transient handling to prevent false-positive posture alerts.
 */
class ContextFilter(
    private val config: ContextFilterConfig = ContextFilterConfig()
) {

    fun evaluate(sample: ContextSample): ContextEvaluation {
        if (sample.gravity.gz < config.overheadGzThreshold) {
            return ContextEvaluation.Ignored(IgnoreReason.OVERHEAD_OR_LYING_DOWN)
        }

        if (sample.gravity.gy < config.invertedGyThreshold) {
            return ContextEvaluation.Ignored(IgnoreReason.INVERTED_OR_POCKET)
        }

        val isGravityLandscape =
            abs(sample.gravity.gx) > config.landscapeGxThreshold &&
                abs(sample.gravity.gy) < config.landscapeGyMaxThreshold

        if (sample.isLandscape || isGravityLandscape) {
            return ContextEvaluation.Ignored(IgnoreReason.LANDSCAPE)
        }

        val rollDegrees = calculateRollDegrees(sample.gravity)
        if (abs(rollDegrees) > config.sideLyingRollThresholdDegrees) {
            return ContextEvaluation.Ignored(IgnoreReason.SIDE_LYING)
        }

        val isStrictlyFlat =
            abs(sample.pitchDegrees) <= config.flatImmediatePitchToleranceDegrees &&
                sample.gravity.gz > 0f &&
                sample.movementDelta != null &&
                sample.movementDelta <= config.flatImmediateMaxMovementDelta

        val isSustainedFlatResting =
            abs(sample.pitchDegrees) <= config.flatSustainedPitchToleranceDegrees &&
                sample.gravity.gz > 0f &&
                sample.movementDelta != null &&
                sample.movementDelta <= config.flatSustainedMaxMovementDelta &&
                sample.stationaryStreak >= config.flatSustainedMinStreak

        if (isStrictlyFlat || isSustainedFlatResting) {
            return ContextEvaluation.Ignored(IgnoreReason.FLAT_ON_TABLE)
        }

        return ContextEvaluation.Active
    }

    companion object {
        private const val RAD_TO_DEG = 180.0 / PI

        /**
         * Computes sideways roll magnitude in degrees (0 = upright portrait, 90 = sideways).
         */
        fun calculateRollDegrees(gravity: GravityVector): Float {
            val denom = sqrt((gravity.gy * gravity.gy + gravity.gz * gravity.gz).toDouble())
            return (atan2(gravity.gx.toDouble(), denom) * RAD_TO_DEG).toFloat()
        }

        /**
         * Computes Euclidean delta (m/s^2) between consecutive gravity vectors.
         */
        fun computeMovementDelta(previous: GravityVector, current: GravityVector): Float {
            val dx = current.gx - previous.gx
            val dy = current.gy - previous.gy
            val dz = current.gz - previous.gz
            return sqrt(dx * dx + dy * dy + dz * dz)
        }
    }
}
