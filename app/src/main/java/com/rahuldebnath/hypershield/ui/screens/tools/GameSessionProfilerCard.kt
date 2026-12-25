package com.rahuldebnath.hypershield.ui.screens.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rahuldebnath.hypershield.data.GameSessionRecord
import com.rahuldebnath.hypershield.ui.components.ObsidianCard
import com.rahuldebnath.hypershield.ui.components.ObsidianInnerSurface
import com.rahuldebnath.hypershield.ui.theme.HyperAmber
import com.rahuldebnath.hypershield.ui.theme.HyperCyan
import com.rahuldebnath.hypershield.ui.theme.HyperEmerald
import com.rahuldebnath.hypershield.ui.theme.HyperRed
import com.rahuldebnath.hypershield.ui.theme.JetBrainsMonoFontFamily
import com.rahuldebnath.hypershield.ui.theme.ObsidianBg
import com.rahuldebnath.hypershield.ui.theme.ObsidianBorder
import com.rahuldebnath.hypershield.ui.theme.TextPrimary
import com.rahuldebnath.hypershield.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

private val TempGold = Color(0xFFFBBF24)
private val GraphTroughBg = Color(0xCC070709)

@Composable
fun GameSessionProfilerCard(
    sessions: List<GameSessionRecord>,
    onClearSessions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAllSessions by remember { mutableStateOf(false) }
    val visibleSessions = remember(sessions, showAllSessions) {
        if (showAllSessions || sessions.size <= 5) sessions else sessions.take(5)
    }

    ObsidianCard(
        modifier = modifier.testTag("game_session_profiler_card"),
        contentPadding = 16.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Game Session Profiler",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (sessions.isEmpty()) {
                        "FPS & thermal history for selected games"
                    } else {
                        "${sessions.size} recorded session${if (sessions.size == 1) "" else "s"} • latest 15 saved"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            if (sessions.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            showAllSessions = false
                            onClearSessions()
                        }
                        .testTag("game_sessions_clear_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = HyperRed.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, HyperRed.copy(alpha = 0.42f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Clear recorded game sessions",
                            tint = HyperRed,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium,
                            color = HyperRed,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (sessions.isEmpty()) {
            ObsidianInnerSurface(
                contentPaddingHorizontal = 14.dp,
                contentPaddingVertical = 16.dp,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QueryStats,
                        contentDescription = "No recorded game sessions",
                        tint = HyperCyan,
                        modifier = Modifier.size(30.dp),
                    )
                    Text(
                        text = "No Sessions Recorded Yet",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Play any selected game for 15+ seconds to record your first FPS & Thermal session graph",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                visibleSessions.forEach { session ->
                    GameSessionRecordItem(session = session)
                }

                if (sessions.size > 5) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showAllSessions = !showAllSessions }
                            .testTag("game_sessions_expand_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, ObsidianBorder),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (showAllSessions) {
                                    "Show Fewer Sessions"
                                } else {
                                    "Show All ${sessions.size} Sessions"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = HyperCyan,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameSessionRecordItem(session: GameSessionRecord) {
    val dateLabel = remember(session.startTimeMs) {
        if (session.startTimeMs > 0L) {
            SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(session.startTimeMs))
        } else {
            "Recent"
        }
    }
    val durationLabel = remember(session.durationSec) {
        formatProfilerDuration(session.durationSec)
    }

    val avgColor = sessionFpsColor(session.avgFps)
    val minColor = sessionFpsColor(session.minFps)
    val tempColor = if (session.peakTempC >= 42f) HyperRed else TempGold

    ObsidianInnerSurface(
        borderColor = avgColor.copy(alpha = 0.28f),
        contentPaddingHorizontal = 12.dp,
        contentPaddingVertical = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = session.appLabel,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$dateLabel • $durationLabel",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                ),
                color = TextSecondary,
                maxLines = 1,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 3-column metrics strip: Avg FPS | Min FPS | Peak Temp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SessionStatChip(
                label = "AVG FPS",
                value = "${session.avgFps}",
                accentColor = avgColor,
                modifier = Modifier.weight(1f),
            )
            SessionStatChip(
                label = "MIN FPS",
                value = "${session.minFps}",
                accentColor = minColor,
                modifier = Modifier.weight(1f),
            )
            SessionStatChip(
                label = "PEAK TEMP",
                value = "${"%.1f".format(session.peakTempC)}°C",
                accentColor = tempColor,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        SessionFpsLineGraph(
            samples = session.fpsSamples,
            maxRecordedFps = max(session.maxFps, session.avgFps),
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp),
        )
    }
}

@Composable
private fun SessionStatChip(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, ObsidianBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = TextSecondary,
                maxLines = 1,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = accentColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SessionFpsLineGraph(
    samples: List<Int>,
    maxRecordedFps: Int,
    modifier: Modifier = Modifier,
) {
    val peakSample = remember(samples, maxRecordedFps) {
        max(maxRecordedFps, samples.maxOrNull() ?: 60)
    }
    val topScale = remember(peakSample) {
        when {
            peakSample > 120 -> 144
            peakSample > 90 -> 120
            peakSample > 60 -> 90
            else -> 60
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(GraphTroughBg),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 12f || h <= 12f) return@Canvas

            val corner = 10.dp.toPx()
            drawRoundRect(
                color = GraphTroughBg,
                cornerRadius = CornerRadius(corner, corner),
            )
            drawRoundRect(
                color = Color(0xFF1E293B),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = 1.dp.toPx()),
            )

            val padLeft = 8.dp.toPx()
            val padRight = 8.dp.toPx()
            val padTop = 10.dp.toPx()
            val padBottom = 10.dp.toPx()
            val plotW = (w - padLeft - padRight).coerceAtLeast(1f)
            val plotH = (h - padTop - padBottom).coerceAtLeast(1f)

            // Horizontal guide lines for 55 FPS (smooth) and 35 FPS (warning)
            val guide55Y = padTop + plotH * (1f - (55f / topScale.toFloat()).coerceIn(0f, 1f))
            val guide35Y = padTop + plotH * (1f - (35f / topScale.toFloat()).coerceIn(0f, 1f))
            drawLine(
                color = Color(0x2210B981),
                start = Offset(padLeft, guide55Y),
                end = Offset(w - padRight, guide55Y),
                strokeWidth = 0.8.dp.toPx(),
            )
            drawLine(
                color = Color(0x22F59E0B),
                start = Offset(padLeft, guide35Y),
                end = Offset(w - padRight, guide35Y),
                strokeWidth = 0.8.dp.toPx(),
            )

            if (samples.isEmpty()) return@Canvas

            val points = samples.mapIndexed { idx, fps ->
                val x = if (samples.size == 1) {
                    padLeft + plotW * 0.5f
                } else {
                    padLeft + (idx.toFloat() / (samples.size - 1).toFloat()) * plotW
                }
                val norm = (fps.toFloat() / topScale.toFloat()).coerceIn(0f, 1f)
                val y = padTop + plotH * (1f - norm)
                Offset(x, y)
            }

            if (points.size == 1) {
                drawCircle(
                    color = sessionFpsColor(samples.first()),
                    radius = 3.5.dp.toPx(),
                    center = points.first(),
                )
                return@Canvas
            }

            // Soft translucent fill under full smooth curve
            val avgSample = samples.average().toInt()
            val fillTint = sessionFpsColor(avgSample)
            val fillPath = Path().apply {
                moveTo(points.first().x, padTop + plotH)
                lineTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    val prev = points[i - 1]
                    val curr = points[i]
                    val midX = (prev.x + curr.x) * 0.5f
                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                }
                lineTo(points.last().x, padTop + plotH)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(fillTint.copy(alpha = 0.24f), Color.Transparent),
                    startY = padTop,
                    endY = padTop + plotH,
                ),
            )

            // Smooth color-coded cubic segments (Emerald >=55, Amber 35-54, Coral Red <35)
            val strokePx = 2.2.dp.toPx()
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) * 0.5f
                val segColor = sessionFpsColor(minOf(samples[i - 1], samples[i]))
                val segPath = Path().apply {
                    moveTo(prev.x, prev.y)
                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                }
                drawPath(
                    path = segPath,
                    color = segColor,
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }

        // Subtle Y-axis scale label
        Text(
            text = "${topScale} FPS",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.sp,
            ),
            color = TextSecondary.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 8.dp, top = 4.dp),
        )
    }
}

private fun sessionFpsColor(fps: Int): Color = when {
    fps >= 55 -> HyperEmerald
    fps >= 35 -> HyperAmber
    else -> HyperRed
}

private fun formatProfilerDuration(durationSec: Int): String {
    val safeSec = durationSec.coerceAtLeast(0)
    val hours = safeSec / 3600
    val minutes = (safeSec % 3600) / 60
    val seconds = safeSec % 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}
