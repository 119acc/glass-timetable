package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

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
    val credits: Double = 0.0,
    val timetableId: Long = 1
)
