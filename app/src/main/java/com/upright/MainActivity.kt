package com.upright

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.upright.ui.common.UpRightAmbientBackground
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.upright.service.LyingDownActionReceiver
import com.upright.service.MonitorStateHolder
import com.upright.service.OverlayToastManager
import com.upright.service.PostureMonitorService
import com.upright.ui.calibration.CalibrationScreen
import com.upright.ui.calibration.CalibrationViewModel
import com.upright.ui.common.TimeFormatters
import com.upright.ui.dashboard.DashboardScreen
import com.upright.ui.dashboard.DashboardViewModel
import com.upright.ui.onboarding.OnboardingScreen
import com.upright.ui.settings.SettingsScreen
import com.upright.ui.settings.SettingsViewModel
import com.upright.ui.stats.StatsScreen
import com.upright.ui.stats.StatsViewModel
import com.upright.ui.theme.UpRightTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppDestination(
    val label: String,
    val icon: ImageVector
) {
    DASHBOARD("Home", Icons.Rounded.Home),
    CALIBRATE("Calibrate", Icons.Rounded.Tune),
    STATS("Stats", Icons.Rounded.BarChart),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {

    private val appContainer by lazy { (application as UpRightApplication).container }

    private val dashboardViewModel: DashboardViewModel by viewModels {
        DashboardViewModel.Factory(
            preferencesRepository = appContainer.preferencesRepository,
            postureEventDao = appContainer.postureEventDao,
            pausePatternDao = appContainer.pausePatternDao,
            dailySummaryDao = appContainer.dailySummaryDao,
            patternAnalyzer = appContainer.patternAnalyzer,
            dispatchers = appContainer.dispatchers
        )
    }

    private val calibrationViewModel: CalibrationViewModel by viewModels {
        CalibrationViewModel.Factory(
            preferencesRepository = appContainer.preferencesRepository,
            dispatchers = appContainer.dispatchers
        )
    }

    private val statsViewModel: StatsViewModel by viewModels {
        StatsViewModel.Factory(
            postureEventDao = appContainer.postureEventDao,
            dailySummaryDao = appContainer.dailySummaryDao
        )
    }

    private val settingsViewModel: SettingsViewModel by viewModels {
        SettingsViewModel.Factory(
            preferencesRepository = appContainer.preferencesRepository,
            dispatchers = appContainer.dispatchers
        )
    }

    private lateinit var previewOverlayManager: OverlayToastManager
    private var currentTab: AppDestination = AppDestination.DASHBOARD
    private var startMonitoringAfterNotificationGrant = false
    private val exportStatusFlow = MutableStateFlow<String?>(null)

    private val exportCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            writeExportToUri(uri, label = "CSV") { statsViewModel.buildCsvExport() }
        }
    }

    private val exportJsonLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            writeExportToUri(uri, label = "JSON") { statsViewModel.buildJsonExport() }
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshPermissions()
        if (granted && startMonitoringAfterNotificationGrant) {
            dashboardViewModel.setMonitoringPreference(true)
            PostureMonitorService.start(this)
        }
        startMonitoringAfterNotificationGrant = false
    }

    private val activityRecognitionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissions()
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        calibrationViewModel.updateCameraPermission(granted)
        calibrationViewModel.setCameraHelperEnabled(granted)
    }

    private val overlaySettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        previewOverlayManager = OverlayToastManager(applicationContext, appContainer.dispatchers)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                val prefs = appContainer.preferencesRepository.preferencesFlow.first()
                if (prefs.isMonitoringEnabled && hasNotificationPermission()) {
                    if (MonitorStateHolder.state.value.isServiceRunning) {
                        PostureMonitorService.ensurePolling(this@MainActivity)
                    } else {
                        PostureMonitorService.start(this@MainActivity)
                    }
                }
            }
        }

        setContent {
            var currentDestination by rememberSaveable { mutableStateOf(AppDestination.DASHBOARD) }
            currentTab = currentDestination

            val dashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
            val calibrationState by calibrationViewModel.uiState.collectAsStateWithLifecycle()
            val statsState by statsViewModel.uiState.collectAsStateWithLifecycle()
            val settingsState by settingsViewModel.preferences.collectAsStateWithLifecycle()
            val exportStatusMessage by exportStatusFlow.collectAsStateWithLifecycle()
            val coroutineScope = rememberCoroutineScope()

            LaunchedEffect(currentDestination, settingsState.hasCompletedOnboarding) {
                if (settingsState.hasCompletedOnboarding && currentDestination == AppDestination.DASHBOARD) {
                    dashboardViewModel.startForegroundPreview(appContainer.sensorSampler)
                } else {
                    dashboardViewModel.stopForegroundPreview()
                }

                if (settingsState.hasCompletedOnboarding && currentDestination == AppDestination.CALIBRATE) {
                    calibrationViewModel.startSampling(appContainer.sensorSampler)
                } else {
                    calibrationViewModel.stopSampling()
                }
            }

            UpRightTheme(themeMode = settingsState.themeMode) {
                if (!settingsState.hasCompletedOnboarding) {
                    OnboardingScreen(
                        hasNotificationPermission = dashboardState.hasNotificationPermission,
                        hasOverlayPermission = dashboardState.hasOverlayPermission,
                        hasActivityRecognitionPermission = dashboardState.hasActivityRecognitionPermission,
                        initialWalkingEnabled = settingsState.walkingRemindersEnabled,
                        initialPauseDuringCalls = settingsState.pauseDuringCalls,
                        initialRespectDnd = settingsState.respectAndroidDnd,
                        onRequestNotificationPermission = {
                            requestNotificationPermission(startMonitoringAfterGrant = false)
                        },
                        onRequestOverlayPermission = { openOverlayPermissionSettings() },
                        onRequestActivityPermission = { requestActivityRecognitionPermission() },
                        onToggleWalkingEnabled = settingsViewModel::updateWalkingRemindersEnabled,
                        onTogglePauseDuringCalls = settingsViewModel::updatePauseDuringCalls,
                        onToggleRespectDnd = settingsViewModel::updateRespectAndroidDnd,
                        onCompleteWithProfile = { age, lifestyle, gender, recommendedStrictness, stepGoal ->
                            coroutineScope.launch(appContainer.dispatchers.io) {
                                appContainer.preferencesRepository.saveLocalProfileAndApplyPreset(
                                    ageBracket = age,
                                    lifestyleType = lifestyle,
                                    gender = gender,
                                    recommendedStrictness = recommendedStrictness,
                                    recommendedStepGoal = stepGoal
                                )
                                appContainer.preferencesRepository.setOnboardingCompleted(true)
                            }
                        },
                        onSkipOnboarding = {
                            coroutineScope.launch(appContainer.dispatchers.io) {
                                appContainer.preferencesRepository.setOnboardingCompleted(true)
                            }
                        }
                    )
                } else {
                    UpRightAmbientBackground {
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = Color.Transparent,
                            bottomBar = {
                                val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                                val glassFill = if (isDark) {
                                    Color(0xFF13201E).copy(alpha = 0.86f)
                                } else {
                                    Color.White.copy(alpha = 0.86f)
                                }
                                val topSpecular = if (isDark) {
                                    Color.White.copy(alpha = 0.16f)
                                } else {
                                    Color.White.copy(alpha = 0.90f)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(28.dp),
                                        color = glassFill,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        shadowElevation = if (isDark) 0.dp else 6.dp,
                                        border = BorderStroke(
                                            width = 1.dp,
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    topSpecular,
                                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                                )
                                            )
                                        )
                                    ) {
                                        NavigationBar(
                                            containerColor = Color.Transparent,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            tonalElevation = 0.dp,
                                            windowInsets = WindowInsets(0)
                                        ) {
                                            AppDestination.entries.forEach { destination ->
                                                NavigationBarItem(
                                                    selected = currentDestination == destination,
                                                    onClick = { currentDestination = destination },
                                                    icon = {
                                                        Icon(
                                                            imageVector = destination.icon,
                                                            contentDescription = destination.label
                                                        )
                                                    },
                                                    label = { Text(destination.label) },
                                                    colors = NavigationBarItemDefaults.colors(
                                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                        when (currentDestination) {
                            AppDestination.DASHBOARD -> DashboardScreen(
                                uiState = dashboardState,
                                onToggleMonitoring = { enable -> handleMonitoringToggle(enable) },
                                onPauseLyingDown = {
                                    coroutineScope.launch(appContainer.dispatchers.io) {
                                        LyingDownActionReceiver.recordLyingDownPauseAndNotifyService(
                                            context = applicationContext,
                                            container = appContainer,
                                            averagePitchDegrees = dashboardState.livePitchDegrees ?: 0f
                                        )
                                    }
                                },
                                onResumeManualPause = {
                                    PostureMonitorService.resumeManualPause(this@MainActivity)
                                },
                                onMarkWalkedNow = {
                                    PostureMonitorService.markWalkedNow(this@MainActivity)
                                },
                                onTestWalkBreak = {
                                    PostureMonitorService.startTestWalkBreak(this@MainActivity)
                                },
                                onAcceptAutoPauseSuggestion = { suggestion ->
                                    dashboardViewModel.acceptAutoPauseSuggestion(suggestion)
                                },
                                onDismissAutoPauseSuggestion = { suggestion ->
                                    dashboardViewModel.dismissAutoPauseSuggestion(suggestion)
                                },
                                onOpenCalibration = { currentDestination = AppDestination.CALIBRATE },
                                onOpenStats = { currentDestination = AppDestination.STATS },
                                onOpenSettings = { currentDestination = AppDestination.SETTINGS },
                                onRequestNotificationPermission = {
                                    requestNotificationPermission(startMonitoringAfterGrant = false)
                                },
                                onRequestOverlayPermission = { openOverlayPermissionSettings() },
                                onRequestActivityPermission = { requestActivityRecognitionPermission() },
                                onPreviewNudge = {
                                    previewOverlayManager.showPostureNudge(
                                        message = getString(R.string.nudge_posture_check),
                                        hapticsEnabled = settingsState.hapticsEnabled,
                                        deliveryMode = settingsState.nudgeDeliveryMode
                                    )
                                },
                                onDismissHomeGuide = {
                                    dashboardViewModel.dismissHomeGuide()
                                },
                                modifier = Modifier.padding(innerPadding)
                            )

                            AppDestination.CALIBRATE -> CalibrationScreen(
                                uiState = calibrationState,
                                onCaptureNeutralAngle = {
                                    calibrationViewModel.captureCurrentAsNeutral()
                                },
                                onResetDefault = {
                                    calibrationViewModel.resetToDefault()
                                },
                                onToggleCameraHelper = { enabled ->
                                    handleCameraHelperToggle(enabled)
                                },
                                onHeadPitchUpdated = { headPitch ->
                                    calibrationViewModel.updateDetectedHeadPitch(headPitch)
                                },
                                modifier = Modifier.padding(innerPadding)
                            )

                            AppDestination.STATS -> StatsScreen(
                                uiState = statsState,
                                onSelectDay = statsViewModel::selectDay,
                                onSelectFilter = statsViewModel::selectFilter,
                                onToggleShowAllDays = statsViewModel::toggleShowAllDays,
                                onExportCsv = {
                                    exportCsvLauncher.launch(
                                        "upright-summary-${TimeFormatters.dayKeyFor()}.csv"
                                    )
                                },
                                onExportJson = {
                                    exportJsonLauncher.launch(
                                        "upright-backup-${TimeFormatters.dayKeyFor()}.json"
                                    )
                                },
                                exportStatusMessage = exportStatusMessage,
                                modifier = Modifier.padding(innerPadding)
                            )

                            AppDestination.SETTINGS -> SettingsScreen(
                                preferences = settingsState,
                                hasOverlayPermission = dashboardState.hasOverlayPermission,
                                hasActivityRecognitionPermission = dashboardState.hasActivityRecognitionPermission,
                                onUpdateThemeMode = settingsViewModel::updateThemeMode,
                                onUpdateStrictnessLevel = settingsViewModel::updateStrictnessLevel,
                                onUpdateNeutralThreshold = settingsViewModel::updateNeutralThreshold,
                                onUpdateSamplingInterval = settingsViewModel::updateSamplingInterval,
                                onUpdateNudgeTriggerSeconds = settingsViewModel::updateNudgeTriggerSeconds,
                                onUpdateAlertRatio = settingsViewModel::updateAlertRatio,
                                onUpdateCooldownMinutes = settingsViewModel::updateCooldownMinutes,
                                onUpdateWalkingRemindersEnabled = settingsViewModel::updateWalkingRemindersEnabled,
                                onUpdateSedentaryLimitMinutes = settingsViewModel::updateSedentaryLimitMinutes,
                                onUpdateWalkBreakMinutes = settingsViewModel::updateWalkBreakMinutes,
                                onUpdateEnforceWalkLockOverlay = settingsViewModel::updateEnforceWalkLockOverlay,
                                onUpdateWalkDismissHoldSeconds = settingsViewModel::updateWalkDismissHoldSeconds,
                                onUpdateEyeStrainRemindersEnabled = settingsViewModel::updateEyeStrainRemindersEnabled,
                                onUpdateLowLightAlertEnabled = settingsViewModel::updateLowLightAlertEnabled,
                                onUpdatePauseDuringCalls = settingsViewModel::updatePauseDuringCalls,
                                onUpdateRespectAndroidDnd = settingsViewModel::updateRespectAndroidDnd,
                                onUpdateWorkDaysSchedule = settingsViewModel::updateWorkDaysSchedule,
                                onUpdateHapticsEnabled = settingsViewModel::updateHapticsEnabled,
                                onUpdateNudgeDeliveryMode = settingsViewModel::updateNudgeDeliveryMode,
                                onUpdateAutoPauseSchedule = settingsViewModel::updateAutoPauseSchedule,
                                onResetDefaults = settingsViewModel::resetDetectionDefaults,
                                onRequestOverlayPermission = { openOverlayPermissionSettings() },
                                onRequestActivityPermission = { requestActivityRecognitionPermission() },
                                onReopenOnboarding = settingsViewModel::reopenOnboarding,
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                    }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
        calibrationViewModel.updateCameraPermission(hasCameraPermission())
        when (currentTab) {
            AppDestination.DASHBOARD -> dashboardViewModel.startForegroundPreview(appContainer.sensorSampler)
            AppDestination.CALIBRATE -> calibrationViewModel.startSampling(appContainer.sensorSampler)
            else -> Unit
        }
    }

    override fun onPause() {
        dashboardViewModel.stopForegroundPreview()
        calibrationViewModel.stopSampling()
        super.onPause()
    }

    override fun onDestroy() {
        previewOverlayManager.cleanup()
        super.onDestroy()
    }

    private fun handleMonitoringToggle(enable: Boolean) {
        if (!enable) {
            dashboardViewModel.setMonitoringPreference(false)
            PostureMonitorService.stop(this)
            return
        }
        if (hasNotificationPermission()) {
            dashboardViewModel.setMonitoringPreference(true)
            PostureMonitorService.start(this)
        } else {
            requestNotificationPermission(startMonitoringAfterGrant = true)
        }
    }

    private fun handleCameraHelperToggle(enable: Boolean) {
        if (!enable) {
            calibrationViewModel.setCameraHelperEnabled(false)
            return
        }
        if (hasCameraPermission()) {
            calibrationViewModel.updateCameraPermission(true)
            calibrationViewModel.setCameraHelperEnabled(true)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun refreshPermissions() {
        dashboardViewModel.updatePermissionStatus(
            hasNotificationPermission = hasNotificationPermission(),
            hasOverlayPermission = Settings.canDrawOverlays(this),
            hasActivityRecognitionPermission = hasActivityRecognitionPermission()
        )
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun hasActivityRecognitionPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestNotificationPermission(startMonitoringAfterGrant: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            startMonitoringAfterNotificationGrant = startMonitoringAfterGrant
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun requestActivityRecognitionPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            activityRecognitionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }

    private fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        overlaySettingsLauncher.launch(intent)
    }

    private fun writeExportToUri(
        uri: Uri,
        label: String,
        contentProducer: suspend () -> String
    ) {
        lifecycleScope.launch(appContainer.dispatchers.io) {
            val message = runCatching {
                val payload = contentProducer()
                contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(payload.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open destination file")
                "Saved local $label backup cleanly"
            }.getOrElse { err ->
                "Export failed: ${err.localizedMessage ?: "unknown error"}"
            }
            withContext(appContainer.dispatchers.main) {
                exportStatusFlow.value = message
            }
        }
    }
}
