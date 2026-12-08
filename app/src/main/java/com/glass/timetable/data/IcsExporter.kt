package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** 把课程 / 考试导出为 iCalendar (.ics)，可导入系统日历。 */
object IcsExporter {

    private val stampFmt = SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private val localFmt = SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US)

    fun exportCourses(semester: Semester, courses: List<Course>, periods: List<Period>): String {
        val periodByNum = periods.associateBy { it.number }
        val events = StringBuilder()
        for (c in courses) {
            val sp = periodByNum[c.startPeriod] ?: continue
            val ep = periodByNum[c.endPeriod] ?: sp
            val startMin = WeekUtils.parseTime(sp.startTime)
            val endMin = WeekUtils.parseTime(ep.endTime).takeIf { it > 0 } ?: (startMin + 45)
            for (w in c.weekStart..c.weekEnd) {
                if (!c.occursInWeek(w)) continue
                val day = WeekUtils.weekMonday(semester.startDate, w) + (c.weekday - 1).toLong() * 86400_000
                val dtStart = day + startMin * 60_000L
                val dtEnd = day + endMin * 60_000L
                events.append(event(
                    uid = "course-${c.id}-$w@glass-timetable",
                    summary = c.name,
                    location = c.classroom,
                    description = listOf(c.teacher, c.note, c.weeksLabel()).filter { it.isNotBlank() }.joinToString(" "),
                    dtStart = dtStart, dtEnd = dtEnd,
                ))
            }
        }
        return wrap(events.toString())
    }

    fun exportExams(exams: List<Exam>): String {
        val events = StringBuilder()
        for (e in exams) {
            val startMin = WeekUtils.parseTime(e.startTime).takeIf { it >= 0 } ?: (9 * 60)
            val endMin = WeekUtils.parseTime(e.endTime).takeIf { it >= 0 } ?: (startMin + 120)
            val dtStart = e.date + startMin * 60_000L
            val dtEnd = e.date + endMin * 60_000L
            events.append(event(
                uid = "exam-${e.id}@glass-timetable",
                summary = "考试：${e.title}",
                location = e.classroom,
                description = e.note,
                dtStart = dtStart, dtEnd = dtEnd,
            ))
        }
        return wrap(events.toString())
    }

    private fun event(uid: String, summary: String, location: String, description: String, dtStart: Long, dtEnd: Long): String =
        buildString {
            appendLine("BEGIN:VEVENT")
            appendLine("UID:$uid")
            appendLine("DTSTAMP:${stampFmt.format(Date())}")
            appendLine("DTSTART:${localFmt.format(Date(dtStart))}")
            appendLine("DTEND:${localFmt.format(Date(dtEnd))}")
            appendLine("SUMMARY:${fold(summary)}")
            if (location.isNotBlank()) appendLine("LOCATION:${fold(location)}")
            if (description.isNotBlank()) appendLine("DESCRIPTION:${fold(description)}")
            appendLine("END:VEVENT")
        }

    private fun wrap(events: String): String = buildString {
        appendLine("BEGIN:VCALENDAR")
        appendLine("VERSION:2.0")
        appendLine("PRODID:-//Glass Timetable//Timetable//ZH-CN")
        appendLine("CALSCALE:GREGORIAN")
        appendLine("METHOD:PUBLISH")
        append(events)
        appendLine("END:VCALENDAR")
    }

    /** RFC 5545 要求长行折行（75 字节后续行以空格开头）。 */
    private fun fold(s: String): String {
        val bytes = s.toByteArray(Charsets.UTF_8)
        if (bytes.size <= 75) return s
        val out = StringBuilder()
        var i = 0
        while (i < bytes.size) {
            val end = (i + if (i == 0) 75 else 74).coerceAtMost(bytes.size)
            if (i > 0) out.append(' ')
            out.append(String(bytes, i, end - i, Charsets.UTF_8))
            out.append("\r\n")
            i = end
        }
        return out.toString().trimEnd()
    }
}
