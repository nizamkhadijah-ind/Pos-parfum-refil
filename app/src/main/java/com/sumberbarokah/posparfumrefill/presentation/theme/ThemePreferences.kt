package com.sumberbarokah.posparfumrefill.presentation.theme

import android.content.Context
import android.content.SharedPreferences

/**
 * Penyimpanan preferensi tema lokal (Light / Dark / System).
 * Menggunakan SharedPreferences sinkron agar dapat dibaca sebelum frame UI pertama dirender
 * tanpa flash tema default. Instalasi bersih default ke [PosThemeMode.LIGHT] (Elegant Green).
 */
class ThemePreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadThemeMode(): PosThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, null) ?: return PosThemeMode.LIGHT
        return PosThemeMode.entries.firstOrNull { it.name == raw } ?: PosThemeMode.LIGHT
    }

    fun saveThemeMode(mode: PosThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).commit()
    }

    companion object {
        private const val PREFS_NAME = "pos_parfum_ui_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}
