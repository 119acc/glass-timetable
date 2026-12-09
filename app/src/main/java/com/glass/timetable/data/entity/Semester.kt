package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "semesters")
data class Semester(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startDate: Long,   // 第 1 周周一 00:00 的 epoch millis
    val totalWeeks: Int = 20,
    val isActive: Boolean = false,
)
