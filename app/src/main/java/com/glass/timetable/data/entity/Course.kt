package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A single course entry on the weekly grid.
 *
 * @property dayOfWeek 1 = Monday ... 7 = Sunday
 * @property startPeriod 1-based index of the first period
 * @property periodSpan number of consecutive periods the course occupies
 * @property weekRule 0 = every week, 1 = odd week only, 2 = even week only
 * @property weekRange inclusive week numbers, e.g. "1-16"
 * @property colorHex ARGB hex string used to tint the course block
 */
@Entity(tableName = "courses")
data class Course(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val teacher: String = "",
    val room: String = "",
    val dayOfWeek: Int,
    val startPeriod: Int,
    val periodSpan: Int,
    val weekRule: Int = 0,
    val weekRange: String = "1-16",
    val note: String = "",
    val colorHex: String = "#6C8CFF",
    val timetableId: Long = 1
)
