package com.glass.timetable.domain

import com.glass.timetable.data.SampleData
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleCalculatorTest {
    private val semester = Semester(
        id = 1,
        name = "秋季学期",
        startDate = "2026-09-01",
        totalWeeks = 16
    )

    @Test
    fun teachingWeekUsesSemesterStartAndCalendarWeeks() {
        assertNull(ScheduleCalculator.teachingWeek(semester, LocalDate.of(2026, 8, 31)))
        assertEquals(1, ScheduleCalculator.teachingWeek(semester, LocalDate.of(2026, 9, 1)))
        assertEquals(1, ScheduleCalculator.teachingWeek(semester, LocalDate.of(2026, 9, 6)))
        assertEquals(2, ScheduleCalculator.teachingWeek(semester, LocalDate.of(2026, 9, 7)))
        assertEquals(16, ScheduleCalculator.teachingWeek(semester, LocalDate.of(2026, 12, 20)))
        assertNull(ScheduleCalculator.teachingWeek(semester, LocalDate.of(2026, 12, 21)))
        assertNull(ScheduleCalculator.teachingWeek(semester.copy(startDate = "bad"), LocalDate.of(2026, 9, 1)))
        assertEquals(
            LocalDate.of(2026, 8, 31) to LocalDate.of(2026, 9, 6),
            ScheduleCalculator.datesForWeek(semester, 1)
        )
    }

    @Test
    fun weekRangesSupportImportedAndChineseFormats() {
        assertEquals(setOf(3), ScheduleCalculator.parseWeekRange("第3周"))
        assertEquals(
            setOf(1, 2, 3, 4, 6, 8, 9, 10),
            ScheduleCalculator.parseWeekRange("1-4，6、8~10周 单周")
        )
        assertEquals(setOf(5, 6, 7), ScheduleCalculator.parseWeekRange("5至7周"))
        assertNull(ScheduleCalculator.parseWeekRange(""))
        assertNull(ScheduleCalculator.parseWeekRange("0-3"))
        assertNull(ScheduleCalculator.parseWeekRange("8-4"))
        assertNull(ScheduleCalculator.parseWeekRange("未知"))
    }

    @Test
    fun courseMustMatchWeekRuleAndRange() {
        val course = course(weekRule = 1, weekRange = "1-8")
        assertTrue(ScheduleCalculator.occursInWeek(course, semester, 1))
        assertFalse(ScheduleCalculator.occursInWeek(course, semester, 2))
        assertTrue(ScheduleCalculator.occursInWeek(course, semester, 7))
        assertFalse(ScheduleCalculator.occursInWeek(course, semester, 9))
        assertFalse(ScheduleCalculator.occursInWeek(course.copy(weekRange = "bad"), semester, 1))
        assertFalse(ScheduleCalculator.occursInWeek(course.copy(weekRule = 9), semester, 1))
    }

    @Test
    fun courseTimeUsesFirstStartAndLastEnd() {
        val time = ScheduleCalculator.courseTime(
            course(startPeriod = 3, periodSpan = 2),
            SampleData.defaultPeriods
        )
        assertEquals(LocalTime.of(10, 0), time?.start)
        assertEquals(LocalTime.of(11, 40), time?.end)

        val missingMiddle = SampleData.defaultPeriods.filterNot { it.index == 4 }
        assertNull(ScheduleCalculator.courseTime(course(startPeriod = 3, periodSpan = 2), missingMiddle))
        assertNull(ScheduleCalculator.courseTime(course(startPeriod = 8, periodSpan = 2), SampleData.defaultPeriods))

        val invalid = SampleData.defaultPeriods.map {
            if (it.index == 1) it.copy(startTime = "24:00") else it
        }
        assertNull(ScheduleCalculator.courseTime(course(), invalid))
    }

    @Test
    fun todayCoursesApplyDateWeekAndTimeRules() {
        val monday = LocalDate.of(2026, 9, 7)
        val weekly = course(id = 1, dayOfWeek = 1)
        val wrongWeek = course(id = 2, dayOfWeek = 1, weekRule = 1)
        val sunday = course(id = 3, dayOfWeek = 7)
        val result = ScheduleCalculator.coursesOn(
            listOf(weekly, wrongWeek, sunday), semester, SampleData.defaultPeriods, monday
        )
        assertEquals(listOf(1L), result.map { it.course.id })
        assertEquals(LocalDateTime.of(2026, 9, 7, 8, 0), result.single().start)
        assertEquals(LocalDateTime.of(2026, 9, 7, 8, 45), result.single().end)
    }

    @Test
    fun nextReminderSkipsPastAndEvenWeeks() {
        val mondaySemester = semester.copy(startDate = "2026-09-07", totalWeeks = 4)
        val oddMonday = course(dayOfWeek = 1, weekRule = 1, weekRange = "1-4")
        val next = ScheduleCalculator.nextOccurrence(
            oddMonday,
            mondaySemester,
            SampleData.defaultPeriods,
            LocalDateTime.of(2026, 9, 7, 7, 50)
        )
        assertEquals(LocalDateTime.of(2026, 9, 21, 8, 0), next?.start)

        val sameDay = ScheduleCalculator.nextOccurrence(
            oddMonday,
            mondaySemester,
            SampleData.defaultPeriods,
            LocalDateTime.of(2026, 9, 7, 7, 45)
        )
        assertEquals(LocalDateTime.of(2026, 9, 7, 8, 0), sameDay?.start)
    }

    private fun course(
        id: Long = 1,
        dayOfWeek: Int = 1,
        startPeriod: Int = 1,
        periodSpan: Int = 1,
        weekRule: Int = 0,
        weekRange: String = "1-16"
    ) = Course(
        id = id,
        name = "课程$id",
        dayOfWeek = dayOfWeek,
        startPeriod = startPeriod,
        periodSpan = periodSpan,
        weekRule = weekRule,
        weekRange = weekRange
    )
}
