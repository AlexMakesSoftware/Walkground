@file:Suppress("UNUSED_PARAMETER")

package io.github.alexmakessoftware.walkground

import android.content.SharedPreferences
import android.widget.LinearLayout

/** A release build has no diagnostics: see src/debug. */
fun savedDiagnostics(preferences: SharedPreferences): Diagnostics = Diagnostics()

fun addDiagnosticsSection(previewSection: LinearLayout, preferences: SharedPreferences) = Unit
