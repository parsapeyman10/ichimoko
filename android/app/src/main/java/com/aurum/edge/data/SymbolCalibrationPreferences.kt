package com.aurum.edge.data

import android.content.Context

/** Deliberately separate, opt-in; no effect on manual entries or risk/SL. */
object SymbolCalibrationPreferences {
    private const val KEY = "symbol_calibration_enabled"
    fun enabled(context: Context): Boolean = context.getSharedPreferences("trading_preferences", Context.MODE_PRIVATE).getBoolean(KEY, false)
    fun setEnabled(context: Context, enabled: Boolean) = context.getSharedPreferences("trading_preferences", Context.MODE_PRIVATE).edit().putBoolean(KEY, enabled).commit()
}
