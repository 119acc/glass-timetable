package com.glass.timetable.data

import com.glass.timetable.data.entity.Course

/**
 * 教务系统课表导入：尽力解析粘贴的 HTML / 文本表格。
 * 支持两种常见形态：
 * 1) 带表头的 CSV/TSV：课程名,教师,教室,星期,起始节,结束节,起始周,结束周,单双周
 * 2) 教务 HTML：剥掉标签后按行解析（清华 / 北大 / 正方等导出的文本表格）
 * 无法识别时返回空列表，由调用方提示。
 */
object AcademicParser {

    private val palette = listOf(
        0xFFE57373, 0xFF81C784, 0xFF64B5F6, 0xFFFFB74D, 0xFFBA68C8, 0xFF4DD0E1,
    )

    fun parse(text: String, semesterId: Long): List<Course> {
        val rows = extractRows(text)
        if (rows.isEmpty()) return emptyList()

        val parsed = mutableListOf<Course>()
        var colorIdx = 0
        val colorByName = HashMap<String, Int>()

        for (row in rows) {
            if (row.size < 5) continue
            val name = row[0].trim()
            if (name.isBlank() || name in skipHeaders) continue
            val teacher = row.getOrNull(1).orEmpty().trim()
            val room = row.getOrNull(2).orEmpty().trim()
            val weekday = parseInt(row.getOrNull(3)) ?: continue
            val startP = parseInt(row.getOrNull(4)) ?: continue
            val endP = parseInt(row.getOrNull(5)) ?: startP
            val weekStart = parseInt(row.getOrNull(6)) ?: 1
            val weekEnd = parseInt(row.getOrNull(7)) ?: 20
            val parity = parseInt(row.getOrNull(8)) ?: 0
            if (weekday !in 1..7 || startP < 1) continue
            val color = colorByName.getOrPut(name) { palette[colorIdx++ % palette.size].toInt() }
            parsed += Course(
                semesterId = semesterId,
                name = name,
                teacher = teacher,
                classroom = room,
                weekday = weekday,
                startPeriod = startP,
                endPeriod = endP.coerceAtLeast(startP),
                weekStart = weekStart.coerceIn(1, weekEnd),
                weekEnd = weekEnd.coerceAtLeast(weekStart),
                weekParity = parity.coerceIn(0, 2),
                color = color,
            )
        }
        return parsed
    }

    private fun extractRows(text: String): List<List<String>> {
        // 去掉 HTML 标签，保留单元格分隔
        val stripped = text
            .replace(Regex("(?i)</tr>"), "\n")
            .replace(Regex("(?i)</t[dh]>"), "\t")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
        val lines = stripped.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        return lines.map { line ->
            when {
                line.contains("\t") -> line.split("\t").map { it.trim() }
                line.contains(",") -> splitCsv(line)
                line.contains("，") -> line.split("，").map { it.trim() }
                else -> line.split(Regex("\\s{2,}")).map { it.trim() }
            }.filter { it.isNotEmpty() }
        }
    }

    private fun splitCsv(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuote = false
        for (ch in line) {
            when {
                ch == '"' -> inQuote = !inQuote
                ch == ',' && !inQuote -> { out += cur.toString().trim(); cur.clear() }
                else -> cur.append(ch)
            }
        }
        out += cur.toString().trim()
        return out
    }

    private fun parseInt(s: String?): Int? {
        if (s == null) return null
        val t = s.trim()
        // 支持 "周一"/"1"/"第3节"/"1-18周" 等里的首个数字
        val m = Regex("\\d+").find(t) ?: return null
        return m.value.toIntOrNull()
    }

    private val skipHeaders = setOf(
        "课程", "课程名", "课程名称", "教师", "老师", "教室", "上课地点", "星期", "周次", "节次",
        "course", "teacher", "classroom", "weekday", "period", "week",
    )
}
