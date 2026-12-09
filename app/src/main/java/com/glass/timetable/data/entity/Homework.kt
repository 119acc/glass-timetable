package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "homework", indices = [Index("courseId"), Index("dueAt")])
data class Homework(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val courseId: Long? = null,
    val dueAt: Long = 0,     // epoch millis，0 表示无截止
    val note: String = "",
    val done: Boolean = false,
    val priority: Int = 1,   // 0=低 1=中 2=高
    val createdAt: Long = System.currentTimeMillis(),
)
