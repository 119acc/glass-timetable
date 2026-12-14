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

    // 0 = 关 / 1 = 清晰（clear glass）/ 2 = 磨砂（8pt）。
    // 老存档里范围是 0..3（1 淡 / 2 中 / 3 浓），这里 coerceIn 会把旧的 3 归到磨砂档，
    // 旧 1/2 也落在 1/2 上，语义刚好对得上，不用额外写迁移。
    private val _glassStrength = MutableStateFlow(prefs.getInt(KEY_GLASS, 2).coerceIn(0, 2))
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

    /**
     * 无图时的背景样式（[com.glass.timetable.ui.theme.BackgroundPreset] 的下标）：
     * 0 纯色 / 1 柔光 / 2 波纹 / 3 格栅 / 4 点阵 / 5 水波 / 6 星芒。
     *
     * 键名带版本号：预设的组成改过几轮（2 号位换过 流光 → 断层 → 云霞 → 暖带），
     * 换键名比写迁移简单，也不会把旧的「格栅」读成别的。
     *
     * 再往前的老存档只有 `bg_solid` 这个布尔（纯色开关）：没写过新键时按它迁移一次 ——
     * 以前开过纯色就落在 0，没开过就落在 1（柔光，也就是原来的默认观感）。
     */
    private val _bgPreset = MutableStateFlow(
        if (prefs.contains(KEY_BG_PRESET)) {
            prefs.getInt(KEY_BG_PRESET, 1).coerceIn(0, BG_PRESET_COUNT - 1)
        } else {
            if (prefs.getBoolean(KEY_BG_SOLID, false)) 0 else 1
        },
    )
    val bgPreset: StateFlow<Int> = _bgPreset.asStateFlow()

    /**
     * 清晰玻璃的三个可调参数（只影响 [com.glass.timetable.ui.theme.BackgroundPreset] 无关的
     * 清晰档材质，见 ui.feice.mochi.theme.MochiClearTuning）：折射总量 / 边缘厚度 / 边光。
     * 默认值就是上游配方里的原值，改回 100% 等于回到「原来的清晰档」。
     */
    private val _clearRefraction = MutableStateFlow(prefs.getFloat(KEY_CLEAR_REFRACTION, 0.6f))
    val clearRefraction: StateFlow<Float> = _clearRefraction.asStateFlow()

    private val _clearThickness = MutableStateFlow(prefs.getFloat(KEY_CLEAR_THICKNESS, 1f))
    val clearThickness: StateFlow<Float> = _clearThickness.asStateFlow()

    private val _clearRim = MutableStateFlow(prefs.getFloat(KEY_CLEAR_RIM, 1f))
    val clearRim: StateFlow<Float> = _clearRim.asStateFlow()

    private val _clearDispersion = MutableStateFlow(prefs.getFloat(KEY_CLEAR_DISPERSION, 0.05f))
    val clearDispersion: StateFlow<Float> = _clearDispersion.asStateFlow()

    private val _clearLens = MutableStateFlow(prefs.getFloat(KEY_CLEAR_LENS, 0f))
    val clearLens: StateFlow<Float> = _clearLens.asStateFlow()

    private val _clearLightAngle = MutableStateFlow(prefs.getFloat(KEY_CLEAR_LIGHT_ANGLE, 0.25f))
    val clearLightAngle: StateFlow<Float> = _clearLightAngle.asStateFlow()

    private val _clearRipple = MutableStateFlow(prefs.getFloat(KEY_CLEAR_RIPPLE, 0f))
    val clearRipple: StateFlow<Float> = _clearRipple.asStateFlow()

    private val _seeded = MutableStateFlow(prefs.getBoolean(KEY_SEEDED, false))
    val seeded: StateFlow<Boolean> = _seeded.asStateFlow()

    /** 课表个性化样式（唯一来源） */
    private val _gridStyle = MutableStateFlow(loadGridStyle())
    val gridStyle: StateFlow<GridStyle> = _gridStyle.asStateFlow()

    /** 自定义背景图片路径（存于 filesDir，null 表示背景由主题色生成） */
    private val _wallpaperImage = MutableStateFlow(prefs.getString(KEY_WALLPAPER_IMAGE, null))
    val wallpaperImage: StateFlow<String?> = _wallpaperImage.asStateFlow()

    /** 绩点换算规则，默认标准 4.0（和老版本写死的那套一致，读不到键时不改变既有数字） */
    private val _gpaScheme = MutableStateFlow(
        GpaScheme.entries.getOrElse(prefs.getInt(KEY_GPA_SCHEME, 0)) { GpaScheme.Standard4 },
    )
    val gpaScheme: StateFlow<GpaScheme> = _gpaScheme.asStateFlow()

    fun setTheme(index: Int) = set(KEY_THEME, index) { _themeIndex.value = it }
    fun setThemeMode(mode: Int) = set(KEY_THEME_MODE, mode.coerceIn(0, 2)) { _themeMode.value = it }
    fun setGlassStrength(v: Int) = set(KEY_GLASS, v.coerceIn(0, 2)) { _glassStrength.value = it }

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

    fun setBgPreset(index: Int) = set(KEY_BG_PRESET, index.coerceIn(0, BG_PRESET_COUNT - 1)) {
        _bgPreset.value = it.coerceIn(0, BG_PRESET_COUNT - 1)
    }
    fun markSeeded() = set(KEY_SEEDED, true) { _seeded.value = it }
    fun setWallpaperImage(path: String?) = set(KEY_WALLPAPER_IMAGE, path) { _wallpaperImage.value = it }

    fun setGpaScheme(scheme: GpaScheme) {
        prefs.edit().putInt(KEY_GPA_SCHEME, scheme.ordinal).apply()
        _gpaScheme.value = scheme
    }

    fun setClearRefraction(v: Float) =
        set(KEY_CLEAR_REFRACTION, v.coerceIn(0f, 1f)) { _clearRefraction.value = it.coerceIn(0f, 1f) }

    fun setClearThickness(v: Float) =
        set(KEY_CLEAR_THICKNESS, v.coerceIn(0.25f, 4f)) { _clearThickness.value = it.coerceIn(0.25f, 4f) }

    fun setClearRim(v: Float) =
        set(KEY_CLEAR_RIM, v.coerceIn(0f, 2.5f)) { _clearRim.value = it.coerceIn(0f, 2.5f) }

    fun setClearDispersion(v: Float) =
        set(KEY_CLEAR_DISPERSION, v.coerceIn(0f, 0.5f)) { _clearDispersion.value = it.coerceIn(0f, 0.5f) }

    fun setClearLens(v: Float) =
        set(KEY_CLEAR_LENS, v.coerceIn(0f, 1f)) { _clearLens.value = it.coerceIn(0f, 1f) }

    fun setClearLightAngle(v: Float) =
        set(KEY_CLEAR_LIGHT_ANGLE, v.coerceIn(0f, 1f)) { _clearLightAngle.value = it.coerceIn(0f, 1f) }

    fun setClearRipple(v: Float) =
        set(KEY_CLEAR_RIPPLE, v.coerceIn(0f, 1f)) { _clearRipple.value = it.coerceIn(0f, 1f) }

    /**
     * 一次性写入整套清晰档配方（实验室里「套用预设」用）。
     *
     * 逐个调 setClearXxx 会开 7 次 SharedPreferences 事务、推 7 次 StateFlow ——
     * 而每一个值都会让主题新建一整套材质实例，那一瞬间整页玻璃会被按 7 份中间配方重画。
     * 这里合成一次事务、一轮赋值：Compose 在同一帧里看到最终配方，只重画一遍。
     */
    fun setClearTuning(
        refraction: Float,
        thickness: Float,
        rim: Float,
        dispersion: Float,
        lens: Float,
        lightAngle: Float,
        ripple: Float,
    ) {
        val r = refraction.coerceIn(0f, 1f)
        val t = thickness.coerceIn(0.25f, 4f)
        val e = rim.coerceIn(0f, 2.5f)
        val d = dispersion.coerceIn(0f, 0.5f)
        val l = lens.coerceIn(0f, 1f)
        val a = lightAngle.coerceIn(0f, 1f)
        val p = ripple.coerceIn(0f, 1f)
        prefs.edit()
            .putFloat(KEY_CLEAR_REFRACTION, r)
            .putFloat(KEY_CLEAR_THICKNESS, t)
            .putFloat(KEY_CLEAR_RIM, e)
            .putFloat(KEY_CLEAR_DISPERSION, d)
            .putFloat(KEY_CLEAR_LENS, l)
            .putFloat(KEY_CLEAR_LIGHT_ANGLE, a)
            .putFloat(KEY_CLEAR_RIPPLE, p)
            .apply()
        _clearRefraction.value = r
        _clearThickness.value = t
        _clearRim.value = e
        _clearDispersion.value = d
        _clearLens.value = l
        _clearLightAngle.value = a
        _clearRipple.value = p
    }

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
        private const val KEY_BG_PRESET = "bg_preset_v5"

        /** 背景预设的套数，和 [com.glass.timetable.ui.theme.BackgroundPreset] 一一对应 */
        private const val BG_PRESET_COUNT = 7
        private const val KEY_SEEDED = "seeded_v1"
        private const val KEY_UPDATE_CHECK_AT = "update_check_at"
        private const val KEY_UPDATE_SKIP = "update_skip_version"
        private const val KEY_GRID_STYLE = "grid_style_json"
        private const val KEY_WALLPAPER_IMAGE = "wallpaper_image_path"
        private const val KEY_CLEAR_REFRACTION = "clear_refraction"
        private const val KEY_CLEAR_THICKNESS = "clear_thickness"
        private const val KEY_CLEAR_RIM = "clear_rim"
        private const val KEY_CLEAR_DISPERSION = "clear_dispersion"
        private const val KEY_CLEAR_LENS = "clear_lens"
        private const val KEY_CLEAR_LIGHT_ANGLE = "clear_light_angle"
        private const val KEY_CLEAR_RIPPLE = "clear_ripple"
        private const val KEY_GPA_SCHEME = "gpa_scheme"
    }
}
