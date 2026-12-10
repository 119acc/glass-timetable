package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 导入后的自动配色：每门课一种颜色，同名同色。
 *
 * 背景：拾光适配脚本导出的 color 大多是 0（学校脚本不填），
 * 以前直接当 colorIndex 用，导致整张课表只有一种配色。
 */
class CourseColorsTest {

    private fun course(name: String, weekday: Int = 1, start: Int = 1) = Course(
        name = name,
        weekday = weekday,
        startPeriod = start,
        endPeriod = start + 1,
    )

    @Test
    fun `every distinct course gets its own color`() {
        val names = listOf("高等数学", "线性代数", "大学物理", "程序设计", "英语听说", "体育")
        val colored = CourseColors.assignPalette(names.map { course(it) })
        val indices = colored.map { it.colorIndex }
        assertEquals("不应有未分配的课", 0, indices.count { it < 0 })
        assertEquals("6 门课应该有 6 种颜色", names.size, indices.distinct().size)
    }

    @Test
    fun `same course name shares one color`() {
        val colored = CourseColors.assignPalette(
            listOf(
                course("高等数学", weekday = 1),
                course("高等数学", weekday = 3),
                course("线性代数", weekday = 5),
            ),
        )
        assertEquals(colored[0].colorIndex, colored[1].colorIndex)
        assertTrue(colored[0].colorIndex != colored[2].colorIndex)
    }

    @Test
    fun `source colors are ignored when the file has only one`() {
        // 模拟学校脚本：所有课的 color 都是 0
        val file = ShiguangFile(
            courses = listOf("Math", "Physics", "English").map {
                ShiguangCourse(name = it, day = 1, startSection = 1, endSection = 2, color = 0)
            },
        )
        val parsed = ShiguangJson.toCourses(file, semesterId = 1L)
        assertTrue("单一颜色的来源不该被采信", parsed.courses.all { it.colorIndex == -1 })

        val colored = CourseColors.assignPalette(parsed.courses)
        assertEquals(3, colored.map { it.colorIndex }.distinct().size)
    }

    @Test
    fun `source colors are kept when the file really has several`() {
        val file = ShiguangFile(
            courses = listOf(
                ShiguangCourse(name = "Math", day = 1, startSection = 1, endSection = 2, color = 0),
                ShiguangCourse(name = "Physics", day = 2, startSection = 1, endSection = 2, color = 5),
            ),
        )
        val parsed = ShiguangJson.toCourses(file, semesterId = 1L)
        assertEquals(listOf(0, 5), parsed.courses.map { it.colorIndex })
    }

    @Test
    fun `academic parser leaves colors to the pool`() {
        val text = """
            课程名称,教师,教室,星期,开始节,结束节,开始周,结束周,单双周
            高等数学,张伟,A301,周一,1,2,1,16,
            大学物理,王强,C102,周三,3,4,1,16,
        """.trimIndent()
        val parsed = AcademicParser.parse(text, semesterId = 1L)
        assertEquals(2, parsed.courses.size)
        assertTrue("不再写死绝对色", parsed.courses.all { it.color == 0 })
        assertTrue("留给颜色池分配", parsed.courses.all { it.colorIndex == -1 })

        val colored = CourseColors.assignPalette(parsed.courses)
        assertEquals(2, colored.map { it.colorIndex }.distinct().size)
    }
}
