package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Homework
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupModelMapperTest {
    @Test
    fun roundTripPreservesEverySemesterAndAssociationKey() {
        val active = Semester(id = 11, name = "第一学期", startDate = 1_000, totalWeeks = 20, isActive = true)
        val other = Semester(id = 22, name = "第二学期", startDate = 2_000, totalWeeks = 18)
        val course = Course(id = 99, semesterId = 22, name = "数学", weekday = 1, startPeriod = 1, endPeriod = 2)
        val model = BackupModel(
            semester = BackupModelMapper.run { active.toDto() },
            semesters = listOf(active, other).map { BackupModelMapper.run { it.toDto() } },
            periods = listOf(Period(1, "08:00", "08:45")).map { BackupModelMapper.run { it.toDto() } },
            courses = listOf(course).map { BackupModelMapper.run { it.toDto() } },
            homework = listOf(Homework(title = "练习", courseId = 99)).map {
                BackupModelMapper.run { it.toDto("数学") }
            },
            exams = listOf(Exam(title = "期末", courseId = 99, date = 3_000)).map {
                BackupModelMapper.run { it.toDto("数学") }
            },
        )

        val decoded = BackupModelMapper.decode(BackupModelMapper.encode(model))

        assertEquals(3, decoded.version)
        assertEquals(listOf("11", "22"), decoded.semesters.map { it.key })
        assertEquals("22", decoded.courses.single().semesterKey)
        assertEquals("99", decoded.courses.single().key)
        assertEquals("99", decoded.homework.single().courseKey)
        assertEquals("99", decoded.exams.single().courseKey)
        assertTrue(decoded.semesters.single { it.key == "11" }.isActive)
    }

    @Test
    fun decodesLegacySingleSemesterBackup() {
        val legacy = """
            {
              "version": 1,
              "semester": {"name":"旧学期","startDate":1000,"totalWeeks":20},
              "periods": [{"number":1,"startTime":"08:00","endTime":"08:45"}],
              "courses": [{"name":"数学","weekday":1,"startPeriod":1,"endPeriod":2}],
              "homework": [{"title":"作业","courseName":"数学"}],
              "exams": []
            }
        """.trimIndent()

        val decoded = BackupModelMapper.decode(legacy)

        assertTrue(decoded.semesters.isEmpty())
        assertEquals("旧学期", decoded.semester.name)
        assertEquals("", decoded.courses.single().semesterKey)
        assertEquals("数学", decoded.homework.single().courseName)
    }
}
