package com.glass.timetable.data

import com.glass.timetable.data.entity.Course

data class CourseImportResult(
    val courses: List<Course>,
    val skippedRows: Int,
)

/**
 * 教务 HTML、文本表格及 CSV/TSV 导入。
 * 有表头时按常见中英文字段名定位列；无表头时兼容固定的九列格式。
 */
object AcademicParser {

    fun parse(text: String, semesterId: Long): CourseImportResult {
        val rows = extractRows(text)
        if (rows.isEmpty()) return CourseImportResult(emptyList(), 0)

        val headerIndex = rows.indexOfFirst { row ->
            column(row, nameHeaders) >= 0 && column(row, weekdayHeaders) >= 0
        }
        val header = rows.getOrNull(headerIndex)
        val nameColumn = if (header != null) column(header, nameHeaders) else 0
        val teacherColumn = if (header != null) column(header, teacherHeaders) else 1
        val roomColumn = if (header != null) column(header, roomHeaders) else 2
        val weekdayColumn = if (header != null) column(header, weekdayHeaders) else 3
        val startPeriodColumn = if (header != null) column(header, startPeriodHeaders) else 4
        val endPeriodColumn = if (header != null) column(header, endPeriodHeaders) else 5
        val weekStartColumn = if (header != null) column(header, weekStartHeaders) else 6
        val weekEndColumn = if (header != null) column(header, weekEndHeaders) else 7
        val parityColumn = if (header != null) column(header, parityHeaders) else 8

        val parsed = mutableListOf<Course>()
        var skippedRows = 0
        for (index in (headerIndex + 1).coerceAtLeast(0) until rows.size) {
            val row = rows[index]
            if (row.all { it.isBlank() }) continue
            val name = row.cell(nameColumn)
            if (name.isBlank() || normalize(name) in skipHeaders) continue

            val weekday = parseWeekday(row.cell(weekdayColumn))
            val startPeriod = numbers(row.cell(startPeriodColumn)).firstOrNull()
            val endPeriod = if (endPeriodColumn >= 0 && endPeriodColumn == startPeriodColumn) {
                // 同一列写了 "1-2" / "1、2、3" / "1～2"：取最大数字作为结束节，
                // 避免合并单元格展开后跨度被截断（原先只取第二个数字）。
                numbers(row.cell(endPeriodColumn)).maxOrNull() ?: startPeriod
            } else {
                numbers(row.cell(endPeriodColumn)).firstOrNull() ?: startPeriod
            }
            val weekStart = numbers(row.cell(weekStartColumn)).firstOrNull() ?: 1
            val weekEnd = if (weekEndColumn >= 0 && weekEndColumn == weekStartColumn) {
                numbers(row.cell(weekEndColumn)).maxOrNull() ?: weekStart
            } else {
                numbers(row.cell(weekEndColumn)).firstOrNull() ?: 20
            }
            if (weekday == null || startPeriod == null || endPeriod == null ||
                startPeriod < 1 || endPeriod < startPeriod || weekStart < 1 || weekEnd < weekStart
            ) {
                skippedRows++
                continue
            }

            // 这里不再写死颜色：以前按 6 个高饱和 ARGB 循环上色，颜色是「绝对色」，
            // 会把课程表自己的配色池整个绕过去（改配色池对这些课毫无作用）。
            // 留 colorIndex = -1，交给 CourseColors.assignPalette 按课程名分配，
            // 同名课共用一色、不同课尽量不撞色，且跟着配色池走。
            parsed += Course(
                semesterId = semesterId,
                name = name,
                teacher = row.cell(teacherColumn),
                classroom = row.cell(roomColumn),
                weekday = weekday,
                startPeriod = startPeriod,
                endPeriod = endPeriod,
                weekStart = weekStart,
                weekEnd = weekEnd,
                weekParity = parseParity(row.cell(parityColumn)),
            )
        }
        return CourseImportResult(parsed, skippedRows)
    }

    private fun extractRows(text: String): List<List<String>> {
        val stripped = text
            .replace(Regex("(?i)</tr>"), "\n")
            .replace(Regex("(?i)</t[dh]>"), "\t")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
        return stripped.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { line ->
                when {
                    line.contains("\t") -> splitDelimited(line, '\t')
                    line.contains(",") -> splitDelimited(line, ',')
                    line.contains("，") -> line.split("，").map { it.trim() }
                    else -> line.split(Regex("\\s{2,}")).map { it.trim() }
                }
            }
            .toList()
    }

    private fun splitDelimited(line: String, delimiter: Char): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var inQuote = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                char == '"' && inQuote && line.getOrNull(index + 1) == '"' -> {
                    current.append('"')
                    index++
                }
                char == '"' -> inQuote = !inQuote
                char == delimiter && !inQuote -> {
                    out += current.toString().trim()
                    current.clear()
                }
                else -> current.append(char)
            }
            index++
        }
        out += current.toString().trim()
        return out
    }

    private fun List<String>.cell(index: Int): String = getOrNull(index).orEmpty().trim()

    private fun column(header: List<String>, aliases: Set<String>): Int =
        header.indexOfFirst { normalize(it) in aliases }

    private fun normalize(value: String): String = value.trim().lowercase()
        .replace(Regex("[\\s_()（）:：]"), "")

    private fun numbers(value: String): List<Int> =
        Regex("\\d+").findAll(value).mapNotNull { it.value.toIntOrNull() }.toList()

    private fun parseWeekday(value: String): Int? {
        val chinese = mapOf("一" to 1, "二" to 2, "三" to 3, "四" to 4, "五" to 5, "六" to 6, "日" to 7, "天" to 7)
        chinese.forEach { (name, day) -> if (value.contains("周$name") || value.contains("星期$name")) return day }
        return numbers(value).firstOrNull()?.takeIf { it in 1..7 }
    }

    private fun parseParity(value: String): Int = when {
        value.contains("单") -> 1
        value.contains("双") -> 2
        else -> numbers(value).firstOrNull()?.coerceIn(0, 2) ?: 0
    }

    private val nameHeaders = setOf("课程", "课程名", "课程名称", "course", "coursename", "name")
    private val teacherHeaders = setOf("教师", "老师", "任课教师", "teacher")
    private val roomHeaders = setOf("教室", "上课地点", "地点", "classroom", "location")
    private val weekdayHeaders = setOf("星期", "周几", "上课星期", "weekday", "day")
    private val startPeriodHeaders = setOf("起始节", "开始节", "起始节次", "开始节次", "节次", "startperiod", "period")
    private val endPeriodHeaders = setOf("结束节", "结束节次", "节次", "endperiod", "period")
    private val weekStartHeaders = setOf("起始周", "开始周", "起始周次", "周次", "weekstart", "week")
    private val weekEndHeaders = setOf("结束周", "结束周次", "周次", "weekend", "week")
    private val parityHeaders = setOf("单双周", "周类型", "parity", "weekparity")
    private val skipHeaders = nameHeaders + teacherHeaders + weekdayHeaders
}
