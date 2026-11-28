package com.rifki.scannerdokumen.util

import android.content.Context

data class AppSettings(
    val ocrEnabled: Boolean = true,
    val defaultFilter: Int = 0,
    val jpegQuality: Int = 88,
)

object SettingsStore {
    private const val PREF = "scanner_settings"
    private const val KEY_OCR = "ocr_enabled"
    private const val KEY_FILTER = "default_filter"
    private const val KEY_QUALITY = "jpeg_quality"

    fun load(context: Context): AppSettings {
        val prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return AppSettings(
            ocrEnabled = prefs.getBoolean(KEY_OCR, true),
            defaultFilter = prefs.getInt(KEY_FILTER, 0).coerceIn(0, 4),
            jpegQuality = prefs.getInt(KEY_QUALITY, 88).coerceIn(60, 95),
        )
    }

    fun save(context: Context, settings: AppSettings) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_OCR, settings.ocrEnabled)
            .putInt(KEY_FILTER, settings.defaultFilter)
            .putInt(KEY_QUALITY, settings.jpegQuality)
            .apply()
    }
}
