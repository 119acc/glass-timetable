package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

class IcsExporterTest {
    private lateinit var previousZone: TimeZone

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
    fun exportsOneValidCalendarWithCoursesExamsEscapingAndUtf8Folding() {
        val semester = Semester(id = 1, name = "秋季, 学期", startDate = date(2026, 9, 7), totalWeeks = 20)
        val course = Course(
            id = 42,
            semesterId = 1,
            name = "高等数学; A\nB",
            teacher = "王,老师",
            classroom = "教1,201",
            weekday = 1,
            startPeriod = 1,
            endPeriod = 2,
            weekStart = 1,
            weekEnd = 2,
            extraWeeks = "4",
            note = "第一\\第二节",
        )
        val exam = Exam(
            id = 7,
            title = "期中考试",
            classroom = "教1;201",
            date = date(2026, 10, 1),
            startTime = "09:00",
            endTime = "11:00",
        )

        val ics = IcsExporter.export(
            semester,
            listOf(course),
            listOf(Period(1, "08:00", "08:45"), Period(2, "08:55", "09:40")),
            listOf(exam),
        )
        val unfolded = ics.replace("\r\n ", "")

        assertEquals(1, "BEGIN:VCALENDAR".toRegex().findAll(ics).count())
        assertEquals(1, "END:VCALENDAR".toRegex().findAll(ics).count())
        assertEquals(4, "BEGIN:VEVENT".toRegex().findAll(ics).count())
        assertFalse(Regex("(?<!\\r)\\n").containsMatchIn(ics))
        assertTrue(ics.lineSequence().filter { it.isNotEmpty() }.all { it.toByteArray(Charsets.UTF_8).size <= 75 })
        assertTrue(unfolded.contains("X-WR-CALNAME:秋季\\, 学期"))
        assertTrue(unfolded.contains("SUMMARY:高等数学\\; A\\nB"))
        assertTrue(unfolded.contains("LOCATION:教1\\,201"))
        assertTrue(unfolded.contains("DESCRIPTION:王\\,老师 第一\\\\第二节"))
        assertTrue(Regex("DTSTAMP:\\d{8}T\\d{6}Z").containsMatchIn(ics))
        assertTrue(Regex("DTSTART:\\d{8}T\\d{6}Z").containsMatchIn(ics))
        assertTrue(ics.endsWith("END:VCALENDAR\r\n"))
    }

    private fun date(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
