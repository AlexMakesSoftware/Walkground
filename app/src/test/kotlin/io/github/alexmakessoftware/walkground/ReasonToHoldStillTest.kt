package io.github.alexmakessoftware.walkground

import org.junit.Assert.assertEquals
import org.junit.Test

/** Android's heat levels, from none (0) to shutdown (6). */
private val COOL_ENOUGH_TO_WALK = 0..2
private val VERY_HOT = 3..6

class ReasonToHoldStillTest {

    @Test
    fun `walks while cool enough and Battery Saver is off`() {
        for (heat in COOL_ENOUGH_TO_WALK) {
            assertEquals("heat level $heat", null, reasonToHoldStill(batterySaverOn = false, thermalStatus = heat))
        }
    }

    @Test
    fun `holds still for Battery Saver while cool enough`() {
        for (heat in COOL_ENOUGH_TO_WALK) {
            val reason = reasonToHoldStill(batterySaverOn = true, thermalStatus = heat)
            assertEquals("heat level $heat", ReasonToHoldStill.BATTERY_SAVER, reason)
        }
    }

    @Test
    fun `holds still when very hot`() {
        for (heat in VERY_HOT) {
            val reason = reasonToHoldStill(batterySaverOn = false, thermalStatus = heat)
            assertEquals("heat level $heat", ReasonToHoldStill.TOO_HOT, reason)
        }
    }

    @Test
    fun `heat is the reason when both apply`() {
        for (heat in VERY_HOT) {
            val reason = reasonToHoldStill(batterySaverOn = true, thermalStatus = heat)
            assertEquals("heat level $heat", ReasonToHoldStill.TOO_HOT, reason)
        }
    }
}
