package com.glass.timetable.domain

import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

data class CourseTime(val start: LocalTime, val end: LocalTime)

data class ScheduledCourse(
    val course: Course,
    val date: LocalDate,
    val week: Int,
    val start: LocalDateTime,
    val end: LocalDateTime
)

/** Shared, Android-independent schedule rules for UI, widgets and reminders. */
object ScheduleCalculator {

    fun teachingWeek(semester: Semester?, date: LocalDate): Int? {
        semester ?: return null
        if (semester.totalWeeks <= 0) return null
        val start = parseDate(semester.startDate) ?: return null
        if (date.isBefore(start)) return null
        val firstMonday = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val week = ChronoUnit.DAYS.between(firstMonday, date).toInt() / 7 + 1
        return week.takeIf { it in 1..semester.totalWeeks }
    }

    fun datesForWeek(semester: Semester?, week: Int): Pair<LocalDate, LocalDate>? {
        semester ?: return null
        if (week !in 1..semester.totalWeeks) return null
        val start = parseDate(semester.startDate) ?: return null
        val monday = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .plusWeeks((week - 1).toLong())
        return monday to monday.plusDays(6)
    }

    /** Returns null for malformed ranges instead of treating them as every week. */
    fun parseWeekRange(raw: String): Set<Int>? {
        if (raw.isBlank()) return null
        val normalized = raw
            .replace("单周", "")
            .replace("双周", "")
            .replace("每周", "")
            .trim()
        if (normalized.isEmpty()) return null

        val result = mutableSetOf<Int>()
        normalized.split(Regex("[,，、;；]+")).forEach { rawPart ->
            val part = rawPart.trim()
                .removePrefix("第")
                .removeSuffix("周")
                .trim()
            val range = Regex("^(\\d+)\\s*[-–—~～至]\\s*(\\d+)$").matchEntire(part)
            val single = Regex("^\\d+$").matchEntire(part)
            when {
                range != null -> {
                    val first = range.groupValues[1].toIntOrNull() ?: return null
                    val last = range.groupValues[2].toIntOrNull() ?: return null
                    if (first <= 0 || last < first) return null
                    result.addAll(first..last)
                }
                single != null -> {
                    val week = part.toIntOrNull() ?: return null
                    if (week <= 0) return null
                    result.add(week)
                }
                else -> return null
            }
        }
        return result.takeIf { it.isNotEmpty() }
    }

    fun occursInWeek(course: Course, semester: Semester?, week: Int): Boolean {
        semester ?: return false
        if (week !in 1..semester.totalWeeks || course.dayOfWeek !in 1..7) return false
        val ruleMatches = when (course.weekRule) {
            0 -> true
            1 -> week % 2 == 1
            2 -> week % 2 == 0
            else -> false
        }
        return ruleMatches && parseWeekRange(course.weekRange)?.contains(week) == true
    }

    fun courseTime(course: Course, periods: List<Period>): CourseTime? {
        if (course.startPeriod <= 0 || course.periodSpan <= 0) return null
        val indices = course.startPeriod until course.startPeriod + course.periodSpan
        val scheduledPeriods = indices.map { index ->
            periods.filter { it.index == index }.singleOrNull() ?: return null
        }
        val times = scheduledPeriods.map { period ->
            val start = parseTime(period.startTime) ?: return null
            val end = parseTime(period.endTime) ?: return null
            if (!start.isBefore(end)) return null
            start to end
        }
        val start = times.first().first
        val end = times.last().second
        return if (start.isBefore(end)) CourseTime(start, end) else null
    }

    fun scheduledOn(
        course: Course,
        semester: Semester?,
        periods: List<Period>,
        date: LocalDate
    ): ScheduledCourse? {
        if (course.dayOfWeek != date.dayOfWeek.value) return null
        val week = teachingWeek(semester, date) ?: return null
        if (!occursInWeek(course, semester, week)) return null
        val time = courseTime(course, periods) ?: return null
        return ScheduledCourse(
            course = course,
            date = date,
            week = week,
            start = date.atTime(time.start),
            end = date.atTime(time.end)
        )
    }

    fun coursesOn(
        courses: List<Course>,
        semester: Semester?,
        periods: List<Period>,
        date: LocalDate
    ): List<ScheduledCourse> = courses.mapNotNull { scheduledOn(it, semester, periods, date) }
        .sortedBy { it.start }

    fun nextOccurrence(
        course: Course,
        semester: Semester?,
        periods: List<Period>,
        now: LocalDateTime,
        leadMinutes: Int = 15
    ): ScheduledCourse? {
        semester ?: return null
        if (semester.totalWeeks <= 0 || leadMinutes < 0) return null
        val semesterStart = parseDate(semester.startDate) ?: return null
        val lastDate = semesterStart.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .plusWeeks(semester.totalWeeks.toLong()).minusDays(1)
        var date = maxOf(now.toLocalDate(), semesterStart)
        while (!date.isAfter(lastDate)) {
            val occurrence = scheduledOn(course, semester, periods, date)
            if (occurrence != null && !occurrence.start.minusMinutes(leadMinutes.toLong()).isBefore(now)) {
                return occurrence
            }
            date = date.plusDays(1)
        }
        return null
    }

    private fun parseDate(value: String): LocalDate? = try {
        LocalDate.parse(value)
    } catch (_: DateTimeParseException) {
        null
    }

    private fun parseTime(value: String): LocalTime? {
        if (!Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(value)) return null
        return try {
            LocalTime.parse(value)
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
