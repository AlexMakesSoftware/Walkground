package io.github.alexmakessoftware.walkground

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager

/** Android 8 and 9 don't report heat, so this stands in for it: no heat at all. */
private const val NO_HEAT_REPORTED = 0

/** Listens for Battery Saver and heat changes while the wallpaper is showing. Used on the main thread only. */
class HoldStillWatcher(private val context: Context, private val onChange: (ReasonToHoldStill?) -> Unit) {
    private val powerManager = context.getSystemService(PowerManager::class.java)
    private var started = false
    private var reported: ReasonToHoldStill? = null

    private val batterySaverReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = reportAnyChange()
    }

    /** Only ever set on Android 10 and later. */
    private var heatListener: PowerManager.OnThermalStatusChangedListener? = null

    /** Reports the current reason before returning, then every change. */
    fun start() {
        stop()
        context.registerReceiver(batterySaverReceiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val listener = PowerManager.OnThermalStatusChangedListener { reportAnyChange() }
            powerManager.addThermalStatusListener(listener)
            heatListener = listener
        }
        started = true
        reported = currentReason()
        onChange(reported)
    }

    /** Safe to call when not started. */
    fun stop() {
        if (!started) return
        started = false
        context.unregisterReceiver(batterySaverReceiver)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            heatListener?.let(powerManager::removeThermalStatusListener)
            heatListener = null
        }
    }

    /** An event may already be on its way when [stop] is called, and mustn't be reported. */
    private fun reportAnyChange() {
        if (!started) return
        val reason = currentReason()
        if (reason == reported) return
        reported = reason
        onChange(reason)
    }

    private fun currentReason(): ReasonToHoldStill? {
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            powerManager.currentThermalStatus
        } else {
            NO_HEAT_REPORTED
        }
        return reasonToHoldStill(powerManager.isPowerSaveMode, thermalStatus)
    }
}
