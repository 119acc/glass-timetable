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
        val size = GridStyle.DefaultPalette.size
        return if (name.isEmpty()) 0 else name.hashCode().absoluteValue % size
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
