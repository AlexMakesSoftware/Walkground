package io.github.alexmakessoftware.walkground

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.alexmakessoftware.walkground.world.AnimalKind
import io.github.alexmakessoftware.walkground.world.Biome

/** Saves the choices that `phone.sh choose` sends as text extras, and replies with "done" or what's wrong with them. */
class DiagnosticsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val extras = intent.extras
        val choices = extras?.keySet().orEmpty().associateWith { extras?.getString(it).orEmpty() }
        try {
            saveDiagnostics(diagnosticsFrom(choices), context.defaultPreferences())
            setResult(Activity.RESULT_OK, "done", null)
        } catch (refusal: IllegalArgumentException) {
            setResult(Activity.RESULT_CANCELED, refusal.message, null)
        }
    }
}

/** Whatever isn't named in [choices] is as normal. An unknown name or value is an [IllegalArgumentException]. */
fun diagnosticsFrom(choices: Map<String, String>): Diagnostics =
    choices.entries.fold(Diagnostics()) { diagnostics, (name, value) ->
        when (name) {
            "landscape" -> diagnostics.copy(landscape = chosenFrom(Biome.entries, name, value))
            "animal" -> diagnostics.copy(animal = chosenFrom(AnimalKind.entries, name, value))
            "animals_ignore_walker" -> diagnostics.copy(animalsIgnoreWalker = switchFrom(name, value))
            "side_paths_often" -> diagnostics.copy(sidePathsOften = switchFrom(name, value))
            "metres_per_second" -> diagnostics.copy(
                metresPerSecond = requireNotNull(metresPerSecondFrom(value)) {
                    "$name can't be '$value'. It must be a number above 0"
                },
            )
            else -> throw IllegalArgumentException(
                "There's no choice called '$name'. The choices are: " +
                    "landscape, animal, animals_ignore_walker, side_paths_often, metres_per_second",
            )
        }
    }

private fun <T : Enum<T>> chosenFrom(kinds: List<T>, name: String, value: String): T =
    requireNotNull(kinds.firstOrNull { it.name == value }) {
        "$name can't be '$value'. It must be one of: ${kinds.joinToString { it.name }}"
    }

private fun switchFrom(name: String, value: String): Boolean =
    requireNotNull(value.toBooleanStrictOrNull()) { "$name can't be '$value'. It must be true or false" }
