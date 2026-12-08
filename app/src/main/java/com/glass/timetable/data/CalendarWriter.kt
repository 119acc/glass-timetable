package com.glass.timetable.data

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Writes weekly recurring course events into the first available system calendar. */
object CalendarWriter {

    private const val PERMISSION_DENIED = -1
    private const val NO_CALENDAR = -2

    /** Returns number of inserted events, or a negative status code. */
    fun write(
        context: Context,
        courses: List<Course>,
        periods: List<Period>,
        semester: Semester?
    ): Int {
        if (context.checkSelfPermission(android.Manifest.permission.WRITE_CALENDAR)
            != PackageManager.PERMISSION_GRANTED
        ) return PERMISSION_DENIED

        val resolver = context.contentResolver
        val calendarId = queryFirstCalendarId(resolver) ?: return NO_CALENDAR
        val totalWeeks = semester?.totalWeeks ?: 16
        val semesterStart = semester?.startDate ?: "2026-09-01"

        var count = 0
        courses.forEach { course ->
            val period = periods.firstOrNull { it.index == course.startPeriod }
            val startMin = period?.startTime?.toMinuteOfDay() ?: fallbackStart(course.startPeriod)
            val endMin = period?.endTime?.toMinuteOfDay() ?: startMin + course.periodSpan * 45

            val begin = firstOccurrenceMillis(semesterStart, course.dayOfWeek, startMin)
            val end = begin + (endMin - startMin).coerceAtLeast(45) * 60_000L

            val values = ContentValues().apply {
                put(Events.CALENDAR_ID, calendarId)
                put(Events.TITLE, course.name)
                put(Events.EVENT_LOCATION, course.room)
                put(Events.DESCRIPTION, buildString {
                    if (course.teacher.isNotBlank()) append("教师 ${course.teacher}\n")
                    if (course.note.isNotBlank()) append(course.note)
                })
                put(Events.DTSTART, begin)
                put(Events.DTEND, end)
                put(Events.RRULE, "FREQ=WEEKLY;COUNT=$totalWeeks")
                put(Events.ALL_DAY, 0)
                put(Events.HAS_ALARM, 0)
            }
            resolver.insert(Events.CONTENT_URI, values)?.let { count++ }
        }
        return count
    }

    private fun queryFirstCalendarId(resolver: android.content.ContentResolver): Long? {
        resolver.query(
            Calendars.CONTENT_URI,
            arrayOf(Calendars._ID),
            null, null, null
        )?.use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else null
        }
        return null
    }

    private fun String.toMinuteOfDay(): Int {
        val parts = split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return hour * 60 + minute
    }

    private fun fallbackStart(period: Int): Int {
        val hour = if (period <= 4) 8 + (period - 1) / 2 else 14 + (period - 5) / 2
        val minute = if (period % 2 == 1) 0 else 55
        return hour * 60 + minute
    }

    private fun firstOccurrenceMillis(dateStr: String, dayOfWeek: Int, minuteOfDay: Int): Long {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"))
        runCatching { fmt.parse(dateStr)?.let { cal.time = it } }
        while (toCalendarDay(cal.get(Calendar.DAY_OF_WEEK)) != dayOfWeek) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        cal.set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
        cal.set(Calendar.MINUTE, minuteOfDay % 60)
        cal.set(Calendar.SECOND, 0)
        return cal.timeInMillis
    }

    private fun toCalendarDay(dayOfWeek: Int): Int = when (dayOfWeek) {
        Calendar.MONDAY -> 1; Calendar.TUESDAY -> 2; Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4; Calendar.FRIDAY -> 5; Calendar.SATURDAY -> 6; else -> 7
    }
}
