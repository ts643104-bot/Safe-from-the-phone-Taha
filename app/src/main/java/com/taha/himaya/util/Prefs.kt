package com.taha.himaya.util

import android.content.Context

/** Tiny settings store. Nothing here leaves the device. */
class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("himaya_prefs", Context.MODE_PRIVATE)

    var guardEnabled: Boolean
        get() = sp.getBoolean(KEY_GUARD, false)
        set(value) = sp.edit().putBoolean(KEY_GUARD, value).apply()

    var lastScanAt: Long
        get() = sp.getLong(KEY_LAST_SCAN, 0L)
        set(value) = sp.edit().putLong(KEY_LAST_SCAN, value).apply()

    var lastScore: Int
        get() = sp.getInt(KEY_LAST_SCORE, -1)
        set(value) = sp.edit().putInt(KEY_LAST_SCORE, value).apply()

    private companion object {
        const val KEY_GUARD = "guard_enabled"
        const val KEY_LAST_SCAN = "last_scan_at"
        const val KEY_LAST_SCORE = "last_score"
    }
}
