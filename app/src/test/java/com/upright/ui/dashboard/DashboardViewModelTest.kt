package com.upright.ui.dashboard

import com.upright.data.preferences.UserPreferences
import com.upright.domain.DispatcherProvider
import com.upright.domain.EvaluatorState
import com.upright.domain.GravityVector
import com.upright.domain.SampleClassification
import com.upright.domain.SensorMath
import com.upright.service.MonitorSnapshot
import com.upright.service.PostureSensorSampler
import com.upright.service.SensorSample
import com.upright.service.SensorSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private val mainDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `uiState reflects service telemetry and threshold config when monitoring is active`() = runTest(mainDispatcher) {
        val dispatchers = object : DispatcherProvider {
            override val main: CoroutineDispatcher = mainDispatcher
            override val io: CoroutineDispatcher = mainDispatcher
            override val default: CoroutineDispatcher = mainDispatcher
        }

        val monitorFlow = MutableStateFlow(MonitorSnapshot())
        val viewModel = DashboardViewModel(
            monitorStateFlow = monitorFlow,
            preferencesFlow = flowOf(
                UserPreferences(
                    neutralPitchThreshold = 45f,
                    samplingIntervalSeconds = 5,
                    nudgeTriggerSeconds = 30,
                    alertRatioThreshold = 0.50f
                )
            ),
            dispatchers = dispatchers,
            timeProvider = { 10_000L }
        )
        val collectJob = backgroundScope.launch(mainDispatcher) {
            viewModel.uiState.collect()
        }

        val sample = SensorSample(
            gravity = GravityVector(0f, 4.0f, 8.9f),
            pitchDegrees = 24.2f,
            isLandscape = false,
            source = SensorSource.ROTATION_VECTOR
        )
        monitorFlow.value = MonitorSnapshot(
            isServiceRunning = true,
            evaluatorState = EvaluatorState.COOLDOWN,
            cooldownUntilMillis = 42_000L,
            latestPitchDegrees = sample.pitchDegrees,
            latestClassification = SampleClassification.CONCERNING,
            sensorSource = sample.source,
            concerningCount = 5,
            concerningThreshold = 6,
            windowCapacity = 12,
            currentActiveSessionMinutes = 18
        )

        val state = viewModel.uiState.value
        assertTrue(state.isMonitoringActive)
        assertEquals(24.2f, state.livePitchDegrees!!, 0.01f)
        assertEquals(SampleClassification.CONCERNING, state.latestClassification)
        assertEquals(5, state.concerningCount)
        assertEquals(6, state.concerningThreshold)
        assertEquals(32, state.cooldownRemainingSeconds)
        assertEquals(18, state.longestSessionMinutes)
        assertEquals(45f, state.neutralThresholdDegrees, 0.01f)

        collectJob.cancel()
    }

    @Test
    fun `foreground preview updates live pitch even when monitoring service is active`() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = object : DispatcherProvider {
            override val main: CoroutineDispatcher = testDispatcher
            override val io: CoroutineDispatcher = testDispatcher
            override val default: CoroutineDispatcher = testDispatcher
        }

        val monitorFlow = MutableStateFlow(
            MonitorSnapshot(
                isServiceRunning = true,
                evaluatorState = EvaluatorState.MONITORING,
                latestPitchDegrees = 20.0f
            )
        )
        val viewModel = DashboardViewModel(
            monitorStateFlow = monitorFlow,
            preferencesFlow = flowOf(UserPreferences()),
            dispatchers = dispatchers
        )
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        val gravity = GravityVector(0f, 8.5f, 4.9f)
        val sampler = object : PostureSensorSampler {
            override suspend fun sample(includeAmbientLight: Boolean): SensorSample = SensorSample(
                gravity = gravity,
                pitchDegrees = SensorMath.calculatePitchDegrees(gravity),
                isLandscape = false,
                source = SensorSource.GRAVITY
            )
        }

        viewModel.startForegroundPreview(sampler, intervalMillis = 500L)
        runCurrent()

        val activeState = viewModel.uiState.value
        assertTrue(activeState.isLivePreviewActive)
        assertNotNull(activeState.livePitchDegrees)
        assertTrue(activeState.livePitchDegrees!! > 55f)
        assertEquals(SampleClassification.GOOD, activeState.latestClassification)

        viewModel.stopForegroundPreview()
        advanceTimeBy(100L)
        runCurrent()
        assertFalse(viewModel.uiState.value.isLivePreviewActive)

        collectJob.cancel()
    }

    @Test
    fun `permission updates propagate to uiState`() = runTest(mainDispatcher) {
        val dispatchers = object : DispatcherProvider {
            override val main: CoroutineDispatcher = mainDispatcher
            override val io: CoroutineDispatcher = mainDispatcher
            override val default: CoroutineDispatcher = mainDispatcher
        }

        val monitorFlow = MutableStateFlow(MonitorSnapshot())
        val viewModel = DashboardViewModel(
            monitorStateFlow = monitorFlow,
            preferencesFlow = flowOf(UserPreferences()),
            dispatchers = dispatchers
        )
        val collectJob = backgroundScope.launch(mainDispatcher) {
            viewModel.uiState.collect()
        }

        viewModel.updatePermissionStatus(
            hasNotificationPermission = false,
            hasOverlayPermission = true
        )

        val state = viewModel.uiState.value
        assertFalse(state.hasNotificationPermission)
        assertTrue(state.hasOverlayPermission)

        collectJob.cancel()
    }
}
