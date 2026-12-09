package com.glass.timetable.data

import kotlin.math.absoluteValue

/** 课程卡片配色：新建课程时按课程名稳定分配，选色后写回 Course.color。 */
object CourseColors {
    /** 与深色/浅色玻璃卡片都能保持可读性的柔和色。 */
    val palette = listOf(
        0xFFE57373, 0xFF81C784, 0xFF64B5F6, 0xFFFFB74D,
        0xFFBA68C8, 0xFF4DD0E1, 0xFFF06292, 0xFFAED581,
        0xFF7986CB, 0xFFFF8A65, 0xFFA1887F, 0xFF90A4AE,
    )

    fun autoFor(name: String): Int =
        palette[name.hashCode().absoluteValue % palette.size].toInt()
}
