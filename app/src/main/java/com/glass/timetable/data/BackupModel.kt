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
    val version: Int = 3,
    val exportedAt: Long = System.currentTimeMillis(),
    val app: String = "glass-timetable",
    /** v1/v2 的活动学期字段，保留用于向后兼容。 */
    val semester: SemesterDto,
    /** v3 起保存全部学期；为空时按旧备份恢复单个 semester。 */
    val semesters: List<SemesterDto> = emptyList(),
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
    val key: String = "",
    val isActive: Boolean = false,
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
    /** 导出时的稳定关联键；恢复后会被映射为新的数据库 id。 */
    val key: String = "",
    val semesterKey: String = "",
)

@Serializable
data class HomeworkDto(
    val title: String,
    val courseName: String? = null,
    val dueAt: Long = 0,
    val note: String = "",
    val done: Boolean = false,
    val priority: Int = 1,
    val courseKey: String? = null,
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
    val courseKey: String? = null,
)

object BackupModelMapper {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    fun encode(model: BackupModel): String = json.encodeToString(BackupModel.serializer(), model)
    fun decode(text: String): BackupModel = json.decodeFromString(BackupModel.serializer(), text)

    fun Semester.toDto() = SemesterDto(name, startDate, totalWeeks, id.toString(), isActive)
    fun Period.toDto() = PeriodDto(number, startTime, endTime, label)
    fun Course.toDto() = CourseDto(
        name, teacher, classroom, weekday, startPeriod, endPeriod, weekStart, weekEnd,
        weekParity, extraWeeks, note, color, credits, key = id.toString(), semesterKey = semesterId.toString(),
    )
    fun Homework.toDto(courseName: String?) =
        HomeworkDto(title, courseName, dueAt, note, done, priority, courseId?.toString())
    fun Exam.toDto(courseName: String?) =
        ExamDto(title, courseName, classroom, date, startTime, endTime, note, courseId?.toString())

    fun CourseDto.toEntity(semesterId: Long) = Course(
        semesterId = semesterId, name = name, teacher = teacher, classroom = classroom,
        weekday = weekday, startPeriod = startPeriod, endPeriod = endPeriod,
        weekStart = weekStart, weekEnd = weekEnd, weekParity = weekParity, extraWeeks = extraWeeks,
        note = note, color = color, credits = credits,
    )
}
