package com.kulykp47.rgbbledom.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kulykp47.rgbbledom.model.ColorMath
import com.kulykp47.rgbbledom.model.RgbColor
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ColorWheel(
    rgb: RgbColor,
    onColorInput: (RgbColor) -> Unit,
    onColorCommit: (RgbColor) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnInput by rememberUpdatedState(onColorInput)
    val latestOnCommit by rememberUpdatedState(onColorCommit)

    var isDragging by remember { mutableStateOf(false) }
    var internalHue by remember { mutableFloatStateOf(36f) }
    var internalSat by remember { mutableFloatStateOf(0.82f) }

    // Synchronize external color changes when user isn't actively dragging
    if (!isDragging) {
        val hsv = ColorMath.rgbToHsv(rgb.r, rgb.g, rgb.b)
        if (hsv.s > 0.005f) {
            internalHue = hsv.h
        }
        internalSat = hsv.s
    }

    var canvasSizePx by remember { mutableIntStateOf(0) }
    val cachedWheel: ImageBitmap? = remember(canvasSizePx) {
        if (canvasSizePx <= 0) null else buildColorWheelBitmap(canvasSizePx)
    }

    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.24f else 1.0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "wheelThumbScale",
    )

    val ringBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    fun resolveTouch(position: Offset, sizePx: Int, paddingPx: Float): RgbColor {
        val center = sizePx / 2f
        val radius = (center - paddingPx).coerceAtLeast(1f)
        val dx = position.x - center
        val dy = position.y - center
        val dist = hypot(dx, dy)
        val clamped = min(dist, radius)

        var angle = (atan2(dy, dx) * 180.0 / PI).toFloat()
        if (angle < 0f) angle += 360f

        internalHue = angle
        internalSat = (clamped / radius).coerceIn(0f, 1f)
        return ColorMath.hsvToRgb(internalHue, internalSat, 1f)
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .onSizeChanged { sz ->
                val side = min(sz.width, sz.height)
                if (side > 0 && side != canvasSizePx) {
                    canvasSizePx = side
                }
            },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(canvasSizePx) {
                    if (canvasSizePx <= 0) return@pointerInput
                    val pad = 18.dp.toPx()
                    detectTapGestures { offset ->
                        val picked = resolveTouch(offset, canvasSizePx, pad)
                        latestOnInput(picked)
                        latestOnCommit(picked)
                    }
                }
                .pointerInput(canvasSizePx) {
                    if (canvasSizePx <= 0) return@pointerInput
                    val pad = 18.dp.toPx()
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            val picked = resolveTouch(startOffset, canvasSizePx, pad)
                            latestOnInput(picked)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val picked = resolveTouch(change.position, canvasSizePx, pad)
                            latestOnInput(picked)
                        },
                        onDragEnd = {
                            isDragging = false
                            val finalRgb = ColorMath.hsvToRgb(internalHue, internalSat, 1f)
                            latestOnCommit(finalRgb)
                        },
                        onDragCancel = {
                            isDragging = false
                            val finalRgb = ColorMath.hsvToRgb(internalHue, internalSat, 1f)
                            latestOnCommit(finalRgb)
                        },
                    )
                },
        ) {
            val side = min(size.width, size.height)
            val center = Offset(size.width / 2f, size.height / 2f)
            val pad = 18.dp.toPx()
            val radius = (side / 2f - pad).coerceAtLeast(1f)

            cachedWheel?.let { bmp ->
                val dstSide = side.roundToInt()
                val offsetX = ((size.width - dstSide) / 2f).roundToInt()
                val offsetY = ((size.height - dstSide) / 2f).roundToInt()
                drawImage(
                    image = bmp,
                    dstOffset = IntOffset(offsetX, offsetY),
                    dstSize = IntSize(dstSide, dstSide),
                )
            }

            // Crisp expressive outer rim
            drawCircle(
                color = ringBorderColor,
                radius = radius + 1.dp.toPx(),
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )

            // Thumb coordinates
            val rad = internalHue * (PI / 180.0)
            val tx = center.x + (cos(rad) * internalSat * radius).toFloat()
            val ty = center.y + (sin(rad) * internalSat * radius).toFloat()
            val thumbCenter = Offset(tx, ty)
            val thumbRgb = ColorMath.hsvToRgb(internalHue, internalSat, 1f)
            val thumbColor = Color(thumbRgb.r, thumbRgb.g, thumbRgb.b)

            val thumbRadius = 14.dp.toPx() * thumbScale

            // Soft drop shadow halo
            drawCircle(
                color = Color.Black.copy(alpha = 0.38f),
                radius = thumbRadius + 2.5.dp.toPx(),
                center = thumbCenter + Offset(0f, 2.dp.toPx()),
            )

            // White expressive outer ring
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = thumbCenter,
            )

            // Inner live color fill
            drawCircle(
                color = thumbColor,
                radius = (thumbRadius - 3.5.dp.toPx()).coerceAtLeast(4f),
                center = thumbCenter,
            )

            // Subtle inner dark hairline for light colors (white/yellow)
            drawCircle(
                color = Color.Black.copy(alpha = 0.22f),
                radius = (thumbRadius - 3.5.dp.toPx()).coerceAtLeast(4f),
                center = thumbCenter,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

private fun buildColorWheelBitmap(sizePx: Int): ImageBitmap {
    // Cap backing bitmap to 520px for instant generation & crisp rendering
    val renderSide = sizePx.coerceIn(180, 520)
    val bmp = Bitmap.createBitmap(renderSide, renderSide, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(renderSide * renderSide)
    val cx = renderSide / 2f
    val cy = renderSide / 2f
    // Match 18dp padding proportion (~7.5% margin)
    val margin = renderSide * 0.072f
    val r = (renderSide / 2f - margin).coerceAtLeast(1f)
    val radToDeg = (180.0 / PI).toFloat()

    for (y in 0 until renderSide) {
        val dy = y - cy
        val rowOffset = y * renderSide
        for (x in 0 until renderSide) {
            val dx = x - cx
            val dist = hypot(dx, dy)
            if (dist <= r + 1.2f) {
                val sat = (dist / r).coerceAtMost(1f)
                var angle = atan2(dy, dx) * radToDeg
                if (angle < 0f) angle += 360f
                val c = ColorMath.hsvToRgb(angle, sat, 1f)
                val alpha = if (dist > r) {
                    ((1f - (dist - r) / 1.2f).coerceIn(0f, 1f) * 255f).roundToInt()
                } else {
                    255
                }
                pixels[rowOffset + x] = (alpha shl 24) or (c.r shl 16) or (c.g shl 8) or c.b
            }
        }
    }
    bmp.setPixels(pixels, 0, renderSide, 0, 0, renderSide, renderSide)
    return bmp.asImageBitmap()
}
