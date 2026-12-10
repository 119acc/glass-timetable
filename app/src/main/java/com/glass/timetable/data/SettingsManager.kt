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

    // —— 会真正改变网格结构的布局项 ——
    /** 是否显示周六周日 */
    private val _showWeekends = MutableStateFlow(prefs.getBoolean(KEY_SHOW_WEEKENDS, true))
    val showWeekends: StateFlow<Boolean> = _showWeekends.asStateFlow()

    /** 一周从周日开始（显示顺序 日一二三四五六） */
    private val _weekStartSunday = MutableStateFlow(prefs.getBoolean(KEY_WEEK_START_SUNDAY, false))
    val weekStartSunday: StateFlow<Boolean> = _weekStartSunday.asStateFlow()

    /** 左侧节次时间列 */
    private val _showTimeColumn = MutableStateFlow(prefs.getBoolean(KEY_SHOW_TIME_COLUMN, true))
    val showTimeColumn: StateFlow<Boolean> = _showTimeColumn.asStateFlow()

    /** 网格线 */
    private val _showGridLines = MutableStateFlow(prefs.getBoolean(KEY_SHOW_GRID_LINES, true))
    val showGridLines: StateFlow<Boolean> = _showGridLines.asStateFlow()

    /** 课程块字体缩放，百分比 */
    private val _fontScale = MutableStateFlow(prefs.getInt(KEY_FONT_SCALE, 100))
    val fontScale: StateFlow<Int> = _fontScale.asStateFlow()

    /** 课程块内容：0=精简 1=标准 2=详细 */
    private val _contentStyle = MutableStateFlow(prefs.getInt(KEY_CONTENT_STYLE, 1))
    val contentStyle: StateFlow<Int> = _contentStyle.asStateFlow()

    /** 课程块配色：0=原色 1=柔和 2=鲜明 3=单色 */
    private val _colorMode = MutableStateFlow(prefs.getInt(KEY_COLOR_MODE, 0))
    val colorMode: StateFlow<Int> = _colorMode.asStateFlow()

    fun setTheme(index: Int) = set(KEY_THEME, index) { _themeIndex.value = it }
    fun setThemeMode(mode: Int) = set(KEY_THEME_MODE, mode.coerceIn(0, 2)) { _themeMode.value = it }
    fun setGlassStrength(v: Int) = set(KEY_GLASS, v.coerceIn(0, 3)) { _glassStrength.value = it }
    fun setReminderLead(min: Int) = set(KEY_REMINDER_LEAD, min.coerceIn(0, 120)) { _reminderLead.value = it }
    fun setRemindersEnabled(v: Boolean) = set(KEY_REMINDERS, v) { _remindersEnabled.value = it }
    fun setReduceMotion(v: Boolean) = set(KEY_REDUCE_MOTION, v) { _reduceMotion.value = it }
    fun markSeeded() = set(KEY_SEEDED, true) { _seeded.value = it }

    fun setCellHeight(v: Int) = set(KEY_CELL_HEIGHT, v.coerceIn(40, 110)) { _cellHeight.value = it }
    fun setBlockCorner(v: Int) = set(KEY_BLOCK_CORNER, v.coerceIn(0, 24)) { _blockCorner.value = it }
    fun setBlockGap(v: Int) = set(KEY_BLOCK_GAP, v.coerceIn(0, 12)) { _blockGap.value = it }
    fun setBlockAlpha(v: Int) = set(KEY_BLOCK_ALPHA, v.coerceIn(40, 100)) { _blockAlpha.value = it }
    fun setShowClassroom(v: Boolean) = set(KEY_SHOW_CLASSROOM, v) { _showClassroom.value = it }
    fun setShowTeacher(v: Boolean) = set(KEY_SHOW_TEACHER, v) { _showTeacher.value = it }
    fun setWallpaper(v: Int) = set(KEY_WALLPAPER, v.coerceIn(0, 3)) { _wallpaper.value = it }
    fun setShowWeekends(v: Boolean) = set(KEY_SHOW_WEEKENDS, v) { _showWeekends.value = it }
    fun setWeekStartSunday(v: Boolean) = set(KEY_WEEK_START_SUNDAY, v) { _weekStartSunday.value = it }
    fun setShowTimeColumn(v: Boolean) = set(KEY_SHOW_TIME_COLUMN, v) { _showTimeColumn.value = it }
    fun setShowGridLines(v: Boolean) = set(KEY_SHOW_GRID_LINES, v) { _showGridLines.value = it }
    fun setFontScale(v: Int) = set(KEY_FONT_SCALE, v.coerceIn(80, 130)) { _fontScale.value = it }
    fun setContentStyle(v: Int) = set(KEY_CONTENT_STYLE, v.coerceIn(0, 2)) { _contentStyle.value = it }
    fun setColorMode(v: Int) = set(KEY_COLOR_MODE, v.coerceIn(0, 3)) { _colorMode.value = it }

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
        private const val KEY_SHOW_WEEKENDS = "timetable_show_weekends"
        private const val KEY_WEEK_START_SUNDAY = "timetable_week_start_sunday"
        private const val KEY_SHOW_TIME_COLUMN = "timetable_show_time_column"
        private const val KEY_SHOW_GRID_LINES = "timetable_show_grid_lines"
        private const val KEY_FONT_SCALE = "timetable_font_scale"
        private const val KEY_CONTENT_STYLE = "timetable_content_style"
        private const val KEY_COLOR_MODE = "timetable_color_mode"
    }
}
