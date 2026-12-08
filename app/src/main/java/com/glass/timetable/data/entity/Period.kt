package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 作息节次：全局作息时间表，number 从 1 开始。 */
@Entity(tableName = "periods")
data class Period(
    @PrimaryKey val number: Int,
    val startTime: String, // "HH:mm"
    val endTime: String,   // "HH:mm"
    val label: String = "",
)
