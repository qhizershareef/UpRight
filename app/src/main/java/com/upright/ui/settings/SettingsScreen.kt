package com.upright.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.upright.BuildConfig
import com.upright.data.preferences.NudgeDeliveryMode
import com.upright.data.preferences.UserPreferences
import com.upright.domain.StrictnessLevel
import com.upright.ui.common.MinimalCard
import com.upright.ui.common.SectionOverline
import com.upright.ui.common.TimeFormatters
import com.upright.ui.common.UpRightBrandBadge
import com.upright.ui.theme.ThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    hasOverlayPermission: Boolean,
    hasActivityRecognitionPermission: Boolean,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onUpdateStrictnessLevel: (StrictnessLevel) -> Unit,
    onUpdateNeutralThreshold: (Float) -> Unit,
    onUpdateSamplingInterval: (Int) -> Unit,
    onUpdateNudgeTriggerSeconds: (Int) -> Unit,
    onUpdateAlertRatio: (Float) -> Unit,
    onUpdateCooldownMinutes: (Int) -> Unit,
    onUpdateWalkingRemindersEnabled: (Boolean) -> Unit,
    onUpdateSedentaryLimitMinutes: (Int) -> Unit,
    onUpdateWalkBreakMinutes: (Int) -> Unit,
    onUpdateEnforceWalkLockOverlay: (Boolean) -> Unit,
    onUpdateWalkDismissHoldSeconds: (Int) -> Unit,
    onUpdateEyeStrainRemindersEnabled: (Boolean) -> Unit,
    onUpdateLowLightAlertEnabled: (Boolean) -> Unit,
    onUpdatePauseDuringCalls: (Boolean) -> Unit,
    onUpdateRespectAndroidDnd: (Boolean) -> Unit,
    onUpdateWorkDaysSchedule: (Boolean, Int, Int) -> Unit,
    onUpdateHapticsEnabled: (Boolean) -> Unit,
    onUpdateNudgeDeliveryMode: (NudgeDeliveryMode) -> Unit,
    onUpdateAutoPauseSchedule: (Int?, Int?) -> Unit,
    onResetDefaults: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestActivityPermission: () -> Unit,
    onReopenOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }
    var editingStartTime by remember { mutableStateOf(false) }
    var editingEndTime by remember { mutableStateOf(false) }
    var editingWorkStart by remember { mutableStateOf(false) }
    var editingWorkEnd by remember { mutableStateOf(false) }

    val autoPauseEnabled =
        preferences.autoPauseStartMinute != null && preferences.autoPauseEndMinute != null
    val effectiveStart = preferences.autoPauseStartMinute ?: (22 * 60 + 30)
    val effectiveEnd = preferences.autoPauseEndMinute ?: (7 * 60)

    val config = preferences.toPostureConfig()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium
        )

        // 1. App Behavior Strictness
        MinimalCard(
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionOverline(text = "App Behavior Strictness")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StrictnessLevel.entries.forEach { level ->
                        FilterChip(
                            selected = preferences.strictnessLevel == level,
                            onClick = { onUpdateStrictnessLevel(level) },
                            label = { Text(level.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    text = preferences.strictnessLevel.summary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // 2. Appearance (Light / Dark / System)
        MinimalCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionOverline(text = "Appearance")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onUpdateThemeMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 3. Sleep & Quiet Hours
        MinimalCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sleep & Quiet Hours",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Excludes posture checks and walking breaks while sleeping",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoPauseEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                onUpdateAutoPauseSchedule(effectiveStart, effectiveEnd)
                            } else {
                                onUpdateAutoPauseSchedule(null, null)
                            }
                        }
                    )
                }

                if (autoPauseEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { editingStartTime = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sleep: ${TimeFormatters.formatMinuteOfDay(effectiveStart)}")
                        }
                        OutlinedButton(
                            onClick = { editingEndTime = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Wake: ${TimeFormatters.formatMinuteOfDay(effectiveEnd)}")
                        }
                    }
                }
            }
        }

        // 3b. Smart Context & Micro-Habits
        MinimalCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionOverline(text = "Smart Context & Micro-Habits")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pause During Calls",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Suppress posture nudges and break locks on active calls",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.pauseDuringCalls,
                        onCheckedChange = onUpdatePauseDuringCalls
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Respect Android Do Not Disturb",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Auto-pause nudges & breaks while DND is active",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.respectAndroidDnd,
                        onCheckedChange = onUpdateRespectAndroidDnd
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Workdays Only (Mon–Fri)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Limit monitoring to your work hours & pause weekends",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.workDaysOnlyEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateWorkDaysSchedule(
                                enabled,
                                preferences.workStartMinute,
                                preferences.workEndMinute
                            )
                        }
                    )
                }

                if (preferences.workDaysOnlyEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { editingWorkStart = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Start: ${TimeFormatters.formatMinuteOfDay(preferences.workStartMinute)}")
                        }
                        OutlinedButton(
                            onClick = { editingWorkEnd = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("End: ${TimeFormatters.formatMinuteOfDay(preferences.workEndMinute)}")
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "20-20-20 Eye-Strain Guard",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Gentle nudge after 20m of continuous screen use",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.eyeStrainRemindersEnabled,
                        onCheckedChange = onUpdateEyeStrainRemindersEnabled
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dark-Room Tilt Guard",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Notice sustained downward tilt in dim light (< 5 lux)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.lowLightAlertEnabled,
                        onCheckedChange = onUpdateLowLightAlertEnabled
                    )
                }
            }
        }

        // 4. Nudges & Permissions
        MinimalCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionOverline(text = "Nudges & Permissions")

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NudgeDeliveryMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.nudgeDeliveryMode == mode,
                            onClick = { onUpdateNudgeDeliveryMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Text(
                    text = preferences.nudgeDeliveryMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gentle Haptic Pulse",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Soft vibration pulse with each nudge",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.hapticsEnabled,
                        onCheckedChange = onUpdateHapticsEnabled
                    )
                }

                if (!hasOverlayPermission) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Floating Overlay permission off",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = onRequestOverlayPermission) {
                            Text("Enable")
                        }
                    }
                }

                if (!hasActivityRecognitionPermission) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Step counter (Physical Activity) off",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = onRequestActivityPermission) {
                            Text("Allow")
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "App Intro & Privacy Guide",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    TextButton(onClick = onReopenOnboarding) {
                        Text("Open Guide")
                    }
                }
            }
        }

        // 5. Collapsible Advanced Settings
        MinimalCard(onClick = { advancedExpanded = !advancedExpanded }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Advanced Settings",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (advancedExpanded) {
                                    "Customize timing, angles, and mobility limits"
                                } else {
                                    "Nudge at ${preferences.nudgeTriggerSeconds}s • ${preferences.neutralPitchThreshold.roundToInt()}° • Walk every ${preferences.sedentaryLimitMinutes}m"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (advancedExpanded) "Collapse" else "Expand"
                    )
                }

                AnimatedVisibility(visible = advancedExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionOverline(text = "Posture Engine")
                            TextButton(onClick = onResetDefaults) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Reset ${preferences.strictnessLevel.label}",
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }

                        SmoothPreferenceSlider(
                            title = "Periodic Nudge Timer (n seconds)",
                            subtitle = "Triggers after ${config.concerningCountThreshold} downward checks (${preferences.nudgeTriggerSeconds}s at ${preferences.samplingIntervalSeconds}s polling)",
                            persistedValue = preferences.nudgeTriggerSeconds.toFloat(),
                            range = 15f..300f,
                            stepSize = 5f,
                            formatValue = { "${it.roundToInt()}s" },
                            onCommit = { onUpdateNudgeTriggerSeconds(it.roundToInt()) }
                        )

                        SmoothPreferenceSlider(
                            title = "Neutral Angle Threshold",
                            subtitle = "Tilt below this angle counts as downward posture",
                            persistedValue = preferences.neutralPitchThreshold,
                            range = 15f..75f,
                            stepSize = 1f,
                            formatValue = { "${it.roundToInt()}°" },
                            onCommit = { onUpdateNeutralThreshold(it.roundToInt().toFloat()) }
                        )

                        Column {
                            Text(
                                text = "Sampling Interval",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(5, 10, 15).forEach { seconds ->
                                    FilterChip(
                                        selected = preferences.samplingIntervalSeconds == seconds,
                                        onClick = { onUpdateSamplingInterval(seconds) },
                                        label = { Text("Every ${seconds}s") }
                                    )
                                }
                            }
                        }

                        SmoothPreferenceSlider(
                            title = "Sliding Window Ratio",
                            subtitle = "Share of rolling window samples tilted down before nudging",
                            persistedValue = (preferences.alertRatioThreshold * 100f),
                            range = 50f..85f,
                            stepSize = 5f,
                            discreteTicks = 6,
                            formatValue = { "${it.roundToInt()}%" },
                            onCommit = { onUpdateAlertRatio((it.roundToInt() / 100f).coerceIn(0.4f, 0.9f)) }
                        )

                        SmoothPreferenceSlider(
                            title = "Nudge Cooldown",
                            subtitle = "Quiet pause after each nudge",
                            persistedValue = preferences.cooldownMinutes.toFloat(),
                            range = 1f..15f,
                            stepSize = 1f,
                            formatValue = { "${it.roundToInt()} min" },
                            onCommit = { onUpdateCooldownMinutes(it.roundToInt()) }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Walking & Mobility Breaks",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Track stationary duration and remind to walk",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.walkingRemindersEnabled,
                                onCheckedChange = onUpdateWalkingRemindersEnabled
                            )
                        }

                        if (preferences.walkingRemindersEnabled) {
                            SmoothPreferenceSlider(
                                title = "Stationary Limit",
                                subtitle = "Minutes without 25+ steps before triggering a walk break",
                                persistedValue = preferences.sedentaryLimitMinutes.toFloat(),
                                range = 15f..120f,
                                stepSize = 5f,
                                formatValue = { "${it.roundToInt()} min" },
                                onCommit = { onUpdateSedentaryLimitMinutes(it.roundToInt()) }
                            )

                            SmoothPreferenceSlider(
                                title = "Walk Break Duration",
                                subtitle = "Countdown length for each movement break",
                                persistedValue = preferences.walkBreakMinutes.toFloat(),
                                range = 1f..5f,
                                stepSize = 1f,
                                discreteTicks = 3,
                                formatValue = { "${it.roundToInt()} min" },
                                onCommit = { onUpdateWalkBreakMinutes(it.roundToInt()) }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Full-Screen Walk Break",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Cover the screen with countdown & guided stretches",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = preferences.enforceWalkLockOverlay,
                                    onCheckedChange = onUpdateEnforceWalkLockOverlay
                                )
                            }

                            if (preferences.enforceWalkLockOverlay) {
                                SmoothPreferenceSlider(
                                    title = "Early Dismiss Hold Time",
                                    subtitle = "Seconds to hold to unlock early (0s = tap to dismiss)",
                                    persistedValue = preferences.walkDismissHoldSeconds.toFloat(),
                                    range = 0f..15f,
                                    stepSize = 1f,
                                    formatValue = {
                                        val s = it.roundToInt()
                                        if (s <= 0) "Dismissible" else "Hold ${s}s"
                                    },
                                    onCommit = { onUpdateWalkDismissHoldSeconds(it.roundToInt()) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Version & Developer Info
        AboutDeveloperCard()
    }

    if (editingStartTime) {
        TimePickerDialog(
            title = "Select Sleep Start",
            initialMinuteOfDay = effectiveStart,
            onDismiss = { editingStartTime = false },
            onConfirm = { newMinute ->
                editingStartTime = false
                onUpdateAutoPauseSchedule(newMinute, effectiveEnd)
            }
        )
    }

    if (editingEndTime) {
        TimePickerDialog(
            title = "Select Wake Time",
            initialMinuteOfDay = effectiveEnd,
            onDismiss = { editingEndTime = false },
            onConfirm = { newMinute ->
                editingEndTime = false
                onUpdateAutoPauseSchedule(effectiveStart, newMinute)
            }
        )
    }

    if (editingWorkStart) {
        TimePickerDialog(
            title = "Workday Start",
            initialMinuteOfDay = preferences.workStartMinute,
            onDismiss = { editingWorkStart = false },
            onConfirm = { newMinute ->
                editingWorkStart = false
                onUpdateWorkDaysSchedule(true, newMinute, preferences.workEndMinute)
            }
        )
    }

    if (editingWorkEnd) {
        TimePickerDialog(
            title = "Workday End",
            initialMinuteOfDay = preferences.workEndMinute,
            onDismiss = { editingWorkEnd = false },
            onConfirm = { newMinute ->
                editingWorkEnd = false
                onUpdateWorkDaysSchedule(true, preferences.workStartMinute, newMinute)
            }
        )
    }
}

@Composable
private fun AboutDeveloperCard() {
    val uriHandler = LocalUriHandler.current

    MinimalCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionOverline(text = "About")

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UpRightBrandBadge(size = 40.dp, cornerRadius = 11.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "UpRight",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "MIT Open Source",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Text(
                text = "100% on-device posture & mobility awareness. Zero internet permission, zero analytics, zero background camera.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Developed by Qhizer Shareef",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "github.com/qhizershareef",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            uriHandler.openUri("https://github.com/qhizershareef/UpRight/releases/latest")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Latest Release")
                    Spacer(modifier = Modifier.size(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Open latest release on GitHub",
                        modifier = Modifier.size(16.dp)
                    )
                }

                OutlinedButton(
                    onClick = {
                        runCatching {
                            uriHandler.openUri("https://github.com/qhizershareef/")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("GitHub")
                    Spacer(modifier = Modifier.size(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Open GitHub profile",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SmoothPreferenceSlider(
    title: String,
    subtitle: String,
    persistedValue: Float,
    range: ClosedFloatingPointRange<Float>,
    stepSize: Float,
    discreteTicks: Int = 0,
    formatValue: (Float) -> String,
    onCommit: (Float) -> Unit
) {
    val clampedPersisted = persistedValue.coerceIn(range.start, range.endInclusive)
    var sliderPosition by remember { mutableFloatStateOf(clampedPersisted) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(clampedPersisted, isDragging) {
        if (!isDragging) {
            sliderPosition = clampedPersisted
        }
    }

    fun snapValue(raw: Float): Float {
        val stepsFromStart = ((raw - range.start) / stepSize).roundToInt()
        return (range.start + stepsFromStart * stepSize).coerceIn(range.start, range.endInclusive)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = formatValue(snapValue(sliderPosition)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalIconButton(
                onClick = {
                    val next = snapValue(sliderPosition - stepSize)
                    sliderPosition = next
                    onCommit(next)
                },
                enabled = snapValue(sliderPosition) > range.start,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease $title",
                    modifier = Modifier.size(18.dp)
                )
            }

            Slider(
                value = sliderPosition,
                onValueChange = { raw ->
                    isDragging = true
                    sliderPosition = raw.coerceIn(range.start, range.endInclusive)
                },
                onValueChangeFinished = {
                    val snapped = snapValue(sliderPosition)
                    sliderPosition = snapped
                    isDragging = false
                    onCommit(snapped)
                },
                valueRange = range,
                steps = discreteTicks,
                modifier = Modifier.weight(1f)
            )

            FilledTonalIconButton(
                onClick = {
                    val next = snapValue(sliderPosition + stepSize)
                    sliderPosition = next
                    onCommit(next)
                },
                enabled = snapValue(sliderPosition) < range.endInclusive,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase $title",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    title: String,
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val normalized = ((initialMinuteOfDay % 1440) + 1440) % 1440
    val state = rememberTimePickerState(
        initialHour = normalized / 60,
        initialMinute = normalized % 60
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
