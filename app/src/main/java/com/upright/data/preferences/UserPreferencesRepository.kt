package com.upright.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.upright.domain.MobilityConfig
import com.upright.domain.PostureConfig
import com.upright.domain.StrictnessLevel
import com.upright.domain.StrictnessProfiles
import com.upright.domain.WellnessConfig
import com.upright.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "upright_preferences"
)

enum class NudgeDeliveryMode(val label: String, val description: String) {
    AUTO_OVERLAY(
        label = "Floating Pill",
        description = "Toast pill when permitted, notification fallback otherwise"
    ),
    NOTIFICATION_ONLY(
        label = "Notification Only",
        description = "Always deliver a quiet status-bar notification"
    ),
    OVERLAY_AND_NOTIFICATION(
        label = "Pill + Notification",
        description = "Show the floating pill and log a visible notification"
    )
}

data class UserPreferences(
    val isMonitoringEnabled: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val strictnessLevel: StrictnessLevel = StrictnessLevel.MEDIUM,
    val neutralPitchThreshold: Float = 40.0f,
    val samplingIntervalSeconds: Int = 10,
    val nudgeTriggerSeconds: Int = 120,
    val alertRatioThreshold: Float = 0.65f,
    val cooldownMinutes: Int = 5,
    val walkingRemindersEnabled: Boolean = true,
    val sedentaryLimitMinutes: Int = 60,
    val walkBreakMinutes: Int = 2,
    val walkBreakStepGoal: Int = 120,
    val enforceWalkLockOverlay: Boolean = true,
    val walkDismissHoldSeconds: Int = 5,
    val eyeStrainRemindersEnabled: Boolean = true,
    val lowLightAlertEnabled: Boolean = true,
    val pauseDuringCalls: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val nudgeDeliveryMode: NudgeDeliveryMode = NudgeDeliveryMode.AUTO_OVERLAY,
    val autoPauseStartMinute: Int? = null,
    val autoPauseEndMinute: Int? = null,
    val dismissedSuggestionMinute: Int? = null
) {
    fun toPostureConfig(): PostureConfig = PostureConfig(
        neutralPitchThresholdDegrees = neutralPitchThreshold,
        samplingIntervalSeconds = samplingIntervalSeconds,
        nudgeTriggerSeconds = nudgeTriggerSeconds,
        alertRatioThreshold = alertRatioThreshold,
        cooldownMinutes = cooldownMinutes
    )

    fun toMobilityConfig(): MobilityConfig {
        val strictnessDefaults = StrictnessProfiles.presetFor(strictnessLevel)
        return MobilityConfig(
            enabled = walkingRemindersEnabled,
            strictnessLevel = strictnessLevel,
            sedentaryLimitMinutes = sedentaryLimitMinutes,
            walkBreakMinutes = walkBreakMinutes,
            walkBreakStepGoal = walkBreakStepGoal,
            enforceLockOverlay = enforceWalkLockOverlay,
            allowSnoozeOnBreak = strictnessDefaults.allowSnoozeOnBreak,
            dismissHoldSeconds = walkDismissHoldSeconds
        )
    }

    fun toWellnessConfig(): WellnessConfig = WellnessConfig(
        eyeStrainEnabled = eyeStrainRemindersEnabled,
        lowLightGuardEnabled = lowLightAlertEnabled
    )
}

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.applicationContext.userPreferencesDataStore)

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        val rawMode = prefs[Keys.NUDGE_DELIVERY_MODE]
        val deliveryMode = NudgeDeliveryMode.entries.firstOrNull { it.name == rawMode }
            ?: NudgeDeliveryMode.AUTO_OVERLAY

        val rawStrictness = prefs[Keys.STRICTNESS_LEVEL]
        val strictness = StrictnessLevel.entries.firstOrNull { it.name == rawStrictness }
            ?: StrictnessLevel.MEDIUM
        val defaults = StrictnessProfiles.presetFor(strictness)

        val rawTheme = prefs[Keys.THEME_MODE]
        val themeMode = ThemeMode.entries.firstOrNull { it.name == rawTheme }
            ?: ThemeMode.SYSTEM

        UserPreferences(
            isMonitoringEnabled = prefs[Keys.IS_MONITORING_ENABLED] ?: false,
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            themeMode = themeMode,
            strictnessLevel = strictness,
            neutralPitchThreshold = (prefs[Keys.NEUTRAL_PITCH_THRESHOLD] ?: defaults.neutralPitchDegrees)
                .coerceIn(15f, 75f),
            samplingIntervalSeconds = (prefs[Keys.SAMPLING_INTERVAL_SECONDS] ?: defaults.samplingIntervalSeconds)
                .coerceIn(5, 15),
            nudgeTriggerSeconds = (prefs[Keys.NUDGE_TRIGGER_SECONDS] ?: defaults.nudgeTriggerSeconds)
                .coerceIn(15, 300),
            alertRatioThreshold = (prefs[Keys.ALERT_RATIO_THRESHOLD] ?: defaults.alertRatioThreshold)
                .coerceIn(0.4f, 0.9f),
            cooldownMinutes = (prefs[Keys.COOLDOWN_MINUTES] ?: defaults.cooldownMinutes)
                .coerceIn(1, 30),
            walkingRemindersEnabled = prefs[Keys.WALKING_REMINDERS_ENABLED] ?: true,
            sedentaryLimitMinutes = (prefs[Keys.SEDENTARY_LIMIT_MINUTES] ?: defaults.sedentaryLimitMinutes)
                .coerceIn(15, 180),
            walkBreakMinutes = (prefs[Keys.WALK_BREAK_MINUTES] ?: defaults.walkBreakMinutes)
                .coerceIn(1, 10),
            walkBreakStepGoal = (prefs[Keys.WALK_BREAK_STEP_GOAL] ?: defaults.walkBreakStepGoal)
                .coerceIn(30, 500),
            enforceWalkLockOverlay = prefs[Keys.ENFORCE_WALK_LOCK_OVERLAY] ?: defaults.enforceLockOverlay,
            walkDismissHoldSeconds = (prefs[Keys.WALK_DISMISS_HOLD_SECONDS] ?: defaults.walkDismissHoldSeconds)
                .coerceIn(0, 30),
            eyeStrainRemindersEnabled = prefs[Keys.EYE_STRAIN_REMINDERS_ENABLED] ?: true,
            lowLightAlertEnabled = prefs[Keys.LOW_LIGHT_ALERT_ENABLED] ?: true,
            pauseDuringCalls = prefs[Keys.PAUSE_DURING_CALLS] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            nudgeDeliveryMode = deliveryMode,
            autoPauseStartMinute = prefs[Keys.AUTO_PAUSE_START_MINUTE],
            autoPauseEndMinute = prefs[Keys.AUTO_PAUSE_END_MINUTE],
            dismissedSuggestionMinute = prefs[Keys.DISMISSED_SUGGESTION_MINUTE]
        )
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.IS_MONITORING_ENABLED] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun applyStrictnessLevel(level: StrictnessLevel) {
        val preset = StrictnessProfiles.presetFor(level)
        dataStore.edit { prefs ->
            prefs[Keys.STRICTNESS_LEVEL] = level.name
            prefs[Keys.NEUTRAL_PITCH_THRESHOLD] = preset.neutralPitchDegrees
            prefs[Keys.SAMPLING_INTERVAL_SECONDS] = preset.samplingIntervalSeconds
            prefs[Keys.NUDGE_TRIGGER_SECONDS] = preset.nudgeTriggerSeconds
            prefs[Keys.ALERT_RATIO_THRESHOLD] = preset.alertRatioThreshold
            prefs[Keys.COOLDOWN_MINUTES] = preset.cooldownMinutes
            prefs[Keys.SEDENTARY_LIMIT_MINUTES] = preset.sedentaryLimitMinutes
            prefs[Keys.WALK_BREAK_MINUTES] = preset.walkBreakMinutes
            prefs[Keys.WALK_BREAK_STEP_GOAL] = preset.walkBreakStepGoal
            prefs[Keys.ENFORCE_WALK_LOCK_OVERLAY] = preset.enforceLockOverlay
            prefs[Keys.WALK_DISMISS_HOLD_SECONDS] = preset.walkDismissHoldSeconds
        }
    }

    suspend fun setNeutralPitchThreshold(degrees: Float) {
        dataStore.edit { it[Keys.NEUTRAL_PITCH_THRESHOLD] = degrees.coerceIn(15f, 75f) }
    }

    suspend fun setSamplingIntervalSeconds(seconds: Int) {
        dataStore.edit { it[Keys.SAMPLING_INTERVAL_SECONDS] = seconds.coerceIn(5, 15) }
    }

    suspend fun setNudgeTriggerSeconds(seconds: Int) {
        dataStore.edit { it[Keys.NUDGE_TRIGGER_SECONDS] = seconds.coerceIn(15, 300) }
    }

    suspend fun setAlertRatioThreshold(ratio: Float) {
        dataStore.edit { it[Keys.ALERT_RATIO_THRESHOLD] = ratio.coerceIn(0.4f, 0.9f) }
    }

    suspend fun setCooldownMinutes(minutes: Int) {
        dataStore.edit { it[Keys.COOLDOWN_MINUTES] = minutes.coerceIn(1, 30) }
    }

    suspend fun setWalkingRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.WALKING_REMINDERS_ENABLED] = enabled }
    }

    suspend fun setSedentaryLimitMinutes(minutes: Int) {
        dataStore.edit { it[Keys.SEDENTARY_LIMIT_MINUTES] = minutes.coerceIn(15, 180) }
    }

    suspend fun setWalkBreakMinutes(minutes: Int) {
        dataStore.edit { it[Keys.WALK_BREAK_MINUTES] = minutes.coerceIn(1, 10) }
    }

    suspend fun setEnforceWalkLockOverlay(enforce: Boolean) {
        dataStore.edit { it[Keys.ENFORCE_WALK_LOCK_OVERLAY] = enforce }
    }

    suspend fun setWalkDismissHoldSeconds(seconds: Int) {
        dataStore.edit { it[Keys.WALK_DISMISS_HOLD_SECONDS] = seconds.coerceIn(0, 30) }
    }

    suspend fun setEyeStrainRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.EYE_STRAIN_REMINDERS_ENABLED] = enabled }
    }

    suspend fun setLowLightAlertEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.LOW_LIGHT_ALERT_ENABLED] = enabled }
    }

    suspend fun setPauseDuringCalls(enabled: Boolean) {
        dataStore.edit { it[Keys.PAUSE_DURING_CALLS] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setNudgeDeliveryMode(mode: NudgeDeliveryMode) {
        dataStore.edit { it[Keys.NUDGE_DELIVERY_MODE] = mode.name }
    }

    suspend fun setAutoPauseSchedule(startMinute: Int?, endMinute: Int?) {
        dataStore.edit { prefs ->
            if (startMinute != null && endMinute != null) {
                prefs[Keys.AUTO_PAUSE_START_MINUTE] = startMinute
                prefs[Keys.AUTO_PAUSE_END_MINUTE] = endMinute
            } else {
                prefs.remove(Keys.AUTO_PAUSE_START_MINUTE)
                prefs.remove(Keys.AUTO_PAUSE_END_MINUTE)
            }
        }
    }

    suspend fun setDismissedSuggestionMinute(minute: Int?) {
        dataStore.edit { prefs ->
            if (minute != null) {
                prefs[Keys.DISMISSED_SUGGESTION_MINUTE] = minute
            } else {
                prefs.remove(Keys.DISMISSED_SUGGESTION_MINUTE)
            }
        }
    }

    suspend fun resetDetectionDefaults(currentLevel: StrictnessLevel = StrictnessLevel.MEDIUM) {
        applyStrictnessLevel(currentLevel)
    }

    private object Keys {
        val IS_MONITORING_ENABLED = booleanPreferencesKey("is_monitoring_enabled")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val STRICTNESS_LEVEL = stringPreferencesKey("strictness_level")
        val NEUTRAL_PITCH_THRESHOLD = floatPreferencesKey("neutral_pitch_threshold")
        val SAMPLING_INTERVAL_SECONDS = intPreferencesKey("sampling_interval_seconds")
        val NUDGE_TRIGGER_SECONDS = intPreferencesKey("nudge_trigger_seconds")
        val ALERT_RATIO_THRESHOLD = floatPreferencesKey("alert_ratio_threshold")
        val COOLDOWN_MINUTES = intPreferencesKey("cooldown_minutes")
        val WALKING_REMINDERS_ENABLED = booleanPreferencesKey("walking_reminders_enabled")
        val SEDENTARY_LIMIT_MINUTES = intPreferencesKey("sedentary_limit_minutes")
        val WALK_BREAK_MINUTES = intPreferencesKey("walk_break_minutes")
        val WALK_BREAK_STEP_GOAL = intPreferencesKey("walk_break_step_goal")
        val ENFORCE_WALK_LOCK_OVERLAY = booleanPreferencesKey("enforce_walk_lock_overlay")
        val WALK_DISMISS_HOLD_SECONDS = intPreferencesKey("walk_dismiss_hold_seconds")
        val EYE_STRAIN_REMINDERS_ENABLED = booleanPreferencesKey("eye_strain_reminders_enabled")
        val LOW_LIGHT_ALERT_ENABLED = booleanPreferencesKey("low_light_alert_enabled")
        val PAUSE_DURING_CALLS = booleanPreferencesKey("pause_during_calls")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val NUDGE_DELIVERY_MODE = stringPreferencesKey("nudge_delivery_mode")
        val AUTO_PAUSE_START_MINUTE = intPreferencesKey("auto_pause_start_minute")
        val AUTO_PAUSE_END_MINUTE = intPreferencesKey("auto_pause_end_minute")
        val DISMISSED_SUGGESTION_MINUTE = intPreferencesKey("dismissed_suggestion_minute")
    }
}
