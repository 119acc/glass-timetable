package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 拾光课程表（ShiGuangSchedule）JSON 格式兼容层。
 * 格式参考：courses[].weeks[] + timeSlots[] + config。
 */
@Serializable
data class ShiguangFile(
    val courses: List<ShiguangCourse> = emptyList(),
    val timeSlots: List<ShiguangTimeSlot> = emptyList(),
    val config: ShiguangConfig? = null,
)

@Serializable
data class ShiguangCourse(
    val name: String = "",
    val teacher: String = "",
    val position: String = "",
    val day: Int = 0,
    val startSection: Int = 0,
    val endSection: Int = 0,
    val color: Int = 0,
    val weeks: List<Int> = emptyList(),
    val note: String = "",
)

@Serializable
data class ShiguangTimeSlot(
    val number: Int = 0,
    val startTime: String = "",
    val endTime: String = "",
)

@Serializable
data class ShiguangConfig(
    val semesterStartDate: String = "",
    val semesterTotalWeeks: Int = 20,
)

data class WeekFields(val start: Int, val end: Int, val parity: Int, val extras: String)

object ShiguangJson {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun decode(text: String): ShiguangFile? = runCatching {
        json.decodeFromString<ShiguangFile>(text)
    }.getOrNull()

    fun toCourses(file: ShiguangFile, semesterId: Long, fallbackTotalWeeks: Int = 20): CourseImportResult {
        val courses = mutableListOf<Course>()
        var skipped = 0
        file.courses.forEach { dto ->
            if (dto.name.isBlank() || dto.day !in 1..7 ||
                dto.startSection < 1 || dto.endSection < dto.startSection
            ) {
                skipped++
                return@forEach
            }
            val fields = weeksToFields(dto.weeks, fallbackTotalWeeks)
            val color = if (dto.color in CourseColors.palette.indices) {
                CourseColors.palette[dto.color].toInt()
            } else {
                CourseColors.autoFor(dto.name.trim())
            }
            courses += Course(
                semesterId = semesterId,
                name = dto.name.trim(),
                teacher = dto.teacher,
                classroom = dto.position,
                weekday = dto.day,
                startPeriod = dto.startSection,
                endPeriod = dto.endSection,
                weekStart = fields.start,
                weekEnd = fields.end,
                weekParity = fields.parity,
                extraWeeks = fields.extras,
                note = dto.note,
                color = color,
            )
        }
        return CourseImportResult(courses, skipped)
    }

    fun parseStartDate(text: String): Long? = runCatching {
        LocalDate.parse(text, dateFmt)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }.getOrNull()

    fun encode(semester: Semester, courses: List<Course>, periods: List<Period>): String {
        val maxWeek = maxOf(
            semester.totalWeeks,
            courses.maxOfOrNull { it.weekEnd } ?: 0,
            courses.mapNotNull { c -> c.extraWeeks.split(",").mapNotNull(String::toIntOrNull).maxOrNull() }
                .maxOrNull() ?: 0,
        ).coerceAtLeast(1)
        val file = ShiguangFile(
            courses = courses.map { c ->
                ShiguangCourse(
                    name = c.name,
                    teacher = c.teacher,
                    position = c.classroom,
                    day = c.weekday,
                    startSection = c.startPeriod,
                    endSection = c.endPeriod,
                    color = CourseColors.palette.indexOfFirst { it.toInt() == c.color }.coerceAtLeast(0),
                    weeks = (1..maxWeek).filter { c.occursInWeek(it) },
                    note = c.note,
                )
            },
            timeSlots = periods.map { ShiguangTimeSlot(it.number, it.startTime, it.endTime) },
            config = ShiguangConfig(
                semesterStartDate = LocalDate.ofInstant(
                    Instant.ofEpochMilli(semester.startDate), ZoneId.systemDefault()
                ).format(dateFmt),
                semesterTotalWeeks = semester.totalWeeks,
            ),
        )
        return json.encodeToString(ShiguangFile.serializer(), file)
    }

    /** 把任意周次集合还原成 Course 可表达的 (范围, 单双周, 额外周)。 */
    fun weeksToFields(weeks: List<Int>, fallbackTotalWeeks: Int): WeekFields {
        val set = weeks.filter { it in 1..104 }.distinct().sorted()
        if (set.isEmpty()) return WeekFields(1, fallbackTotalWeeks.coerceAtLeast(1), 0, "")
        val min = set.first()
        val max = set.last()
        if (set.size == max - min + 1) return WeekFields(min, max, 0, "")
        val allOdd = set.all { it % 2 == 1 }
        val allEven = set.all { it % 2 == 0 }
        if (allOdd && set.size == (max - min) / 2 + 1) return WeekFields(min, max, 1, "")
        if (allEven && set.size == (max - min) / 2 + 1) return WeekFields(min, max, 2, "")
        // 无法用范围 + 单双周表达时，只取首周为范围，其余落到额外周。
        return WeekFields(min, min, 0, set.drop(1).joinToString(","))
    }
}
