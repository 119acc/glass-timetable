package com.glass.timetable.data

import kotlinx.serialization.Serializable

/**
 * 课表个性化样式。结构参照拾光课程表（Apache-2.0）的 ScheduleGridStyle：
 * 尺寸用 Int(dp)、颜色用 Long(ARGB)、配色是「浅色/深色成对」的颜色池，
 * 整份样式序列化成一个 JSON 存在 SharedPreferences 里，改一项就整体落盘，避免十几个 key 各写各的。
 */
@Serializable
data class DualTone(val light: Long, val dark: Long)

@Serializable
data class GridStyle(
    // —— 网格尺寸 ——
    val cellHeight: Int = 58,
    val headerHeight: Int = 40,
    val timeColumnWidth: Int = 42,
    // —— 课程块外观 ——
    val corner: Int = 12,
    val outerPad: Int = 2,
    val innerPad: Int = 5,
    val alpha: Int = 100,
    val fontScale: Int = 100,
    /** 0=无边框 1=实线 2=虚线（对应拾光 BorderType） */
    val border: Int = 1,
    // —— 显示开关 ——
    val gridLines: Boolean = true,
    val timeColumn: Boolean = true,
    val sectionTime: Boolean = true,
    val showDate: Boolean = true,
    val showStartTime: Boolean = false,
    val showClassroom: Boolean = true,
    val showTeacher: Boolean = true,
    val removeAt: Boolean = false,
    val hCenter: Boolean = false,
    val vCenter: Boolean = false,
    // —— 内容与配色 ——
    /**
     * 课程块里的信息层级。默认 1（标准）：课程名、地点、教师各占一行，**三行同一个字号**
     * （都取 [fontScale] 那一档），差别只在颜色深浅和字重 —— 后两行不是脚注。
     * 0=精简（课名+地点挤一行） 1=标准（课名 / 地点 / 教师） 2=详细（再加周次）
     */
    val contentStyle: Int = 1,
    /** 0=原色 1=柔和 2=鲜明 3=单色 */
    val colorMode: Int = 0,
    val palette: List<DualTone> = DefaultPalette,
    /** null 表示跟随主题 */
    val pageTextColor: Long? = null,
    val courseTextColor: Long? = null,
    // —— 布局 ——
    val showWeekends: Boolean = true,
    val weekStartSunday: Boolean = false,
) {
    val displayDays: List<Int>
        get() = when {
            !showWeekends -> (1..5).toList()
            weekStartSunday -> listOf(7, 1, 2, 3, 4, 5, 6)
            else -> (1..7).toList()
        }

    fun paletteTone(index: Int): DualTone =
        palette.getOrElse(index) { palette.first() }

    companion object {
        /**
         * 12 组浅/深成对配色。
         *
         * 上一版用的是粉彩（L≈82%），叠在液态玻璃上被折射一层白之后几乎只剩「淡淡的影子」，
         * 一屏课表看着没有分量。这一版把饱和度提上去、明度压下来一档：
         * 浅色 L≈62~68%（块上黑字仍然清楚），深色 L≈30%（白字对比更强）。
         * 12 组色相均匀铺开，相邻两门课不会撞色。
         */
        val DefaultPalette = listOf(
            DualTone(0xFFF58C7A, 0xFF8E3226), // 珊瑚
            DualTone(0xFFF2A052, 0xFF8A4C15), // 蜜橘
            DualTone(0xFFE8B94A, 0xFF7A5A12), // 琥珀
            DualTone(0xFFAFCE5C, 0xFF4E6A1C), // 抹茶
            DualTone(0xFF58C58A, 0xFF1C6B41), // 薄荷
            DualTone(0xFF45C2C9, 0xFF14606A), // 湖水
            DualTone(0xFF6FB2EE, 0xFF1D5488), // 天空
            DualTone(0xFF8189E3, 0xFF333B8A), // 靛蓝
            DualTone(0xFFA98DE4, 0xFF4B3A85), // 薰衣草
            DualTone(0xFFEB84B4, 0xFF8A2F5E), // 玫瑰
            DualTone(0xFFF5969C, 0xFF8E3A44), // 蜜桃
            DualTone(0xFFA8AEBF, 0xFF474C58), // 石墨
        )

        /** v1.9.3 及更早的粉彩默认池：老存档没改过配色就自动升级到上面那套。 */
        val PastelPalette = listOf(
            DualTone(0xFFFFB1A6, 0xFF9A4B40),
            DualTone(0xFFFFC48C, 0xFF9A6236),
            DualTone(0xFFFFD684, 0xFF8F6D26),
            DualTone(0xFFCBE394, 0xFF5E7736),
            DualTone(0xFFA6DBBC, 0xFF3B775A),
            DualTone(0xFF96D6DA, 0xFF2E6B6F),
            DualTone(0xFFA2C8EC, 0xFF35608A),
            DualTone(0xFFAAB2E5, 0xFF4A5490),
            DualTone(0xFFC4B0EA, 0xFF5F4E8C),
            DualTone(0xFFE8AFD0, 0xFF874867),
            DualTone(0xFFFFB8BF, 0xFF914C56),
            DualTone(0xFFCCCFD8, 0xFF4E525C),
        )

        /** 老版本（拾光原色）的默认池，用于把没改过配色的老存档平滑升级到新默认。 */
        val LegacyPalette = listOf(
            DualTone(0xFFFFCC99, 0xFF663300),
            DualTone(0xFFFFE699, 0xFF664D00),
            DualTone(0xFFE6FF99, 0xFF4D6600),
            DualTone(0xFFCCFF99, 0xFF336600),
            DualTone(0xFF99FFB3, 0xFF00661A),
            DualTone(0xFF99FFE6, 0xFF00664D),
            DualTone(0xFF99FFFF, 0xFF006666),
            DualTone(0xFF99E6FF, 0xFF004D66),
            DualTone(0xFFB399FF, 0xFF1A0066),
            DualTone(0xFFFF99E6, 0xFF66004D),
            DualTone(0xFFFF99CC, 0xFF660033),
            DualTone(0xFFFF99B3, 0xFF66001A),
        )
    }
}
