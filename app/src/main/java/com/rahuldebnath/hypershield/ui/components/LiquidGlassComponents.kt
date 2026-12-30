package com.rahuldebnath.hypershield.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rahuldebnath.hypershield.ui.theme.GlassOrbBlue
import com.rahuldebnath.hypershield.ui.theme.GlassOrbLove
import com.rahuldebnath.hypershield.ui.theme.GlassOrbTeal
import com.rahuldebnath.hypershield.ui.theme.GlassOrbViolet
import com.rahuldebnath.hypershield.ui.theme.GlassRimBottom
import com.rahuldebnath.hypershield.ui.theme.GlassRimTop
import com.rahuldebnath.hypershield.ui.theme.HyperBlue
import com.rahuldebnath.hypershield.ui.theme.HyperCyan
import com.rahuldebnath.hypershield.ui.theme.HyperLoveGlow
import com.rahuldebnath.hypershield.ui.theme.ObsidianBg
import com.rahuldebnath.hypershield.ui.theme.ObsidianBgDeep
import com.rahuldebnath.hypershield.ui.theme.ObsidianBorder
import com.rahuldebnath.hypershield.ui.theme.ObsidianCardBottom
import com.rahuldebnath.hypershield.ui.theme.ObsidianCardTop
import com.rahuldebnath.hypershield.ui.theme.ObsidianInnerRow
import com.rahuldebnath.hypershield.ui.theme.ObsidianSurface
import com.rahuldebnath.hypershield.ui.theme.TextOnAccent
import com.rahuldebnath.hypershield.ui.theme.TextPrimary
import com.rahuldebnath.hypershield.ui.theme.TextSecondary

@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBg, ObsidianSurface, ObsidianBgDeep),
                ),
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Soft sRGB Cyan-Blue orb (top-left ambient glow)
            val topLeftCenter = Offset(x = size.width * 0.14f, y = size.height * 0.12f)
            val topLeftRadius = size.maxDimension * 0.56f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GlassOrbBlue.copy(alpha = 0.24f),
                        GlassOrbBlue.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    center = topLeftCenter,
                    radius = topLeftRadius,
                ),
                center = topLeftCenter,
                radius = topLeftRadius,
            )

            // Soft RGB Violet orb (right-upper ambient wash)
            val midRightCenter = Offset(x = size.width * 0.90f, y = size.height * 0.30f)
            val midRightRadius = size.maxDimension * 0.54f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GlassOrbViolet.copy(alpha = 0.22f),
                        GlassOrbViolet.copy(alpha = 0.07f),
                        Color.Transparent,
                    ),
                    center = midRightCenter,
                    radius = midRightRadius,
                ),
                center = midRightCenter,
                radius = midRightRadius,
            )

            // Soft Love Glow rose-magenta ambient orb (gentle blend behind cards)
            val loveCenter = Offset(x = size.width * 0.78f, y = size.height * 0.68f)
            val loveRadius = size.maxDimension * 0.48f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GlassOrbLove.copy(alpha = 0.17f),
                        GlassOrbLove.copy(alpha = 0.05f),
                        Color.Transparent,
                    ),
                    center = loveCenter,
                    radius = loveRadius,
                ),
                center = loveCenter,
                radius = loveRadius,
            )

            // Soft sRGB Teal-Emerald orb (bottom-left depth glow)
            val bottomLeftCenter = Offset(x = size.width * 0.12f, y = size.height * 0.88f)
            val bottomLeftRadius = size.maxDimension * 0.52f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GlassOrbTeal.copy(alpha = 0.20f),
                        GlassOrbTeal.copy(alpha = 0.06f),
                        Color.Transparent,
                    ),
                    center = bottomLeftCenter,
                    radius = bottomLeftRadius,
                ),
                center = bottomLeftCenter,
                radius = bottomLeftRadius,
            )
        }
        content()
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    accentGlowColor: Color? = null,
    contentPadding: Dp = 18.dp,
    borderBrush: Brush? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val resolvedBorderBrush = borderBrush ?: if (accentGlowColor != null) {
        Brush.linearGradient(
            colors = listOf(
                accentGlowColor.copy(alpha = 0.62f),
                GlassRimTop,
                GlassRimBottom,
                accentGlowColor.copy(alpha = 0.24f),
            ),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                GlassRimTop,
                ObsidianBorder,
                GlassRimBottom,
            ),
        )
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            ObsidianCardTop,
            ObsidianCardBottom,
        ),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundBrush)
            .border(width = 1.dp, brush = resolvedBorderBrush, shape = shape),
    ) {
        if (accentGlowColor != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accentGlowColor.copy(alpha = 0.16f),
                                HyperLoveGlow.copy(alpha = 0.05f),
                                Color.Transparent,
                            ),
                            radius = 360f,
                        ),
                    ),
            )
        }
        // Specular top-edge highlight shimmer (sRGB cyan to soft love-glow reflection)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .padding(horizontal = 22.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            HyperCyan.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.35f),
                            HyperLoveGlow.copy(alpha = 0.32f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun GlassCircleIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    iconTint: Color = TextPrimary,
    containerTint: Color = Color.White.copy(alpha = 0.08f),
    borderColor: Color = Color(0x38FFFFFF),
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(containerTint)
                .border(1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun GlassOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconAccent: Color = HyperCyan,
    statusBadgeText: String? = null,
    statusBadgeColor: Color = iconAccent,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        modifier = modifier
            .heightIn(min = 74.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        cornerRadius = 24.dp,
        contentPadding = 16.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                iconAccent.copy(alpha = 0.24f),
                                iconAccent.copy(alpha = 0.08f),
                            ),
                        ),
                    )
                    .border(1.dp, iconAccent.copy(alpha = 0.42f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconAccent,
                    modifier = Modifier.size(21.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!statusBadgeText.isNullOrBlank()) {
                        StatusPill(
                            text = statusBadgeText,
                            accentColor = statusBadgeColor,
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.07f))
                    .border(1.dp, Color(0x2EFFFFFF), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Open $title",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun GlassDetailTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassCircleIconButton(
            onClick = onBack,
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun <T> GlassSegmentedBar(
    options: List<T>,
    selectedOption: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = HyperCyan,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        color = ObsidianInnerRow,
        border = BorderStroke(1.dp, ObsidianBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { option ->
                val selected = option == selectedOption
                val pillShape = RoundedCornerShape(50)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(pillShape)
                        .then(
                            if (selected) {
                                Modifier
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                accentColor.copy(alpha = 0.28f),
                                                accentColor.copy(alpha = 0.14f),
                                            ),
                                        ),
                                    )
                                    .border(1.dp, accentColor.copy(alpha = 0.55f), pillShape)
                            } else {
                                Modifier.background(Color.Transparent)
                            },
                        )
                        .clickable { onSelect(option) }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = labelProvider(option),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) TextPrimary else TextSecondary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
