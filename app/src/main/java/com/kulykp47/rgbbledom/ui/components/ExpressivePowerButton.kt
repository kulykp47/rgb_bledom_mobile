package com.kulykp47.rgbbledom.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kulykp47.rgbbledom.ui.theme.LocalLedAccent
import com.kulykp47.rgbbledom.ui.theme.contrastContentColor

/**
 * Material 3 Expressive morphing Power Button:
 * - ON: MaterialShapes.Cookie9Sided rotating gently with live LED radial aura & spring bounce
 * - OFF: Calm rounded squircle in tonal surfaceContainerHighest
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressivePowerButton(
    isOn: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
) {
    val accent = LocalLedAccent.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.88f
            isOn -> 1.04f
            else -> 0.96f
        },
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "powerBtnScale",
    )

    val containerColor by animateColorAsState(
        targetValue = if (isOn) accent.liveColor else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "powerContainerColor",
    )

    val iconTint by animateColorAsState(
        targetValue = if (isOn) accent.liveColor.contrastContentColor() else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "powerIconTint",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "powerSpin")
    val slowAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cookieRotation",
    )

    val cookieShape = MaterialShapes.Cookie9Sided.toShape()
    val offShape = RoundedCornerShape(22.dp)
    val activeShape = if (isOn) cookieShape else offShape

    Box(
        modifier = modifier
            .size(size + 18.dp)
            .semantics {
                contentDescription = if (isOn) "Выключить светодиодную ленту" else "Включить светодиодную ленту"
            },
        contentAlignment = Alignment.Center,
    ) {
        // Dynamic LED halo behind scalloped shape when ON
        if (isOn) {
            val haloAlpha = 0.25f + accent.brightnessFraction * 0.38f
            Canvas(modifier = Modifier.size(size + 18.dp)) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.liveColor.copy(alpha = haloAlpha),
                            Color.Transparent,
                        ),
                    ),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(size)
                .scale(scale)
                .rotate(if (isOn) slowAngle else 0f)
                .clip(activeShape)
                .background(containerColor)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Switch,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggle()
                },
            contentAlignment = Alignment.Center,
        ) {
            // Counter-rotate icon so the power symbol always stays perfectly upright!
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier
                    .size(size * 0.46f)
                    .rotate(if (isOn) -slowAngle else 0f),
            )
        }
    }
}
