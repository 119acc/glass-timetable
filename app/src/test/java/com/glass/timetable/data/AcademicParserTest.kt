package com.glass.timetable.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicParserTest {
    @Test
    fun parsesReorderedHeadersAndCombinedRanges() {
        val text = """
            星期,课程名称,上课地点,节次,周次,任课教师,单双周
            周三,数据结构,实验楼-A402,3-4,1-16,张伟,单周
            周五,大学英语,教2-305,1-2,2-18,李娜,每周
            无效行,缺少必要字段
        """.trimIndent()

        val result = AcademicParser.parse(text, semesterId = 8)

        assertEquals(2, result.courses.size)
        assertEquals(1, result.skippedRows)
        assertEquals("数据结构", result.courses[0].name)
        assertEquals(3, result.courses[0].weekday)
        assertEquals(3, result.courses[0].startPeriod)
        assertEquals(4, result.courses[0].endPeriod)
        assertEquals(16, result.courses[0].weekEnd)
        assertEquals(1, result.courses[0].weekParity)
        assertEquals("李娜", result.courses[1].teacher)
        assertEquals(2, result.courses[1].weekStart)
        assertEquals(0, result.courses[1].weekParity)
        assertTrue(result.courses.all { it.semesterId == 8L })
    }

    @Test
    fun preservesEmptyCellsInFixedColumns() {
        val result = CsvParser.parse("大学英语,,教2-305,3,4,5,2,16,2", semesterId = 1)

        assertEquals(1, result.courses.size)
        assertEquals(0, result.skippedRows)
        assertEquals("", result.courses.single().teacher)
        assertEquals("教2-305", result.courses.single().classroom)
        assertEquals(2, result.courses.single().weekParity)
    }

    @Test
    fun sparseHeadersDoNotShiftValuesIntoOptionalColumns() {
        val result = AcademicParser.parse("课程名称,星期,节次,周次\n数学,周一,1-2,1-16", 1)

        assertEquals(1, result.courses.size)
        assertEquals("", result.courses.single().teacher)
        assertEquals("", result.courses.single().classroom)
        assertEquals(1, result.courses.single().startPeriod)
        assertEquals(2, result.courses.single().endPeriod)
    }

    @Test
    fun missingWeekColumnsDefaultToFullTwentyWeekRange() {
        val result = AcademicParser.parse("课程名称,星期,起始节,结束节\n数学,周一,1,2", 1)

        assertEquals(1, result.courses.size)
        assertEquals(1, result.courses.single().weekStart)
        assertEquals(20, result.courses.single().weekEnd)
    }

    @Test
    fun rejectsInvalidTimeRangesInsteadOfSilentlyChangingThem() {
        val result = AcademicParser.parse("课程,教师,教室,星期,起始节,结束节\n数学,王,教1,周一,4,3", 1)

        assertEquals(0, result.courses.size)
        assertEquals(1, result.skippedRows)
    }

    @Test
    fun periodRangeWithThreeNumbersSpansFullRange() {
        // "1、2、3" 用全角顿号分隔，不会被 CSV 逗号拆列；应识别为 1..3 节，
        // 而不是只取第二个数字把跨度截成 1..2。
        val result = AcademicParser.parse("课程名称,星期,节次,周次\n数学,周一,1、2、3,1-16", 1)

        assertEquals(1, result.courses.size)
        assertEquals(1, result.courses.single().startPeriod)
        assertEquals(3, result.courses.single().endPeriod)
    }

    @Test
    fun periodRangeWithFullwidthTildeIsParsed() {
        val result = AcademicParser.parse("课程名称,星期,节次,周次\n数学,周一,1～2,1-16", 1)

        assertEquals(1, result.courses.single().startPeriod)
        assertEquals(2, result.courses.single().endPeriod)
    }
}
