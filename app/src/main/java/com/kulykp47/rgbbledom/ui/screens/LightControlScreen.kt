package com.kulykp47.rgbbledom.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kulykp47.rgbbledom.model.ColorMath
import com.kulykp47.rgbbledom.model.ColorPreset
import com.kulykp47.rgbbledom.model.RgbColor
import com.kulykp47.rgbbledom.state.LedUiState
import com.kulykp47.rgbbledom.ui.components.ColorWheel
import com.kulykp47.rgbbledom.ui.components.ExpressivePowerButton
import com.kulykp47.rgbbledom.ui.components.LedStripVisualizerCard
import com.kulykp47.rgbbledom.ui.theme.LocalLedAccent
import com.kulykp47.rgbbledom.ui.theme.MonoFontFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
@Composable
fun LightControlScreen(
    state: LedUiState,
    onTogglePower: () -> Unit,
    onColorWheelInput: (RgbColor) -> Unit,
    onColorWheelCommit: (RgbColor) -> Unit,
    onApplyHex: (String) -> Boolean,
    onBrightnessInput: (Int) -> Unit,
    onBrightnessCommit: (Int) -> Unit,
    onPresetClick: (Int) -> Unit,
    onPresetLongPress: (Int) -> Unit,
    onTogglePresetEdit: () -> Unit,
    onResetPresets: () -> Unit,
    onCopyHexFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    val accent = LocalLedAccent.current

    val currentHex = remember(state.rgb) { ColorMath.rgbToHex(state.rgb) }
    var hexFieldText by remember { mutableStateOf(currentHex) }
    var hexFocused by remember { mutableStateOf(false) }

    LaunchedEffect(currentHex, hexFocused) {
        if (!hexFocused) {
            hexFieldText = currentHex
        }
    }

    var sliderValue by remember { mutableFloatStateOf(state.brightness.toFloat()) }
    LaunchedEffect(state.brightness) {
        if (sliderValue.roundToInt() != state.brightness) {
            sliderValue = state.brightness.toFloat()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Live LED Strip Visualizer
        item(key = "strip") {
            LedStripVisualizerCard(
                rgb = state.displayRgb,
                brightnessPercent = state.displayBrightness,
                isPowerOn = state.power,
                modeLabel = state.stripModeLabel,
            )
        }

        // 2. Hero Power + Color Wheel + HEX/RGB Card
        item(key = "wheel_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Header with expressive morphing power button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "Управление светом",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = if (state.power) {
                                    "Питание включено · касайтесь круга"
                                } else {
                                    "Питание выключено"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (state.power) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                            ) {
                                Text(
                                    text = if (state.power) "ВКЛ" else "ВЫКЛ",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (state.power) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            ExpressivePowerButton(
                                isOn = state.power,
                                onToggle = onTogglePower,
                                size = 62.dp,
                            )
                        }
                    }

                    // Smooth HSV Color Wheel
                    ColorWheel(
                        rgb = state.rgb,
                        onColorInput = onColorWheelInput,
                        onColorCommit = onColorWheelCommit,
                        modifier = Modifier.size(264.dp),
                    )

                    // HEX Input + Copy + RGB Readout
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color(state.rgb.r, state.rgb.g, state.rgb.b))
                                        .border(
                                            width = 2.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape,
                                        ),
                                )

                                OutlinedTextField(
                                    value = hexFieldText,
                                    onValueChange = { hexFieldText = it.take(7).uppercase() },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (!onApplyHex(hexFieldText)) {
                                                hexFieldText = currentHex
                                            }
                                            focusManager.clearFocus()
                                        },
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .onFocusChanged { fs ->
                                            if (hexFocused && !fs.isFocused) {
                                                if (!onApplyHex(hexFieldText)) {
                                                    hexFieldText = currentHex
                                                }
                                            }
                                            hexFocused = fs.isFocused
                                        },
                                )

                                FilledTonalIconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("HEX", currentHex))
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onCopyHexFeedback("Цвет $currentHex скопирован")
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Копировать HEX",
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "RGB-каналы",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "R ${state.rgb.r}  ·  G ${state.rgb.g}  ·  B ${state.rgb.b}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Brightness Card
        item(key = "brightness_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Brightness6,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Яркость",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "${sliderValue.roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Slider(
                        value = sliderValue,
                        onValueChange = { next ->
                            sliderValue = next
                            onBrightnessInput(next.roundToInt())
                        },
                        onValueChangeFinished = {
                            onBrightnessCommit(sliderValue.roundToInt())
                        },
                        valueRange = 1f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = if (state.power) accent.liveColor else MaterialTheme.colorScheme.primary,
                            activeTrackColor = if (state.power) accent.liveColor else MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                    )
                }
            }
        }

        // 4. 8 Quick Presets Card
        item(key = "presets_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Быстрые пресеты",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FilterChip(
                                selected = state.presetEditMode,
                                onClick = onTogglePresetEdit,
                                label = {
                                    Text(if (state.presetEditMode) "Готово" else "Перезаписать")
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (state.presetEditMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                shape = RoundedCornerShape(999.dp),
                            )
                            TextButton(
                                onClick = onResetPresets,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Сбросить пресеты",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = state.presetEditMode) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Text(
                                text = "Нажмите на любой пресет ниже, чтобы сохранить в него текущий цвет $currentHex.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            )
                        }
                    }

                    // 2-column grid of 8 presets
                    val rows = state.presets.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEachIndexed { rowIdx, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEachIndexed { colIdx, preset ->
                                    val idx = rowIdx * 2 + colIdx
                                    val presetHex = ColorMath.rgbToHex(preset.rgb)
                                    val isActive = !state.presetEditMode && presetHex == currentHex
                                    PresetCardItem(
                                        preset = preset,
                                        isActive = isActive,
                                        isEditMode = state.presetEditMode,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onPresetClick(idx)
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onPresetLongPress(idx)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Text(
                        text = "Совет: долгое нажатие на любой пресет сразу сохраняет в него текущий цвет.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(6.dp)) }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PresetCardItem(
    preset: ColorPreset,
    isActive: Boolean,
    isEditMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val swatchColor = Color(preset.r, preset.g, preset.b)
    val bgColor by animateColorAsState(
        targetValue = when {
            isEditMode -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
            isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "presetBg",
    )

    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .then(
                if (isActive) {
                    Modifier.border(1.5.dp, swatchColor.copy(alpha = 0.85f), shape)
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = bgColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isEditMode) "Записать" else ColorMath.rgbToHex(preset.rgb),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = if (isEditMode) MaterialTheme.typography.labelSmall.fontFamily else MonoFontFamily,
                    ),
                    color = if (isEditMode) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}
