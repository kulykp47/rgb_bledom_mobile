package com.kulykp47.rgbbledom

import android.app.Application
import com.kulykp47.rgbbledom.ble.BleLedManager
import com.kulykp47.rgbbledom.data.SettingsRepository
import com.kulykp47.rgbbledom.state.LedAppController

class RgbBledomApp : Application() {
    lateinit var controller: LedAppController
        private set

    override fun onCreate() {
        super.onCreate()
        val bleManager = BleLedManager(applicationContext)
        val repository = SettingsRepository(applicationContext)
        controller = LedAppController(applicationContext, bleManager, repository)
    }
}
