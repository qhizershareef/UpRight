package com.upright.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.upright.domain.AutoPauseSuggestion
import com.upright.domain.EvaluatorState
import com.upright.domain.IgnoreReason
import com.upright.domain.SampleClassification
import com.upright.domain.StrictnessLevel
import com.upright.ui.common.MinimalCard
import com.upright.ui.common.SectionOverline
import com.upright.ui.common.StatusDotPill
import com.upright.ui.common.SubtleGlassCard
import com.upright.ui.common.TimeFormatters
import com.upright.ui.common.UpRightBrandBadge
import com.upright.ui.theme.UpRightSemanticColors
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onToggleMonitoring: (Boolean) -> Unit,
    onPauseLyingDown: () -> Unit,
    onResumeManualPause: () -> Unit,
    onMarkWalkedNow: () -> Unit,
    onTestWalkBreak: () -> Unit,
    onAcceptAutoPauseSuggestion: (AutoPauseSuggestion) -> Unit,
    onDismissAutoPauseSuggestion: (AutoPauseSuggestion) -> Unit,
    onOpenCalibration: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestActivityPermission: () -> Unit,
    onPreviewNudge: () -> Unit,
    onDismissHomeGuide: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        DashboardHeader(
            uiState = uiState,
            onOpenSettings = onOpenSettings
        )

        AnimatedVisibility(visible = !uiState.hasSeenHomeGuide) {
            HomeFeatureGuideCard(onDismiss = onDismissHomeGuide)
        }

        MonitoringHeroCard(
            uiState = uiState,
            onToggleMonitoring = onToggleMonitoring,
            onPauseLyingDown = onPauseLyingDown,
            onResumeManualPause = onResumeManualPause
        )

        AnimatedVisibility(visible = uiState.autoPauseSuggestion != null) {
            uiState.autoPauseSuggestion?.let { suggestion ->
                AutoPauseSuggestionCard(
                    suggestion = suggestion,
                    onAccept = { onAcceptAutoPauseSuggestion(suggestion) },
                    onDismiss = { onDismissAutoPauseSuggestion(suggestion) }
                )
            }
        }

        LivePitchCard(
            uiState = uiState,
            onOpenCalibration = onOpenCalibration,
            onPreviewNudge = onPreviewNudge
        )

        if (uiState.walkingRemindersEnabled) {
            MobilityBreakCard(
                uiState = uiState,
                onMarkWalkedNow = onMarkWalkedNow,
                onTestWalkBreak = onTestWalkBreak
            )
        }

        DailySnapshotRow(
            uiState = uiState,
            onOpenStats = onOpenStats
        )

        if (!uiState.hasNotificationPermission ||
            !uiState.hasOverlayPermission ||
            (uiState.walkingRemindersEnabled && !uiState.hasActivityRecognitionPermission)
        ) {
            PermissionsCard(
                hasNotificationPermission = uiState.hasNotificationPermission,
                hasOverlayPermission = uiState.hasOverlayPermission,
                hasActivityRecognitionPermission = uiState.hasActivityRecognitionPermission,
                showActivityPermission = uiState.walkingRemindersEnabled,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onRequestOverlayPermission = onRequestOverlayPermission,
                onRequestActivityPermission = onRequestActivityPermission
            )
        }

        PrivacyBadgeFooter()
    }
}

@Composable
private fun DashboardHeader(
    uiState: DashboardUiState,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UpRightBrandBadge(size = 42.dp, cornerRadius = 12.dp)
            Column {
                Text(
                    text = "UpRight",
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1
                )
                Text(
                    text = "Stay Up & Right • On-device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = "${uiState.strictnessLevel.label} Mode",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
            val startMin = uiState.autoPauseStartMinute
            val endMin = uiState.autoPauseEndMinute
            if (startMin != null && endMin != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${TimeFormatters.formatMinuteOfDay(startMin)}–${TimeFormatters.formatMinuteOfDay(endMin)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonitoringHeroCard(
    uiState: DashboardUiState,
    onToggleMonitoring: (Boolean) -> Unit,
    onPauseLyingDown: () -> Unit,
    onResumeManualPause: () -> Unit
) {
    val activeAccent = if (uiState.isMonitoringActive && !uiState.isAutoPaused) {
        MaterialTheme.colorScheme.primary
    } else {
        null
    }

    SubtleGlassCard(
        accentBlendColor = activeAccent,
        borderHighlightColor = activeAccent?.copy(alpha = 0.45f),
        cornerRadius = 24.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            !uiState.isMonitoringActive -> "Monitoring Paused"
                            uiState.isAutoPaused -> "Sleep Hours Active"
                            uiState.evaluatorState == EvaluatorState.MANUAL_PAUSED -> "Paused for Lying Down"
                            uiState.evaluatorState == EvaluatorState.COOLDOWN -> "Cooldown Active"
                            else -> "Monitoring Active"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = statusSubtitle(uiState),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = uiState.isMonitoringActive,
                    onCheckedChange = onToggleMonitoring
                )
            }

            if (uiState.isMonitoringActive) {
                if (uiState.evaluatorState == EvaluatorState.MANUAL_PAUSED && !uiState.isAutoPaused) {
                    FilledTonalButton(
                        onClick = onResumeManualPause,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Resume Checks Now")
                    }
                } else if (!uiState.isAutoPaused) {
                    OutlinedButton(
                        onClick = onPauseLyingDown,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("I'm Lying Down • Pause 1 hr")
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePitchCard(
    uiState: DashboardUiState,
    onOpenCalibration: () -> Unit,
    onPreviewNudge: () -> Unit
) {
    val goodColor = UpRightSemanticColors.goodColor()
    val warnColor = UpRightSemanticColors.warningColor()

    val statusColor = when (uiState.latestClassification) {
        SampleClassification.GOOD -> goodColor
        SampleClassification.CONCERNING -> warnColor
        SampleClassification.IGNORED, null -> MaterialTheme.colorScheme.outline
    }

    SubtleGlassCard(cornerRadius = 24.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionOverline(text = "Live Phone Tilt")
                StatusDotPill(
                    label = classificationLabel(uiState),
                    dotColor = statusColor
                )
            }

            LiveGaugeReadout(
                pitchDegrees = uiState.livePitchDegrees,
                thresholdDegrees = uiState.neutralThresholdDegrees,
                accentColor = statusColor
            )

            Text(
                text = "Target ${uiState.neutralThresholdDegrees.toInt()}° • Poll ${uiState.samplingIntervalSeconds}s • ${uiState.nudgeDeliveryMode.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (uiState.isMonitoringActive) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val triggerTarget = uiState.concerningThreshold.coerceAtLeast(1)
                    val progress = (uiState.concerningCount.toFloat() / triggerTarget.toFloat()).coerceIn(0f, 1f)
                    val remainingSamples = (triggerTarget - uiState.concerningCount).coerceAtLeast(0)
                    val approxSecondsLeft = remainingSamples * uiState.samplingIntervalSeconds

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (uiState.evaluatorState == EvaluatorState.COOLDOWN) {
                                "Cooldown (${uiState.cooldownRemainingSeconds}s remaining)"
                            } else {
                                "Nudge trigger progress"
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "${uiState.concerningCount} / $triggerTarget (~${approxSecondsLeft}s)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp),
                        strokeCap = StrokeCap.Round
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = serviceCheckSummary(uiState),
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
                    onClick = onOpenCalibration,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Calibrate")
                }
                FilledTonalButton(
                    onClick = onPreviewNudge,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Nudge")
                }
            }
        }
    }
}

/**
 * Isolated sub-composable so fast foreground pitch updates only recompose the gauge and readout.
 */
@Composable
private fun LiveGaugeReadout(
    pitchDegrees: Float?,
    thresholdDegrees: Float,
    accentColor: Color
) {
    val animatedPitch by animateFloatAsState(
        targetValue = (pitchDegrees ?: 0f).coerceIn(0f, 90f),
        animationSpec = tween(durationMillis = 200),
        label = "pitchAnimation"
    )
    PitchArcGauge(
        pitchDegrees = animatedPitch,
        thresholdDegrees = thresholdDegrees,
        accentColor = accentColor
    )
    Text(
        text = if (pitchDegrees != null) {
            String.format(Locale.US, "%.1f°", pitchDegrees)
        } else {
            "—°"
        },
        style = MaterialTheme.typography.displaySmall
    )
}

@Composable
private fun MobilityBreakCard(
    uiState: DashboardUiState,
    onMarkWalkedNow: () -> Unit,
    onTestWalkBreak: () -> Unit
) {
    val limitMinutes = uiState.sedentaryLimitMinutes.coerceAtLeast(1)
    val limitSeconds = limitMinutes * 60
    val progress = (uiState.sedentaryElapsedSeconds.toFloat() / limitSeconds.toFloat()).coerceIn(0f, 1f)
    val enforcesLock = uiState.enforceWalkLockOverlay
    val dismissLabel = if (uiState.walkDismissHoldSeconds <= 0) {
        "Dismissible"
    } else {
        "Hold ${uiState.walkDismissHoldSeconds}s"
    }
    val elapsedMins = uiState.sedentaryElapsedSeconds / 60
    val elapsedRemSecs = uiState.sedentaryElapsedSeconds % 60
    val elapsedFormatted = if (elapsedMins == 0) "${elapsedRemSecs}s" else "${elapsedMins}m ${elapsedRemSecs}s"

    SubtleGlassCard(cornerRadius = 24.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    SectionOverline(text = "Mobility & Walk Breaks")
                }
                StatusDotPill(
                    label = when {
                        uiState.isWalkBreakActive -> "Break Active"
                        uiState.isAutoPaused -> "Sleep Paused"
                        enforcesLock -> "Break ($dismissLabel)"
                        else -> "Nudge Only"
                    },
                    dotColor = if (uiState.isWalkBreakActive) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.primary
                )
            }

            if (uiState.isWalkBreakActive) {
                val mins = uiState.walkBreakRemainingSeconds / 60
                val secs = uiState.walkBreakRemainingSeconds % 60
                Text(
                    text = String.format(
                        Locale.US,
                        "Walk break: %02d:%02d left • %d / %d steps",
                        mins,
                        secs,
                        uiState.walkBreakStepsWalked,
                        uiState.walkBreakStepGoal
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (uiState.isMonitoringActive) "Stationary duration" else "Enable monitoring to track",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = "$elapsedFormatted / ${limitMinutes}m",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp),
                    strokeCap = StrokeCap.Round
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Daily steps accounted",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(Locale.US, "%,d steps", uiState.stepsObservedToday),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    text = when {
                        !uiState.hasActivityRecognitionPermission ->
                            "Step counter off—allow Physical Activity below so walking auto-resets this timer."
                        enforcesLock && uiState.walkDismissHoldSeconds <= 0 ->
                            "Walk 25+ steps to reset automatically, or a dismissible break screen opens after ${limitMinutes}m."
                        enforcesLock ->
                            "Walk 25+ steps to reset automatically, or UpRight opens a timed break after ${limitMinutes}m (Hold ${uiState.walkDismissHoldSeconds}s to unlock)."
                        else ->
                            "Sends a gentle walk reminder after ${limitMinutes}m without covering the screen."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onMarkWalkedNow,
                    enabled = uiState.isMonitoringActive,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("I Just Walked")
                }
                FilledTonalButton(
                    onClick = onTestWalkBreak,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Test Break")
                }
            }
        }
    }
}

@Composable
private fun AutoPauseSuggestionCard(
    suggestion: AutoPauseSuggestion,
    onAccept: () -> Unit,
    onDismiss: () -> Unit
) {
    val startLabel = TimeFormatters.formatMinuteOfDay(suggestion.suggestedStartMinute)
    val endLabel = TimeFormatters.formatMinuteOfDay(suggestion.suggestedEndMinute)

    MinimalCard(
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Recurring Bedtime Pattern",
                    style = MaterialTheme.typography.titleSmall
                )
            }

            Text(
                text = "You paused posture checks around $startLabel on ${suggestion.matchingDaysCount} recent days. Auto-pause daily from $startLabel to $endLabel?",
                style = MaterialTheme.typography.bodySmall
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Not now")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = onAccept, shape = RoundedCornerShape(12.dp)) {
                    Text("Enable Sleep Hours")
                }
            }
        }
    }
}

@Composable
fun PitchArcGauge(
    pitchDegrees: Float,
    thresholdDegrees: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val clampedPitch = pitchDegrees.coerceIn(0f, 90f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val thresholdColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier.size(180.dp, 104.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 14.dp.toPx()
            val center = Offset(size.width / 2f, size.height - strokeWidth / 2f)

            drawArc(
                color = trackColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            val pitchSweep = (clampedPitch / 90f) * 180f
            drawArc(
                color = accentColor,
                startAngle = 180f,
                sweepAngle = pitchSweep,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            val markerAngleRad = Math.toRadians(
                (180f + (thresholdDegrees.coerceIn(0f, 90f) / 90f) * 180f).toDouble()
            )
            val innerR = (size.width / 2f) - strokeWidth * 1.4f
            val outerR = (size.width / 2f) - strokeWidth * 0.05f
            val start = Offset(
                center.x + (innerR * cos(markerAngleRad)).toFloat(),
                center.y + (innerR * sin(markerAngleRad)).toFloat()
            )
            val end = Offset(
                center.x + (outerR * cos(markerAngleRad)).toFloat(),
                center.y + (outerR * sin(markerAngleRad)).toFloat()
            )
            drawLine(
                color = thresholdColor,
                start = start,
                end = end,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun DailySnapshotRow(
    uiState: DashboardUiState,
    onOpenStats: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SnapshotStatCard(
            title = "Score",
            value = uiState.upRightScoreToday?.toString() ?: "—",
            onClick = onOpenStats,
            modifier = Modifier.weight(1f)
        )
        SnapshotStatCard(
            title = "Nudges",
            value = uiState.alertCountToday.toString(),
            onClick = onOpenStats,
            modifier = Modifier.weight(1f)
        )
        SnapshotStatCard(
            title = "Walks",
            value = uiState.walkBreaksToday.toString(),
            onClick = onOpenStats,
            modifier = Modifier.weight(1f)
        )
        SnapshotStatCard(
            title = "Streak",
            value = "${uiState.longestSessionMinutes}m",
            onClick = onOpenStats,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SnapshotStatCard(
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    MinimalCard(onClick = onClick, modifier = modifier, cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionsCard(
    hasNotificationPermission: Boolean,
    hasOverlayPermission: Boolean,
    hasActivityRecognitionPermission: Boolean,
    showActivityPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestActivityPermission: () -> Unit
) {
    MinimalCard(
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionOverline(text = "Recommended Permissions")

            if (!hasNotificationPermission) {
                Text(
                    text = "Allow notifications so UpRight can run its background service and lying-down prompts.",
                    style = MaterialTheme.typography.bodySmall
                )
                Button(onClick = onRequestNotificationPermission, shape = RoundedCornerShape(12.dp)) {
                    Text("Allow Notifications")
                }
            }

            if (!hasOverlayPermission) {
                Text(
                    text = "Allow floating overlay for toast pills and timed walk-break screens.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = onRequestOverlayPermission, shape = RoundedCornerShape(12.dp)) {
                    Text("Allow Floating Overlay")
                }
            }

            if (showActivityPermission && !hasActivityRecognitionPermission) {
                Text(
                    text = "Allow Physical Activity so UpRight can read your hardware step counter to auto-reset walking reminders.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(onClick = onRequestActivityPermission, shape = RoundedCornerShape(12.dp)) {
                    Text("Allow Physical Activity")
                }
            }
        }
    }
}

@Composable
private fun PrivacyBadgeFooter() {
    MinimalCard(
        cornerRadius = 16.dp
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "100% on-device. Zero internet permission, zero analytics, zero background camera.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun statusSubtitle(uiState: DashboardUiState): String {
    if (!uiState.isMonitoringActive) {
        return if (uiState.isLivePreviewActive) {
            "Foreground sensor preview active"
        } else {
            "Toggle on to start posture & mobility checks"
        }
    }
    return when {
        uiState.isAutoPaused -> "Sleep hours active • posture & walking checks paused"
        uiState.evaluatorState == EvaluatorState.MONITORING ->
            "Sampling every ${uiState.samplingIntervalSeconds}s while unlocked"
        uiState.evaluatorState == EvaluatorState.COOLDOWN ->
            if (uiState.cooldownRemainingSeconds > 0) {
                "Cooldown: ${uiState.cooldownRemainingSeconds}s until monitoring resumes"
            } else {
                "In cooldown after recent nudge"
            }
        uiState.evaluatorState == EvaluatorState.IDLE_PAUSED ->
            "Paused (${ignoreReasonText(uiState.latestIgnoreReason)})"
        uiState.evaluatorState == EvaluatorState.MANUAL_PAUSED ->
            if (uiState.manualPauseRemainingMinutes > 0) {
                "Relaxing • ${uiState.manualPauseRemainingMinutes}m remaining"
            } else {
                "Relaxing • paused for up to 1 hr"
            }
        else -> ""
    }
}

private fun classificationLabel(uiState: DashboardUiState): String {
    return when (uiState.latestClassification) {
        SampleClassification.GOOD -> "Comfortable"
        SampleClassification.CONCERNING -> "Tilted Down"
        SampleClassification.IGNORED -> ignoreReasonText(uiState.latestIgnoreReason)
        null -> "Waiting..."
    }
}

private fun ignoreReasonText(reason: IgnoreReason?): String = when (reason) {
    IgnoreReason.LANDSCAPE -> "Landscape"
    IgnoreReason.FLAT_ON_TABLE -> "Flat on desk"
    IgnoreReason.OVERHEAD_OR_LYING_DOWN -> "Overhead"
    IgnoreReason.SIDE_LYING -> "Side-lying"
    IgnoreReason.INVERTED_OR_POCKET -> "Inverted / pocket"
    null -> "Paused"
}

private fun serviceCheckSummary(uiState: DashboardUiState): String {
    val pitchText = uiState.serviceLatestPitchDegrees?.let {
        String.format(Locale.US, "%.1f°", it)
    } ?: "—"
    val timeText = uiState.serviceLastUpdatedMillis?.let {
        TimeFormatters.formatTimestampTime(it)
    }
    return when (uiState.serviceLatestClassification) {
        SampleClassification.CONCERNING ->
            "Last check ($timeText): $pitchText • counted toward nudge"
        SampleClassification.GOOD ->
            "Last check ($timeText): $pitchText • comfortable posture"
        SampleClassification.IGNORED ->
            "Last check ($timeText): $pitchText • ignored (${ignoreReasonText(uiState.serviceLatestIgnoreReason)})"
        null -> "Waiting for first ${uiState.samplingIntervalSeconds}s background check..."
    }
}

@Composable
private fun HomeFeatureGuideCard(onDismiss: () -> Unit) {
    val steps = remember {
        listOf(
            "Live Tilt & Mode" to "Your gauge shows live eye-level angle. Tap the Mode pill anytime to switch between Low, Medium, or High strictness.",
            "Mobility & Daily Steps" to "Stationary duration counts toward movement breaks and resets automatically when Physical Activity detects 25+ steps.",
            "Calibrate, Stats & Controls" to "Calibrate captures your personal angle, Stats exports CSV/JSON offline, and Quick Settings toggles monitoring cleanly."
        )
    }
    var stepIndex by remember { mutableIntStateOf(0) }
    val (title, description) = steps[stepIndex]

    SubtleGlassCard(
        accentBlendColor = MaterialTheme.colorScheme.primary,
        borderHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.40f),
        cornerRadius = 20.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionOverline(text = "Quick Guide • ${stepIndex + 1} / ${steps.size}")
                TextButton(onClick = onDismiss) {
                    Text("Skip")
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = {
                        if (stepIndex < steps.lastIndex) {
                            stepIndex += 1
                        } else {
                            onDismiss()
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (stepIndex < steps.lastIndex) "Next Tip" else "Got It")
                }
            }
        }
    }
}
