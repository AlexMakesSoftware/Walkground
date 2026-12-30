package io.github.alexmakessoftware.walkground

import android.content.Context
import android.content.SharedPreferences
import io.github.alexmakessoftware.walkground.world.Detail

private const val SPEED_KEY = "speed"
private const val DETAIL_KEY = "detail"
private const val REALISTIC_MOVEMENT_KEY = "realistic_movement"
private const val SPEED_CHANGES_ON_HILLS_KEY = "speed_changes_on_hills"
private const val FOREST_KEY = "landscape_forest"
private const val SNOW_KEY = "landscape_snow"
private const val HOT_PLACES_KEY = "landscape_hot_places"

/** Android's own name for an app's preferences. */
fun Context.defaultPreferences(): SharedPreferences =
    getSharedPreferences("${packageName}_preferences", Context.MODE_PRIVATE)

/** The user's [WalkSettings] as kept in [preferences]. */
class SavedSettings(private val preferences: SharedPreferences) {

    /** A missing or unknown value gives its default. */
    fun read(): WalkSettings {
        val defaults = WalkSettings()
        return WalkSettings(
            speed = saved(SPEED_KEY, WalkingSpeed.entries) ?: defaults.speed,
            detail = saved(DETAIL_KEY, Detail.entries) ?: defaults.detail,
            realisticMovement = preferences.getBoolean(REALISTIC_MOVEMENT_KEY, defaults.realisticMovement),
            speedChangesOnHills = preferences.getBoolean(SPEED_CHANGES_ON_HILLS_KEY, defaults.speedChangesOnHills),
            biomeSwitches = BiomeSwitches(
                forest = preferences.getBoolean(FOREST_KEY, defaults.biomeSwitches.forest),
                snow = preferences.getBoolean(SNOW_KEY, defaults.biomeSwitches.snow),
                hotPlaces = preferences.getBoolean(HOT_PLACES_KEY, defaults.biomeSwitches.hotPlaces),
            ),
        )
    }

    fun save(settings: WalkSettings) {
        preferences.edit()
            .putString(SPEED_KEY, settings.speed.name)
            .putString(DETAIL_KEY, settings.detail.name)
            .putBoolean(REALISTIC_MOVEMENT_KEY, settings.realisticMovement)
            .putBoolean(SPEED_CHANGES_ON_HILLS_KEY, settings.speedChangesOnHills)
            .putBoolean(FOREST_KEY, settings.biomeSwitches.forest)
            .putBoolean(SNOW_KEY, settings.biomeSwitches.snow)
            .putBoolean(HOT_PLACES_KEY, settings.biomeSwitches.hotPlaces)
            .apply()
    }

    private fun <T : Enum<T>> saved(key: String, choices: List<T>): T? {
        val name = preferences.getString(key, null)
        return choices.firstOrNull { it.name == name }
    }
}
