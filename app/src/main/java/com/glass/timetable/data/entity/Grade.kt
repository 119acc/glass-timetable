package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 一门课程的成绩记录，用于统计加权平均分与 GPA。 */
@Entity(tableName = "grades", indices = [Index("semesterId")])
data class Grade(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val semesterId: Long = 0L,
    val courseName: String,
    val credits: Float = 0f,
    val score: Float = 0f,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)
