package com.upright.domain

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Pure Kotlin gravity vector representation in m/s^2 along device axes.
 */
data class GravityVector(
    val gx: Float,
    val gy: Float,
    val gz: Float
)

/**
 * Pure Kotlin sensor orientation and pitch math helpers.
 */
object SensorMath {

    const val STANDARD_GRAVITY: Float = 9.80665f
    private const val RAD_TO_DEG: Double = 180.0 / PI

    /**
     * Computes phone pitch angle in degrees relative to the horizontal plane:
     * theta = atan2(gy, sqrt(gx^2 + gz^2)) * 180 / pi.
     *
     * Upright vertical portrait ~= +90 deg; flat face-up ~= 0 deg.
     */
    fun calculatePitchDegrees(gravity: GravityVector): Float {
        val horizontalMagnitude = sqrt(
            (gravity.gx * gravity.gx + gravity.gz * gravity.gz).toDouble()
        )
        val radians = atan2(gravity.gy.toDouble(), horizontalMagnitude)
        return (radians * RAD_TO_DEG).toFloat()
    }

    /**
     * Converts an Android rotation vector (qx, qy, qz, optional qw) into an implied
     * device-frame gravity vector in m/s^2 by projecting world +Z (0, 0, 1) into device axes.
     */
    fun gravityFromRotationVector(
        x: Float,
        y: Float,
        z: Float,
        w: Float? = null
    ): GravityVector {
        val rawW = w ?: sqrt(max(0f, 1f - (x * x + y * y + z * z)))
        val norm = sqrt(x * x + y * y + z * z + rawW * rawW)
        if (norm <= 1e-6f) {
            return GravityVector(0f, 0f, STANDARD_GRAVITY)
        }

        val qx = x / norm
        val qy = y / norm
        val qz = z / norm
        val qw = rawW / norm

        val r20 = 2f * (qx * qz - qy * qw)
        val r21 = 2f * (qy * qz + qx * qw)
        val r22 = 1f - 2f * (qx * qx + qy * qy)

        return GravityVector(
            gx = r20 * STANDARD_GRAVITY,
            gy = r21 * STANDARD_GRAVITY,
            gz = r22 * STANDARD_GRAVITY
        )
    }

    /**
     * Convenience helper that extracts pitch angle in degrees directly from a rotation vector.
     */
    fun calculatePitchFromRotationVector(
        x: Float,
        y: Float,
        z: Float,
        w: Float? = null
    ): Float = calculatePitchDegrees(gravityFromRotationVector(x, y, z, w))
}
