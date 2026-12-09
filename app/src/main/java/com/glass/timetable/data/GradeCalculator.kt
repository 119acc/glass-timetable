package com.glass.timetable.data

import com.glass.timetable.data.entity.Grade

/** 成绩统计：加权平均分与 4.0 制 GPA（分数段映射）。 */
object GradeCalculator {

    fun gradePoint(score: Float): Double = when {
        score >= 90f -> 4.0
        score >= 85f -> 3.7
        score >= 82f -> 3.3
        score >= 78f -> 3.0
        score >= 75f -> 2.7
        score >= 72f -> 2.3
        score >= 68f -> 2.0
        score >= 64f -> 1.5
        score >= 60f -> 1.0
        else -> 0.0
    }

    /** 加权平均分；学分全部为 0 时退化为算术平均。 */
    fun weightedAverage(grades: List<Grade>): Double {
        if (grades.isEmpty()) return 0.0
        val totalCredits = grades.sumOf { it.credits.toDouble() }
        return if (totalCredits > 0) {
            grades.sumOf { it.credits.toDouble() * it.score } / totalCredits
        } else {
            grades.sumOf { it.score.toDouble() } / grades.size
        }
    }

    /** 加权 GPA；学分全部为 0 时退化为算术平均绩点。 */
    fun weightedGpa(grades: List<Grade>): Double {
        if (grades.isEmpty()) return 0.0
        val totalCredits = grades.sumOf { it.credits.toDouble() }
        return if (totalCredits > 0) {
            grades.sumOf { it.credits.toDouble() * gradePoint(it.score) } / totalCredits
        } else {
            grades.sumOf { gradePoint(it.score) } / grades.size
        }
    }

    fun totalCredits(grades: List<Grade>): Double = grades.sumOf { it.credits.toDouble() }
}
