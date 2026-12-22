package com.meshlink.app.mesh.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.meshlink.app.MeshLinkApplication

/**
 * Foreground Service that keeps the BLE mesh alive while the app is backgrounded
 * or the screen is locked.
 */
class BleMeshService : Service() {

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val started = runCatching {
                    ServiceCompat.startForeground(
                        this,
                        NOTIFICATION_ID,
                        buildNotification(),
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                        } else {
                            0
                        }
                    )
                }.isSuccess

                val app = application as MeshLinkApplication
                if (started) {
                    app.container.startBleEngine()
                } else {
                    stopSelf()
                }
            }
            ACTION_STOP -> {
                val app = application as MeshLinkApplication
                app.container.stopBleEngine()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        val app = application as MeshLinkApplication
        app.container.stopBleEngine()
        // Arm passive hardware-offloaded BLE wake scan so the app wakes if an SOS arrives later
        app.container.registerBackgroundWakeScan()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "BLE Mesh Radio",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps offline BLE mesh discovery and relaying active"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("MeshLink Active")
            .setContentText("Scanning and relaying offline BLE mesh packets")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "meshlink_ble_service"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.meshlink.app.action.START_MESH"
        const val ACTION_STOP = "com.meshlink.app.action.STOP_MESH"

        fun startIntent(context: Context): Intent =
            Intent(context, BleMeshService::class.java).setAction(ACTION_START)

        fun stopIntent(context: Context): Intent =
            Intent(context, BleMeshService::class.java).setAction(ACTION_STOP)
    }
}
