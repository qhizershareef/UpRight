package com.upright.ui.stats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.upright.data.local.PostureEventEntity
import com.upright.domain.DailyStatsSummary
import com.upright.domain.PostureEventTypes
import com.upright.ui.common.MinimalCard
import com.upright.ui.common.SectionOverline
import com.upright.ui.common.TimeFormatters
import com.upright.ui.theme.UpRightSemanticColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(
    uiState: StatsUiState,
    onSelectDay: (Int) -> Unit,
    onSelectFilter: (EventFilterType) -> Unit,
    onToggleShowAllDays: (Boolean) -> Unit,
    onExportCsv: () -> Unit = {},
    onExportJson: () -> Unit = {},
    exportStatusMessage: String? = null,
    modifier: Modifier = Modifier
) {
    var expandedEventId by remember { mutableStateOf<Long?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "Insights",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "${uiState.selectedDayLabel} • Stored 100% locally",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            ScoreAndBreakdownCard(
                dayLabel = uiState.selectedDayLabel,
                summary = uiState.selectedDaySummary
            )
        }

        item {
            WeeklyTrendCard(
                points = uiState.weeklyTrend,
                selectedDayKey = uiState.selectedDayKey,
                onSelectDay = onSelectDay
            )
        }

        item {
            DetailedMetricsGrid(summary = uiState.selectedDaySummary)
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionOverline(
                    text = if (uiState.showAllDaysEvents) "All Recent Activity" else "${uiState.selectedDayLabel} Activity"
                )
                TextButton(onClick = { onToggleShowAllDays(!uiState.showAllDaysEvents) }) {
                    Text(if (uiState.showAllDaysEvents) "Selected Day Only" else "Show All Days")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                EventFilterType.entries.forEach { filter ->
                    FilterChip(
                        selected = uiState.selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(filter.label) }
                    )
                }
            }
        }

        if (uiState.filteredEvents.isEmpty()) {
            item {
                MinimalCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timeline,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "No matching events",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Keep passive monitoring enabled to build your posture and mobility history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.filteredEvents, key = { it.id }) { event ->
                val isExpanded = expandedEventId == event.id
                EventTimelineRow(
                    event = event,
                    isExpanded = isExpanded,
                    onClick = {
                        expandedEventId = if (isExpanded) null else event.id
                    }
                )
            }
        }

        item {
            MinimalCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionOverline(text = "Offline Data Backup")
                    Text(
                        text = "Export your posture metrics and history locally via Android's file picker—zero cloud or internet permission.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportCsv,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Export CSV")
                        }
                        OutlinedButton(
                            onClick = onExportJson,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Export JSON")
                        }
                    }
                    if (!exportStatusMessage.isNullOrBlank()) {
                        Text(
                            text = exportStatusMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ScoreAndBreakdownCard(
    dayLabel: String,
    summary: DailyStatsSummary
) {
    val score = summary.upRightScore
    val animatedSweep by animateFloatAsState(
        targetValue = ((score ?: 0) / 100f) * 360f,
        animationSpec = tween(durationMillis = 450),
        label = "scoreSweep"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val goodColor = UpRightSemanticColors.goodColor()
    val warnColor = UpRightSemanticColors.warningColor()

    MinimalCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier.size(88.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 9.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = primaryColor,
                            startAngle = -90f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = score?.toString() ?: "—",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Score",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SectionOverline(text = "$dayLabel Overview")
                    Text(
                        text = when {
                            score == null -> "No samples recorded yet"
                            score >= 85 -> "Strong upright alignment"
                            score >= 65 -> "Steady awareness"
                            else -> "Needs more eye-level breaks"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    val avgPitchText = summary.averagePitchDegrees?.let {
                        String.format(Locale.US, "Avg angle %.1f°", it)
                    } ?: "Avg angle —"
                    Text(
                        text = "${summary.monitoringMinutes}m tracked • $avgPitchText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Posture breakdown bar
            val totalSamples = (summary.goodSamples + summary.concerningSamples + summary.ignoredSamples)
                .coerceAtLeast(1)
            val goodWeight = summary.goodSamples.toFloat() / totalSamples
            val warnWeight = summary.concerningSamples.toFloat() / totalSamples
            val ignoredWeight = summary.ignoredSamples.toFloat() / totalSamples

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(trackColor)
                ) {
                    if (summary.goodSamples + summary.concerningSamples + summary.ignoredSamples > 0) {
                        if (goodWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(goodWeight)
                                    .height(10.dp)
                                    .background(goodColor)
                            )
                        }
                        if (warnWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(warnWeight)
                                    .height(10.dp)
                                    .background(warnColor)
                            )
                        }
                        if (ignoredWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(ignoredWeight)
                                    .height(10.dp)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LegendLabel(
                        color = goodColor,
                        text = "Comfortable ${summary.comfortablePercent?.let { "$it%" } ?: "—"}"
                    )
                    LegendLabel(
                        color = warnColor,
                        text = "Tilted ${summary.concerningSamples}"
                    )
                    LegendLabel(
                        color = MaterialTheme.colorScheme.outline,
                        text = "Ignored ${summary.ignoredSamples}"
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendLabel(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WeeklyTrendCard(
    points: List<DayTrendPoint>,
    selectedDayKey: Int,
    onSelectDay: (Int) -> Unit
) {
    MinimalCard {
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
                SectionOverline(text = "7-Day UpRight Score")
                Text(
                    text = "Tap a day to inspect",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                points.forEach { point ->
                    val isSelected = point.dayKey == selectedDayKey
                    val scoreValue = point.score ?: 0
                    val barFraction = (scoreValue / 100f).coerceIn(0.08f, 1f)
                    val barColor = when {
                        point.score == null -> MaterialTheme.colorScheme.surfaceVariant
                        isSelected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectDay(point.dayKey) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = point.score?.toString() ?: "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.58f)
                                .height(64.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((64f * barFraction).dp)
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                    .background(barColor)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) else null
                        ) {
                            Text(
                                text = point.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailedMetricsGrid(summary: DailyStatsSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                label = "Nudges",
                value = summary.alertsToday.toString(),
                subtitle = "Posture reminders",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "Corrections",
                value = summary.correctionsToday.toString(),
                subtitle = summary.correctionRatePercent?.let { "$it% response rate" } ?: "Posture lifts",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                label = "Best Upright Streak",
                value = "${summary.longestComfortableSessionMinutes} min",
                subtitle = "Continuous comfort",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "Walk Breaks",
                value = summary.walkBreaksToday.toString(),
                subtitle = "${summary.lyingDownPausesToday} lying-down pauses",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile(
                label = "Daily Steps Accounted",
                value = String.format(Locale.US, "%,d", summary.stepsObserved),
                subtitle = "Step counter while monitoring",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "Peak Sitting",
                value = "${summary.peakSedentaryMinutes} min",
                subtitle = "Longest stationary stretch",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    MinimalCard(modifier = modifier, cornerRadius = 18.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EventTimelineRow(
    event: PostureEventEntity,
    isExpanded: Boolean,
    onClick: () -> Unit
) {
    val goodColor = UpRightSemanticColors.goodColor()
    val warnColor = UpRightSemanticColors.warningColor()

    val (icon, tint, title) = when (event.eventType) {
        PostureEventTypes.ALERT_TRIGGERED -> Triple(
            Icons.Rounded.Notifications,
            warnColor,
            "Posture nudge"
        )
        PostureEventTypes.POSTURE_CORRECTED -> Triple(
            Icons.Rounded.CheckCircle,
            goodColor,
            "Posture corrected"
        )
        PostureEventTypes.LYING_DOWN_PAUSE -> Triple(
            Icons.Rounded.Bedtime,
            MaterialTheme.colorScheme.secondary,
            "Lying-down pause (1 hr)"
        )
        PostureEventTypes.WALK_BREAK_TRIGGERED -> Triple(
            Icons.AutoMirrored.Rounded.DirectionsWalk,
            warnColor,
            "Walk break started"
        )
        PostureEventTypes.WALK_BREAK_COMPLETED -> Triple(
            Icons.AutoMirrored.Rounded.DirectionsWalk,
            goodColor,
            "Walk break completed"
        )
        else -> Triple(
            Icons.Rounded.Timeline,
            MaterialTheme.colorScheme.primary,
            event.eventType
        )
    }

    MinimalCard(onClick = onClick, cornerRadius = 16.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tint.copy(alpha = 0.14f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    if (event.averagePitchDegrees > 0f) {
                        Text(
                            text = String.format(Locale.US, "%.1f° tilt", event.averagePitchDegrees),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = TimeFormatters.formatTimestampTime(event.timestampMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Logged: ${TimeFormatters.formatTimestampDateTime(event.timestampMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (event.windowDurationSeconds > 0) {
                        Text(
                            text = "Evaluation window: ${event.windowDurationSeconds}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (event.averagePitchDegrees > 0f) {
                        Text(
                            text = String.format(Locale.US, "Average device tilt: %.1f°", event.averagePitchDegrees),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
