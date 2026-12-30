package io.github.alexmakessoftware.walkground

import android.app.Activity
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.Toast
import io.github.alexmakessoftware.walkground.world.Detail

/** What Android's wallpaper preview adds when it opens this screen. It isn't a public constant. */
private const val PREVIEW_MODE_EXTRA = "android.service.wallpaper.PREVIEW_MODE"

private val SPEED_BUTTONS = mapOf(
    R.id.speed_slow to WalkingSpeed.SLOW,
    R.id.speed_medium to WalkingSpeed.MEDIUM,
    R.id.speed_fast to WalkingSpeed.FAST,
)

private val DETAIL_BUTTONS = mapOf(
    R.id.detail_low to Detail.LOW,
    R.id.detail_medium to Detail.MEDIUM,
    R.id.detail_high to Detail.HIGH,
)

/** The one screen: what the user can choose, and the way to Android's wallpaper preview. */
class SettingsActivity : Activity() {
    private val savedSettings by lazy { SavedSettings(defaultPreferences()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.settings)

        for ((id, speed) in SPEED_BUTTONS) {
            findViewById<RadioButton>(id).setOnClickListener {
                savedSettings.save(savedSettings.read().copy(speed = speed))
            }
        }
        for ((id, detail) in DETAIL_BUTTONS) {
            findViewById<RadioButton>(id).setOnClickListener {
                savedSettings.save(savedSettings.read().copy(detail = detail))
            }
        }

        findViewById<Switch>(R.id.realistic_movement).setOnCheckedChangeListener { _, isOn ->
            saveIfChanged { it.copy(realisticMovement = isOn) }
        }
        findViewById<Switch>(R.id.speed_changes_on_hills).setOnCheckedChangeListener { _, isOn ->
            saveIfChanged { it.copy(speedChangesOnHills = isOn) }
        }

        findViewById<Switch>(R.id.landscape_forest).setOnCheckedChangeListener { _, isOn ->
            saveIfChanged { it.copy(biomeSwitches = it.biomeSwitches.copy(forest = isOn)) }
            findViewById<Switch>(R.id.landscape_snow).isEnabled = isOn
        }
        findViewById<Switch>(R.id.landscape_snow).setOnCheckedChangeListener { _, isOn ->
            saveIfChanged { it.copy(biomeSwitches = it.biomeSwitches.copy(snow = isOn)) }
        }
        findViewById<Switch>(R.id.landscape_hot_places).setOnCheckedChangeListener { _, isOn ->
            saveIfChanged { it.copy(biomeSwitches = it.biomeSwitches.copy(hotPlaces = isOn)) }
        }

        addDiagnosticsSection(findViewById(R.id.preview_section), defaultPreferences())
        findViewById<View>(R.id.preview_button).setOnClickListener { openPreview() }
        if (intent.getBooleanExtra(PREVIEW_MODE_EXTRA, false)) {
            findViewById<View>(R.id.preview_section).visibility = View.GONE
        }
    }

    /** Each time, because another copy of this screen may have changed the choices. */
    override fun onResume() {
        super.onResume()
        val settings = savedSettings.read()
        findViewById<RadioGroup>(R.id.speed_group).check(SPEED_BUTTONS.entries.first { it.value == settings.speed }.key)
        findViewById<RadioGroup>(R.id.detail_group)
            .check(DETAIL_BUTTONS.entries.first { it.value == settings.detail }.key)
        findViewById<Switch>(R.id.realistic_movement).isChecked = settings.realisticMovement
        findViewById<Switch>(R.id.speed_changes_on_hills).isChecked = settings.speedChangesOnHills
        findViewById<Switch>(R.id.landscape_forest).isChecked = settings.biomeSwitches.forest
        findViewById<Switch>(R.id.landscape_snow).apply {
            isChecked = settings.biomeSwitches.snow
            isEnabled = settings.biomeSwitches.forest
        }
        findViewById<Switch>(R.id.landscape_hot_places).isChecked = settings.biomeSwitches.hotPlaces
    }

    /** A switch also reports being set by [onResume], which isn't the user's doing. */
    private fun saveIfChanged(change: (WalkSettings) -> WalkSettings) {
        val saved = savedSettings.read()
        val changed = change(saved)
        if (changed != saved) savedSettings.save(changed)
    }

    private fun openPreview() {
        val thisWallpaper = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
            WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
            ComponentName(this, WalkgroundService::class.java),
        )
        val anyWallpaper = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)
        if (!tryToStart(thisWallpaper) && !tryToStart(anyWallpaper)) {
            Toast.makeText(this, R.string.no_live_wallpapers, Toast.LENGTH_LONG).show()
        }
    }

    private fun tryToStart(screen: Intent): Boolean = try {
        startActivity(screen)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
