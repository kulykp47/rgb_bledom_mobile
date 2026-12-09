package com.kulykp47.rgbbledom.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kulykp47.rgbbledom.ble.LedProtocols
import com.kulykp47.rgbbledom.model.BleLogEntry
import com.kulykp47.rgbbledom.model.GattServiceInfo
import com.kulykp47.rgbbledom.model.LogLevel
import com.kulykp47.rgbbledom.model.ProtocolOverride
import com.kulykp47.rgbbledom.state.LedUiState
import com.kulykp47.rgbbledom.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DebugConsoleScreen(
    state: LedUiState,
    onProtocolOverrideChange: (ProtocolOverride) -> Unit,
    onSelectCharacteristic: (serviceUuid: String, charUuid: String) -> Unit,
    onSendManualHex: (String) -> Unit,
    onClearLogs: () -> Unit,
    onFormatLogsForCopy: () -> String,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var protocolExpanded by remember { mutableStateOf(false) }
    var manualHexText by remember { mutableStateOf("") }

    val activeTargetText = when {
        state.ble.activeCharUuid != null ->
            "TX: ${LedProtocols.formatUuidLabel(state.ble.activeCharUuid)} (${state.ble.activeProfile.shortLabel})"
        state.ble.isConnected -> "TX: не выбрана (выберите ниже)"
        else -> "Нет активного подключения"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Protocol Override & Active TX Summary Card
        item(key = "debug_header_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Консоль отладки BLE",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = "GATT-дерево, протокол и HEX-пакеты",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "${state.txPacketCount} TX",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }

                    // Active target readout
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = activeTargetText,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }

                    // Protocol Override Dropdown
                    ExposedDropdownMenuBox(
                        expanded = protocolExpanded,
                        onExpandedChange = { protocolExpanded = it },
                    ) {
                        OutlinedTextField(
                            value = state.ble.protocolOverride.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Протокол пакетов") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = protocolExpanded)
                            },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(
                            expanded = protocolExpanded,
                            onDismissRequest = { protocolExpanded = false },
                        ) {
                            ProtocolOverride.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        onProtocolOverrideChange(option)
                                        protocolExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Manual HEX Sender Card
        item(key = "manual_hex_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Ручная отправка HEX",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    OutlinedTextField(
                        value = manualHexText,
                        onValueChange = { manualHexText = it.uppercase() },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = "CC 23 33 или 7E 00 04 F0 00 01 FF 00 EF",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        shape = RoundedCornerShape(18.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Send,
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                onSendManualHex(manualHexText)
                                focusManager.clearFocus()
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val quickHexes = listOf(
                            "Triones ON" to "CC 23 33",
                            "Triones OFF" to "CC 24 33",
                            "ELK ON" to "7E 00 04 F0 00 01 FF 00 EF",
                            "ELK OFF" to "7E 00 04 00 00 00 FF 00 EF",
                        )
                        quickHexes.forEach { (label, hex) ->
                            AssistChip(
                                onClick = { manualHexText = hex },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                shape = RoundedCornerShape(999.dp),
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onSendManualHex(manualHexText)
                            focusManager.clearFocus()
                        },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Отправить HEX")
                    }
                }
            }
        }

        // 3. GATT Services & Characteristics Tree Card
        item(key = "gatt_tree_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountTree,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "GATT Services & Characteristics",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Нажмите «Выбрать» для смены TX-характеристики",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (state.ble.servicesTree.isEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Text(
                                text = "Подключите Bluetooth-контроллер, чтобы увидеть дерево GATT-сервисов и характеристик.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.ble.servicesTree.forEach { svc ->
                                GattServiceCard(
                                    service = svc,
                                    activeCharUuid = state.ble.activeCharUuid,
                                    onSelectChar = { chUuid ->
                                        onSelectCharacteristic(svc.uuid, chUuid)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Timestamped HEX Packet Log Card
        item(key = "hex_log_card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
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
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = "Лог HEX-пакетов",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Троттлинг 70 мс + очередь GATT",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalIconButton(
                                onClick = {
                                    val text = onFormatLogsForCopy()
                                    if (text.isBlank()) {
                                        onShowMessage("Лог пуст")
                                    } else {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("BLE Log", text))
                                        onShowMessage("Лог пакетов скопирован в буфер обмена")
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Копировать лог",
                                )
                            }
                            FilledTonalIconButton(onClick = onClearLogs) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Очистить лог",
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ) {
                        if (state.logs.isEmpty()) {
                            Text(
                                text = "Лог пуст. Подключите Bluetooth-контроллер для просмотра отправляемых пакетов.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        } else {
                            // Display newest entries first so latest TX packets are visible immediately on mobile
                            val timeFmt = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT) }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                state.logs.asReversed().forEach { entry ->
                                    LogEntryRow(entry = entry, timeFmt = timeFmt)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(6.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GattServiceCard(
    service: GattServiceInfo,
    activeCharUuid: String?,
    onSelectChar: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "SERVICE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = LedProtocols.formatUuidLabel(service.uuid),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                )
            }
            Text(
                text = service.uuid,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (service.characteristics.isEmpty()) {
                Text(
                    text = "Нет доступных характеристик",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                service.characteristics.forEach { ch ->
                    val isSelected = activeCharUuid != null && activeCharUuid.equals(ch.uuid, ignoreCase = true)
                    val writable = ch.properties.isWritable
                    val rowShape = RoundedCornerShape(16.dp)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isSelected) {
                                    Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, rowShape)
                                } else {
                                    Modifier
                                },
                            ),
                        shape = rowShape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = LedProtocols.formatUuidLabel(ch.uuid),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                )
                                if (writable) {
                                    if (isSelected) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    text = "Активна (TX)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                )
                                            }
                                        }
                                    } else {
                                        FilledTonalButton(
                                            onClick = { onSelectChar(ch.uuid) },
                                            shape = RoundedCornerShape(999.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier.height(30.dp),
                                        ) {
                                            Text("Выбрать", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "только чтение",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                val flags = buildList {
                                    if (ch.properties.read) add("read" to Color(0xFF64B5F6))
                                    if (ch.properties.write) add("write" to Color(0xFF22D37A))
                                    if (ch.properties.writeWithoutResponse) add("writeNoResp" to Color(0xFF00E5FF))
                                    if (ch.properties.notify) add("notify" to Color(0xFFFFB74D))
                                    if (ch.properties.indicate) add("indicate" to Color(0xFFCE93D8))
                                }
                                if (flags.isEmpty()) {
                                    PropBadge("none", MaterialTheme.colorScheme.outline)
                                } else {
                                    flags.forEach { (label, color) -> PropBadge(label, color) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PropBadge(label: String, tint: Color) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
        color = tint,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.16f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
private fun LogEntryRow(
    entry: BleLogEntry,
    timeFmt: SimpleDateFormat,
) {
    val badgeColor = when (entry.level) {
        LogLevel.TX -> Color(0xFF22D37A)
        LogLevel.SYS -> MaterialTheme.colorScheme.primary
        LogLevel.WARN -> Color(0xFFF59E0B)
        LogLevel.ERR -> MaterialTheme.colorScheme.error
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = timeFmt.format(Date(entry.timestampMs)),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = entry.level.badge,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = badgeColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeColor.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        if (!entry.hex.isNullOrBlank()) {
            val metaBits = listOfNotNull(entry.charUuid, entry.method, entry.profile).joinToString(" • ")
            Text(
                text = entry.hex,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = badgeColor,
            )
            if (metaBits.isNotBlank()) {
                Text(
                    text = metaBits,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
