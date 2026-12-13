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

    // —— 提醒：上课 / 作业 / 考试三路独立 ——
    //
    // 以前只有一个总开关 + 一个「提前 N 分钟」，而这三类提醒的时间尺度完全不同：
    // 上课要「还有 10 分钟，该走了」，作业是「今天到期」，考试是「一小时后开考」。
    // 共用一个值的结果就是作业提醒永远形同虚设（10 分钟前提醒交作业没有意义）。
    // 老存档没有新键时回落到旧键的值，用户之前的开关状态不会丢。
    private val legacyRemindersEnabled = prefs.getBoolean(KEY_REMINDERS, true)
    private val legacyReminderLead = prefs.getInt(KEY_REMINDER_LEAD, 10)

    private val _classRemindersEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_CLASS_REMINDERS, legacyRemindersEnabled),
    )
    val classRemindersEnabled: StateFlow<Boolean> = _classRemindersEnabled.asStateFlow()

    private val _classReminderLead = MutableStateFlow(
        prefs.getInt(KEY_CLASS_LEAD, legacyReminderLead),
    )
    val classReminderLead: StateFlow<Int> = _classReminderLead.asStateFlow()

    private val _homeworkRemindersEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_HOMEWORK_REMINDERS, legacyRemindersEnabled),
    )
    val homeworkRemindersEnabled: StateFlow<Boolean> = _homeworkRemindersEnabled.asStateFlow()

    /** 作业提前量（分钟），默认 60。作业不会用「10 分钟前」这种尺度。 */
    private val _homeworkReminderLead = MutableStateFlow(prefs.getInt(KEY_HOMEWORK_LEAD, 60))
    val homeworkReminderLead: StateFlow<Int> = _homeworkReminderLead.asStateFlow()

    private val _examRemindersEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_EXAM_REMINDERS, legacyRemindersEnabled),
    )
    val examRemindersEnabled: StateFlow<Boolean> = _examRemindersEnabled.asStateFlow()

    /** 考试提前量（分钟），默认 60。 */
    private val _examReminderLead = MutableStateFlow(prefs.getInt(KEY_EXAM_LEAD, 60))
    val examReminderLead: StateFlow<Int> = _examReminderLead.asStateFlow()

    // —— 自定义日程提醒 ——
    //
    // 和作业/考试分开一路：日程是用户自己加的，可能一天好几条，
    // 也可能完全不想被提醒（比如「取快递」），所以既有总开关，每条日程上还能单独关。
    private val _eventRemindersEnabled = MutableStateFlow(prefs.getBoolean(KEY_EVENT_REMINDERS, true))
    val eventRemindersEnabled: StateFlow<Boolean> = _eventRemindersEnabled.asStateFlow()

    /** 新建日程时的默认提前量（分钟），默认 30。 */
    private val _eventReminderLead = MutableStateFlow(prefs.getInt(KEY_EVENT_LEAD, 30))
    val eventReminderLead: StateFlow<Int> = _eventReminderLead.asStateFlow()

    /** 纯色背景：关掉光斑，整块底色是主题背景色（区别于动态渐变） */
    private val _bgSolid = MutableStateFlow(prefs.getBoolean(KEY_BG_SOLID, false))
    val bgSolid: StateFlow<Boolean> = _bgSolid.asStateFlow()

    private val _seeded = MutableStateFlow(prefs.getBoolean(KEY_SEEDED, false))
    val seeded: StateFlow<Boolean> = _seeded.asStateFlow()

    /** 课表个性化样式（唯一来源） */
    private val _gridStyle = MutableStateFlow(loadGridStyle())
    val gridStyle: StateFlow<GridStyle> = _gridStyle.asStateFlow()

    /** 自定义背景图片路径（存于 filesDir，null 表示背景由主题色生成） */
    private val _wallpaperImage = MutableStateFlow(prefs.getString(KEY_WALLPAPER_IMAGE, null))
    val wallpaperImage: StateFlow<String?> = _wallpaperImage.asStateFlow()

    fun setTheme(index: Int) = set(KEY_THEME, index) { _themeIndex.value = it }
    fun setThemeMode(mode: Int) = set(KEY_THEME_MODE, mode.coerceIn(0, 2)) { _themeMode.value = it }
    fun setGlassStrength(v: Int) = set(KEY_GLASS, v.coerceIn(0, 3)) { _glassStrength.value = it }

    fun setClassRemindersEnabled(v: Boolean) =
        set(KEY_CLASS_REMINDERS, v) { _classRemindersEnabled.value = it }

    fun setClassReminderLead(min: Int) =
        set(KEY_CLASS_LEAD, min.coerceIn(0, 120)) { _classReminderLead.value = it }

    fun setHomeworkRemindersEnabled(v: Boolean) =
        set(KEY_HOMEWORK_REMINDERS, v) { _homeworkRemindersEnabled.value = it }

    /** 作业提前量：0..1440 分钟，滑杆按 30 分钟一档 */
    fun setHomeworkReminderLead(min: Int) =
        set(KEY_HOMEWORK_LEAD, min.coerceIn(0, 1440)) { _homeworkReminderLead.value = it }

    fun setExamRemindersEnabled(v: Boolean) =
        set(KEY_EXAM_REMINDERS, v) { _examRemindersEnabled.value = it }

    fun setExamReminderLead(min: Int) =
        set(KEY_EXAM_LEAD, min.coerceIn(0, 1440)) { _examReminderLead.value = it }

    fun setEventRemindersEnabled(v: Boolean) =
        set(KEY_EVENT_REMINDERS, v) { _eventRemindersEnabled.value = it }

    fun setEventReminderLead(min: Int) =
        set(KEY_EVENT_LEAD, min.coerceIn(0, 1440)) { _eventReminderLead.value = it }

    fun setBgSolid(v: Boolean) = set(KEY_BG_SOLID, v) { _bgSolid.value = it }
    fun markSeeded() = set(KEY_SEEDED, true) { _seeded.value = it }
    fun setWallpaperImage(path: String?) = set(KEY_WALLPAPER_IMAGE, path) { _wallpaperImage.value = it }

    /** 上次自动检查更新的时间戳（毫秒）；0 表示从未检查过 */
    fun lastUpdateCheckAt(): Long = prefs.getLong(KEY_UPDATE_CHECK_AT, 0L)
    fun markUpdateChecked(at: Long = System.currentTimeMillis()) = prefs.edit().putLong(KEY_UPDATE_CHECK_AT, at).apply()
    /** 用户点过「跳过此版本」的话，记下那个版本号，不再为它弹提示 */
    fun skippedUpdateVersion(): String? = prefs.getString(KEY_UPDATE_SKIP, null)
    fun skipUpdate(version: String?) = set(KEY_UPDATE_SKIP, version) { }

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
                // 没动过配色池的老存档直接升级到当前默认：拾光那套糖果色、以及 v1.9.3 的粉彩，
                // 都换成 v1.9.5 的高饱和色板。用户自己改过色的池子一律原样保留。
                val palette = when (saved.palette) {
                    GridStyle.LegacyPalette, GridStyle.PastelPalette -> GridStyle.DefaultPalette
                    else -> saved.palette
                }
                // 尺寸也一样：还是老默认（62/46/3/6）说明用户没动过，跟着新默认一起变紧凑。
                // 自己调过任意一项就整组保留，免得把人的设置改掉。
                val untouchedSize = saved.cellHeight == 62 && saved.timeColumnWidth == 46 &&
                    saved.outerPad == 3 && saved.innerPad == 6
                return saved.copy(
                    palette = palette,
                    cellHeight = if (untouchedSize) 58 else saved.cellHeight,
                    timeColumnWidth = if (untouchedSize) 42 else saved.timeColumnWidth,
                    outerPad = if (untouchedSize) 2 else saved.outerPad,
                    innerPad = if (untouchedSize) 5 else saved.innerPad,
                )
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
        private const val KEY_CLASS_REMINDERS = "class_reminders_enabled"
        private const val KEY_CLASS_LEAD = "class_reminder_lead"
        private const val KEY_HOMEWORK_REMINDERS = "homework_reminders_enabled"
        private const val KEY_HOMEWORK_LEAD = "homework_reminder_lead"
        private const val KEY_EXAM_REMINDERS = "exam_reminders_enabled"
        private const val KEY_EXAM_LEAD = "exam_reminder_lead"
        private const val KEY_EVENT_REMINDERS = "event_reminders_enabled"
        private const val KEY_EVENT_LEAD = "event_reminder_lead"
        private const val KEY_BG_SOLID = "bg_solid"
        private const val KEY_SEEDED = "seeded_v1"
        private const val KEY_UPDATE_CHECK_AT = "update_check_at"
        private const val KEY_UPDATE_SKIP = "update_skip_version"
        private const val KEY_GRID_STYLE = "grid_style_json"
        private const val KEY_WALLPAPER_IMAGE = "wallpaper_image_path"
    }
}
