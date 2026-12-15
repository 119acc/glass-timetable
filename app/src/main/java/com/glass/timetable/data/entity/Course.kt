package com.glass.timetable.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 一节课的排课记录。同一门课在不同星期 / 节次会有多条 Course。
 * weekStart / weekEnd / weekParity 描述周次范围与单双周；extraWeeks 可补充非连续周。
 */
@Entity(
    tableName = "courses",
    indices = [Index("semesterId"), Index("weekday")]
)
data class Course(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val semesterId: Long = 0L,
    val name: String,
    val teacher: String = "",
    val classroom: String = "",
    val weekday: Int,          // 1=周一 .. 7=周日
    val startPeriod: Int,      // 起始节次，1-based
    val endPeriod: Int,        // 结束节次（含）
    val weekStart: Int = 1,
    val weekEnd: Int = 20,
    val weekParity: Int = 0,   // 0=每周, 1=单周, 2=双周
    val extraWeeks: String = "",// 额外周次，逗号分隔，例如 "1,3,16"
    val note: String = "",
    val color: Int = 0,        // 自定义 ARGB，0 表示跟随颜色池
    /** 颜色池下标（-1 表示按课程名自动分配）；改颜色池会即时影响所有课程 */
    @ColumnInfo(defaultValue = "-1")
    val colorIndex: Int = -1,
    val credits: Float = 0f,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val span: Int get() = (endPeriod - startPeriod + 1).coerceAtLeast(1)

    /** 额外周次解析结果缓存：网格 / 统计 / 提醒都会反复调用 occursInWeek，避免每次 split 分配。 */
    private val extraWeekSet: Set<Int> by lazy {
        extraWeeks.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    fun occursInWeek(week: Int): Boolean {
        // 额外周是强制生效的补充安排，绕过单双周与连续范围限制。
        if (week in extraWeekSet) return true
        if (week !in weekStart..weekEnd) return false
        return when (weekParity) {
            1 -> week % 2 == 1
            2 -> week % 2 == 0
            else -> true
        }
    }

    fun weeksLabel(): String {
        val parity = when (weekParity) {
            1 -> "单周"
            2 -> "双周"
            else -> ""
        }
        val base = if (weekStart == weekEnd) "第${weekStart}周" else "第${weekStart}-${weekEnd}周"
        return listOf(base, parity, extraWeeks.takeIf { it.isNotBlank() }?.let { "[$it]" })
            .filterNotNull().filter { it.isNotEmpty() }.joinToString(" ")
    }
}
