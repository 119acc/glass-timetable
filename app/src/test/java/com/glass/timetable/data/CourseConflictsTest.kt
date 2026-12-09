package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseConflictsTest {

    private fun course(
        id: Long = 0,
        name: String = "课程",
        weekday: Int = 1,
        start: Int = 1,
        end: Int = 2,
        weekStart: Int = 1,
        weekEnd: Int = 16,
        parity: Int = 0,
        semesterId: Long = 1,
    ) = Course(
        id = id,
        semesterId = semesterId,
        name = name,
        weekday = weekday,
        startPeriod = start,
        endPeriod = end,
        weekStart = weekStart,
        weekEnd = weekEnd,
        weekParity = parity,
    )

    @Test
    fun `same weekday and overlapping periods conflict`() {
        val target = course(id = 1, start = 1, end = 2)
        val other = course(id = 2, name = "物理", start = 2, end = 3)
        val conflicts = CourseConflicts.find(target, listOf(target, other), 16)
        assertEquals(listOf(other), conflicts)
    }

    @Test
    fun `different weekday does not conflict`() {
        val target = course(id = 1, weekday = 1)
        val other = course(id = 2, weekday = 2)
        assertTrue(CourseConflicts.find(target, listOf(other), 16).isEmpty())
    }

    @Test
    fun `odd and even weeks do not conflict`() {
        val target = course(id = 1, parity = 1)
        val other = course(id = 2, parity = 2)
        assertTrue(CourseConflicts.find(target, listOf(other), 16).isEmpty())
    }

    @Test
    fun `disjoint week ranges do not conflict`() {
        val target = course(id = 1, weekStart = 1, weekEnd = 8)
        val other = course(id = 2, weekStart = 9, weekEnd = 16)
        assertTrue(CourseConflicts.find(target, listOf(other), 16).isEmpty())
    }

    @Test
    fun `editing a course ignores itself`() {
        val target = course(id = 7, start = 1, end = 2)
        val same = target.copy()
        assertTrue(CourseConflicts.find(target, listOf(target, same), 16).isEmpty())
    }

    @Test
    fun `extra weeks conflict when parity matches`() {
        val target = course(id = 1, weekStart = 1, weekEnd = 1, parity = 0)
            .copy(extraWeeks = "9")
        val other = course(id = 2, weekStart = 9, weekEnd = 9)
        assertEquals(listOf(other), CourseConflicts.find(target, listOf(other), 16))
    }
}
