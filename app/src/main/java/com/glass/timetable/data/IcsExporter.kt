package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.CourseCancellation
import com.glass.timetable.data.entity.CourseReschedule
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** 把课程和考试导出为单个符合 RFC 5545 的 iCalendar。 */
object IcsExporter {

    private val utcFormat = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    fun export(
        semester: Semester,
        courses: List<Course>,
        periods: List<Period>,
        exams: List<Exam>,
        cancellations: List<CourseCancellation> = emptyList(),
        reschedules: List<CourseReschedule> = emptyList(),
    ): String {
        val stamp = synchronized(utcFormat) { utcFormat.format(Date()) }
        val events = buildString {
            append(courseEvents(semester, courses, periods, cancellations, reschedules, stamp))
            append(examEvents(exams, stamp))
        }
        return buildString {
            append("BEGIN:VCALENDAR\r\n")
            append("VERSION:2.0\r\n")
            append("PRODID:-//Glass Timetable//Timetable//ZH-CN\r\n")
            append("CALSCALE:GREGORIAN\r\n")
            append("METHOD:PUBLISH\r\n")
            append(textProperty("X-WR-CALNAME", semester.name))
            append(events)
            append("END:VCALENDAR\r\n")
        }
    }

    private fun courseEvents(
        semester: Semester,
        courses: List<Course>,
        periods: List<Period>,
        cancellations: List<CourseCancellation>,
        reschedules: List<CourseReschedule>,
        stamp: String,
    ): String = buildString {
        val periodByNumber = periods.associateBy { it.number }
        // 与课表网格 / 统计页同一口径：按周扣停课、应用当周调课。
        val canceledWeeks = cancellations.groupBy({ it.courseId }, { it.week })
            .mapValues { it.value.toSet() }
        val resByCourse = reschedules.groupBy { it.courseId }
        for (course in courses) {
            val canceled = canceledWeeks[course.id].orEmpty()
            val resForCourse = resByCourse[course.id].orEmpty()
            val extraWeeks = course.extraWeeks.split(",").mapNotNull { it.trim().toIntOrNull() }
            val weeks = ((course.weekStart..course.weekEnd).toSet() + extraWeeks)
                .filter { it in 1..semester.totalWeeks && course.occursInWeek(it) }
                .sorted()
            for (week in weeks) {
                if (week in canceled) continue
                val adjust = resForCourse.firstOrNull { it.week == week }
                val weekday = adjust?.weekday ?: course.weekday
                val startPeriodNo = adjust?.startPeriod ?: course.startPeriod
                val endPeriodNo = adjust?.endPeriod ?: course.endPeriod
                val classroom = adjust?.classroom?.takeIf { it.isNotBlank() } ?: course.classroom
                val startPeriod = periodByNumber[startPeriodNo] ?: continue
                val endPeriod = periodByNumber[endPeriodNo] ?: startPeriod
                val startMinute = WeekUtils.parseTime(startPeriod.startTime).takeIf { it >= 0 } ?: continue
                val endMinute = WeekUtils.parseTime(endPeriod.endTime).takeIf { it >= 0 } ?: (startMinute + 45)
                val start = localDateTime(semester.startDate, week, weekday, startMinute)
                var end = localDateTime(semester.startDate, week, weekday, endMinute)
                if (end <= start) end += 86_400_000L
                append(event(
                    uid = "course-${course.id}-$week@glass-timetable",
                    summary = course.name,
                    location = classroom,
                    description = listOf(course.teacher, course.note, course.weeksLabel())
                        .filter { it.isNotBlank() }.joinToString(" "),
                    dtStart = start,
                    dtEnd = end,
                    stamp = stamp,
                ))
            }
        }
    }

    private fun examEvents(exams: List<Exam>, stamp: String): String = buildString {
        for (exam in exams) {
            val startMinute = WeekUtils.parseTime(exam.startTime).takeIf { it >= 0 } ?: (9 * 60)
            val endMinute = WeekUtils.parseTime(exam.endTime).takeIf { it >= 0 } ?: (startMinute + 120)
            val start = atMinute(exam.date, startMinute)
            var end = atMinute(exam.date, endMinute)
            if (end <= start) end += 86_400_000L
            append(event(
                uid = "exam-${exam.id}@glass-timetable",
                summary = "考试：${exam.title}",
                location = exam.classroom,
                description = exam.note,
                dtStart = start,
                dtEnd = end,
                stamp = stamp,
            ))
        }
    }

    private fun localDateTime(semesterStart: Long, week: Int, weekday: Int, minute: Int): Long {
        val day = Calendar.getInstance().run {
            timeInMillis = WeekUtils.weekMonday(semesterStart, week)
            add(Calendar.DAY_OF_YEAR, weekday - 1)
            timeInMillis
        }
        return atMinute(day, minute)
    }

    private fun atMinute(day: Long, minute: Int): Long = Calendar.getInstance().run {
        timeInMillis = day
        set(Calendar.HOUR_OF_DAY, minute / 60)
        set(Calendar.MINUTE, minute % 60)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        timeInMillis
    }

    private fun event(
        uid: String,
        summary: String,
        location: String,
        description: String,
        dtStart: Long,
        dtEnd: Long,
        stamp: String,
    ): String = buildString {
        append("BEGIN:VEVENT\r\n")
        append(foldedLine("UID:$uid"))
        append(foldedLine("DTSTAMP:$stamp"))
        append(foldedLine("DTSTART:${formatUtc(dtStart)}"))
        append(foldedLine("DTEND:${formatUtc(dtEnd)}"))
        append(textProperty("SUMMARY", summary))
        if (location.isNotBlank()) append(textProperty("LOCATION", location))
        if (description.isNotBlank()) append(textProperty("DESCRIPTION", description))
        append("END:VEVENT\r\n")
    }

    private fun formatUtc(millis: Long): String = synchronized(utcFormat) { utcFormat.format(Date(millis)) }

    private fun textProperty(name: String, value: String): String =
        foldedLine("$name:${escapeText(value)}")

    private fun escapeText(value: String): String = value
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\\n")
        .replace("\r", "\\n")
        .replace("\n", "\\n")

    /** 每行最多 75 个 UTF-8 字节，续行以空格开头，且不切断多字节字符。 */
    private fun foldedLine(line: String): String {
        val out = StringBuilder()
        var bytes = 0
        var firstLine = true
        var index = 0
        while (index < line.length) {
            val codePoint = line.codePointAt(index)
            val text = String(Character.toChars(codePoint))
            val size = text.toByteArray(Charsets.UTF_8).size
            val limit = if (firstLine) 75 else 74
            if (bytes + size > limit) {
                out.append("\r\n ")
                firstLine = false
                bytes = 0
            }
            out.append(text)
            bytes += size
            index += Character.charCount(codePoint)
        }
        return out.append("\r\n").toString()
    }
}
