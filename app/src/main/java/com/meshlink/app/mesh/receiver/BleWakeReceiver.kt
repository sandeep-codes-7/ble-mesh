package com.meshlink.app.mesh.receiver

import android.bluetooth.le.BluetoothLeScanner
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.meshlink.app.mesh.service.BleMeshService

/**
 * Triggered by Android's hardware-offloaded PendingIntent BLE scan whenever
 * a nearby phone broadcasts MeshConstants.MESH_SERVICE_UUID — even if the app
 * was closed or swiped away.
 */
class BleWakeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val errorCode = intent.getIntExtra(BluetoothLeScanner.EXTRA_ERROR_CODE, -1)
        if (errorCode != -1) return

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
