package com.glass.timetable.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Lightweight SharedPreferences store for appearance settings (accent color, glass opacity). */
object AppPreferences {
    private const val NAME = "glass_prefs"
    private const val KEY_ACCENT = "accent"
    private const val KEY_GLASS_ALPHA = "glass_alpha"

    private val defaultAccent = "#6C8CFF"
    private const val defaultAlpha = 0.28f

    private lateinit var prefs: android.content.SharedPreferences

    private val _accent = MutableStateFlow(defaultAccent)
    val accent: StateFlow<String> = _accent

    private val _glassAlpha = MutableStateFlow(defaultAlpha)
    val glassAlpha: StateFlow<Float> = _glassAlpha

    fun init(context: Context) {
        prefs = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
        _accent.value = prefs.getString(KEY_ACCENT, defaultAccent) ?: defaultAccent
        _glassAlpha.value = prefs.getFloat(KEY_GLASS_ALPHA, defaultAlpha)
    }

    fun setAccent(hex: String) {
        prefs.edit().putString(KEY_ACCENT, hex).apply()
        _accent.value = hex
    }

    fun setGlassAlpha(alpha: Float) {
        prefs.edit().putFloat(KEY_GLASS_ALPHA, alpha).apply()
        _glassAlpha.value = alpha
    }
}
