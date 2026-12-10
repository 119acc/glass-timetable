package com.glass.timetable.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.glass.timetable.data.entity.Course
import kotlin.math.absoluteValue

/**
 * 课程配色解析，参照拾光的「颜色池 + 课程存索引」方案：
 * - [Course.colorIndex] >= 0：直接取颜色池里的那一组（改池子即时换色）
 * - [Course.color] != 0：用户在编辑器里挑的自定义色，优先级最高
 * - 都没有：按课程名稳定散列到颜色池
 */
object CourseColors {

    fun autoIndexFor(name: String): Int {
        // 末位是中性石墨色，留给用户手动挑；自动配色只用前面这些彩色，
        // 否则碰巧落到石墨上的课会是一块灰白块，看着像没上色。
        val size = (GridStyle.DefaultPalette.size - 1).coerceAtLeast(1)
        val key = name.trim()
        if (key.isEmpty()) return 0
        // FNV-1a：比 String.hashCode 分布更均匀，中文课程名不会挤在同一两个色上
        var hash = 0x811C9DC5.toInt()
        for (ch in key) {
            hash = hash xor ch.code
            hash *= 0x01000193
        }
        return (hash.absoluteValue) % size
    }

    /**
     * 给一批课程分配颜色池下标，用于导入后的自动配色。
     *
     * 规则：
     * - 同名课程（同一门课排在多个时间段）共用一种颜色；
     * - 用户已经指定过 colorIndex 的课程保持原样；
     * - 其余课程优先挑「当前用得最少」的色，并且避开上一门课刚用过的色，
     *   使相邻课程在视觉上能区分开，不会出现半屏都是同一种颜色。
     */
    fun assignPalette(
        courses: List<Course>,
        size: Int = GridStyle.DefaultPalette.size,
    ): List<Course> {
        if (size <= 0) return courses
        val byName = HashMap<String, Int>()
        val counts = IntArray(size)
        var last = -1

        // 第一遍：先登记课程自己带的下标，统计各自用量
        courses.forEach { c ->
            val key = c.name.trim()
            if (c.colorIndex in 0 until size) {
                counts[c.colorIndex]++
                byName.putIfAbsent(key, c.colorIndex)
            }
        }

        return courses.map { c ->
            val key = c.name.trim()
            if (c.colorIndex in 0 until size) {
                last = c.colorIndex
                return@map c
            }
            byName[key]?.let { shared ->
                counts[shared]++
                last = shared
                return@map c.copy(colorIndex = shared)
            }
            val picked = pickIndex(counts, last)
            counts[picked]++
            byName[key] = picked
            last = picked
            c.copy(colorIndex = picked)
        }
    }

    /** 用量最少的候选里，优先挑离上一门课最远的色相，避免相邻同色。 */
    private fun pickIndex(counts: IntArray, last: Int): Int {
        val min = counts.min()
        val candidates = counts.indices.filter { counts[it] == min }
        if (last < 0 || candidates.size == 1) return candidates.first()
        return candidates.maxByOrNull { candidate ->
            val gap = (candidate - last + counts.size) % counts.size
            minOf(gap, counts.size - gap)
        } ?: candidates.first()
    }

    fun indexOf(course: Course): Int =
        if (course.colorIndex >= 0) course.colorIndex else autoIndexFor(course.name)

    /** 未叠加 colorMode 的原始色 */
    fun tintOf(course: Course, style: GridStyle, isDark: Boolean): Color {
        if (course.color != 0) return Color(course.color)
        val tone = style.paletteTone(indexOf(course))
        return Color(if (isDark) tone.dark else tone.light)
    }

    /** 叠加「原色 / 柔和 / 鲜明 / 单色」后的最终块底色 */
    fun displayTint(
        course: Course,
        style: GridStyle,
        isDark: Boolean,
        mono: Color = Color(0xFF8E8E93),
    ): Color {
        val raw = tintOf(course, style, isDark)
        return when (style.colorMode) {
            1 -> lerp(raw, if (isDark) Color(0xFF1C1C1E) else Color.White, 0.45f)
            3 -> mono
            else -> raw
        }
    }

    fun alphaFactor(style: GridStyle): Float = when (style.colorMode) {
        1 -> 0.8f
        2 -> 1.25f
        else -> 1f
    }
}
