package com.glass.timetable.notify

import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.CourseReschedule
import com.glass.timetable.data.entity.Period
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

class NextCourseReminderTest {
    private lateinit var previousZone: TimeZone
    private val zone: ZoneId get() = ZoneId.systemDefault()

    @Before
    fun setUp() {
        previousZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(previousZone)
    }

    @Test
    fun findsCourseBeyondOriginalThreeWeekWindow() {
        val start = date(2026, 3, 2)
        val now = dateTime(2026, 3, 2, 8, 0)
        val course = Course(
            semesterId = 1,
            name = "数学",
            weekday = 1,
            startPeriod = 1,
            endPeriod = 2,
            weekStart = 6,
            weekEnd = 6,
        )

        val reminder = nextCourseReminder(
            course,
            mapOf(1 to Period(1, "08:00", "08:45")),
            start,
            totalWeeks = 20,
            now = now,
            leadMinutes = 10,
        )

        assertEquals(dateTime(2026, 4, 6, 7, 50), reminder?.first)
    }

    @Test
    fun skipsOccurrenceWhoseLeadTimeAlreadyPassed() {
        val start = date(2026, 3, 2)
        val now = dateTime(2026, 3, 4, 7, 55)
        val course = Course(
            semesterId = 1,
            name = "数学",
            weekday = 3,
            startPeriod = 1,
            endPeriod = 2,
            weekStart = 1,
            weekEnd = 20,
        )

        val reminder = nextCourseReminder(
            course,
            mapOf(1 to Period(1, "08:00", "08:45")),
            start,
            totalWeeks = 20,
            now = now,
            leadMinutes = 10,
        )

        assertEquals(dateTime(2026, 3, 11, 7, 50), reminder?.first)
    }

    @Test
    fun skipsCanceledWeek() {
        val start = date(2026, 3, 2)
        val now = dateTime(2026, 3, 2, 8, 0)
        val course = Course(
            semesterId = 1,
            name = "数学",
            weekday = 1,
            startPeriod = 1,
            endPeriod = 2,
            weekStart = 1,
            weekEnd = 20,
        )

        val reminder = nextCourseReminder(
            course,
            mapOf(1 to Period(1, "08:00", "08:45")),
            start,
            totalWeeks = 20,
            now = now,
            leadMinutes = 10,
            canceledWeeks = setOf(1),
        )

        assertEquals(dateTime(2026, 3, 9, 7, 50), reminder?.first)
    }

    @Test
    fun usesRescheduledWeekTime() {
        val start = date(2026, 3, 2)
        val now = dateTime(2026, 3, 2, 8, 0)
        val course = Course(
            semesterId = 1,
            name = "数学",
            weekday = 1,
            startPeriod = 1,
            endPeriod = 2,
            weekStart = 1,
            weekEnd = 20,
        )
        val reschedule = CourseReschedule(
            semesterId = 1,
            courseId = 1,
            week = 1,
            weekday = 3,
            startPeriod = 3,
            endPeriod = 4,
        )

        val reminder = nextCourseReminder(
            course,
            mapOf(
                1 to Period(1, "08:00", "08:45"),
                3 to Period(3, "10:00", "10:45"),
            ),
            start,
            totalWeeks = 20,
            now = now,
            leadMinutes = 10,
            reschedules = mapOf(1 to reschedule),
        )

        assertEquals(dateTime(2026, 3, 4, 9, 50), reminder?.first)
    }

    private fun date(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun dateTime(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()
}
