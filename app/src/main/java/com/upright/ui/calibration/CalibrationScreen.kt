package com.upright.ui.calibration

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.upright.ui.common.MinimalCard
import com.upright.ui.common.SectionOverline
import com.upright.ui.dashboard.PitchArcGauge
import com.upright.ui.theme.UpRightSemanticColors
import java.util.Locale

@Composable
fun CalibrationScreen(
    uiState: CalibrationUiState,
    onCaptureNeutralAngle: () -> Unit,
    onResetDefault: () -> Unit,
    onToggleCameraHelper: (Boolean) -> Unit,
    onHeadPitchUpdated: (Float?) -> Unit,
    modifier: Modifier = Modifier
) {
    val goodColor = if (isSystemInDarkTheme()) UpRightSemanticColors.GoodDark else UpRightSemanticColors.GoodLight
    val warnColor = if (isSystemInDarkTheme()) UpRightSemanticColors.WarningDark else UpRightSemanticColors.WarningLight
    val pitch = uiState.livePitchDegrees ?: 0f
    val isInIdealRange = pitch in 35f..80f
    val gaugeColor = if (isInIdealRange) goodColor else warnColor

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Calibrate",
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = "Hold your phone at a comfortable eye-level angle, then tap Set Neutral Angle.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        MinimalCard(cornerRadius = 22.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionOverline(text = "Baseline Angle")

                CalibrationGaugeReadout(
                    pitchDegrees = uiState.livePitchDegrees,
                    savedThresholdDegrees = uiState.savedThresholdDegrees,
                    gaugeColor = gaugeColor
                )

                if (uiState.estimatedNeckLoadLbs != null && uiState.estimatedNeckFlexionDegrees != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "Est. neck flexion ~${uiState.estimatedNeckFlexionDegrees}° (~${uiState.estimatedNeckLoadLbs} lbs load)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Text(
                    text = when {
                        uiState.livePitchDegrees == null -> "Reading device orientation..."
                        pitch < 30f -> "Tilted sharply down — try raising slightly"
                        pitch in 30f..75f -> "Comfortable reading range"
                        else -> "Held nearly vertical"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = gaugeColor,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Saved neutral threshold: ${uiState.savedThresholdDegrees.toInt()}°",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onCaptureNeutralAngle,
                    enabled = uiState.livePitchDegrees != null,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Set Neutral Angle")
                }

                OutlinedButton(
                    onClick = onResetDefault,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Reset to Default (40°)")
                }
            }
        }

        AnimatedVisibility(visible = uiState.savedConfirmationMessage != null) {
            uiState.savedConfirmationMessage?.let { msg ->
                MinimalCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        MinimalCard(cornerRadius = 20.dp) {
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
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Guided Head Alignment",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Optional foreground-only camera helper",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = uiState.isCameraHelperEnabled,
                        onCheckedChange = onToggleCameraHelper
                    )
                }

                Text(
                    text = "Uses on-device ML Kit face alignment strictly while this screen is open. Frames are never saved and the camera is never used in the background.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (uiState.isCameraHelperEnabled && uiState.hasCameraPermission) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ForegroundFaceAlignmentPreview(
                            onHeadPitchUpdated = onHeadPitchUpdated
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val headPitch = uiState.detectedHeadPitchDegrees
                            val isLevel = headPitch != null && headPitch in -10f..12f
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isLevel) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = goodColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = when {
                                        headPitch == null -> "Look at your screen..."
                                        headPitch < -10f -> "Chin tilted down (${headPitch.toInt()}°)"
                                        headPitch > 12f -> "Head tilted back (+${headPitch.toInt()}°)"
                                        else -> "Head level (${headPitch.toInt()}°)"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isLevel) goodColor else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = if (isLevel) {
                                    "Your head is aligned—tap Set Neutral Angle above."
                                } else {
                                    "Raise the phone until your head feels level."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalibrationGaugeReadout(
    pitchDegrees: Float?,
    savedThresholdDegrees: Float,
    gaugeColor: androidx.compose.ui.graphics.Color
) {
    val animatedPitch by animateFloatAsState(
        targetValue = (pitchDegrees ?: 0f).coerceIn(0f, 90f),
        animationSpec = tween(durationMillis = 200),
        label = "calibrationPitch"
    )
    PitchArcGauge(
        pitchDegrees = animatedPitch,
        thresholdDegrees = savedThresholdDegrees,
        accentColor = gaugeColor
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
