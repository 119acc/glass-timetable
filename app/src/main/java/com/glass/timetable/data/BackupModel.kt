package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import kotlinx.serialization.Serializable

/** JSON backup envelope: courses, period schedule and semester settings. */
@Serializable
data class BackupPayload(
    val version: Int = 1,
    val courses: List<CourseDto> = emptyList(),
    val periods: List<PeriodDto> = emptyList(),
    val semester: SemesterDto? = null
)

@Serializable
data class CourseDto(
    val id: Long = 0,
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
    val timetableId: Long = 1
)

@Serializable
data class PeriodDto(
    val id: Long = 0,
    val index: Int,
    val name: String,
    val startTime: String,
    val endTime: String
)

@Serializable
data class SemesterDto(
    val id: Long = 0,
    val name: String,
    val startDate: String,
    val totalWeeks: Int = 16,
    val currentWeek: Int = 1
)

fun Course.toDto() = CourseDto(
    id = id, name = name, teacher = teacher, room = room, dayOfWeek = dayOfWeek,
    startPeriod = startPeriod, periodSpan = periodSpan, weekRule = weekRule,
    weekRange = weekRange, note = note, colorHex = colorHex, timetableId = timetableId
)

fun CourseDto.toEntity() = Course(
    id = id, name = name, teacher = teacher, room = room, dayOfWeek = dayOfWeek,
    startPeriod = startPeriod, periodSpan = periodSpan, weekRule = weekRule,
    weekRange = weekRange, note = note, colorHex = colorHex, timetableId = timetableId
)

fun Period.toDto() = PeriodDto(id = id, index = index, name = name, startTime = startTime, endTime = endTime)

fun PeriodDto.toEntity() = Period(id = id, index = index, name = name, startTime = startTime, endTime = endTime)

fun Semester.toDto() = SemesterDto(id = id, name = name, startDate = startDate, totalWeeks = totalWeeks, currentWeek = currentWeek)

fun SemesterDto.toEntity() = Semester(id = id, name = name, startDate = startDate, totalWeeks = totalWeeks, currentWeek = currentWeek)
