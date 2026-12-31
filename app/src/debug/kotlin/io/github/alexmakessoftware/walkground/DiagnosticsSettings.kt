package io.github.alexmakessoftware.walkground

import android.content.SharedPreferences
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.Switch
import io.github.alexmakessoftware.walkground.world.AnimalKind
import io.github.alexmakessoftware.walkground.world.Biome

private const val ANIMAL_KEY = "diagnostics_animal"
private const val LANDSCAPE_KEY = "diagnostics_landscape"
private const val ANIMALS_IGNORE_WALKER_KEY = "diagnostics_animals_ignore_walker"
private const val SIDE_PATHS_OFTEN_KEY = "diagnostics_side_paths_often"
private const val METRES_PER_SECOND_KEY = "diagnostics_metres_per_second"

/** A missing or unknown value means "as normal". */
fun savedDiagnostics(preferences: SharedPreferences): Diagnostics {
    val animalName = preferences.getString(ANIMAL_KEY, null)
    val landscapeName = preferences.getString(LANDSCAPE_KEY, null)
    return Diagnostics(
        animal = AnimalKind.entries.firstOrNull { it.name == animalName },
        landscape = Biome.entries.firstOrNull { it.name == landscapeName },
        animalsIgnoreWalker = preferences.getBoolean(ANIMALS_IGNORE_WALKER_KEY, Diagnostics().animalsIgnoreWalker),
        sidePathsOften = preferences.getBoolean(SIDE_PATHS_OFTEN_KEY, Diagnostics().sidePathsOften),
        metresPerSecond = preferences.getString(METRES_PER_SECOND_KEY, null)?.let(::metresPerSecondFrom),
    )
}

/** Null unless [text] is a speed that can be walked at. */
fun metresPerSecondFrom(text: String): Double? = text.toDoubleOrNull()?.takeIf { it > 0 && it.isFinite() }

fun saveDiagnostics(diagnostics: Diagnostics, preferences: SharedPreferences) {
    preferences.edit()
        .putString(ANIMAL_KEY, diagnostics.animal?.name)
        .putString(LANDSCAPE_KEY, diagnostics.landscape?.name)
        .putBoolean(ANIMALS_IGNORE_WALKER_KEY, diagnostics.animalsIgnoreWalker)
        .putBoolean(SIDE_PATHS_OFTEN_KEY, diagnostics.sidePathsOften)
        .putString(METRES_PER_SECOND_KEY, diagnostics.metresPerSecond?.toString())
        .apply()
}

/** Puts the section at the top of [previewSection], so that it's hidden whenever the preview button is. */
fun addDiagnosticsSection(previewSection: LinearLayout, preferences: SharedPreferences) {
    val section = LayoutInflater.from(previewSection.context)
        .inflate(R.layout.diagnostics, previewSection, false)
    previewSection.addView(section, 0)

    fun saveChange(change: (Diagnostics) -> Diagnostics) {
        val saved = savedDiagnostics(preferences)
        val changed = change(saved)
        if (changed != saved) saveDiagnostics(changed, preferences)
    }

    val diagnostics = savedDiagnostics(preferences)
    section.findViewById<Spinner>(R.id.diagnostics_animal)
        .offer(AnimalKind.entries, diagnostics.animal) { animal -> saveChange { it.copy(animal = animal) } }
    section.findViewById<Spinner>(R.id.diagnostics_landscape)
        .offer(Biome.entries, diagnostics.landscape) { landscape -> saveChange { it.copy(landscape = landscape) } }
    section.findViewById<Switch>(R.id.diagnostics_ignore_walker).apply {
        isChecked = diagnostics.animalsIgnoreWalker
        setOnCheckedChangeListener { _, isOn -> saveChange { it.copy(animalsIgnoreWalker = isOn) } }
    }
    section.findViewById<Switch>(R.id.diagnostics_side_paths_often).apply {
        isChecked = diagnostics.sidePathsOften
        setOnCheckedChangeListener { _, isOn -> saveChange { it.copy(sidePathsOften = isOn) } }
    }
}

/** A drop-down of "As normal", which is null, and then each of [kinds]. */
private fun <T : Enum<T>> Spinner.offer(kinds: List<T>, chosen: T?, onChosen: (T?) -> Unit) {
    val choices: List<T?> = listOf(null) + kinds
    val labels = choices.map { choice ->
        choice?.let { labelFrom(it.name) } ?: context.getString(R.string.diagnostics_as_normal)
    }
    adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, labels).apply {
        setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
    }
    setSelection(choices.indexOf(chosen))
    onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) =
            onChosen(choices[position])

        override fun onNothingSelected(parent: AdapterView<*>?) = Unit
    }
}

/** "SNOWY_PINES" becomes "Snowy pines". */
private fun labelFrom(name: String): String =
    name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
