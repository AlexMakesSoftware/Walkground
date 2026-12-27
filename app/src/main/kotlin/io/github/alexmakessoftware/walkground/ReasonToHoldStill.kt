package io.github.alexmakessoftware.walkground

import android.annotation.SuppressLint
import android.os.PowerManager

enum class ReasonToHoldStill { BATTERY_SAVER, TOO_HOT }

/** TOO_HOT wins when both apply. */
@SuppressLint("InlinedApi") // Only the number is used, so older versions don't need to know the name.
fun reasonToHoldStill(batterySaverOn: Boolean, thermalStatus: Int): ReasonToHoldStill? = when {
    thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE -> ReasonToHoldStill.TOO_HOT
    batterySaverOn -> ReasonToHoldStill.BATTERY_SAVER
    else -> null
}
