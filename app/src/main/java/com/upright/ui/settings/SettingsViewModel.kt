package com.upright.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.upright.data.preferences.NudgeDeliveryMode
import com.upright.data.preferences.UserPreferences
import com.upright.data.preferences.UserPreferencesRepository
import com.upright.domain.DefaultDispatcherProvider
import com.upright.domain.DispatcherProvider
import com.upright.domain.StrictnessLevel
import com.upright.ui.theme.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferencesRepository: UserPreferencesRepository,
    private val dispatchers: DispatcherProvider = DefaultDispatcherProvider()
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UserPreferences()
        )

    fun updateStrictnessLevel(level: StrictnessLevel) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.applyStrictnessLevel(level)
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun updateNeutralThreshold(degrees: Float) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setNeutralPitchThreshold(degrees)
        }
    }

    fun updateSamplingInterval(seconds: Int) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setSamplingIntervalSeconds(seconds)
        }
    }

    fun updateNudgeTriggerSeconds(seconds: Int) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setNudgeTriggerSeconds(seconds)
        }
    }

    fun updateAlertRatio(ratio: Float) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setAlertRatioThreshold(ratio)
        }
    }

    fun updateCooldownMinutes(minutes: Int) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setCooldownMinutes(minutes)
        }
    }

    fun updateWalkingRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setWalkingRemindersEnabled(enabled)
        }
    }

    fun updateSedentaryLimitMinutes(minutes: Int) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setSedentaryLimitMinutes(minutes)
        }
    }

    fun updateWalkBreakMinutes(minutes: Int) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setWalkBreakMinutes(minutes)
        }
    }

    fun updateEnforceWalkLockOverlay(enforce: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setEnforceWalkLockOverlay(enforce)
        }
    }

    fun updateWalkDismissHoldSeconds(seconds: Int) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setWalkDismissHoldSeconds(seconds)
        }
    }

    fun updateEyeStrainRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setEyeStrainRemindersEnabled(enabled)
        }
    }

    fun updateLowLightAlertEnabled(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setLowLightAlertEnabled(enabled)
        }
    }

    fun updatePauseDuringCalls(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setPauseDuringCalls(enabled)
        }
    }

    fun updateRespectAndroidDnd(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setRespectAndroidDnd(enabled)
        }
    }

    fun updateWorkDaysSchedule(enabled: Boolean, startMinute: Int, endMinute: Int) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setWorkDaysSchedule(enabled, startMinute, endMinute)
        }
    }

    fun updateHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setHapticsEnabled(enabled)
        }
    }

    fun updateNudgeDeliveryMode(mode: NudgeDeliveryMode) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setNudgeDeliveryMode(mode)
        }
    }

    fun updateAutoPauseSchedule(startMinute: Int?, endMinute: Int?) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setAutoPauseSchedule(startMinute, endMinute)
        }
    }

    fun resetDetectionDefaults() {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.resetDetectionDefaults(preferences.value.strictnessLevel)
        }
    }

    fun reopenOnboarding() {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository.setOnboardingCompleted(false)
        }
    }

    class Factory(
        private val preferencesRepository: UserPreferencesRepository,
        private val dispatchers: DispatcherProvider
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(preferencesRepository, dispatchers) as T
        }
    }
}
