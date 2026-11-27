package com.upright.ui.calibration

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.upright.data.preferences.UserPreferencesRepository
import com.upright.domain.DefaultDispatcherProvider
import com.upright.domain.DispatcherProvider
import com.upright.domain.ErgonomicInsights
import com.upright.service.PostureSensorSampler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CalibrationUiState(
    val livePitchDegrees: Float? = null,
    val savedThresholdDegrees: Float = 40.0f,
    val savedConfirmationMessage: String? = null,
    val estimatedNeckLoadLbs: Int? = null,
    val estimatedNeckFlexionDegrees: Int? = null,
    val isCameraHelperEnabled: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val detectedHeadPitchDegrees: Float? = null
)

private data class LocalCalibrationState(
    val livePitchDegrees: Float? = null,
    val confirmationMessage: String? = null,
    val isCameraHelperEnabled: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val detectedHeadPitchDegrees: Float? = null
)

class CalibrationViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val dispatchers: DispatcherProvider = DefaultDispatcherProvider()
) : ViewModel() {

    private val localState = MutableStateFlow(LocalCalibrationState())
    private var samplingJob: Job? = null

    val uiState: StateFlow<CalibrationUiState> = combine(
        preferencesRepository.preferencesFlow,
        localState
    ) { prefs, local ->
        val estimate = local.livePitchDegrees?.let { ErgonomicInsights.estimateFromPhonePitch(it) }
        CalibrationUiState(
            livePitchDegrees = local.livePitchDegrees,
            savedThresholdDegrees = prefs.neutralPitchThreshold,
            savedConfirmationMessage = local.confirmationMessage,
            estimatedNeckLoadLbs = estimate?.approximateLoadLbs,
            estimatedNeckFlexionDegrees = estimate?.estimatedFlexionDegrees,
            isCameraHelperEnabled = local.isCameraHelperEnabled,
            hasCameraPermission = local.hasCameraPermission,
            detectedHeadPitchDegrees = local.detectedHeadPitchDegrees
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CalibrationUiState()
    )

    fun updateCameraPermission(granted: Boolean) {
        localState.update { it.copy(hasCameraPermission = granted) }
    }

    fun setCameraHelperEnabled(enabled: Boolean) {
        localState.update {
            it.copy(
                isCameraHelperEnabled = enabled,
                detectedHeadPitchDegrees = if (enabled) it.detectedHeadPitchDegrees else null
            )
        }
    }

    fun updateDetectedHeadPitch(headPitchDegrees: Float?) {
        localState.update { it.copy(detectedHeadPitchDegrees = headPitchDegrees) }
    }

    fun startSampling(sampler: PostureSensorSampler, intervalMillis: Long = 350L) {
        if (samplingJob?.isActive == true) return
        samplingJob = viewModelScope.launch(dispatchers.default) {
            while (true) {
                val sample = sampler.sample()
                if (sample != null) {
                    localState.update { it.copy(livePitchDegrees = sample.pitchDegrees) }
                }
                delay(intervalMillis)
            }
        }
    }

    fun stopSampling() {
        samplingJob?.cancel()
        samplingJob = null
        localState.update {
            it.copy(
                isCameraHelperEnabled = false,
                detectedHeadPitchDegrees = null
            )
        }
    }

    fun captureCurrentAsNeutral() {
        val current = localState.value.livePitchDegrees ?: return
        val clamped = current.coerceIn(15f, 75f)
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setNeutralPitchThreshold(clamped)
            localState.update {
                it.copy(confirmationMessage = "Saved neutral threshold: ${clamped.toInt()}°")
            }
        }
    }

    fun resetToDefault() {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setNeutralPitchThreshold(40.0f)
            localState.update {
                it.copy(confirmationMessage = "Reset neutral threshold to default 40°")
            }
        }
    }

    override fun onCleared() {
        stopSampling()
        super.onCleared()
    }

    class Factory(
        private val preferencesRepository: UserPreferencesRepository,
        private val dispatchers: DispatcherProvider
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CalibrationViewModel(preferencesRepository, dispatchers) as T
        }
    }
}
