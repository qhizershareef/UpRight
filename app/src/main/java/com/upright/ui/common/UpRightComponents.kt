package com.upright.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.upright.R

/**
 * Calm ambient radial backdrop behind primary screens so translucent glass surfaces have subtle depth.
 */
@Composable
fun UpRightAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val primaryColor = MaterialTheme.colorScheme.primary
    val isDark = bgColor.luminance() < 0.5f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topGlowRadius = size.width * 0.92f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = if (isDark) 0.14f else 0.11f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.08f),
                    radius = topGlowRadius
                ),
                radius = topGlowRadius,
                center = Offset(size.width * 0.88f, size.height * 0.08f)
            )

            val bottomGlowRadius = size.width * 0.85f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = if (isDark) 0.08f else 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.78f),
                    radius = bottomGlowRadius
                ),
                radius = bottomGlowRadius,
                center = Offset(size.width * 0.12f, size.height * 0.78f)
            )
        }
        content()
    }
}

/**
 * Hairline-bordered elevated surface card for cohesive styling across Dashboard, Insights, and Settings.
 */
@Composable
fun MinimalCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    cornerRadius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val resolvedColor = containerColor ?: MaterialTheme.colorScheme.surface
    val shape = RoundedCornerShape(cornerRadius)
    val border = BorderStroke(1.dp, borderColor.copy(alpha = if (isDark) 0.72f else 0.85f))
    val elevation = if (isDark) 2.dp else 3.dp
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = resolvedColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = elevation,
            border = border
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = resolvedColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = elevation,
            border = border
        ) {
            Column(content = content)
        }
    }
}

/**
 * Elevated translucent hero card sharing the unified surface shade family,
 * with subtle top sheen and soft drop shadow.
 */
@Composable
fun SubtleGlassCard(
    modifier: Modifier = Modifier,
    tintColor: Color? = null,
    accentBlendColor: Color? = null,
    borderHighlightColor: Color? = null,
    cornerRadius: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(cornerRadius)
    val baseFill = tintColor ?: if (isDark) {
        Color(0xFF121A19).copy(alpha = 0.90f)
    } else {
        Color.White.copy(alpha = 0.90f)
    }
    val topSpecular = borderHighlightColor ?: if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.92f)
    }
    val bottomEdge = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (isDark) 0.65f else 0.80f
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = baseFill,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = if (isDark) 2.dp else 6.dp,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(topSpecular, bottomEdge)
            )
        )
    ) {
        Column(
            modifier = if (accentBlendColor != null) {
                Modifier.background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accentBlendColor.copy(alpha = if (isDark) 0.12f else 0.08f),
                            Color.Transparent
                        )
                    )
                )
            } else {
                Modifier
            },
            content = content
        )
    }
}

@Composable
fun UpRightBrandBadge(
    size: Dp = 44.dp,
    cornerRadius: Dp = 13.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(cornerRadius),
        color = Color(0xFF146461),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        shadowElevation = 2.dp
    ) {
        Image(
            painter = painterResource(id = R.drawable.upright_logo_badge),
            contentDescription = "UpRight logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun SectionOverline(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
}

@Composable
fun StatusDotPill(
    label: String,
    dotColor: Color,
    containerColor: Color = dotColor.copy(alpha = 0.12f),
    textColor: Color = dotColor,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = textColor
            )
        }
    }
}
