package io.github.alexmakessoftware.walkground

import android.content.SharedPreferences

/** Behaves like Android's preferences, without a phone: an editor's changes appear together, when they're applied. */
class InMemorySharedPreferences(vararg initial: Pair<String, Any>) : SharedPreferences {
    private val values = mutableMapOf(*initial)

    fun contents(): Map<String, Any> = values.toMap()

    override fun getAll(): Map<String, *> = contents()
    override fun contains(key: String) = key in values
    override fun getString(key: String, defValue: String?) = values[key] as String? ?: defValue
    override fun getInt(key: String, defValue: Int) = values[key] as Int? ?: defValue
    override fun getLong(key: String, defValue: Long) = values[key] as Long? ?: defValue
    override fun getFloat(key: String, defValue: Float) = values[key] as Float? ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = values[key] as Boolean? ?: defValue

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: Set<String>?) = values[key] as Set<String>? ?: defValues

    override fun edit(): SharedPreferences.Editor = PendingEdit()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) = throw UnsupportedOperationException()

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) = throw UnsupportedOperationException()

    private inner class PendingEdit : SharedPreferences.Editor {
        private val changes = mutableListOf<() -> Unit>()

        private fun change(action: () -> Unit) = apply { changes.add(action) }

        private fun put(key: String, value: Any?) =
            change { if (value == null) values.remove(key) else values[key] = value }

        override fun putString(key: String, value: String?) = put(key, value)
        override fun putStringSet(key: String, values: Set<String>?) = put(key, values)
        override fun putInt(key: String, value: Int) = put(key, value)
        override fun putLong(key: String, value: Long) = put(key, value)
        override fun putFloat(key: String, value: Float) = put(key, value)
        override fun putBoolean(key: String, value: Boolean) = put(key, value)
        override fun remove(key: String) = change { values.remove(key) }
        override fun clear() = change { values.clear() }

        override fun apply() {
            changes.forEach { it() }
            changes.clear()
        }

        override fun commit(): Boolean {
            apply()
            return true
        }
    }
}
