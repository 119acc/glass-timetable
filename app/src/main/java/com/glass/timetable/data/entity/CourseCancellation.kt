package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 某门课程在某周临时停课（假期、教师请假等），不影响其它周。 */
@Entity(
    tableName = "course_cancellations",
    indices = [Index(value = ["courseId", "week"], unique = true), Index("semesterId")],
)
data class CourseCancellation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val semesterId: Long,
    val courseId: Long,
    val week: Int,
)
