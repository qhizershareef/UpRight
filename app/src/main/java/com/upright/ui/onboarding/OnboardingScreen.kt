package com.upright.ui.onboarding

import androidx.compose.foundation.background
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.upright.domain.AgeBracket
import com.upright.domain.LifestyleType
import com.upright.domain.OptionalGender
import com.upright.domain.ProfileRecommendationEngine
import com.upright.domain.StrictnessLevel
import com.upright.ui.common.MinimalCard
import com.upright.ui.common.SectionOverline
import com.upright.ui.common.SubtleGlassCard
import com.upright.ui.common.UpRightAmbientBackground
import com.upright.ui.common.UpRightBrandBadge
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    hasNotificationPermission: Boolean,
    hasOverlayPermission: Boolean,
    hasActivityRecognitionPermission: Boolean,
    initialWalkingEnabled: Boolean,
    initialPauseDuringCalls: Boolean,
    initialRespectDnd: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestActivityPermission: () -> Unit,
    onToggleWalkingEnabled: (Boolean) -> Unit,
    onTogglePauseDuringCalls: (Boolean) -> Unit,
    onToggleRespectDnd: (Boolean) -> Unit,
    onCompleteWithProfile: (
        ageBracket: AgeBracket?,
        lifestyle: LifestyleType?,
        gender: OptionalGender,
        recommendedStrictness: StrictnessLevel,
        recommendedStepGoal: Int
    ) -> Unit,
    onSkipOnboarding: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    var selectedAge by rememberSaveable { mutableStateOf<AgeBracket?>(null) }
    var selectedLifestyle by rememberSaveable { mutableStateOf<LifestyleType?>(null) }
    var selectedGender by rememberSaveable { mutableStateOf(OptionalGender.UNSPECIFIED) }

    val recommendation = ProfileRecommendationEngine.recommend(
        ageBracket = selectedAge,
        lifestyle = selectedLifestyle,
        gender = selectedGender
    )

    UpRightAmbientBackground {
        Scaffold(containerColor = Color.Transparent) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Step ${pagerState.currentPage + 1} of 3",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onSkipOnboarding) {
                        Text("Skip")
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    when (page) {
                        0 -> WelcomeIntroPage()

                        1 -> OptionalProfilePage(
                            selectedAge = selectedAge,
                            selectedLifestyle = selectedLifestyle,
                            selectedGender = selectedGender,
                            recommendationHeadline = recommendation.headline,
                            recommendationRationale = recommendation.rationale,
                            onSelectAge = { selectedAge = if (selectedAge == it) null else it },
                            onSelectLifestyle = {
                                selectedLifestyle = if (selectedLifestyle == it) null else it
                            },
                            onSelectGender = { selectedGender = it }
                        )

                        else -> GuidedPermissionsAndTogglesPage(
                            hasNotificationPermission = hasNotificationPermission,
                            hasOverlayPermission = hasOverlayPermission,
                            hasActivityRecognitionPermission = hasActivityRecognitionPermission,
                            walkingEnabled = initialWalkingEnabled,
                            pauseDuringCalls = initialPauseDuringCalls,
                            respectDnd = initialRespectDnd,
                            onRequestNotificationPermission = onRequestNotificationPermission,
                            onRequestOverlayPermission = onRequestOverlayPermission,
                            onRequestActivityPermission = onRequestActivityPermission,
                            onToggleWalkingEnabled = onToggleWalkingEnabled,
                            onTogglePauseDuringCalls = onTogglePauseDuringCalls,
                            onToggleRespectDnd = onToggleRespectDnd
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 12.dp)
                ) {
                    repeat(3) { index ->
                        val active = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .size(width = if (active) 24.dp else 8.dp, height = 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                }

                Button(
                    onClick = {
                        if (pagerState.currentPage < 2) {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        } else {
                            onCompleteWithProfile(
                                selectedAge,
                                selectedLifestyle,
                                selectedGender,
                                recommendation.strictnessLevel,
                                recommendation.dailyStepGoal
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = when (pagerState.currentPage) {
                            0 -> "Personalize Setup"
                            1 -> "Continue"
                            else -> "Save & Start"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeIntroPage() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        UpRightBrandBadge(size = 88.dp, cornerRadius = 24.dp)
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Meet UpRight",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Gentle posture awareness, movement breaks, and eye rest—built to respect your focus and battery.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))

        SubtleGlassCard(cornerRadius = 20.dp) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "100% On-Device Privacy",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Text(
                    text = "Zero internet permission, zero analytics, and zero background camera. All checks pause cleanly while locked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionalProfilePage(
    selectedAge: AgeBracket?,
    selectedLifestyle: LifestyleType?,
    selectedGender: OptionalGender,
    recommendationHeadline: String,
    recommendationRationale: String,
    onSelectAge: (AgeBracket) -> Unit,
    onSelectLifestyle: (LifestyleType) -> Unit,
    onSelectGender: (OptionalGender) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Tailor to Your Routine",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = "Optional — processed strictly offline to suggest comfortable defaults. Tap Skip or Continue anytime.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        MinimalCard(cornerRadius = 18.dp) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionOverline(text = "Age Group (Optional)")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AgeBracket.entries.forEach { age ->
                        FilterChip(
                            selected = selectedAge == age,
                            onClick = { onSelectAge(age) },
                            label = { Text(age.label) }
                        )
                    }
                }
            }
        }

        MinimalCard(cornerRadius = 18.dp) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionOverline(text = "Daily Lifestyle (Optional)")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LifestyleType.entries.forEach { lifestyle ->
                        FilterChip(
                            selected = selectedLifestyle == lifestyle,
                            onClick = { onSelectLifestyle(lifestyle) },
                            label = { Text(lifestyle.label) }
                        )
                    }
                }
            }
        }

        MinimalCard(cornerRadius = 18.dp) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionOverline(text = "Gender (Optional)")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OptionalGender.entries.forEach { gender ->
                        FilterChip(
                            selected = selectedGender == gender,
                            onClick = { onSelectGender(gender) },
                            label = { Text(gender.label) }
                        )
                    }
                }
            }
        }

        SubtleGlassCard(
            accentBlendColor = MaterialTheme.colorScheme.primary,
            borderHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.40f),
            cornerRadius = 18.dp
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = recommendationHeadline,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = recommendationRationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GuidedPermissionsAndTogglesPage(
    hasNotificationPermission: Boolean,
    hasOverlayPermission: Boolean,
    hasActivityRecognitionPermission: Boolean,
    walkingEnabled: Boolean,
    pauseDuringCalls: Boolean,
    respectDnd: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestActivityPermission: () -> Unit,
    onToggleWalkingEnabled: (Boolean) -> Unit,
    onTogglePauseDuringCalls: (Boolean) -> Unit,
    onToggleRespectDnd: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Quick Permissions & Controls",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = "Grant what helps you most—you can adjust every setting later.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        PermissionActionCard(
            icon = Icons.Rounded.NotificationsActive,
            title = "Notifications",
            subtitle = "Background status indicator and pause prompts",
            isGranted = hasNotificationPermission,
            buttonLabel = "Allow",
            onClick = onRequestNotificationPermission
        )

        PermissionActionCard(
            icon = Icons.Rounded.Layers,
            title = "Floating Pill Overlay",
            subtitle = "Subtle posture nudges and stretch break overlay",
            isGranted = hasOverlayPermission,
            buttonLabel = "Allow",
            onClick = onRequestOverlayPermission
        )

        PermissionActionCard(
            icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
            title = "Physical Activity (Steps)",
            subtitle = "Auto-resets stationary timers when you walk 25+ steps",
            isGranted = hasActivityRecognitionPermission,
            buttonLabel = "Allow",
            onClick = onRequestActivityPermission
        )

        MinimalCard(cornerRadius = 18.dp) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionOverline(text = "Starter Preferences")

                QuickSwitchRow(
                    title = "Walking Reminders",
                    checked = walkingEnabled,
                    onCheckedChange = onToggleWalkingEnabled
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                QuickSwitchRow(
                    title = "Pause During Calls",
                    checked = pauseDuringCalls,
                    onCheckedChange = onTogglePauseDuringCalls
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                QuickSwitchRow(
                    title = "Respect Android Do Not Disturb",
                    checked = respectDnd,
                    onCheckedChange = onToggleRespectDnd
                )
            }
        }
    }
}

@Composable
private fun PermissionActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    MinimalCard(
        borderColor = if (isGranted) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        cornerRadius = 16.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (isGranted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isGranted) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Allowed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            } else {
                OutlinedButton(onClick = onClick, shape = RoundedCornerShape(10.dp)) {
                    Text(buttonLabel)
                }
            }
        }
    }
}

@Composable
private fun QuickSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
