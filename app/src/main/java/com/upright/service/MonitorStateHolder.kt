package com.upright.service

import com.upright.domain.EvaluatorState
import com.upright.domain.IgnoreReason
import com.upright.domain.MobilityEvaluation
import com.upright.domain.SampleClassification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Snapshot of live posture and mobility monitoring state shared between [PostureMonitorService] and the UI.
 */
data class MonitorSnapshot(
    val isServiceRunning: Boolean = false,
    val evaluatorState: EvaluatorState = EvaluatorState.IDLE_PAUSED,
    val isAutoPaused: Boolean = false,
    val manualPauseUntilMillis: Long? = null,
    val cooldownUntilMillis: Long? = null,
    val latestPitchDegrees: Float? = null,
    val latestClassification: SampleClassification? = null,
    val latestIgnoreReason: IgnoreReason? = null,
    val sensorSource: SensorSource? = null,
    val concerningCount: Int = 0,
    val concerningThreshold: Int = 20,
    val windowCapacity: Int = 30,
    val currentActiveSessionMinutes: Int = 0,
    val sedentaryElapsedSeconds: Int = 0,
    val sedentaryElapsedMinutes: Int = 0,
    val sedentaryLimitMinutes: Int = 60,
    val isWalkBreakActive: Boolean = false,
    val walkBreakRemainingSeconds: Int = 0,
    val walkBreakStepsWalked: Int = 0,
    val walkBreakStepGoal: Int = 120,
    val lastUpdatedMillis: Long? = null
)

/**
 * Process-wide in-memory state holder for live service telemetry.
 */
object MonitorStateHolder {
    private val _state = MutableStateFlow(MonitorSnapshot())
    val state: StateFlow<MonitorSnapshot> = _state.asStateFlow()

    fun setServiceRunning(running: Boolean) {
        _state.update { current ->
            if (running) {
                current.copy(isServiceRunning = true)
            } else {
                current.copy(
                    isServiceRunning = false,
                    evaluatorState = EvaluatorState.IDLE_PAUSED,
                    isAutoPaused = false,
                    manualPauseUntilMillis = null,
                    cooldownUntilMillis = null,
                    concerningCount = 0,
                    currentActiveSessionMinutes = 0,
                    sedentaryElapsedSeconds = 0,
                    sedentaryElapsedMinutes = 0,
                    isWalkBreakActive = false,
                    walkBreakRemainingSeconds = 0,
                    walkBreakStepsWalked = 0
                )
            }
        }
    }

    fun updateSample(
        sample: SensorSample,
        evaluatorState: EvaluatorState,
        classification: SampleClassification,
        ignoreReason: IgnoreReason?,
        concerningCount: Int,
        concerningThreshold: Int,
        windowCapacity: Int,
        cooldownUntilMillis: Long?,
        currentActiveSessionMinutes: Int,
        mobility: MobilityEvaluation,
        timestampMillis: Long
    ) {
        _state.update { current ->
            current.copy(
                evaluatorState = evaluatorState,
                isAutoPaused = false,
                cooldownUntilMillis = cooldownUntilMillis,
                latestPitchDegrees = sample.pitchDegrees,
                latestClassification = classification,
                latestIgnoreReason = ignoreReason,
                sensorSource = sample.source,
                concerningCount = concerningCount,
                concerningThreshold = concerningThreshold,
                windowCapacity = windowCapacity,
                currentActiveSessionMinutes = currentActiveSessionMinutes,
                sedentaryElapsedSeconds = mobility.sedentaryElapsedSeconds,
                sedentaryElapsedMinutes = mobility.sedentaryElapsedMinutes,
                sedentaryLimitMinutes = mobility.sedentaryLimitMinutes,
                isWalkBreakActive = mobility.isWalkBreakActive,
                walkBreakRemainingSeconds = mobility.walkBreakRemainingSeconds,
                walkBreakStepsWalked = mobility.walkBreakStepsWalked,
                walkBreakStepGoal = mobility.walkBreakStepGoal,
                lastUpdatedMillis = timestampMillis
            )
        }
    }

    fun updateMobilityOnly(mobility: MobilityEvaluation) {
        _state.update {
            it.copy(
                sedentaryElapsedSeconds = mobility.sedentaryElapsedSeconds,
                sedentaryElapsedMinutes = mobility.sedentaryElapsedMinutes,
                sedentaryLimitMinutes = mobility.sedentaryLimitMinutes,
                isWalkBreakActive = mobility.isWalkBreakActive,
                walkBreakRemainingSeconds = mobility.walkBreakRemainingSeconds,
                walkBreakStepsWalked = mobility.walkBreakStepsWalked,
                walkBreakStepGoal = mobility.walkBreakStepGoal
            )
        }
    }

    fun updateStateOnly(
        evaluatorState: EvaluatorState,
        isAutoPaused: Boolean = false,
        manualPauseUntilMillis: Long? = null,
        cooldownUntilMillis: Long? = null
    ) {
        _state.update {
            it.copy(
                evaluatorState = evaluatorState,
                isAutoPaused = isAutoPaused,
                manualPauseUntilMillis = manualPauseUntilMillis,
                cooldownUntilMillis = cooldownUntilMillis
            )
        }
    }

    fun resetForTest() {
        _state.value = MonitorSnapshot()
    }
}
