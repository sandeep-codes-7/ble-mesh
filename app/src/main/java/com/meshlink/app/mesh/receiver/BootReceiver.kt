package com.meshlink.app.mesh.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.meshlink.app.MeshLinkApplication
import com.meshlink.app.mesh.service.BleMeshService

/**
 * Restores offline BLE SOS listening automatically after a device reboot.
 * If Android 14+ blocks immediate Foreground Service start from boot,
 * falls back to registering the passive PendingIntent BLE wake scan.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val app = context.applicationContext as? MeshLinkApplication
        app?.container?.registerBackgroundWakeScan()

        val startIntent = BleMeshService.startIntent(context)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(startIntent)
            } else {
                context.startService(startIntent)
            }
        }
    }
}
