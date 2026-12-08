package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Minimal ICS (iCalendar) exporter for weekly recurring courses.
 * Produces RFC 5545 VEVENT blocks; week rule maps to RRULE weekly with BYDAY.
 */
object IcsExporter {
    private val dayMap = mapOf(1 to "MO", 2 to "TU", 3 to "WE", 4 to "TH", 5 to "FR", 6 to "SA", 7 to "SU")

    fun export(courses: List<Course>, semesterStart: String, totalWeeks: Int): String {
        val sb = StringBuilder()
        sb.append("BEGIN:VCALENDAR\r\n")
        sb.append("VERSION:2.0\r\n")
        sb.append("PRODID:-//Glass Timetable//Timetable//CN\r\n")
        sb.append("CALSCALE:GREGORIAN\r\n")

        courses.forEachIndexed { index, course ->
            val day = dayMap[course.dayOfWeek] ?: return@forEachIndexed
            val start = parseTime(course.startPeriod)
            val end = addMinutes(start, course.periodSpan * 45)
            val firstDate = firstWeekdayOnOrAfter(semesterStart, course.dayOfWeek)

            sb.append("BEGIN:VEVENT\r\n")
            sb.append("UID:course-${course.id}-$index@glass-timetable\r\n")
            sb.append("DTSTAMP:${nowStamp()}\r\n")
            sb.append("DTSTART;TZID=Asia/Shanghai:${formatStamp(firstDate, start)}\r\n")
            sb.append("DTEND;TZID=Asia/Shanghai:${formatStamp(firstDate, end)}\r\n")
            sb.append("RRULE:FREQ=WEEKLY;BYDAY=$day;COUNT=$totalWeeks\r\n")
            sb.append("SUMMARY:${escape(course.name)}\r\n")
            if (course.room.isNotBlank()) sb.append("LOCATION:${escape(course.room)}\r\n")
            if (course.teacher.isNotBlank()) sb.append("DESCRIPTION:教师 ${escape(course.teacher)}")
            if (course.note.isNotBlank()) sb.append("\\n备注 ${escape(course.note)}")
            sb.append("\r\n")
            sb.append("END:VEVENT\r\n")
        }

        sb.append("END:VCALENDAR\r\n")
        return sb.toString()
    }

    private fun parseTime(period: Int): Int {
        val hour = if (period <= 4) 8 + (period - 1) / 2 else 14 + (period - 5) / 2
        val minute = if (period % 2 == 1) 0 else 55
        return hour * 60 + minute
    }

    private fun addMinutes(minutes: Int, span: Int): Int = minutes + span * 45

    private fun firstWeekdayOnOrAfter(dateStr: String, dayOfWeek: Int): Calendar {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"))
        runCatching { fmt.parse(dateStr)?.let { cal.time = it } }
        while (toCalendarDay(cal.get(Calendar.DAY_OF_WEEK)) != dayOfWeek) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal
    }

    private fun toCalendarDay(dayOfWeek: Int): Int = when (dayOfWeek) {
        Calendar.MONDAY -> 1; Calendar.TUESDAY -> 2; Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4; Calendar.FRIDAY -> 5; Calendar.SATURDAY -> 6; else -> 7
    }

    private fun formatStamp(cal: Calendar, minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        val y = String.format("%04d", cal.get(Calendar.YEAR))
        val mo = String.format("%02d", cal.get(Calendar.MONTH) + 1)
        val d = String.format("%02d", cal.get(Calendar.DAY_OF_MONTH))
        return "$y$mo$d T${String.format("%02d", h)}${String.format("%02d", m)}00"
    }

    private fun nowStamp(): String {
        val cal = Calendar.getInstance()
        return SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.getDefault()).format(cal.time)
    }

    private fun escape(text: String): String =
        text.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n")
}
