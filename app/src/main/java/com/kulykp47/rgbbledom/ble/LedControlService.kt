package com.kulykp47.rgbbledom.ble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kulykp47.rgbbledom.MainActivity
import com.kulykp47.rgbbledom.R
import com.kulykp47.rgbbledom.RgbBledomApp

/**
 * Lightweight Foreground Service keeping smooth dual-color ping-pong BLE transitions
 * and sleep timer countdown active even when the phone screen is locked.
 */
class LedControlService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_POWER_OFF -> {
                (application as? RgbBledomApp)?.controller?.setPower(false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE) ?: "RGB BLEDOM"
                val text = intent?.getStringExtra(EXTRA_TEXT) ?: "Управление LED-лентой активно"
                ensureChannel()
                val notification = buildNotification(title, text)
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startForeground(
                            NOTIFICATION_ID,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
                        )
                    } else {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                } catch (_: Throwable) {
                    // Gracefully degrade if OS restricts background FGS start
                    stopSelf()
                }
                return START_NOT_STICKY
            }
        }
    }

    private fun ensureChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val powerOffIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, LedControlService::class.java).apply { action = ACTION_POWER_OFF },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, "Выключить", powerOffIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "rgb_bledom_active_control"
        private const val NOTIFICATION_ID = 4701
        private const val ACTION_START = "com.kulykp47.rgbbledom.action.START"
        private const val ACTION_STOP = "com.kulykp47.rgbbledom.action.STOP"
        private const val ACTION_POWER_OFF = "com.kulykp47.rgbbledom.action.POWER_OFF"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_TEXT = "extra_text"

        fun startOrUpdate(context: Context, title: String, text: String) {
            val intent = Intent(context, LedControlService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_TEXT, text)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Throwable) {
                // Ignore if system blocks foreground service start while backgrounded
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, LedControlService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.stopService(intent)
            } catch (_: Throwable) {
            }
        }
    }
}
