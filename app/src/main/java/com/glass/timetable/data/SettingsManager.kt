package com.glass.timetable.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 轻量设置存储：SharedPreferences + StateFlow。
 * 主题色、玻璃强度、提醒提前量、减少动效等偏好。
 */
class SettingsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("glass_settings", Context.MODE_PRIVATE)

    private val _themeIndex = MutableStateFlow(prefs.getInt(KEY_THEME, 0))
    val themeIndex: StateFlow<Int> = _themeIndex.asStateFlow()

    /** 0=跟随系统, 1=浅色, 2=深色 */
    private val _themeMode = MutableStateFlow(prefs.getInt(KEY_THEME_MODE, 0))
    val themeMode: StateFlow<Int> = _themeMode.asStateFlow()

    private val _glassStrength = MutableStateFlow(prefs.getInt(KEY_GLASS, 2)) // 0..3
    val glassStrength: StateFlow<Int> = _glassStrength.asStateFlow()

    private val _reminderLead = MutableStateFlow(prefs.getInt(KEY_REMINDER_LEAD, 10)) // 分钟
    val reminderLead: StateFlow<Int> = _reminderLead.asStateFlow()

    private val _remindersEnabled = MutableStateFlow(prefs.getBoolean(KEY_REMINDERS, true))
    val remindersEnabled: StateFlow<Boolean> = _remindersEnabled.asStateFlow()

    private val _reduceMotion = MutableStateFlow(prefs.getBoolean(KEY_REDUCE_MOTION, false))
    val reduceMotion: StateFlow<Boolean> = _reduceMotion.asStateFlow()

    private val _seeded = MutableStateFlow(prefs.getBoolean(KEY_SEEDED, false))
    val seeded: StateFlow<Boolean> = _seeded.asStateFlow()

    // —— 课表外观（参考拾光课程表的个性化配置）——
    /** 单节次高度，dp */
    private val _cellHeight = MutableStateFlow(prefs.getInt(KEY_CELL_HEIGHT, 62))
    val cellHeight: StateFlow<Int> = _cellHeight.asStateFlow()

    /** 课程块圆角，dp */
    private val _blockCorner = MutableStateFlow(prefs.getInt(KEY_BLOCK_CORNER, 10))
    val blockCorner: StateFlow<Int> = _blockCorner.asStateFlow()

    /** 课程块与格线的间距，dp */
    private val _blockGap = MutableStateFlow(prefs.getInt(KEY_BLOCK_GAP, 3))
    val blockGap: StateFlow<Int> = _blockGap.asStateFlow()

    /** 课程块不透明度，百分比 50..100 */
    private val _blockAlpha = MutableStateFlow(prefs.getInt(KEY_BLOCK_ALPHA, 100))
    val blockAlpha: StateFlow<Int> = _blockAlpha.asStateFlow()

    private val _showClassroom = MutableStateFlow(prefs.getBoolean(KEY_SHOW_CLASSROOM, true))
    val showClassroom: StateFlow<Boolean> = _showClassroom.asStateFlow()

    private val _showTeacher = MutableStateFlow(prefs.getBoolean(KEY_SHOW_TEACHER, true))
    val showTeacher: StateFlow<Boolean> = _showTeacher.asStateFlow()

    /** 壁纸预设：0=极光(默认) 1=暖霞 2=冷海 3=纯色 */
    private val _wallpaper = MutableStateFlow(prefs.getInt(KEY_WALLPAPER, 0))
    val wallpaper: StateFlow<Int> = _wallpaper.asStateFlow()

    fun setTheme(index: Int) = set(KEY_THEME, index) { _themeIndex.value = it }
    fun setThemeMode(mode: Int) = set(KEY_THEME_MODE, mode.coerceIn(0, 2)) { _themeMode.value = it }
    fun setGlassStrength(v: Int) = set(KEY_GLASS, v.coerceIn(0, 3)) { _glassStrength.value = it }
    fun setReminderLead(min: Int) = set(KEY_REMINDER_LEAD, min.coerceIn(0, 120)) { _reminderLead.value = it }
    fun setRemindersEnabled(v: Boolean) = set(KEY_REMINDERS, v) { _remindersEnabled.value = it }
    fun setReduceMotion(v: Boolean) = set(KEY_REDUCE_MOTION, v) { _reduceMotion.value = it }
    fun markSeeded() = set(KEY_SEEDED, true) { _seeded.value = it }

    fun setCellHeight(v: Int) = set(KEY_CELL_HEIGHT, v.coerceIn(46, 84)) { _cellHeight.value = it }
    fun setBlockCorner(v: Int) = set(KEY_BLOCK_CORNER, v.coerceIn(4, 20)) { _blockCorner.value = it }
    fun setBlockGap(v: Int) = set(KEY_BLOCK_GAP, v.coerceIn(0, 8)) { _blockGap.value = it }
    fun setBlockAlpha(v: Int) = set(KEY_BLOCK_ALPHA, v.coerceIn(50, 100)) { _blockAlpha.value = it }
    fun setShowClassroom(v: Boolean) = set(KEY_SHOW_CLASSROOM, v) { _showClassroom.value = it }
    fun setShowTeacher(v: Boolean) = set(KEY_SHOW_TEACHER, v) { _showTeacher.value = it }
    fun setWallpaper(v: Int) = set(KEY_WALLPAPER, v.coerceIn(0, 3)) { _wallpaper.value = it }

    private inline fun <T> set(key: String, value: T, apply: (T) -> Unit) {
        prefs.edit().apply {
            when (value) {
                is Int -> putInt(key, value)
                is Boolean -> putBoolean(key, value)
                is String -> putString(key, value)
                is Long -> putLong(key, value)
                is Float -> putFloat(key, value)
            }
        }.apply()
        apply(value)
    }

    companion object {
        private const val KEY_THEME = "theme_index"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_GLASS = "glass_strength"
        private const val KEY_REMINDER_LEAD = "reminder_lead"
        private const val KEY_REMINDERS = "reminders_enabled"
        private const val KEY_REDUCE_MOTION = "reduce_motion"
        private const val KEY_SEEDED = "seeded_v1"
        private const val KEY_CELL_HEIGHT = "timetable_cell_height"
        private const val KEY_BLOCK_CORNER = "timetable_block_corner"
        private const val KEY_BLOCK_GAP = "timetable_block_gap"
        private const val KEY_BLOCK_ALPHA = "timetable_block_alpha"
        private const val KEY_SHOW_CLASSROOM = "timetable_show_classroom"
        private const val KEY_SHOW_TEACHER = "timetable_show_teacher"
        private const val KEY_WALLPAPER = "wallpaper_preset"
    }
}
