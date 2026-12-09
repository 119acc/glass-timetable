package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import kotlin.math.max

/** 同一天节次重叠、且存在至少一个共同上课周的课程。 */
object CourseConflicts {

    fun find(target: Course, others: List<Course>, totalWeeks: Int): List<Course> {
        val limit = max(totalWeeks, max(target.weekEnd, others.maxOfOrNull { it.weekEnd } ?: 0))
        return others.filter { other ->
            other.id != target.id &&
                other.semesterId == target.semesterId &&
                other.weekday == target.weekday &&
                other.startPeriod <= target.endPeriod &&
                target.startPeriod <= other.endPeriod &&
                (1..limit).any { week -> other.occursInWeek(week) && target.occursInWeek(week) }
        }
    }
}
