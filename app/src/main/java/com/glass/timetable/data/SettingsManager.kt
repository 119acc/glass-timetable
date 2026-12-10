package com.glass.timetable.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/**
 * 轻量设置存储：SharedPreferences + StateFlow。
 *
 * 课表个性化（尺寸 / 颜色池 / 边框 / 背景图…）统一收进 [GridStyle]，
 * 整份 JSON 存一个 key —— 参照拾光课程表的 ScheduleGridStyle 做法，
 * 避免十几个 key 各自独立、回退和重置都容易漏项。
 */
class SettingsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("glass_settings", Context.MODE_PRIVATE)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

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

    /** 课表个性化样式（唯一来源） */
    private val _gridStyle = MutableStateFlow(loadGridStyle())
    val gridStyle: StateFlow<GridStyle> = _gridStyle.asStateFlow()

    /** 壁纸预设：0=极光(默认) 1=暖霞 2=冷海 3=纯色 */
    private val _wallpaper = MutableStateFlow(prefs.getInt(KEY_WALLPAPER, 0))
    val wallpaper: StateFlow<Int> = _wallpaper.asStateFlow()

    /** 自定义背景图片路径（存于 filesDir，null 表示用预设氛围） */
    private val _wallpaperImage = MutableStateFlow(prefs.getString(KEY_WALLPAPER_IMAGE, null))
    val wallpaperImage: StateFlow<String?> = _wallpaperImage.asStateFlow()

    /** 背景图压暗程度，0..70 %，保证前景文字可读 */
    private val _wallpaperDim = MutableStateFlow(prefs.getInt(KEY_WALLPAPER_DIM, 25))
    val wallpaperDim: StateFlow<Int> = _wallpaperDim.asStateFlow()

    fun setTheme(index: Int) = set(KEY_THEME, index) { _themeIndex.value = it }
    fun setThemeMode(mode: Int) = set(KEY_THEME_MODE, mode.coerceIn(0, 2)) { _themeMode.value = it }
    fun setGlassStrength(v: Int) = set(KEY_GLASS, v.coerceIn(0, 3)) { _glassStrength.value = it }
    fun setReminderLead(min: Int) = set(KEY_REMINDER_LEAD, min.coerceIn(0, 120)) { _reminderLead.value = it }
    fun setRemindersEnabled(v: Boolean) = set(KEY_REMINDERS, v) { _remindersEnabled.value = it }
    fun setReduceMotion(v: Boolean) = set(KEY_REDUCE_MOTION, v) { _reduceMotion.value = it }
    fun markSeeded() = set(KEY_SEEDED, true) { _seeded.value = it }
    fun setWallpaper(v: Int) = set(KEY_WALLPAPER, v.coerceIn(0, 3)) { _wallpaper.value = it }
    fun setWallpaperDim(v: Int) = set(KEY_WALLPAPER_DIM, v.coerceIn(0, 70)) { _wallpaperDim.value = it }

    fun setWallpaperImage(path: String?) = set(KEY_WALLPAPER_IMAGE, path) { _wallpaperImage.value = it }

    /** 所有个性化改动的唯一入口：transform 返回新样式，整份落盘。 */
    fun updateStyle(transform: (GridStyle) -> GridStyle) {
        val next = transform(_gridStyle.value)
        if (next == _gridStyle.value) return
        _gridStyle.value = next
        prefs.edit().putString(KEY_GRID_STYLE, json.encodeToString(GridStyle.serializer(), next)).apply()
    }

    fun resetStyle() {
        updateStyle { GridStyle() }
    }

    /** 首次升级时把旧的散装 key 迁移进 GridStyle，用户此前的调整不会丢。 */
    private fun loadGridStyle(): GridStyle {
        prefs.getString(KEY_GRID_STYLE, null)?.let { raw ->
            runCatching { json.decodeFromString(GridStyle.serializer(), raw) }.getOrNull()?.let { saved ->
                // 没动过配色池的老存档直接升级到新默认（拾光那套高饱和糖果色太扎眼）。
                // 用户自己改过色的池子一律原样保留。
                if (saved.palette == GridStyle.LegacyPalette) {
                    return saved.copy(palette = GridStyle.DefaultPalette)
                }
                return saved
            }
        }
        val legacy = GridStyle(
            cellHeight = prefs.getInt("timetable_cell_height", 62),
            corner = prefs.getInt("timetable_block_corner", 10),
            outerPad = prefs.getInt("timetable_block_gap", 3),
            alpha = prefs.getInt("timetable_block_alpha", 100),
            showClassroom = prefs.getBoolean("timetable_show_classroom", true),
            showTeacher = prefs.getBoolean("timetable_show_teacher", true),
            showWeekends = prefs.getBoolean("timetable_show_weekends", true),
            weekStartSunday = prefs.getBoolean("timetable_week_start_sunday", false),
            timeColumn = prefs.getBoolean("timetable_show_time_column", true),
            gridLines = prefs.getBoolean("timetable_show_grid_lines", true),
            fontScale = prefs.getInt("timetable_font_scale", 100),
            contentStyle = prefs.getInt("timetable_content_style", 1),
            colorMode = prefs.getInt("timetable_color_mode", 0),
        )
        prefs.edit()
            .putString(KEY_GRID_STYLE, json.encodeToString(GridStyle.serializer(), legacy))
            .apply()
        return legacy
    }

    private inline fun <T> set(key: String, value: T, apply: (T) -> Unit) {
        prefs.edit().apply {
            when (value) {
                null -> remove(key)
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
        private const val KEY_GRID_STYLE = "grid_style_json"
        private const val KEY_WALLPAPER = "wallpaper_preset"
        private const val KEY_WALLPAPER_IMAGE = "wallpaper_image_path"
        private const val KEY_WALLPAPER_DIM = "wallpaper_dim"
    }
}
