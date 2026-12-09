package com.glass.timetable.data

import com.glass.timetable.data.entity.Grade
import org.junit.Assert.assertEquals
import org.junit.Test

class GradeCalculatorTest {
    @Test
    fun gradePointMapsScoreBands() {
        assertEquals(4.0, GradeCalculator.gradePoint(95f), 0.0001)
        assertEquals(4.0, GradeCalculator.gradePoint(90f), 0.0001)
        assertEquals(3.7, GradeCalculator.gradePoint(85f), 0.0001)
        assertEquals(3.0, GradeCalculator.gradePoint(78f), 0.0001)
        assertEquals(2.0, GradeCalculator.gradePoint(68f), 0.0001)
        assertEquals(1.0, GradeCalculator.gradePoint(60f), 0.0001)
        assertEquals(0.0, GradeCalculator.gradePoint(59f), 0.0001)
    }

    @Test
    fun weightedAverageUsesCredits() {
        val grades = listOf(
            Grade(courseName = "数学", credits = 3f, score = 90f),
            Grade(courseName = "英语", credits = 1f, score = 80f),
        )
        assertEquals(87.5, GradeCalculator.weightedAverage(grades), 0.0001)
    }

    @Test
    fun weightedGpaUsesCredits() {
        val grades = listOf(
            Grade(courseName = "数学", credits = 3f, score = 90f),
            Grade(courseName = "英语", credits = 1f, score = 80f),
        )
        assertEquals(3.75, GradeCalculator.weightedGpa(grades), 0.0001)
    }

    @Test
    fun zeroCreditsFallBackToArithmeticMean() {
        val grades = listOf(
            Grade(courseName = "A", credits = 0f, score = 90f),
            Grade(courseName = "B", credits = 0f, score = 70f),
        )
        assertEquals(80.0, GradeCalculator.weightedAverage(grades), 0.0001)
        assertEquals(3.0, GradeCalculator.weightedGpa(grades), 0.0001)
    }

    @Test
    fun emptyGradesReturnZero() {
        assertEquals(0.0, GradeCalculator.weightedAverage(emptyList()), 0.0001)
        assertEquals(0.0, GradeCalculator.weightedGpa(emptyList()), 0.0001)
        assertEquals(0.0, GradeCalculator.totalCredits(emptyList()), 0.0001)
    }
}
