package com.kulykp47.rgbbledom.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.kulykp47.rgbbledom.RgbBledomApp

class LedViewModel(application: Application) : AndroidViewModel(application) {
    val controller: LedAppController = (application as RgbBledomApp).controller
}
