package com.example.util

import android.content.Context
import org.json.JSONArray

/**
 * Stores user-defined custom class names in SharedPreferences preserving insertion order.
 */
object CustomClassesStore {
    private const val PREFS_NAME = "cbs_physics_classes_prefs"
    private const val KEY_CUSTOM_CLASSES = "custom_class_names"
    private const val MAX_CUSTOM_CLASS_LENGTH = 40

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun normalize(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_CUSTOM_CLASS_LENGTH)

    fun load(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_CUSTOM_CLASSES, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList<String> {
                for (i in 0 until arr.length()) {
                    val value = normalize(arr.optString(i))
                    if (value.isNotEmpty() && none { it.equals(value, ignoreCase = true) }) {
                        add(value)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, classes: List<String>) {
        val cleanList = buildList<String> {
            for (c in classes) {
                val value = normalize(c)
                if (value.isNotEmpty() &&
                    AcademicConstants.classes.none { it.equals(value, ignoreCase = true) } &&
                    none { it.equals(value, ignoreCase = true) }
                ) {
                    add(value)
                }
            }
        }
        val arr = JSONArray()
        cleanList.forEach { arr.put(it) }
        prefs(context).edit().putString(KEY_CUSTOM_CLASSES, arr.toString()).apply()
    }

    fun mergeWithDefaults(customClasses: List<String>): List<String> {
        val result = AcademicConstants.classes.toMutableList()
        for (item in customClasses) {
            val clean = normalize(item)
            if (clean.isNotEmpty() && result.none { it.equals(clean, ignoreCase = true) }) {
                result.add(clean)
            }
        }
        return result
    }
}
