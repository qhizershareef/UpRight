package com.upright.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.upright.domain.GravityVector
import com.upright.domain.SensorMath
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

enum class SensorSource {
    ROTATION_VECTOR,
    GRAVITY
}

data class SensorSample(
    val gravity: GravityVector,
    val pitchDegrees: Float,
    val isLandscape: Boolean,
    val source: SensorSource,
    val stepCount: Float? = null,
    val ambientLux: Float? = null
)

interface PostureSensorSampler {
    suspend fun sample(includeAmbientLight: Boolean = false): SensorSample?
    suspend fun sampleStepCount(): Float? = null
    suspend fun sampleAmbientLux(): Float? = null
}

/**
 * One-shot [SensorManager] wrapper. Registers a sensor listener for a single reading,
 * immediately unregisters on completion, cancellation, or timeout (default 2 seconds).
 */
class AndroidSensorSampler(
    private val context: Context,
    private val timeoutMillis: Long = 2_000L
) : PostureSensorSampler {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    override suspend fun sample(includeAmbientLight: Boolean): SensorSample? {
        val manager = sensorManager ?: return null
        val rotationSensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val gravitySensor = manager.getDefaultSensor(Sensor.TYPE_GRAVITY)

        val (sensor, source) = when {
            rotationSensor != null -> rotationSensor to SensorSource.ROTATION_VECTOR
            gravitySensor != null -> gravitySensor to SensorSource.GRAVITY
            else -> return null
        }

        val orientationSample = withTimeoutOrNull(timeoutMillis) {
            captureSingleOrientationReading(manager, sensor, source)
        } ?: return null

        val steps = sampleStepCount()
        val lux = if (includeAmbientLight) sampleAmbientLux() else null
        return orientationSample.copy(stepCount = steps, ambientLux = lux)
    }

    override suspend fun sampleStepCount(): Float? {
        val manager = sensorManager ?: return null
        if (!hasActivityRecognitionPermission()) return null
        val stepSensor = manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return null
        return withTimeoutOrNull(450L) {
            captureSingleScalarSensorValue(manager, stepSensor)
        }
    }

    override suspend fun sampleAmbientLux(): Float? {
        val manager = sensorManager ?: return null
        val lightSensor = manager.getDefaultSensor(Sensor.TYPE_LIGHT) ?: return null
        return withTimeoutOrNull(350L) {
            captureSingleScalarSensorValue(manager, lightSensor)
        }
    }

    private fun hasActivityRecognitionPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private suspend fun captureSingleOrientationReading(
        manager: SensorManager,
        sensor: Sensor,
        source: SensorSource
    ): SensorSample? = suspendCancellableCoroutine { continuation ->
        var completed = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (completed) return
                completed = true
                manager.unregisterListener(this)

                val gravity = when (source) {
                    SensorSource.ROTATION_VECTOR -> {
                        val w = if (event.values.size >= 4) event.values[3] else null
                        SensorMath.gravityFromRotationVector(
                            x = event.values[0],
                            y = event.values[1],
                            z = event.values[2],
                            w = w
                        )
                    }

                    SensorSource.GRAVITY -> GravityVector(
                        gx = event.values[0],
                        gy = event.values[1],
                        gz = event.values[2]
                    )
                }

                val pitch = SensorMath.calculatePitchDegrees(gravity)
                val isLandscape =
                    context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

                if (continuation.isActive) {
                    continuation.resume(
                        SensorSample(
                            gravity = gravity,
                            pitchDegrees = pitch,
                            isLandscape = isLandscape,
                            source = source
                        )
                    )
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        continuation.invokeOnCancellation {
            completed = true
            manager.unregisterListener(listener)
        }

        val registered = manager.registerListener(
            listener,
            sensor,
            SensorManager.SENSOR_DELAY_NORMAL
        )

        if (!registered) {
            completed = true
            manager.unregisterListener(listener)
            if (continuation.isActive) {
                continuation.resume(null)
            }
        }
    }

    private suspend fun captureSingleScalarSensorValue(
        manager: SensorManager,
        sensor: Sensor
    ): Float? = suspendCancellableCoroutine { continuation ->
        var completed = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (completed) return
                completed = true
                manager.unregisterListener(this)
                if (continuation.isActive) {
                    continuation.resume(event.values.firstOrNull())
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        continuation.invokeOnCancellation {
            completed = true
            manager.unregisterListener(listener)
        }

        val registered = manager.registerListener(
            listener,
            sensor,
            SensorManager.SENSOR_DELAY_NORMAL
        )

        if (!registered) {
            completed = true
            manager.unregisterListener(listener)
            if (continuation.isActive) {
                continuation.resume(null)
            }
        }
    }
}
