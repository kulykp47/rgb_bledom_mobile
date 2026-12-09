package com.kulykp47.rgbbledom.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kulykp47.rgbbledom.model.RgbColor

@Composable
fun LedStripVisualizerCard(
    rgb: RgbColor,
    brightnessPercent: Int,
    isPowerOn: Boolean,
    modeLabel: String,
    modifier: Modifier = Modifier,
    diodeCount: Int = 24,
) {
    val level = if (isPowerOn) (brightnessPercent.coerceIn(0, 100) / 100f) else 0f
    val lit = isPowerOn && level > 0.005f
    val liveColor = Color(rgb.r.coerceIn(0, 255), rgb.g.coerceIn(0, 255), rgb.b.coerceIn(0, 255))

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Индикатор ленты",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = modeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }

            val trackShape = RoundedCornerShape(16.dp)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(trackShape)
                    .background(Color(0xFF0A0C12))
                    .border(
                        width = 1.dp,
                        color = if (lit) {
                            liveColor.copy(alpha = 0.24f + level * 0.28f)
                        } else {
                            Color.White.copy(alpha = 0.08f)
                        },
                        shape = trackShape,
                    ),
            ) {
                if (lit) {
                    // Ambient strip diffuser wash
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                liveColor.copy(alpha = level * 0.24f),
                                liveColor.copy(alpha = level * 0.36f),
                                liveColor.copy(alpha = level * 0.22f),
                            ),
                        ),
                    )
                }

                val hPad = 10.dp.toPx()
                val usableW = (size.width - hPad * 2f).coerceAtLeast(1f)
                val step = usableW / diodeCount
                val diodeW = (step * 0.56f).coerceIn(4f, 14.dp.toPx())
                val diodeH = 12.dp.toPx()
                val centerY = size.height / 2f

                val coreColor = if (lit) {
                    liveColor.copy(alpha = 0.28f + level * 0.72f)
                } else {
                    Color.White.copy(alpha = 0.09f)
                }

                for (i in 0 until diodeCount) {
                    val cx = hPad + step * (i + 0.5f)
                    if (lit) {
                        val glowR = (8.dp.toPx() + level * 14.dp.toPx())
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    liveColor.copy(alpha = level * 0.68f),
                                    Color.Transparent,
                                ),
                                center = Offset(cx, centerY),
                                radius = glowR,
                            ),
                            radius = glowR,
                            center = Offset(cx, centerY),
                        )
                    }

                    drawRoundRect(
                        color = coreColor,
                        topLeft = Offset(cx - diodeW / 2f, centerY - diodeH / 2f),
                        size = Size(diodeW, diodeH),
                        cornerRadius = CornerRadius(diodeW / 2f, diodeW / 2f),
                    )

                    if (lit && level > 0.35f) {
                        // Subtle bright hotspot core
                        drawRoundRect(
                            color = Color.White.copy(alpha = (level - 0.35f) * 0.55f),
                            topLeft = Offset(cx - diodeW * 0.26f, centerY - diodeH * 0.24f),
                            size = Size(diodeW * 0.52f, diodeH * 0.48f),
                            cornerRadius = CornerRadius(diodeW / 3f, diodeW / 3f),
                        )
                    }
                }
            }
        }
    }
}
