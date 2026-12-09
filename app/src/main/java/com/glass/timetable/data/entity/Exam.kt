package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "exams", indices = [Index("courseId"), Index("date")])
data class Exam(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val courseId: Long? = null,
    val classroom: String = "",
    val date: Long,           // 考试日期 epoch millis
    val startTime: String = "",// "HH:mm"
    val endTime: String = "",  // "HH:mm"
    val note: String = "",
)
