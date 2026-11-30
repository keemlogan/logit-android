package com.logit.app.log

import android.content.Context

object LocationHistoryPreferences {
    private const val PREFS_NAME = "location_history_prefs"
    private const val KEY_ENABLED = "location_history_enabled"

    fun isEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ENABLED, false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) {
            HistoryService.start(context)
        } else {
            HistoryService.stop(context)
        }
    }
}
