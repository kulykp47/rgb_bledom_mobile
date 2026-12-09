package com.kulykp47.rgbbledom.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.kulykp47.rgbbledom.model.ColorMath
import com.kulykp47.rgbbledom.model.DefaultPresets
import com.kulykp47.rgbbledom.model.RgbColor
import com.kulykp47.rgbbledom.ui.theme.MonoFontFamily

@Composable
fun ColorPickerDialog(
    title: String,
    initialColor: RgbColor,
    onDismiss: () -> Unit,
    onColorSelected: (RgbColor) -> Unit,
) {
    var currentRgb by remember(initialColor) { mutableStateOf(initialColor) }
    var hexText by remember(initialColor) { mutableStateOf(ColorMath.rgbToHex(initialColor)) }
    var hexError by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(30.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ColorWheel(
                    rgb = currentRgb,
                    onColorInput = { rgb ->
                        currentRgb = rgb
                        hexText = ColorMath.rgbToHex(rgb)
                        hexError = false
                    },
                    onColorCommit = { rgb ->
                        currentRgb = rgb
                        hexText = ColorMath.rgbToHex(rgb)
                        hexError = false
                    },
                    modifier = Modifier.size(220.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(currentRgb.r, currentRgb.g, currentRgb.b))
                            .border(
                                1.5.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(14.dp),
                            ),
                    )
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { raw ->
                            val filtered = raw.take(7).uppercase()
                            hexText = filtered
                            val parsed = ColorMath.hexToRgb(filtered)
                            if (parsed != null) {
                                currentRgb = parsed
                                hexError = false
                            } else {
                                hexError = filtered.length >= 4
                            }
                        },
                        singleLine = true,
                        isError = hexError,
                        label = { Text("HEX") },
                        textStyle = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() },
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }

                // Quick color swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    DefaultPresets.forEach { preset ->
                        val c = Color(preset.r, preset.g, preset.b)
                        val selected = preset.r == currentRgb.r && preset.g == currentRgb.g && preset.b == currentRgb.b
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape,
                                )
                                .clickable {
                                    currentRgb = preset.rgb
                                    hexText = ColorMath.rgbToHex(preset.rgb)
                                    hexError = false
                                },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onColorSelected(currentRgb)
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Выбрать")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        },
    )
}
