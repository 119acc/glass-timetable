package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ShiguangJsonTest {

    @Test
    fun `contiguous weeks become a single range`() {
        val fields = ShiguangJson.weeksToFields((1..16).toList(), 20)
        assertEquals(WeekFields(1, 16, 0, ""), fields)
    }

    @Test
    fun `odd weeks become odd parity range`() {
        val fields = ShiguangJson.weeksToFields(listOf(1, 3, 5, 7), 20)
        assertEquals(WeekFields(1, 7, 1, ""), fields)
    }

    @Test
    fun `even weeks become even parity range`() {
        val fields = ShiguangJson.weeksToFields(listOf(2, 4, 6), 20)
        assertEquals(WeekFields(2, 6, 2, ""), fields)
    }

    @Test
    fun `sparse weeks fall back to extra weeks`() {
        val fields = ShiguangJson.weeksToFields(listOf(1, 2, 5, 9), 20)
        assertEquals(1, fields.start)
        assertEquals(1, fields.end)
        assertEquals(0, fields.parity)
        assertEquals("2,5,9", fields.extras)
    }

    @Test
    fun `decode shiguang json and map courses`() {
        val text = """
            {
              "courses": [
                { "name": "高等数学A", "teacher": "张老师", "position": "东13-D-124c",
                  "day": 1, "startSection": 1, "endSection": 2, "color": 2,
                  "weeks": [1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16] }
              ],
              "timeSlots": [
                { "number": 1, "startTime": "08:00", "endTime": "08:45" }
              ],
              "config": { "semesterStartDate": "2026-03-02", "semesterTotalWeeks": 20 }
            }
        """.trimIndent()
        val file = ShiguangJson.decode(text)
        assertNotNull(file)
        val result = ShiguangJson.toCourses(file!!, semesterId = 9, fallbackTotalWeeks = 20)
        assertEquals(1, result.courses.size)
        val course = result.courses.first()
        assertEquals("高等数学A", course.name)
        assertEquals("东13-D-124c", course.classroom)
        assertEquals(1, course.weekday)
        assertEquals(1, course.weekStart)
        assertEquals(16, course.weekEnd)
        assertEquals(9L, course.semesterId)

        val parsedStart = ShiguangJson.parseStartDate("2026-03-02")
        assertNotNull(parsedStart)
        val expected = LocalDate.of(2026, 3, 2).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals(expected, parsedStart)
    }

    @Test
    fun `encode roundtrip preserves weeks`() {
        val semester = Semester(name = "测试学期", startDate = 0, totalWeeks = 20, isActive = true)
        val course = Course(
            semesterId = 1,
            name = "线性代数",
            weekday = 2,
            startPeriod = 3,
            endPeriod = 4,
            weekStart = 1,
            weekEnd = 16,
            weekParity = 1,
        )
        val periods = listOf(Period(1, "08:00", "08:45"))
        val text = ShiguangJson.encode(semester, listOf(course), periods)
        val decoded = ShiguangJson.decode(text)
        assertNotNull(decoded)
        val dto = decoded!!.courses.first()
        val expectedWeeks = (1..16).filter { course.occursInWeek(it) }
        assertEquals(expectedWeeks, dto.weeks)
        assertTrue(dto.weeks.all { it % 2 == 1 })
    }
}
