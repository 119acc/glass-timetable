package com.glass.timetable.data

import com.glass.timetable.data.entity.Course

/**
 * Generic academic-system timetable importer.
 *
 * Parses a copied HTML timetable table (or plain text dump) into Course entries.
 * The weekday column is derived from the header row; each data row is treated as a
 * period. Cell lines are split into course name, teacher, room and week rule.
 *
 * Limitations kept offline and dependency-free: merged row/column spans cannot be
 * reconstructed perfectly, so periodSpan defaults to 1 and ambiguous cells stay in note.
 */
object AcademicParser {

    private val weekNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    private val brRegex = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val tagRegex = Regex("<[^>]+>")
    private val tableOptions = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    private val rowRegex = Regex("<tr[^>]*>(.*?)</tr>", tableOptions)
    private val cellRegex = Regex("<t[dh][^>]*>(.*?)</t[dh]>", tableOptions)
    private val weekRangeRegex = Regex("\\d+\\s*[-–~至]\\s*\\d+\\s*周?")

    fun parse(input: String): List<Course> {
        val rows = rowRegex.findAll(input).map { it.groupValues[1] }.toList()
        if (rows.isEmpty()) return emptyList()

        val cells = rows.map { row ->
            cellRegex.findAll(row).map { clean(it.groupValues[1]) }.toList()
        }
        if (cells.isEmpty()) return emptyList()

        val header = cells.first()
        val dayColumns = header.mapIndexedNotNull { index, cell ->
            matchDay(cell)?.let { index to it }
        }
        if (dayColumns.isEmpty()) return emptyList()

        val courses = mutableListOf<Course>()
        cells.drop(1).forEach { rowCells ->
            val period = rowCells.firstOrNull()?.let {
                Regex("\\d+").find(it)?.value?.toIntOrNull()
            } ?: return@forEach
            dayColumns.forEach { (columnIndex, day) ->
                val cell = rowCells.getOrNull(columnIndex) ?: return@forEach
                parseCell(cell, day, period)?.let { courses.add(it) }
            }
        }
        return courses
    }

    private fun parseCell(cell: String, day: Int, period: Int): Course? {
        val lines = cell.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return null

        val name = lines.first()
        var teacher = ""
        var room = ""
        var note = ""
        var weekRule = 0
        var weekRange = "1-16"

        lines.drop(1).forEach { line ->
            when {
                line.contains("单周") -> weekRule = 1
                line.contains("双周") -> weekRule = 2
                line.contains("教师") || line.contains("老师") ->
                    teacher = line.replace(Regex("教师[:：]?|老师[:：]?"), "").trim()
                line.contains("教室") || line.contains("地点") ->
                    room = line.replace(Regex("上课地点[:：]?|教室[:：]?|地点[:：]?"), "").trim()
                weekRangeRegex.containsMatchIn(line) -> weekRange = line
                teacher.isEmpty() && looksLikeTeacher(line) -> teacher = line
                else -> note = if (note.isEmpty()) line else "$note；$line"
            }
        }

        return Course(
            name = name,
            teacher = teacher,
            room = room,
            dayOfWeek = day,
            startPeriod = period,
            periodSpan = 1,
            weekRule = weekRule,
            weekRange = weekRange,
            note = note
        )
    }

    private fun matchDay(cell: String): Int? {
        weekNames.forEachIndexed { index, week -> if (cell.contains(week)) return index + 1 }
        val map = mapOf("一" to 1, "二" to 2, "三" to 3, "四" to 4, "五" to 5, "六" to 6, "日" to 7)
        Regex("星期([一二三四五六日])").find(cell)?.groupValues?.getOrNull(1)?.let {
            return map[it]
        }
        return null
    }

    private fun looksLikeTeacher(line: String): Boolean {
        if (line.length !in 2..4) return false
        if (line.contains("教室") || line.contains("地点") || line.contains("周")) return false
        return line.all { it.code in 0x4E00..0x9FFF }
    }

    private fun clean(raw: String): String {
        val withNewlines = brRegex.replace(raw, "\n")
        val text = tagRegex.replace(withNewlines, "")
        return text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }
}
