package com.example.chargingsound

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.*
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import com.example.chargingsound.notification.NotificationHelper

class ChargingService : Service() {

    companion object {

        var isRunning = false

    }

    private lateinit var chargingReceiver: BroadcastReceiver
    private var mediaPlayer: MediaPlayer? = null
    private var fullBatteryPlayer: MediaPlayer? = null


    private lateinit var notificationHelper: NotificationHelper

    override fun onCreate() {
        super.onCreate()
        notificationHelper = NotificationHelper(this)
        notificationHelper.createNotificationChannel()
        setupChargingReceiver()
        isRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = notificationHelper.createForegroundNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NotificationHelper.NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NotificationHelper.NOTIFICATION_ID, notification)
        }
        return START_STICKY
    }
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(chargingReceiver)
        mediaPlayer?.release()
        stopFullBatterySound()   // <-- important
        isRunning = false
    }



    private fun setupChargingReceiver() {
        chargingReceiver = object : BroadcastReceiver() {
            @RequiresPermission(Manifest.permission.VIBRATE)
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_POWER_CONNECTED -> playChargingSound()
                    Intent.ACTION_BATTERY_CHANGED -> checkBatteryLevel(intent)
                    Intent.ACTION_POWER_DISCONNECTED -> {
                        stopFullBatterySound()
                        playDisconnectSound()
                    }

                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)   // <-- add this

        }
        registerReceiver(chargingReceiver, filter)
    }


    @RequiresPermission(Manifest.permission.VIBRATE)
    private fun playChargingSound() {
        try {
            // Play sound
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer.create(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            mediaPlayer?.setOnCompletionListener { mp ->
                mp.release()
            }
            mediaPlayer?.start()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @RequiresPermission(Manifest.permission.VIBRATE)
    private fun playDisconnectSound() {
        try {
            // Play a different sound for disconnect (ringtone instead of notification)
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer.create(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            mediaPlayer?.setOnCompletionListener { mp ->
                mp.release()
            }
            mediaPlayer?.start()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    @RequiresPermission(Manifest.permission.VIBRATE)
    private fun checkBatteryLevel(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percentage = if (level >= 0 && scale > 0) (level * 100) / scale else -1

        // Check if device is currently charging
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

        // Only play full battery sound if battery is 100% AND device is plugged in/charging
        if (percentage == 100 && isCharging) {
            playFullBatterySound()
        } else if (percentage < 100) {
            // Stop the full battery sound if battery drops below 100%
            stopFullBatterySound()
        }
    }

    @RequiresPermission(Manifest.permission.VIBRATE)
    private fun playFullBatterySound() {
        try {
            // Don't start if already playing
            if (fullBatteryPlayer?.isPlaying == true) return

            fullBatteryPlayer?.release()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            fullBatteryPlayer = MediaPlayer.create(this, uri).apply {
                isLooping = true   // This will loop continuously
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopFullBatterySound() {
        fullBatteryPlayer?.let {
            if (it.isPlaying) {
                it.stop()
            }
            it.release()
        }
        fullBatteryPlayer = null
    }

}
