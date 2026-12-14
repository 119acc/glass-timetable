package com.glass.timetable.data

import com.glass.timetable.data.entity.Grade

/** 成绩统计：加权平均分与绩点（换算规则见 [GpaScheme]）。 */
object GradeCalculator {

    /** 分数 → 绩点。默认规则保持原来的标准 4.0，老代码不传参数时行为不变。 */
    fun gradePoint(score: Float, scheme: GpaScheme = GpaScheme.Standard4): Double =
        scheme.gradePoint(score)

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
    fun weightedGpa(grades: List<Grade>, scheme: GpaScheme = GpaScheme.Standard4): Double {
        if (grades.isEmpty()) return 0.0
        val totalCredits = grades.sumOf { it.credits.toDouble() }
        return if (totalCredits > 0) {
            grades.sumOf { it.credits.toDouble() * scheme.gradePoint(it.score) } / totalCredits
        } else {
            grades.sumOf { scheme.gradePoint(it.score) } / grades.size
        }
    }

    fun totalCredits(grades: List<Grade>): Double = grades.sumOf { it.credits.toDouble() }
}
