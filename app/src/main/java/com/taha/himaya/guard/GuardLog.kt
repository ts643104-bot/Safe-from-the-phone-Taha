package com.taha.himaya.guard

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local record of sensor-use signals and coverage notes. AppOps is restricted
 * to this app's UID for ordinary apps, so this is not an all-app activity log.
 */
object GuardLog {

    private const val PREFS = "himaya_guard_log"
    private const val KEY = "entries"
    private const val MAX_ENTRIES = 200

    fun add(context: Context, what: String, appLabel: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val line = "$stamp • $what • $appLabel"
        val existing = prefs.getString(KEY, "").orEmpty()
        val lines = (listOf(line) + existing.split('\n').filter { it.isNotBlank() })
            .take(MAX_ENTRIES)
        prefs.edit().putString(KEY, lines.joinToString("\n")).apply()
    }

    fun read(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY, "").orEmpty()
            .split('\n')
            .filter { it.isNotBlank() }
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
