package io.github.alexmakessoftware.walkground

import android.content.Context
import android.content.SharedPreferences
import io.github.alexmakessoftware.walkground.world.Detail

private const val SPEED_KEY = "speed"
private const val DETAIL_KEY = "detail"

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
        )
    }

    fun save(settings: WalkSettings) {
        preferences.edit()
            .putString(SPEED_KEY, settings.speed.name)
            .putString(DETAIL_KEY, settings.detail.name)
            .apply()
    }

    private fun <T : Enum<T>> saved(key: String, choices: List<T>): T? {
        val name = preferences.getString(key, null)
        return choices.firstOrNull { it.name == name }
    }
}
