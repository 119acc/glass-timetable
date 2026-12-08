package com.glass.timetable.data

import com.glass.timetable.data.entity.Assignment
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import kotlinx.serialization.Serializable

/** JSON backup envelope: courses, period schedule, assignments, exams and semester settings. */
@Serializable
data class BackupPayload(
    val version: Int = 1,
    val courses: List<CourseDto> = emptyList(),
    val periods: List<PeriodDto> = emptyList(),
    val assignments: List<AssignmentDto> = emptyList(),
    val exams: List<ExamDto> = emptyList(),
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
    val credits: Double = 0.0,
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
data class AssignmentDto(
    val id: Long = 0,
    val title: String,
    val courseName: String = "",
    val dueDate: String,
    val dueTime: String = "",
    val note: String = "",
    val done: Boolean = false,
    val priority: Int = 0
)

@Serializable
data class ExamDto(
    val id: Long = 0,
    val courseName: String,
    val room: String = "",
    val date: String,
    val startTime: String = "",
    val endTime: String = "",
    val note: String = ""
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
    weekRange = weekRange, note = note, colorHex = colorHex, credits = credits,
    timetableId = timetableId
)

fun CourseDto.toEntity() = Course(
    id = id, name = name, teacher = teacher, room = room, dayOfWeek = dayOfWeek,
    startPeriod = startPeriod, periodSpan = periodSpan, weekRule = weekRule,
    weekRange = weekRange, note = note, colorHex = colorHex, credits = credits,
    timetableId = timetableId
)

fun Period.toDto() = PeriodDto(id = id, index = index, name = name, startTime = startTime, endTime = endTime)

fun PeriodDto.toEntity() = Period(id = id, index = index, name = name, startTime = startTime, endTime = endTime)

fun Assignment.toDto() = AssignmentDto(
    id = id, title = title, courseName = courseName, dueDate = dueDate,
    dueTime = dueTime, note = note, done = done, priority = priority
)

fun AssignmentDto.toEntity() = Assignment(
    id = id, title = title, courseName = courseName, dueDate = dueDate,
    dueTime = dueTime, note = note, done = done, priority = priority
)

fun Exam.toDto() = ExamDto(
    id = id, courseName = courseName, room = room, date = date,
    startTime = startTime, endTime = endTime, note = note
)

fun ExamDto.toEntity() = Exam(
    id = id, courseName = courseName, room = room, date = date,
    startTime = startTime, endTime = endTime, note = note
)

fun Semester.toDto() = SemesterDto(id = id, name = name, startDate = startDate, totalWeeks = totalWeeks, currentWeek = currentWeek)

fun SemesterDto.toEntity() = Semester(id = id, name = name, startDate = startDate, totalWeeks = totalWeeks, currentWeek = currentWeek)
