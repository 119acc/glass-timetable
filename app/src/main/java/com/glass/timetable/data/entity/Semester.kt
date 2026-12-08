package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Term-level settings: first school date, total teaching weeks, current week. */
@Entity(tableName = "semesters")
data class Semester(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startDate: String,
    val totalWeeks: Int = 16,
    val currentWeek: Int = 1
)
