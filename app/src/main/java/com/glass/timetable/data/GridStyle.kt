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
    val cellHeight: Int = 62,
    val headerHeight: Int = 40,
    val timeColumnWidth: Int = 46,
    // —— 课程块外观 ——
    val corner: Int = 12,
    val outerPad: Int = 3,
    val innerPad: Int = 6,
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
    /** 0=精简 1=标准 2=详细 */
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
         * 拾光自带的那套是高饱和糖果色（FFCC99/99FFFF 之类），铺满一屏很扎眼，
         * 叠在液态玻璃上会把玻璃染成塑料片。这里换成「同色相、低饱和」的一对：
         * 浅色是带灰度的粉彩（块上黑字清晰），深色是中等明度的同色相（不是近乎黑的深棕，
         * 否则在深色背景上整块糊掉）。12 组色相均匀铺开，相邻两门课不会撞色。
         */
        val DefaultPalette = listOf(
            DualTone(0xFFFFB1A6, 0xFF9A4B40), // 珊瑚
            DualTone(0xFFFFC48C, 0xFF9A6236), // 蜜橘
            DualTone(0xFFFFD684, 0xFF8F6D26), // 琥珀
            DualTone(0xFFCBE394, 0xFF5E7736), // 抹茶
            DualTone(0xFFA6DBBC, 0xFF3B775A), // 薄荷
            DualTone(0xFF96D6DA, 0xFF2E6B6F), // 湖水
            DualTone(0xFFA2C8EC, 0xFF35608A), // 天空
            DualTone(0xFFAAB2E5, 0xFF4A5490), // 靛蓝
            DualTone(0xFFC4B0EA, 0xFF5F4E8C), // 薰衣草
            DualTone(0xFFE8AFD0, 0xFF874867), // 玫瑰
            DualTone(0xFFFFB8BF, 0xFF914C56), // 蜜桃
            DualTone(0xFFCCCFD8, 0xFF4E525C), // 石墨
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
