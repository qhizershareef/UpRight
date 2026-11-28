package com.upright.service

import android.Manifest
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.upright.MainActivity
import com.upright.R
import com.upright.UpRightApplication
import com.upright.data.local.PostureEventEntity
import com.upright.data.preferences.UserPreferences
import com.upright.domain.EvaluatorState
import com.upright.domain.MobilityEvaluation
import com.upright.domain.MobilityTracker
import com.upright.domain.PatternAnalyzer
import com.upright.domain.PostureEvaluator
import com.upright.domain.PostureEventTypes
import com.upright.domain.WellnessMicroHabitTracker
import com.upright.domain.WorkScheduleEvaluator
import com.upright.ui.common.TimeFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Foreground service performing lightweight, periodic one-shot posture and mobility sampling
 * strictly while the device screen is unlocked.
 */
class PostureMonitorService : Service() {

    private lateinit var serviceScope: CoroutineScope
    private lateinit var sensorSampler: AndroidSensorSampler
    private lateinit var overlayToastManager: OverlayToastManager
    private lateinit var evaluator: PostureEvaluator
    private lateinit var mobilityTracker: MobilityTracker
    private lateinit var wellnessTracker: WellnessMicroHabitTracker
    private lateinit var controller: PostureSamplingController

    @Volatile
    private var currentPreferences = UserPreferences()
    private var activeStreakStartMillis: Long? = null
    private var lastRecordedStepCounter: Float? = null
    private var lastWidgetSyncMillis: Long = 0L
    private var samplingJob: Job? = null
    private var unlockWatchJob: Job? = null
    private var walkBreakTickerJob: Job? = null
    private var receiverRegistered = false

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    activeStreakStartMillis = null
                    unlockWatchJob?.cancel()
                    unlockWatchJob = null
                    stopWalkBreakTicker()
                    overlayToastManager.dismissWalkBreakOverlay()
                    controller.onScreenOff()
                    stopPollingLoop()
                    updatePersistentNotification()
                }

                Intent.ACTION_USER_PRESENT -> {
                    unlockWatchJob?.cancel()
                    unlockWatchJob = null
                    resumeIfUnlocked()
                }

                Intent.ACTION_SCREEN_ON -> {
                    if (isDeviceUnlocked()) {
                        unlockWatchJob?.cancel()
                        unlockWatchJob = null
                        resumeIfUnlocked()
                    } else {
                        scheduleUnlockWatch()
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val appContainer = (application as UpRightApplication).container
        serviceScope = CoroutineScope(SupervisorJob() + appContainer.dispatchers.default)

        ensureMonitoringChannel()

        sensorSampler = appContainer.sensorSampler
        overlayToastManager = OverlayToastManager(applicationContext, appContainer.dispatchers)
        evaluator = PostureEvaluator(
            config = currentPreferences.toPostureConfig(),
            timeProvider = { System.currentTimeMillis() }
        )
        mobilityTracker = MobilityTracker(timeProvider = { System.currentTimeMillis() })
        wellnessTracker = WellnessMicroHabitTracker(timeProvider = { System.currentTimeMillis() })

        controller = PostureSamplingController(
            evaluator = evaluator,
            sensorSampler = sensorSampler,
            mobilityTracker = mobilityTracker,
            wellnessTracker = wellnessTracker,
            configProvider = { currentPreferences.toPostureConfig() },
            mobilityConfigProvider = { currentPreferences.toMobilityConfig() },
            wellnessConfigProvider = { currentPreferences.toWellnessConfig() },
            isAutoPauseWindowActive = {
                val nowCal = Calendar.getInstance()
                val minuteOfDay =
                    nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
                PatternAnalyzer.isWithinAutoPauseWindow(
                    minuteOfDay = minuteOfDay,
                    startMinute = currentPreferences.autoPauseStartMinute,
                    endMinute = currentPreferences.autoPauseEndMinute
                )
            },
            isCallActiveProvider = { isAudioCallActive() },
            pauseDuringCallsProvider = { currentPreferences.pauseDuringCalls },
            isDndOrOutsideWorkScheduleProvider = { isDndOrOutsideWorkSchedule() },
            isDeviceUnlockedProvider = { isDeviceUnlocked() },
            currentHourOfDayProvider = {
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            },
            timeProvider = { System.currentTimeMillis() },
            onSampleEvaluated = { sample, result, mobilityEval, timestamp ->
                val stepDelta = sample.stepCount?.let { currentSteps ->
                    val prev = lastRecordedStepCounter
                    lastRecordedStepCounter = currentSteps
                    if (prev != null && currentSteps >= prev && (currentSteps - prev) < 30_000f) {
                        (currentSteps - prev).toInt()
                    } else {
                        0
                    }
                } ?: 0

                appContainer.dailySummaryDao.recordSample(
                    dayKey = TimeFormatters.dayKeyFor(timestamp),
                    classification = result.classification,
                    pitchDegrees = result.pitchDegrees,
                    intervalSeconds = currentPreferences.samplingIntervalSeconds,
                    stepsDelta = stepDelta,
                    sedentaryMinutes = mobilityEval.sedentaryElapsedMinutes
                )

                if (result.shouldTriggerAlert) {
                    activeStreakStartMillis = null
                    appContainer.postureEventDao.insert(
                        PostureEventEntity(
                            timestampMillis = timestamp,
                            eventType = PostureEventTypes.ALERT_TRIGGERED,
                            averagePitchDegrees = result.averageWindowPitchDegrees,
                            windowDurationSeconds = result.windowDurationSeconds
                        )
                    )
                } else if (result.postureCorrected) {
                    activeStreakStartMillis = timestamp
                    appContainer.postureEventDao.insert(
                        PostureEventEntity(
                            timestampMillis = timestamp,
                            eventType = PostureEventTypes.POSTURE_CORRECTED,
                            averagePitchDegrees = result.pitchDegrees,
                            windowDurationSeconds = result.windowDurationSeconds
                        )
                    )
                } else if (activeStreakStartMillis == null && result.state == EvaluatorState.MONITORING) {
                    activeStreakStartMillis = timestamp
                }

                val activeMinutes = activeStreakStartMillis?.let { start ->
                    ((timestamp - start) / 60_000L).toInt().coerceAtLeast(0)
                } ?: 0

                val cooldownRemaining = evaluator.cooldownRemainingMillis(timestamp)
                val cooldownUntil = if (cooldownRemaining > 0L) timestamp + cooldownRemaining else null

                MonitorStateHolder.updateSample(
                    sample = sample,
                    evaluatorState = result.state,
                    classification = result.classification,
                    ignoreReason = result.ignoreReason,
                    concerningCount = result.concerningCount,
                    concerningThreshold = result.concerningThreshold,
                    windowCapacity = result.windowCapacity,
                    cooldownUntilMillis = cooldownUntil,
                    currentActiveSessionMinutes = activeMinutes,
                    mobility = mobilityEval,
                    timestampMillis = timestamp
                )
                if (timestamp - lastWidgetSyncMillis >= 60_000L) {
                    lastWidgetSyncMillis = timestamp
                    UpRightWidgetProvider.refreshAll(this@PostureMonitorService)
                }
            },
            onStateChanged = { state, isAutoPaused ->
                val now = System.currentTimeMillis()
                val manualRemaining = evaluator.manualPauseRemainingMillis(now)
                val manualUntil = if (manualRemaining > 0L) now + manualRemaining else null
                val cooldownRemaining = evaluator.cooldownRemainingMillis(now)
                val cooldownUntil = if (cooldownRemaining > 0L) now + cooldownRemaining else null

                MonitorStateHolder.updateStateOnly(
                    evaluatorState = state,
                    isAutoPaused = isAutoPaused,
                    manualPauseUntilMillis = manualUntil,
                    cooldownUntilMillis = cooldownUntil
                )
                updatePersistentNotification()
            },
            onAlertTriggered = { result, shouldPromptLyingDown ->
                val prefs = currentPreferences
                overlayToastManager.showPostureNudge(
                    message = getString(R.string.nudge_posture_check),
                    hapticsEnabled = prefs.hapticsEnabled,
                    deliveryMode = prefs.nudgeDeliveryMode
                )
                if (shouldPromptLyingDown) {
                    overlayToastManager.showLyingDownPromptNotification(
                        averagePitchDegrees = result.averageWindowPitchDegrees
                    )
                }
            },
            onMobilityEvent = { mobilityEval, timestamp ->
                handleMobilityEvaluation(mobilityEval, timestamp)
            },
            onWellnessEvent = { wellnessEval, _ ->
                val prefs = currentPreferences
                when {
                    wellnessEval.shouldTriggerEyeBreakNudge -> {
                        overlayToastManager.showPostureNudge(
                            message = getString(R.string.nudge_eye_strain),
                            hapticsEnabled = prefs.hapticsEnabled,
                            deliveryMode = prefs.nudgeDeliveryMode
                        )
                    }

                    wellnessEval.shouldTriggerLowLightNudge -> {
                        overlayToastManager.showPostureNudge(
                            message = getString(R.string.nudge_low_light),
                            hapticsEnabled = prefs.hapticsEnabled,
                            deliveryMode = prefs.nudgeDeliveryMode
                        )
                    }
                }
            }
        )

        serviceScope.launch {
            appContainer.preferencesRepository.preferencesFlow.collectLatest { prefs ->
                currentPreferences = prefs
                val config = prefs.toPostureConfig()
                evaluator.updateConfig(config)
                MonitorStateHolder.updateStateOnly(
                    evaluatorState = evaluator.currentState(),
                    isAutoPaused = MonitorStateHolder.state.value.isAutoPaused,
                    manualPauseUntilMillis = MonitorStateHolder.state.value.manualPauseUntilMillis,
                    cooldownUntilMillis = MonitorStateHolder.state.value.cooldownUntilMillis
                )
            }
        }

        registerScreenStateReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appContainer = (application as UpRightApplication).container
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    appContainer.preferencesRepository.setMonitoringEnabled(false)
                }
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_PAUSE_LYING_DOWN -> {
                activeStreakStartMillis = null
                stopWalkBreakTicker()
                overlayToastManager.dismissWalkBreakOverlay()
                controller.pauseManually(LYING_DOWN_PAUSE_MILLIS)
                updatePersistentNotification()
                return START_STICKY
            }

            ACTION_RESUME_MANUAL_PAUSE -> {
                activeStreakStartMillis = System.currentTimeMillis()
                controller.resumeManually()
                startPollingLoop()
                updatePersistentNotification()
                return START_STICKY
            }

            ACTION_MARK_WALKED -> {
                stopWalkBreakTicker()
                overlayToastManager.dismissWalkBreakOverlay()
                mobilityTracker.markUserWalkedNow()
                val eval = mobilityTracker.evaluate(
                    stepCount = null,
                    movementDelta = null,
                    isSleepOrAutoPaused = false,
                    config = currentPreferences.toMobilityConfig()
                )
                MonitorStateHolder.updateMobilityOnly(eval)
                return START_STICKY
            }

            ACTION_START_TEST_WALK_BREAK -> {
                val config = currentPreferences.toMobilityConfig().copy(enabled = true)
                val eval = mobilityTracker.startWalkBreak(config)
                MonitorStateHolder.updateMobilityOnly(eval)
                serviceScope.launch {
                    handleMobilityEvaluation(eval, System.currentTimeMillis())
                }
                return START_STICKY
            }

            ACTION_ENSURE_POLLING -> {
                if (isDeviceUnlocked()) {
                    resumeIfUnlocked()
                } else if (isInteractive()) {
                    scheduleUnlockWatch()
                }
                return START_STICKY
            }
        }

        val unlocked = isDeviceUnlocked()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildPersistentNotification(),
            fgsType
        )

        MonitorStateHolder.setServiceRunning(true)
        UpRightTileService.requestSync(this)
        UpRightWidgetProvider.refreshAll(this)

        if (unlocked) {
            resumeIfUnlocked()
        } else {
            activeStreakStartMillis = null
            controller.onScreenOff()
            stopPollingLoop()
            if (isInteractive()) {
                scheduleUnlockWatch()
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        unlockWatchJob?.cancel()
        unlockWatchJob = null
        stopWalkBreakTicker()
        stopPollingLoop()
        unregisterScreenStateReceiverSafely()
        overlayToastManager.cleanup()
        serviceScope.cancel()
        MonitorStateHolder.setServiceRunning(false)
        UpRightTileService.requestSync(this)
        UpRightWidgetProvider.refreshAll(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private suspend fun handleMobilityEvaluation(
        mobilityEval: MobilityEvaluation,
        timestamp: Long
    ) {
        if ((currentPreferences.pauseDuringCalls && isAudioCallActive()) ||
            isDndOrOutsideWorkSchedule()
        ) {
            stopWalkBreakTicker()
            overlayToastManager.dismissWalkBreakOverlay()
            return
        }
        val appContainer = (application as UpRightApplication).container
        if (mobilityEval.shouldStartWalkBreak) {
            appContainer.postureEventDao.insert(
                PostureEventEntity(
                    timestampMillis = timestamp,
                    eventType = PostureEventTypes.WALK_BREAK_TRIGGERED,
                    averagePitchDegrees = 0f,
                    windowDurationSeconds = currentPreferences.walkBreakMinutes * 60
                )
            )
            startWalkBreakTicker(mobilityEval)
        } else if (mobilityEval.isWalkBreakActive && walkBreakTickerJob?.isActive != true) {
            startWalkBreakTicker(mobilityEval)
        } else if (mobilityEval.shouldNotifyWalkNudge) {
            appContainer.postureEventDao.insert(
                PostureEventEntity(
                    timestampMillis = timestamp,
                    eventType = PostureEventTypes.WALK_BREAK_TRIGGERED,
                    averagePitchDegrees = 0f,
                    windowDurationSeconds = 0
                )
            )
            overlayToastManager.showWalkReminderNotification(
                hapticsEnabled = currentPreferences.hapticsEnabled
            )
        } else if (mobilityEval.walkBreakCompleted) {
            stopWalkBreakTicker()
            overlayToastManager.dismissWalkBreakOverlay()
            appContainer.postureEventDao.insert(
                PostureEventEntity(
                    timestampMillis = timestamp,
                    eventType = PostureEventTypes.WALK_BREAK_COMPLETED,
                    averagePitchDegrees = 0f,
                    windowDurationSeconds = currentPreferences.walkBreakMinutes * 60
                )
            )
            MonitorStateHolder.updateMobilityOnly(mobilityEval)
        }
    }

    private fun startWalkBreakTicker(initialEval: MobilityEvaluation) {
        if (walkBreakTickerJob?.isActive == true) return
        val prefs = currentPreferences
        if (initialEval.enforceLockOverlay) {
            showOrUpdateWalkBreakDialog(initialEval, playHaptic = true)
        } else {
            overlayToastManager.showWalkReminderNotification(prefs.hapticsEnabled)
        }

        walkBreakTickerJob = serviceScope.launch {
            var tick = 0
            while (true) {
                delay(1_000L)
                tick += 1
                val stepCount = if (tick % 2 == 0) sensorSampler.sampleStepCount() else null
                val eval = mobilityTracker.evaluate(
                    stepCount = stepCount,
                    movementDelta = null,
                    isSleepOrAutoPaused = false,
                    config = currentPreferences.toMobilityConfig()
                )
                MonitorStateHolder.updateMobilityOnly(eval)
                if (eval.isWalkBreakActive && eval.enforceLockOverlay) {
                    showOrUpdateWalkBreakDialog(eval, playHaptic = false)
                } else {
                    handleMobilityEvaluation(eval, System.currentTimeMillis())
                    return@launch
                }
            }
        }
    }

    private fun showOrUpdateWalkBreakDialog(
        eval: MobilityEvaluation,
        playHaptic: Boolean
    ) {
        val prefs = currentPreferences
        val totalBreakSeconds = prefs.walkBreakMinutes.coerceAtLeast(1) * 60
        overlayToastManager.showOrUpdateWalkBreakOverlay(
            remainingSeconds = eval.walkBreakRemainingSeconds,
            totalBreakSeconds = totalBreakSeconds,
            stepsWalked = eval.walkBreakStepsWalked,
            stepGoal = eval.walkBreakStepGoal,
            allowSnooze = eval.allowSnoozeOnBreak,
            dismissHoldSeconds = eval.dismissHoldSeconds,
            hapticsEnabled = playHaptic && prefs.hapticsEnabled,
            onSnooze = {
                stopWalkBreakTicker()
                mobilityTracker.snoozeWalkBreak(10)
                MonitorStateHolder.updateMobilityOnly(
                    mobilityTracker.evaluate(
                        stepCount = null,
                        movementDelta = null,
                        isSleepOrAutoPaused = false,
                        config = currentPreferences.toMobilityConfig()
                    )
                )
            },
            onEmergencyUnlock = {
                stopWalkBreakTicker()
                mobilityTracker.completeWalkBreakEarly()
                MonitorStateHolder.updateMobilityOnly(
                    mobilityTracker.evaluate(
                        stepCount = null,
                        movementDelta = null,
                        isSleepOrAutoPaused = false,
                        config = currentPreferences.toMobilityConfig()
                    )
                )
            }
        )
    }

    private fun stopWalkBreakTicker() {
        walkBreakTickerJob?.cancel()
        walkBreakTickerJob = null
    }

    private fun startPollingLoop() {
        if (samplingJob?.isActive == true) return
        samplingJob = serviceScope.launch {
            controller.runLoop()
        }
    }

    private fun stopPollingLoop() {
        samplingJob?.cancel()
        samplingJob = null
    }

    private fun resumeIfUnlocked() {
        if (activeStreakStartMillis == null) {
            activeStreakStartMillis = System.currentTimeMillis()
        }
        controller.onScreenUnlocked()
        val activeBreak = mobilityTracker.resumeActiveBreakSnapshot(currentPreferences.toMobilityConfig())
        if (activeBreak != null) {
            MonitorStateHolder.updateMobilityOnly(activeBreak)
            startWalkBreakTicker(activeBreak)
        }
        startPollingLoop()
        updatePersistentNotification()
    }

    private fun scheduleUnlockWatch() {
        if (unlockWatchJob?.isActive == true) return
        unlockWatchJob = serviceScope.launch {
            repeat(10) {
                delay(500L)
                if (!isInteractive()) return@launch
                if (isDeviceUnlocked()) {
                    resumeIfUnlocked()
                    return@launch
                }
            }
        }
    }

    private fun isAudioCallActive(): Boolean {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return when (audioManager.mode) {
            AudioManager.MODE_IN_CALL,
            AudioManager.MODE_IN_COMMUNICATION,
            AudioManager.MODE_RINGTONE -> true
            else -> false
        }
    }

    private fun isDndOrOutsideWorkSchedule(): Boolean {
        val prefs = currentPreferences
        if (prefs.respectAndroidDnd) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val filter = manager?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
            val dndActive = filter == NotificationManager.INTERRUPTION_FILTER_PRIORITY ||
                filter == NotificationManager.INTERRUPTION_FILTER_NONE ||
                filter == NotificationManager.INTERRUPTION_FILTER_ALARMS
            if (dndActive) return true
        }
        if (prefs.workDaysOnlyEnabled) {
            val cal = Calendar.getInstance()
            val calDay = cal.get(Calendar.DAY_OF_WEEK)
            val isoDay = when (calDay) {
                Calendar.MONDAY -> 1
                Calendar.TUESDAY -> 2
                Calendar.WEDNESDAY -> 3
                Calendar.THURSDAY -> 4
                Calendar.FRIDAY -> 5
                Calendar.SATURDAY -> 6
                else -> 7
            }
            val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val withinWork = WorkScheduleEvaluator.isWithinActiveWorkSchedule(
                enabled = true,
                isoDayOfWeek = isoDay,
                minuteOfDay = minuteOfDay,
                startMinute = prefs.workStartMinute,
                endMinute = prefs.workEndMinute
            )
            if (!withinWork) return true
        }
        return false
    }

    private fun isInteractive(): Boolean {
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        return powerManager?.isInteractive ?: true
    }

    private fun isDeviceUnlocked(): Boolean {
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isInteractive = powerManager?.isInteractive ?: true
        val isLocked = keyguardManager?.isKeyguardLocked ?: false
        return isInteractive && !isLocked
    }

    private fun registerScreenStateReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenStateReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    private fun unregisterScreenStateReceiverSafely() {
        if (!receiverRegistered) return
        receiverRegistered = false
        try {
            unregisterReceiver(screenStateReceiver)
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun ensureMonitoringChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(MONITORING_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                MONITORING_CHANNEL_ID,
                getString(R.string.notification_channel_monitoring_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_monitoring_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun updatePersistentNotification() {
        if (!MonitorStateHolder.state.value.isServiceRunning) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        manager.notify(NOTIFICATION_ID, buildPersistentNotification())
    }

    private fun buildPersistentNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, PostureMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val snapshot = MonitorStateHolder.state.value
        val contentText = when {
            snapshot.isAutoPaused -> getString(R.string.notification_monitoring_auto_pause_text)
            snapshot.evaluatorState == EvaluatorState.MANUAL_PAUSED ->
                getString(R.string.notification_monitoring_manual_pause_text)
            !controller.isScreenUnlocked ->
                getString(R.string.notification_monitoring_paused_text)
            else -> getString(R.string.notification_monitoring_text)
        }

        return NotificationCompat.Builder(this, MONITORING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_upright)
            .setContentTitle(getString(R.string.notification_monitoring_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .addAction(
                0,
                getString(R.string.notification_action_stop),
                stopIntent
            )
            .build()
    }

    companion object {
        const val MONITORING_CHANNEL_ID = "upright_monitoring"
        const val ACTION_STOP = "com.upright.action.STOP_MONITORING"
        const val ACTION_PAUSE_LYING_DOWN = "com.upright.action.PAUSE_LYING_DOWN_SERVICE"
        const val ACTION_RESUME_MANUAL_PAUSE = "com.upright.action.RESUME_MANUAL_PAUSE"
        const val ACTION_ENSURE_POLLING = "com.upright.action.ENSURE_POLLING"
        const val ACTION_MARK_WALKED = "com.upright.action.MARK_WALKED"
        const val ACTION_START_TEST_WALK_BREAK = "com.upright.action.START_TEST_WALK_BREAK"
        private const val NOTIFICATION_ID = 1001
        private const val LYING_DOWN_PAUSE_MILLIS = 60 * 60_000L

        fun start(context: Context) {
            val intent = Intent(context, PostureMonitorService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun ensurePolling(context: Context) {
            if (!MonitorStateHolder.state.value.isServiceRunning) return
            val intent = Intent(context, PostureMonitorService::class.java).apply {
                action = ACTION_ENSURE_POLLING
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PostureMonitorService::class.java))
        }

        fun pauseForLyingDown(context: Context) {
            if (!MonitorStateHolder.state.value.isServiceRunning) return
            val intent = Intent(context, PostureMonitorService::class.java).apply {
                action = ACTION_PAUSE_LYING_DOWN
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun resumeManualPause(context: Context) {
            if (!MonitorStateHolder.state.value.isServiceRunning) return
            val intent = Intent(context, PostureMonitorService::class.java).apply {
                action = ACTION_RESUME_MANUAL_PAUSE
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun markWalkedNow(context: Context) {
            if (!MonitorStateHolder.state.value.isServiceRunning) return
            val intent = Intent(context, PostureMonitorService::class.java).apply {
                action = ACTION_MARK_WALKED
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startTestWalkBreak(context: Context) {
            val intent = Intent(context, PostureMonitorService::class.java).apply {
                action = ACTION_START_TEST_WALK_BREAK
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
