package com.upright.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.upright.data.local.DailySummaryDao
import com.upright.data.local.PausePatternDao
import com.upright.data.local.PostureEventDao
import com.upright.data.preferences.NudgeDeliveryMode
import com.upright.data.preferences.UserPreferences
import com.upright.data.preferences.UserPreferencesRepository
import com.upright.domain.AutoPauseSuggestion
import com.upright.domain.ContextEvaluation
import com.upright.domain.ContextFilter
import com.upright.domain.ContextSample
import com.upright.domain.DefaultDispatcherProvider
import com.upright.domain.DispatcherProvider
import com.upright.domain.EvaluatorState
import com.upright.domain.IgnoreReason
import com.upright.domain.PatternAnalyzer
import com.upright.domain.PostureStatsCalculator
import com.upright.domain.SampleClassification
import com.upright.domain.StrictnessLevel
import com.upright.service.MonitorSnapshot
import com.upright.service.MonitorStateHolder
import com.upright.service.PostureSensorSampler
import com.upright.service.SensorSource
import com.upright.ui.common.TimeFormatters
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DashboardUiState(
    val isMonitoringActive: Boolean = false,
    val isMonitoringPreferred: Boolean = false,
    val strictnessLevel: StrictnessLevel = StrictnessLevel.MEDIUM,
    val evaluatorState: EvaluatorState = EvaluatorState.IDLE_PAUSED,
    val isAutoPaused: Boolean = false,
    val livePitchDegrees: Float? = null,
    val latestClassification: SampleClassification? = null,
    val latestIgnoreReason: IgnoreReason? = null,
    val sensorSource: SensorSource? = null,
    val concerningCount: Int = 0,
    val concerningThreshold: Int = 20,
    val windowCapacity: Int = 30,
    val samplingIntervalSeconds: Int = 10,
    val serviceLatestClassification: SampleClassification? = null,
    val serviceLatestIgnoreReason: IgnoreReason? = null,
    val serviceLatestPitchDegrees: Float? = null,
    val serviceLastUpdatedMillis: Long? = null,
    val cooldownRemainingSeconds: Int = 0,
    val manualPauseRemainingMinutes: Int = 0,
    val walkingRemindersEnabled: Boolean = true,
    val sedentaryElapsedSeconds: Int = 0,
    val sedentaryElapsedMinutes: Int = 0,
    val sedentaryLimitMinutes: Int = 60,
    val enforceWalkLockOverlay: Boolean = true,
    val walkDismissHoldSeconds: Int = 5,
    val isWalkBreakActive: Boolean = false,
    val walkBreakRemainingSeconds: Int = 0,
    val walkBreakStepsWalked: Int = 0,
    val walkBreakStepGoal: Int = 120,
    val alertCountToday: Int = 0,
    val correctionCountToday: Int = 0,
    val walkBreaksToday: Int = 0,
    val stepsObservedToday: Int = 0,
    val longestSessionMinutes: Int = 0,
    val upRightScoreToday: Int? = null,
    val neutralThresholdDegrees: Float = 40.0f,
    val nudgeDeliveryMode: NudgeDeliveryMode = NudgeDeliveryMode.AUTO_OVERLAY,
    val hapticsEnabled: Boolean = true,
    val autoPauseStartMinute: Int? = null,
    val autoPauseEndMinute: Int? = null,
    val autoPauseSuggestion: AutoPauseSuggestion? = null,
    val hasNotificationPermission: Boolean = true,
    val hasOverlayPermission: Boolean = false,
    val hasActivityRecognitionPermission: Boolean = true,
    val hasSeenHomeGuide: Boolean = true,
    val isLivePreviewActive: Boolean = false
)

private data class LocalDashboardState(
    val hasNotificationPermission: Boolean = true,
    val hasOverlayPermission: Boolean = false,
    val hasActivityRecognitionPermission: Boolean = true,
    val previewPitchDegrees: Float? = null,
    val previewClassification: SampleClassification? = null,
    val previewIgnoreReason: IgnoreReason? = null,
    val previewSensorSource: SensorSource? = null,
    val isLivePreviewActive: Boolean = false
)

class DashboardViewModel(
    monitorStateFlow: StateFlow<MonitorSnapshot> = MonitorStateHolder.state,
    preferencesFlow: Flow<UserPreferences> = flowOf(UserPreferences()),
    private val preferencesRepository: UserPreferencesRepository? = null,
    private val postureEventDao: PostureEventDao? = null,
    private val pausePatternDao: PausePatternDao? = null,
    private val dailySummaryDao: DailySummaryDao? = null,
    private val patternAnalyzer: PatternAnalyzer = PatternAnalyzer(),
    private val dispatchers: DispatcherProvider = DefaultDispatcherProvider(),
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val contextFilter = ContextFilter()
    private val localState = MutableStateFlow(LocalDashboardState())
    private var previewJob: Job? = null

    private val todayEventsFlow = postureEventDao?.observeEventsSince(
        TimeFormatters.startOfTodayMillis(timeProvider())
    ) ?: flowOf(emptyList())

    private val todaySummaryFlow = dailySummaryDao?.observeForDay(
        TimeFormatters.dayKeyFor(timeProvider())
    ) ?: flowOf(null)

    private val recentPatternsFlow = pausePatternDao?.observePatternsSince(
        timeProvider() - 7 * 86_400_000L
    ) ?: flowOf(emptyList())

    val uiState: StateFlow<DashboardUiState> = combine(
        monitorStateFlow,
        preferencesFlow,
        combine(todayEventsFlow, todaySummaryFlow) { events, summary -> events to summary },
        recentPatternsFlow,
        localState
    ) { monitor, prefs, (todayEvents, todaySummary), recentPatterns, local ->
        val config = prefs.toPostureConfig()
        val now = timeProvider()
        val stats = PostureStatsCalculator.computeDailyStats(
            eventsToday = todayEvents.map { it.toDomain() },
            currentActiveSessionMinutes = monitor.currentActiveSessionMinutes,
            summaryRecord = todaySummary?.toDomain()
        )

        val candidateSuggestion = if (prefs.autoPauseStartMinute == null) {
            patternAnalyzer.findAutoPauseSuggestion(recentPatterns.map { it.toDomain() })
        } else {
            null
        }

        val visibleSuggestion = candidateSuggestion?.takeIf { suggestion ->
            val dismissed = prefs.dismissedSuggestionMinute
            dismissed == null ||
                PatternAnalyzer.circularMinuteDistance(dismissed, suggestion.suggestedStartMinute) > 30
        }

        val pitch = local.previewPitchDegrees ?: monitor.latestPitchDegrees
        val classification = local.previewClassification ?: monitor.latestClassification
        val ignoreReason = if (local.previewPitchDegrees != null) {
            local.previewIgnoreReason
        } else {
            monitor.latestIgnoreReason
        }
        val source = local.previewSensorSource ?: monitor.sensorSource

        val cooldownRemainingSeconds = monitor.cooldownUntilMillis
            ?.let { ((it - now) / 1_000L).toInt().coerceAtLeast(0) } ?: 0
        val manualPauseRemainingMinutes = monitor.manualPauseUntilMillis
            ?.let { (((it - now) + 59_999L) / 60_000L).toInt().coerceAtLeast(0) } ?: 0

        DashboardUiState(
            isMonitoringActive = monitor.isServiceRunning,
            isMonitoringPreferred = prefs.isMonitoringEnabled,
            strictnessLevel = prefs.strictnessLevel,
            evaluatorState = monitor.evaluatorState,
            isAutoPaused = monitor.isAutoPaused,
            livePitchDegrees = pitch,
            latestClassification = classification,
            latestIgnoreReason = ignoreReason,
            sensorSource = source,
            concerningCount = monitor.concerningCount,
            concerningThreshold = config.concerningCountThreshold,
            windowCapacity = config.windowSampleCapacity,
            samplingIntervalSeconds = prefs.samplingIntervalSeconds,
            serviceLatestClassification = monitor.latestClassification,
            serviceLatestIgnoreReason = monitor.latestIgnoreReason,
            serviceLatestPitchDegrees = monitor.latestPitchDegrees,
            serviceLastUpdatedMillis = monitor.lastUpdatedMillis,
            cooldownRemainingSeconds = cooldownRemainingSeconds,
            manualPauseRemainingMinutes = manualPauseRemainingMinutes,
            walkingRemindersEnabled = prefs.walkingRemindersEnabled,
            sedentaryElapsedSeconds = monitor.sedentaryElapsedSeconds,
            sedentaryElapsedMinutes = monitor.sedentaryElapsedMinutes,
            sedentaryLimitMinutes = prefs.sedentaryLimitMinutes,
            enforceWalkLockOverlay = prefs.enforceWalkLockOverlay,
            walkDismissHoldSeconds = prefs.walkDismissHoldSeconds,
            isWalkBreakActive = monitor.isWalkBreakActive,
            walkBreakRemainingSeconds = monitor.walkBreakRemainingSeconds,
            walkBreakStepsWalked = monitor.walkBreakStepsWalked,
            walkBreakStepGoal = prefs.walkBreakStepGoal,
            alertCountToday = stats.alertsToday,
            correctionCountToday = stats.correctionsToday,
            walkBreaksToday = stats.walkBreaksToday,
            stepsObservedToday = stats.stepsObserved,
            longestSessionMinutes = stats.longestComfortableSessionMinutes,
            upRightScoreToday = stats.upRightScore,
            neutralThresholdDegrees = prefs.neutralPitchThreshold,
            nudgeDeliveryMode = prefs.nudgeDeliveryMode,
            hapticsEnabled = prefs.hapticsEnabled,
            autoPauseStartMinute = prefs.autoPauseStartMinute,
            autoPauseEndMinute = prefs.autoPauseEndMinute,
            autoPauseSuggestion = visibleSuggestion,
            hasNotificationPermission = local.hasNotificationPermission,
            hasOverlayPermission = local.hasOverlayPermission,
            hasActivityRecognitionPermission = local.hasActivityRecognitionPermission,
            hasSeenHomeGuide = prefs.hasSeenHomeGuide,
            isLivePreviewActive = local.isLivePreviewActive
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardUiState()
    )

    fun updatePermissionStatus(
        hasNotificationPermission: Boolean,
        hasOverlayPermission: Boolean,
        hasActivityRecognitionPermission: Boolean = localState.value.hasActivityRecognitionPermission
    ) {
        localState.update {
            it.copy(
                hasNotificationPermission = hasNotificationPermission,
                hasOverlayPermission = hasOverlayPermission,
                hasActivityRecognitionPermission = hasActivityRecognitionPermission
            )
        }
    }

    fun setMonitoringPreference(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository?.setMonitoringEnabled(enabled)
        }
    }

    fun acceptAutoPauseSuggestion(suggestion: AutoPauseSuggestion) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository?.setAutoPauseSchedule(
                startMinute = suggestion.suggestedStartMinute,
                endMinute = suggestion.suggestedEndMinute
            )
        }
    }

    fun dismissAutoPauseSuggestion(suggestion: AutoPauseSuggestion) {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository?.setDismissedSuggestionMinute(suggestion.suggestedStartMinute)
        }
    }

    fun dismissHomeGuide() {
        viewModelScope.launch(dispatchers.io) {
            preferencesRepository?.setHasSeenHomeGuide(true)
        }
    }

    fun startForegroundPreview(
        sampler: PostureSensorSampler,
        intervalMillis: Long = 500L
    ) {
        if (previewJob?.isActive == true) return
        localState.update { it.copy(isLivePreviewActive = true) }
        previewJob = viewModelScope.launch(dispatchers.default) {
            try {
                while (true) {
                    val sample = sampler.sample()
                    if (sample != null) {
                        val contextEval = contextFilter.evaluate(
                            ContextSample(
                                gravity = sample.gravity,
                                pitchDegrees = sample.pitchDegrees,
                                isLandscape = sample.isLandscape
                            )
                        )
                        val threshold = uiState.value.neutralThresholdDegrees
                        val (classification, ignoreReason) = when (contextEval) {
                            is ContextEvaluation.Ignored -> SampleClassification.IGNORED to contextEval.reason
                            ContextEvaluation.Active -> {
                                val cls = if (sample.pitchDegrees >= threshold) {
                                    SampleClassification.GOOD
                                } else {
                                    SampleClassification.CONCERNING
                                }
                                cls to null
                            }
                        }
                        localState.update {
                            it.copy(
                                previewPitchDegrees = sample.pitchDegrees,
                                previewClassification = classification,
                                previewIgnoreReason = ignoreReason,
                                previewSensorSource = sample.source
                            )
                        }
                    }
                    delay(intervalMillis)
                }
            } finally {
                localState.update { it.copy(isLivePreviewActive = false) }
            }
        }
    }

    fun stopForegroundPreview() {
        previewJob?.cancel()
        previewJob = null
        localState.update { it.copy(isLivePreviewActive = false) }
    }

    override fun onCleared() {
        stopForegroundPreview()
        super.onCleared()
    }

    class Factory(
        private val preferencesRepository: UserPreferencesRepository,
        private val postureEventDao: PostureEventDao,
        private val pausePatternDao: PausePatternDao,
        private val dailySummaryDao: DailySummaryDao,
        private val patternAnalyzer: PatternAnalyzer,
        private val dispatchers: DispatcherProvider
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(
                monitorStateFlow = MonitorStateHolder.state,
                preferencesFlow = preferencesRepository.preferencesFlow,
                preferencesRepository = preferencesRepository,
                postureEventDao = postureEventDao,
                pausePatternDao = pausePatternDao,
                dailySummaryDao = dailySummaryDao,
                patternAnalyzer = patternAnalyzer,
                dispatchers = dispatchers
            ) as T
        }
    }
}
