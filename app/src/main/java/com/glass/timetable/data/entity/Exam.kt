package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A scheduled exam: course, room, date and time window. */
@Entity(tableName = "exams")
data class Exam(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseName: String,
    val room: String = "",
    val date: String,
    val startTime: String = "",
    val endTime: String = "",
    val note: String = ""
)
