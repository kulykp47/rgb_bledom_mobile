package com.kulykp47.rgbbledom

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kulykp47.rgbbledom.model.ThemePreference
import com.kulykp47.rgbbledom.state.LedViewModel
import com.kulykp47.rgbbledom.ui.RgbBledomRoot
import com.kulykp47.rgbbledom.ui.theme.RgbBledomTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LedViewModel by viewModels()

    private var hasBlePermissions by mutableStateOf(false)
    private var isBluetoothEnabled by mutableStateOf(true)

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshHardwareState()
    }

    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        refreshHardwareState()
    }

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                refreshHardwareState()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshHardwareState()

        registerReceiver(
            bluetoothStateReceiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
        )

        setContent {
            val controller = viewModel.controller
            val state by controller.uiState.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val isDark = when (state.themePreference) {
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
                ThemePreference.SYSTEM -> systemDark
            }

            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            RgbBledomTheme(
                seedRgb = state.rgb,
                liveRgb = state.displayRgb,
                brightnessPercent = state.displayBrightness,
                isPowerOn = state.power,
                themePreference = state.themePreference,
                useSystemDynamicColor = state.useSystemDynamicColor,
            ) {
                RgbBledomRoot(
                    controller = controller,
                    hasBlePermission = hasBlePermissions,
                    isBluetoothEnabled = isBluetoothEnabled,
                    onRequestBlePermissions = ::requestRequiredPermissions,
                    onEnableBluetooth = ::promptEnableBluetooth,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshHardwareState()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(bluetoothStateReceiver)
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun refreshHardwareState() {
        val ble = viewModel.controller.bleManager
        hasBlePermissions = ble.hasScanPermission() && ble.hasConnectPermission()
        isBluetoothEnabled = ble.isBluetoothEnabled
    }

    private fun requestRequiredPermissions() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionsLauncher.launch(perms.toTypedArray())
    }

    private fun promptEnableBluetooth() {
        val ble = viewModel.controller.bleManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !ble.hasConnectPermission()) {
            requestRequiredPermissions()
            return
        }
        try {
            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        } catch (_: Throwable) {
            refreshHardwareState()
        }
    }
}
