package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A scheduled period (节次) with start and end time in "HH:mm". */
@Entity(tableName = "periods")
data class Period(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val index: Int,
    val name: String,
    val startTime: String,
    val endTime: String
)
