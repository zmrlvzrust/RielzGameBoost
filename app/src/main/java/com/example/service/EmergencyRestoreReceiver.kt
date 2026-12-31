package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.example.RielzGameBoostApp
import com.example.overlay.FloatingHudService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class EmergencyRestoreReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? RielzGameBoostApp ?: return
        when (intent.action) {
            ACTION_RESTORE -> {
                val pending = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    val (restored, failed) = app.container.tweakEngine.restoreAllSnapshots()
                    FloatingHudService.stop(context)
                    CoroutineScope(Dispatchers.Main).launch {
                        Toast.makeText(
                            context,
                            "Restore selesai: $restored dipulihkan, $failed dilewati",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    pending.finish()
                }
            }
            ACTION_STOP_HUD -> {
                FloatingHudService.stop(context)
            }
        }
    }

    companion object {
        const val ACTION_RESTORE = "com.aistudio.rielzgameboost.zmrqtv.ACTION_EMERGENCY_RESTORE"
        const val ACTION_STOP_HUD = "com.aistudio.rielzgameboost.zmrqtv.ACTION_STOP_HUD"
    }
}
