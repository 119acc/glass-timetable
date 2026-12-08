package com.glass.timetable.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Lightweight SharedPreferences store for appearance and WebDAV settings. */
object AppPreferences {
    private const val NAME = "glass_prefs"
    private const val KEY_ACCENT = "accent"
    private const val KEY_GLASS_ALPHA = "glass_alpha"
    private const val KEY_WEBDAV_URL = "webdav_url"
    private const val KEY_WEBDAV_USER = "webdav_user"
    private const val KEY_WEBDAV_PASS = "webdav_pass"

    private val defaultAccent = "#6C8CFF"
    private const val defaultAlpha = 0.28f

    private lateinit var prefs: android.content.SharedPreferences

    private val _accent = MutableStateFlow(defaultAccent)
    val accent: StateFlow<String> = _accent

    private val _glassAlpha = MutableStateFlow(defaultAlpha)
    val glassAlpha: StateFlow<Float> = _glassAlpha

    private val _webdavUrl = MutableStateFlow("")
    val webdavUrl: StateFlow<String> = _webdavUrl

    private val _webdavUser = MutableStateFlow("")
    val webdavUser: StateFlow<String> = _webdavUser

    private val _webdavPass = MutableStateFlow("")
    val webdavPass: StateFlow<String> = _webdavPass

    fun init(context: Context) {
        prefs = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
        _accent.value = prefs.getString(KEY_ACCENT, defaultAccent) ?: defaultAccent
        _glassAlpha.value = prefs.getFloat(KEY_GLASS_ALPHA, defaultAlpha)
        _webdavUrl.value = prefs.getString(KEY_WEBDAV_URL, "") ?: ""
        _webdavUser.value = prefs.getString(KEY_WEBDAV_USER, "") ?: ""
        _webdavPass.value = prefs.getString(KEY_WEBDAV_PASS, "") ?: ""
    }

    fun setAccent(hex: String) {
        prefs.edit().putString(KEY_ACCENT, hex).apply()
        _accent.value = hex
    }

    fun setGlassAlpha(alpha: Float) {
        prefs.edit().putFloat(KEY_GLASS_ALPHA, alpha).apply()
        _glassAlpha.value = alpha
    }

    fun setWebdavConfig(url: String, user: String, pass: String) {
        prefs.edit()
            .putString(KEY_WEBDAV_URL, url)
            .putString(KEY_WEBDAV_USER, user)
            .putString(KEY_WEBDAV_PASS, pass)
            .apply()
        _webdavUrl.value = url
        _webdavUser.value = user
        _webdavPass.value = pass
    }
}
