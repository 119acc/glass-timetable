package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A homework / assignment task with a due date and completion flag. */
@Entity(tableName = "assignments")
data class Assignment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val courseName: String = "",
    val dueDate: String,
    val dueTime: String = "",
    val note: String = "",
    val done: Boolean = false,
    val priority: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
