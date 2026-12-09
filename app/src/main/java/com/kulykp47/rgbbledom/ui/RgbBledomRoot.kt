package com.kulykp47.rgbbledom.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kulykp47.rgbbledom.model.ColorMath
import com.kulykp47.rgbbledom.state.LedAppController
import com.kulykp47.rgbbledom.state.LedUiState
import com.kulykp47.rgbbledom.ui.components.BleScannerSheet
import com.kulykp47.rgbbledom.ui.components.StatusBannersColumn
import com.kulykp47.rgbbledom.ui.screens.DebugConsoleScreen
import com.kulykp47.rgbbledom.ui.screens.EffectsScreen
import com.kulykp47.rgbbledom.ui.screens.LightControlScreen
import com.kulykp47.rgbbledom.ui.screens.TimerSettingsScreen
import com.kulykp47.rgbbledom.ui.theme.LocalLedAccent
import com.kulykp47.rgbbledom.ui.theme.MonoFontFamily

private enum class AppTab(
    val label: String,
    val icon: ImageVector,
) {
    LIGHT("Свет", Icons.Rounded.Lightbulb),
    EFFECTS("Эффекты", Icons.Rounded.AutoAwesome),
    TIMER("Таймер", Icons.Rounded.Bedtime),
    DEBUG("Отладка", Icons.Rounded.Terminal),
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RgbBledomRoot(
    controller: LedAppController,
    hasBlePermission: Boolean,
    isBluetoothEnabled: Boolean,
    onRequestBlePermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
) {
    val state by controller.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.LIGHT) }

    var showScannerSheet by remember { mutableStateOf(false) }
    var scannerAllMode by remember { mutableStateOf(false) }

    LaunchedEffect(controller) {
        controller.snackbar.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(controller) {
        controller.openDebugTab.collect {
            currentTab = AppTab.DEBUG
        }
    }

    val openScanner: (Boolean) -> Unit = { scanAll ->
        scannerAllMode = scanAll
        if (!hasBlePermission) {
            onRequestBlePermissions()
        }
        showScannerSheet = true
    }

    val accent = LocalLedAccent.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Subtle atmospheric ambient LED glow wash behind header (matches PC ambient-backdrop)
        if (accent.isPowerOn && accent.brightnessFraction > 0.01f) {
            val glowAlpha = if (accent.isDarkTheme) {
                0.14f + accent.brightnessFraction * 0.16f
            } else {
                0.08f + accent.brightnessFraction * 0.10f
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
            ) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.liveColor.copy(alpha = glowAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.25f, 0f),
                        radius = size.width * 0.95f,
                    ),
                )
            }
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    )
                }
            },
            topBar = {
                ExpressiveAppHeader(
                    state = state,
                    onQuickConnectClick = { openScanner(false) },
                    onScanAllClick = { openScanner(true) },
                    onReconnectLastClick = {
                        if (!hasBlePermission) {
                            onRequestBlePermissions()
                        } else if (!isBluetoothEnabled) {
                            onEnableBluetooth()
                        } else {
                            controller.bleManager.reconnectLastDevice()
                        }
                    },
                    onDisconnectClick = { controller.bleManager.disconnect() },
                    onTimerBadgeClick = { currentTab = AppTab.TIMER },
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 2.dp,
                ) {
                    AppTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        val showTimerBadge = tab == AppTab.TIMER && state.timerRemainingSec != null
                        val showDebugBadge = tab == AppTab.DEBUG && state.ble.needsManualCharacteristic

                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (showTimerBadge || showDebugBadge) {
                                            Badge(
                                                containerColor = if (showDebugBadge) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.primary
                                                },
                                            )
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                StatusBannersColumn(
                    ble = state.ble,
                    isBluetoothEnabled = isBluetoothEnabled,
                    onEnableBluetooth = onEnableBluetooth,
                    onQuickReconnect = {
                        if (!hasBlePermission) {
                            onRequestBlePermissions()
                        } else {
                            controller.bleManager.reconnectLastDevice()
                        }
                    },
                    onDismissReconnect = { controller.bleManager.dismissUnexpectedDisconnectBanner() },
                    onOpenDebugGatt = { currentTab = AppTab.DEBUG },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )

                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    },
                    modifier = Modifier.weight(1f),
                    label = "tabContent",
                ) { tab ->
                    when (tab) {
                        AppTab.LIGHT -> LightControlScreen(
                            state = state,
                            onTogglePower = controller::togglePower,
                            onColorWheelInput = controller::onColorWheelInput,
                            onColorWheelCommit = controller::onColorWheelCommit,
                            onApplyHex = controller::applyStaticHex,
                            onBrightnessInput = controller::onBrightnessInput,
                            onBrightnessCommit = controller::onBrightnessCommit,
                            onPresetClick = controller::onPresetClick,
                            onPresetLongPress = controller::overwritePreset,
                            onTogglePresetEdit = controller::togglePresetEditMode,
                            onResetPresets = controller::resetPresets,
                            onCopyHexFeedback = controller::showMessage,
                        )

                        AppTab.EFFECTS -> EffectsScreen(
                            state = state,
                            onToggleDualEffect = controller::toggleDualEffect,
                            onSwapColors = controller::swapEffectColors,
                            onSlotColorChange = { slot, rgb -> controller.updateEffectSlotColor(slot, rgb, commit = true) },
                            onSlotHexApply = controller::applyEffectSlotHex,
                            onSlotBrightnessChange = controller::updateEffectSlotBrightness,
                            onCopyWheelToSlot = controller::copyWheelToEffectSlot,
                            onSpeedChange = controller::updateDualSpeed,
                            onSaveFavorite = controller::saveFavoriteEffect,
                            onLoadFavorite = controller::loadFavoriteEffect,
                            onUpdateFavorite = controller::updateFavoriteEffect,
                            onDeleteFavorite = controller::deleteFavoriteEffect,
                            onSelectBuiltInEffect = controller::activateBuiltInEffect,
                            onBuiltInSpeedChange = controller::updateBuiltInSpeed,
                        )

                        AppTab.TIMER -> TimerSettingsScreen(
                            state = state,
                            onStartTimer = controller::startSleepTimer,
                            onCancelTimer = { controller.cancelSleepTimer(silent = false) },
                            onChannelOrderSelect = controller::setChannelOrder,
                            onAutoReconnectChange = controller::setAutoReconnect,
                            onThemePreferenceChange = controller::setThemePreference,
                            onSystemDynamicColorChange = controller::setUseSystemDynamicColor,
                        )

                        AppTab.DEBUG -> DebugConsoleScreen(
                            state = state,
                            onProtocolOverrideChange = controller::setProtocolOverride,
                            onSelectCharacteristic = controller::selectCharacteristic,
                            onSendManualHex = controller::sendManualHex,
                            onClearLogs = controller::clearLogs,
                            onFormatLogsForCopy = controller::formatLogsText,
                            onShowMessage = controller::showMessage,
                        )
                    }
                }
            }
        }
    }

    if (showScannerSheet) {
        BleScannerSheet(
            scanAll = scannerAllMode,
            onScanAllChange = { all ->
                scannerAllMode = all
                if (hasBlePermission && isBluetoothEnabled && !state.isScanning) {
                    controller.bleManager.startScan(all)
                }
            },
            isScanning = state.isScanning,
            hasPermission = hasBlePermission,
            isBluetoothEnabled = isBluetoothEnabled,
            devices = state.scannedDevices,
            onRequestPermission = onRequestBlePermissions,
            onEnableBluetooth = onEnableBluetooth,
            onStartScan = { all -> controller.bleManager.startScan(all) },
            onStopScan = { controller.bleManager.stopScan() },
            onDeviceClick = { dev ->
                showScannerSheet = false
                controller.bleManager.connectToDevice(dev.address, dev.displayName)
            },
            onDismiss = {
                showScannerSheet = false
                controller.bleManager.stopScan()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveAppHeader(
    state: LedUiState,
    onQuickConnectClick: () -> Unit,
    onScanAllClick: () -> Unit,
    onReconnectLastClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onTimerBadgeClick: () -> Unit,
) {
    val ble = state.ble
    var splitMenuExpanded by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "connectDotPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )

    val statusDotColor = when {
        ble.isConnected -> Color(0xFF22D37A)
        ble.isConnecting -> Color(0xFFFBBF24)
        else -> MaterialTheme.colorScheme.outline
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Row 1: Brand + Connect/Disconnect SplitButton
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (ble.isConnected) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RGB BLEDOM",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 1,
                    )
                    Text(
                        text = "BLE LED-контроллер",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            when {
                ble.isConnecting -> {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ContainedLoadingIndicator(modifier = Modifier.size(26.dp))
                            Text(
                                text = "Поиск...",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                ble.isConnected -> {
                    FilledTonalButton(
                        onClick = onDisconnectClick,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LinkOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Отключить", style = MaterialTheme.typography.labelLarge)
                    }
                }

                else -> {
                    Box {
                        SplitButtonLayout(
                            leadingButton = {
                                SplitButtonDefaults.LeadingButton(
                                    onClick = onQuickConnectClick,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.BluetoothSearching,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Подключить", maxLines = 1)
                                }
                            },
                            trailingButton = {
                                SplitButtonDefaults.TrailingButton(
                                    checked = splitMenuExpanded,
                                    onCheckedChange = { splitMenuExpanded = it },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Дополнительные режимы поиска BLE",
                                        modifier = Modifier.size(SplitButtonDefaults.TrailingIconSize),
                                    )
                                }
                            },
                        )

                        DropdownMenu(
                            expanded = splitMenuExpanded,
                            onDismissRequest = { splitMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Все BLE-устройства") },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.BluetoothSearching, contentDescription = null)
                                },
                                onClick = {
                                    splitMenuExpanded = false
                                    onScanAllClick()
                                },
                            )
                            if (ble.canQuickReconnect) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Переподключить: ${ble.lastKnownDeviceName.orEmpty()}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                                    },
                                    onClick = {
                                        splitMenuExpanded = false
                                        onReconnectLastClick()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Row 2: Live Connection Status Pill + Active Sleep Timer Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        if (!ble.isConnected && !ble.isConnecting) {
                            onQuickConnectClick()
                        }
                    },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .alpha(if (ble.isConnecting) pulseAlpha else 1f)
                            .clip(CircleShape)
                            .background(statusDotColor),
                    )
                    val primaryText = when {
                        ble.isConnecting -> "Подключение..."
                        ble.isConnected -> ble.deviceName ?: "Подключено"
                        else -> "Отключено"
                    }
                    val secondaryText = when {
                        ble.isConnecting -> "Поиск сервисов GATT"
                        ble.isConnected -> if (ble.needsManualCharacteristic) {
                            "Ручной выбор TX"
                        } else {
                            ble.activeProfile.shortLabel
                        }
                        else -> "Нажмите «Подключить»"
                    }
                    Text(
                        text = "$primaryText · $secondaryText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            state.timerRemainingSec?.let { remaining ->
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onTimerBadgeClick),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = ColorMath.formatCountdown(remaining),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }
    }
}
