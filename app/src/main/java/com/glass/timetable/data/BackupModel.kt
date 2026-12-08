package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Homework
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupModel(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val app: String = "glass-timetable",
    val semester: SemesterDto,
    val periods: List<PeriodDto>,
    val courses: List<CourseDto>,
    val homework: List<HomeworkDto>,
    val exams: List<ExamDto>,
)

@Serializable
data class SemesterDto(
    val name: String,
    val startDate: Long,
    val totalWeeks: Int,
)

@Serializable
data class PeriodDto(
    val number: Int,
    val startTime: String,
    val endTime: String,
    val label: String = "",
)

@Serializable
data class CourseDto(
    val name: String,
    val teacher: String = "",
    val classroom: String = "",
    val weekday: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val weekStart: Int = 1,
    val weekEnd: Int = 20,
    val weekParity: Int = 0,
    val extraWeeks: String = "",
    val note: String = "",
    val color: Int = 0,
    val credits: Float = 0f,
)

@Serializable
data class HomeworkDto(
    val title: String,
    val courseName: String? = null,
    val dueAt: Long = 0,
    val note: String = "",
    val done: Boolean = false,
    val priority: Int = 1,
)

@Serializable
data class ExamDto(
    val title: String,
    val courseName: String? = null,
    val classroom: String = "",
    val date: Long,
    val startTime: String = "",
    val endTime: String = "",
    val note: String = "",
)

object BackupModelMapper {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    fun encode(model: BackupModel): String = json.encodeToString(BackupModel.serializer(), model)
    fun decode(text: String): BackupModel = json.decodeFromString(BackupModel.serializer(), text)

    fun BackupModel.toEntities(): Triple<Semester, List<Period>, Map<String, Long>> {
        val sem = Semester(name = semester.name, startDate = semester.startDate, totalWeeks = semester.totalWeeks)
        val periods = periods.map { Period(it.number, it.startTime, it.endTime, it.label) }
        return Triple(sem, periods, emptyMap())
    }

    fun Semester.toDto() = SemesterDto(name, startDate, totalWeeks)
    fun Period.toDto() = PeriodDto(number, startTime, endTime, label)
    fun Course.toDto() = CourseDto(name, teacher, classroom, weekday, startPeriod, endPeriod, weekStart, weekEnd, weekParity, extraWeeks, note, color, credits)
    fun Homework.toDto(courseName: String?) = HomeworkDto(title, courseName, dueAt, note, done, priority)
    fun Exam.toDto(courseName: String?) = ExamDto(title, courseName, classroom, date, startTime, endTime, note)

    fun CourseDto.toEntity(semesterId: Long) = Course(
        semesterId = semesterId, name = name, teacher = teacher, classroom = classroom,
        weekday = weekday, startPeriod = startPeriod, endPeriod = endPeriod,
        weekStart = weekStart, weekEnd = weekEnd, weekParity = weekParity, extraWeeks = extraWeeks,
        note = note, color = color, credits = credits,
    )
}
