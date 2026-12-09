package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 某门课程在某周临时调课（改到其它星期 / 节次 / 教室），不影响其它周。 */
@Entity(
    tableName = "course_reschedules",
    indices = [Index(value = ["courseId", "week"], unique = true), Index("semesterId")],
)
data class CourseReschedule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val semesterId: Long,
    val courseId: Long,
    val week: Int,
    val weekday: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val classroom: String = "",
)
