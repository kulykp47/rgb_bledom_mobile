package com.kulykp47.rgbbledom.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kulykp47.rgbbledom.ble.LedProtocols
import com.kulykp47.rgbbledom.model.BuiltInEffect
import com.kulykp47.rgbbledom.model.ColorMath
import com.kulykp47.rgbbledom.model.EffectCategory
import com.kulykp47.rgbbledom.model.EffectColorSlot
import com.kulykp47.rgbbledom.model.FavoriteEffect
import com.kulykp47.rgbbledom.model.LightMode
import com.kulykp47.rgbbledom.model.RgbColor
import com.kulykp47.rgbbledom.state.LedUiState
import com.kulykp47.rgbbledom.ui.components.ColorPickerDialog
import com.kulykp47.rgbbledom.ui.components.LedStripVisualizerCard
import com.kulykp47.rgbbledom.ui.theme.MonoFontFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EffectsScreen(
    state: LedUiState,
    onToggleDualEffect: () -> Unit,
    onSwapColors: () -> Unit,
    onSlotColorChange: (Int, RgbColor) -> Unit,
    onSlotHexApply: (Int, String) -> Boolean,
    onSlotBrightnessChange: (Int, Int, Boolean) -> Unit,
    onCopyWheelToSlot: (Int) -> Unit,
    onSpeedChange: (Int, Boolean) -> Unit,
    onSaveFavorite: (String) -> Unit,
    onLoadFavorite: (String) -> Unit,
    onUpdateFavorite: (String) -> Unit,
    onDeleteFavorite: (String) -> Unit,
    onSelectBuiltInEffect: (String) -> Unit,
    onBuiltInSpeedChange: (Int, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var subTab by remember { mutableIntStateOf(0) } // 0 = Цикл 2 цветов, 1 = Встроенные
    var pickingSlot by remember { mutableIntStateOf(0) } // 0 = none, 1 = color1, 2 = color2

    var showSaveFavForm by remember { mutableStateOf(false) }
    var favNameInput by remember { mutableStateOf("") }
    var selectedBuiltInCategory by remember { mutableStateOf<EffectCategory?>(null) }

    if (pickingSlot == 1 || pickingSlot == 2) {
        val initial = if (pickingSlot == 1) state.effectColor1.rgb else state.effectColor2.rgb
        ColorPickerDialog(
            title = if (pickingSlot == 1) "Выбор Цвета 1" else "Выбор Цвета 2",
            initialColor = initial,
            onDismiss = { pickingSlot = 0 },
            onColorSelected = { rgb ->
                onSlotColorChange(pickingSlot, rgb)
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Live LED strip preview
        item(key = "effects_strip") {
            LedStripVisualizerCard(
                rgb = state.displayRgb,
                brightnessPercent = state.displayBrightness,
                isPowerOn = state.power,
                modeLabel = state.stripModeLabel,
            )
        }

        // Expressive connected ToggleButton switcher: Dual Loop vs Built-in Hardware Modes
        item(key = "effects_subtab") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                ToggleButton(
                    checked = subTab == 0,
                    onCheckedChange = { if (it) subTab = 0 },
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                    colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Цикл 2 цветов", maxLines = 1)
                }
                ToggleButton(
                    checked = subTab == 1,
                    onCheckedChange = { if (it) subTab = 1 },
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Встроенные (16)", maxLines = 1)
                }
            }
        }

        if (subTab == 0) {
            // 1. Hero Dual-Color Control & Live Playhead Preview
            item(key = "dual_hero") {
                val c1 = state.effectColor1
                val c2 = state.effectColor2
                val h1 = ColorMath.rgbToHex(c1.rgb)
                val h2 = ColorMath.rgbToHex(c2.rgb)
                val isRunning = state.isDualRunning

                val scaled1 = ColorMath.scaleRgbByBrightness(c1.r, c1.g, c1.b, c1.brightness.coerceAtLeast(15))
                val scaled2 = ColorMath.scaleRgbByBrightness(c2.r, c2.g, c2.b, c2.brightness.coerceAtLeast(15))
                val gradColor1 = Color(scaled1.r, scaled1.g, scaled1.b)
                val gradColor2 = Color(scaled2.r, scaled2.g, scaled2.b)

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Цикл Цвет 1 ⇄ Цвет 2",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = "Плавный переход цвета и яркости",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Action Buttons Row: Start/Stop + Swap
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleDualEffect()
                                },
                                shape = RoundedCornerShape(20.dp),
                                colors = if (isRunning) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                contentPadding = PaddingValues(vertical = 14.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isRunning) "Остановить" else "Запустить",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }

                            FilledTonalIconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSwapColors()
                                },
                                modifier = Modifier.size(52.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Поменять цвета местами",
                                )
                            }
                        }

                        // Live Gradient Track & Playhead Box
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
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
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = when {
                                            isRunning -> state.dualSample.direction
                                            state.mode == LightMode.DUAL_EFFECT && !state.power -> "Пауза (питание выкл)"
                                            else -> "Остановлен"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isRunning) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                    Text(
                                        text = if (isRunning) {
                                            "${ColorMath.rgbToHex(state.dualSample.rgb)} · ${state.dualSample.brightness}%"
                                        } else {
                                            "$h1 (${c1.brightness}%) ⇄ $h2 (${c2.brightness}%)"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }

                                // Gradient bar with live animated playhead thumb
                                val playheadU = if (isRunning) state.dualSample.u else 0f
                                val liveDotColor = if (isRunning) {
                                    Color(state.dualSample.rgb.r, state.dualSample.rgb.g, state.dualSample.rgb.b)
                                } else {
                                    gradColor1
                                }

                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(26.dp),
                                ) {
                                    val barH = 14.dp.toPx()
                                    val barTop = (size.height - barH) / 2f
                                    val pad = 11.dp.toPx()
                                    val trackW = (size.width - pad * 2f).coerceAtLeast(1f)

                                    drawRoundRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(gradColor1, gradColor2),
                                            startX = pad,
                                            endX = pad + trackW,
                                        ),
                                        topLeft = Offset(pad, barTop),
                                        size = androidx.compose.ui.geometry.Size(trackW, barH),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(barH / 2f, barH / 2f),
                                    )

                                    val px = pad + trackW * playheadU.coerceIn(0f, 1f)
                                    val py = size.height / 2f
                                    drawCircle(
                                        color = Color.Black.copy(alpha = 0.4f),
                                        radius = 12.dp.toPx(),
                                        center = Offset(px, py + 1.dp.toPx()),
                                    )
                                    drawCircle(
                                        color = Color.White,
                                        radius = 10.5.dp.toPx(),
                                        center = Offset(px, py),
                                    )
                                    drawCircle(
                                        color = liveDotColor,
                                        radius = 7.5.dp.toPx(),
                                        center = Offset(px, py),
                                    )
                                    drawCircle(
                                        color = Color.Black.copy(alpha = 0.2f),
                                        radius = 7.5.dp.toPx(),
                                        center = Offset(px, py),
                                        style = Stroke(width = 1.dp.toPx()),
                                    )
                                }

                                AnimatedVisibility(visible = isRunning) {
                                    LinearWavyProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = Color(
                                            state.dualSample.rgb.r,
                                            state.dualSample.rgb.g,
                                            state.dualSample.rgb.b,
                                        ),
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Color 1 Slot Card
            item(key = "slot_1") {
                DualColorSlotCard(
                    title = "Цвет 1",
                    brightnessLabel = "Яркость 1",
                    slot = state.effectColor1,
                    onPickColorClick = { pickingSlot = 1 },
                    onHexApply = { onSlotHexApply(1, it) },
                    onBrightnessChange = { b, commit -> onSlotBrightnessChange(1, b, commit) },
                    onCopyFromWheel = { onCopyWheelToSlot(1) },
                )
            }

            // 3. Color 2 Slot Card
            item(key = "slot_2") {
                DualColorSlotCard(
                    title = "Цвет 2",
                    brightnessLabel = "Яркость 2",
                    slot = state.effectColor2,
                    onPickColorClick = { pickingSlot = 2 },
                    onHexApply = { onSlotHexApply(2, it) },
                    onBrightnessChange = { b, commit -> onSlotBrightnessChange(2, b, commit) },
                    onCopyFromWheel = { onCopyWheelToSlot(2) },
                )
            }

            // 4. Transition Speed Card
            item(key = "dual_speed") {
                var speedSlider by remember { mutableFloatStateOf(state.speed.toFloat()) }
                LaunchedEffect(state.speed) {
                    if (speedSlider.roundToInt() != state.speed) {
                        speedSlider = state.speed.toFloat()
                    }
                }
                val cycleSec = String.format("%.1f", ColorMath.getCycleDurationMs(speedSlider.roundToInt()) / 1000.0)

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
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Скорость перехода",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "${speedSlider.roundToInt()}% · $cycleSec сек",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Slider(
                            value = speedSlider,
                            onValueChange = {
                                speedSlider = it
                                onSpeedChange(it.roundToInt(), false)
                            },
                            onValueChangeFinished = {
                                onSpeedChange(speedSlider.roundToInt(), true)
                            },
                            valueRange = 1f..100f,
                        )
                    }
                }
            }

            // 5. Saved Favorite Custom Effects Card
            item(key = "favorites_card") {
                val focusManager = LocalFocusManager.current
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Избранные эффекты",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = "${state.favoriteEffects.size}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }

                            FilledTonalButton(
                                onClick = {
                                    showSaveFavForm = !showSaveFavForm
                                    if (showSaveFavForm) favNameInput = ""
                                },
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("В избранное", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        AnimatedVisibility(visible = showSaveFavForm) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = favNameInput,
                                    onValueChange = { favNameInput = it.take(36) },
                                    singleLine = true,
                                    placeholder = { Text("Название (напр.: Закат, Ночник, Неон)") },
                                    shape = RoundedCornerShape(18.dp),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            onSaveFavorite(favNameInput)
                                            favNameInput = ""
                                            showSaveFavForm = false
                                            focusManager.clearFocus()
                                        },
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(onClick = {
                                        showSaveFavForm = false
                                        favNameInput = ""
                                    }) {
                                        Text("Отмена")
                                    }
                                    Button(
                                        onClick = {
                                            onSaveFavorite(favNameInput)
                                            favNameInput = ""
                                            showSaveFavForm = false
                                            focusManager.clearFocus()
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Text("Сохранить")
                                    }
                                }
                            }
                        }

                        if (state.favoriteEffects.isEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Text(
                                    text = "Нажмите «★ В избранное», чтобы сохранить текущую пару цветов, яркости и скорость. Нажатие на сохранённый эффект загрузит его в редактор без немедленного запуска.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                state.favoriteEffects.forEach { fx ->
                                    FavoriteEffectCard(
                                        effect = fx,
                                        isSelected = state.selectedFavoriteEffectId == fx.id,
                                        onLoad = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onLoadFavorite(fx.id)
                                        },
                                        onUpdate = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onUpdateFavorite(fx.id)
                                        },
                                        onDelete = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onDeleteFavorite(fx.id)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Built-in Hardware Controller Effects (16 modes from protocols.js)
            item(key = "builtin_speed") {
                var builtInSlider by remember { mutableFloatStateOf(state.builtInSpeed.toFloat()) }
                LaunchedEffect(state.builtInSpeed) {
                    if (builtInSlider.roundToInt() != state.builtInSpeed) {
                        builtInSlider = state.builtInSpeed.toFloat()
                    }
                }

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
                            Text(
                                text = "Скорость встроенного режима",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "${builtInSlider.roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Slider(
                            value = builtInSlider,
                            onValueChange = {
                                builtInSlider = it
                                onBuiltInSpeedChange(it.roundToInt(), false)
                            },
                            onValueChangeFinished = {
                                onBuiltInSpeedChange(builtInSlider.roundToInt(), true)
                            },
                            valueRange = 1f..100f,
                        )
                        Text(
                            text = "Встроенные режимы исполняются самим контроллером (Triones 0x25..0x38 / ELK-BLEDOM 0x88..0x9C) и продолжают работать даже после отключения телефона.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item(key = "builtin_categories") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedBuiltInCategory == null,
                        onClick = { selectedBuiltInCategory = null },
                        label = { Text("Все") },
                        shape = RoundedCornerShape(999.dp),
                    )
                    EffectCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedBuiltInCategory == cat,
                            onClick = {
                                selectedBuiltInCategory = if (selectedBuiltInCategory == cat) null else cat
                            },
                            label = { Text(cat.label) },
                            shape = RoundedCornerShape(999.dp),
                        )
                    }
                }
            }

            val visibleEffects = LedProtocols.BUILT_IN_EFFECTS.filter {
                selectedBuiltInCategory == null || it.category == selectedBuiltInCategory
            }
            val effectRows = visibleEffects.chunked(2)

            items(effectRows.size, key = { idx -> "builtin_row_$idx" }) { rowIdx ->
                val pair = effectRows[rowIdx]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { effect ->
                        val isActive = state.mode == LightMode.BUILTIN_EFFECT &&
                            state.activeBuiltInEffectId == effect.id &&
                            state.power
                        BuiltInEffectCard(
                            effect = effect,
                            isActive = isActive,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectBuiltInEffect(effect.id)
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

        item { Spacer(modifier = Modifier.height(6.dp)) }
    }
}

@Composable
private fun DualColorSlotCard(
    title: String,
    brightnessLabel: String,
    slot: EffectColorSlot,
    onPickColorClick: () -> Unit,
    onHexApply: (String) -> Boolean,
    onBrightnessChange: (Int, Boolean) -> Unit,
    onCopyFromWheel: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val slotColor = Color(slot.r, slot.g, slot.b)
    val currentHex = remember(slot.r, slot.g, slot.b) { ColorMath.rgbToHex(slot.rgb) }

    var hexText by remember { mutableStateOf(currentHex) }
    var isFocused by remember { mutableStateOf(false) }
    LaunchedEffect(currentHex, isFocused) {
        if (!isFocused) hexText = currentHex
    }

    var brightSlider by remember { mutableFloatStateOf(slot.brightness.toFloat()) }
    LaunchedEffect(slot.brightness) {
        if (brightSlider.roundToInt() != slot.brightness) {
            brightSlider = slot.brightness.toFloat()
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(slotColor),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                TextButton(
                    onClick = onCopyFromWheel,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Colorize,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("С круга", style = MaterialTheme.typography.labelLarge)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Tappable color picker swatch
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(slotColor)
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(18.dp),
                        )
                        .clickable(onClick = onPickColorClick),
                )

                OutlinedTextField(
                    value = hexText,
                    onValueChange = { hexText = it.take(7).uppercase() },
                    singleLine = true,
                    label = { Text("HEX") },
                    textStyle = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (!onHexApply(hexText)) hexText = currentHex
                            focusManager.clearFocus()
                        },
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { fs ->
                            if (isFocused && !fs.isFocused) {
                                if (!onHexApply(hexText)) hexText = currentHex
                            }
                            isFocused = fs.isFocused
                        },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = brightnessLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${brightSlider.roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                    )
                }
                Slider(
                    value = brightSlider,
                    onValueChange = {
                        brightSlider = it
                        onBrightnessChange(it.roundToInt(), false)
                    },
                    onValueChangeFinished = {
                        onBrightnessChange(brightSlider.roundToInt(), true)
                    },
                    valueRange = 1f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = slotColor,
                        activeTrackColor = slotColor,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
                )
            }
        }
    }
}

@Composable
private fun FavoriteEffectCard(
    effect: FavoriteEffect,
    isSelected: Boolean,
    onLoad: () -> Unit,
    onUpdate: () -> Unit,
    onDelete: () -> Unit,
) {
    val s1 = ColorMath.scaleRgbByBrightness(
        effect.color1.r,
        effect.color1.g,
        effect.color1.b,
        effect.color1.brightness.coerceAtLeast(15),
    )
    val s2 = ColorMath.scaleRgbByBrightness(
        effect.color2.r,
        effect.color2.g,
        effect.color2.b,
        effect.color2.brightness.coerceAtLeast(15),
    )
    val h1 = ColorMath.rgbToHex(effect.color1.rgb)
    val h2 = ColorMath.rgbToHex(effect.color2.rgb)
    val shape = RoundedCornerShape(20.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onLoad)
            .then(
                if (isSelected) {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(s1.r, s1.g, s1.b), Color(s2.r, s2.g, s2.b)),
                        ),
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = effect.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$h1 (${effect.color1.brightness}%) ⇄ $h2 (${effect.color2.brightness}%) · ${effect.speed}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onUpdate,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = "Перезаписать текущими настройками",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Удалить из избранного",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun BuiltInEffectCard(
    effect: BuiltInEffect,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val parsedColors = remember(effect.previewColors) {
        val list = effect.previewColors.mapNotNull { hex ->
            ColorMath.hexToRgb(hex)?.let { Color(it.r, it.g, it.b) }
        }
        when {
            list.isEmpty() -> listOf(Color.White, Color.White)
            list.size == 1 -> listOf(list[0].copy(alpha = 0.25f), list[0], list[0].copy(alpha = 0.25f))
            else -> list
        }
    }

    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick)
            .then(
                if (isActive) {
                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
                } else {
                    Modifier
                },
            ),
        shape = shape,
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(parsedColors)),
            )
            Text(
                text = effect.name,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = effect.category.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
