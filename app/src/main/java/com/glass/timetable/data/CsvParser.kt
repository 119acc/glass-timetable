package com.glass.timetable.data

import com.glass.timetable.data.entity.Course

/** 通用 CSV / TSV 课程导入：首行可为表头，字段同 [AcademicParser]。 */
object CsvParser {

    private val palette = listOf(
        0xFFE57373, 0xFF81C784, 0xFF64B5F6, 0xFFFFB74D, 0xFFBA68C8, 0xFF4DD0E1,
    )

    fun parse(text: String, semesterId: Long): List<Course> {
        val delim = when {
            text.contains("\t") -> '\t'
            else -> ','
        }
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return emptyList()

        // 检测并跳过表头
        val startIdx = if (looksLikeHeader(lines.first())) 1 else 0
        val out = mutableListOf<Course>()
        var colorIdx = 0
        val colorByName = HashMap<String, Int>()
        for (i in startIdx until lines.size) {
            val cells = splitLine(lines[i], delim)
            if (cells.size < 5) continue
            val name = cells[0].trim().trim('"')
            if (name.isBlank()) continue
            val weekday = cells.getOrNull(3)?.trim()?.toIntOrNull() ?: continue
            val sp = cells.getOrNull(4)?.trim()?.toIntOrNull() ?: continue
            val ep = cells.getOrNull(5)?.trim()?.toIntOrNull() ?: sp
            val ws = cells.getOrNull(6)?.trim()?.toIntOrNull() ?: 1
            val we = cells.getOrNull(7)?.trim()?.toIntOrNull() ?: 20
            val parity = cells.getOrNull(8)?.trim()?.toIntOrNull() ?: 0
            if (weekday !in 1..7) continue
            val color = colorByName.getOrPut(name) { palette[colorIdx++ % palette.size].toInt() }
            out += Course(
                semesterId = semesterId,
                name = name,
                teacher = cells.getOrNull(1).orEmpty().trim().trim('"'),
                classroom = cells.getOrNull(2).orEmpty().trim().trim('"'),
                weekday = weekday,
                startPeriod = sp,
                endPeriod = ep.coerceAtLeast(sp),
                weekStart = ws.coerceIn(1, we),
                weekEnd = we.coerceAtLeast(ws),
                weekParity = parity.coerceIn(0, 2),
                color = color,
            )
        }
        return out
    }

    private fun looksLikeHeader(line: String): Boolean {
        val lower = line.lowercase()
        return listOf("课程", "course", "星期", "weekday", "节次", "period").any { it in lower }
    }

    private fun splitLine(line: String, delim: Char): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuote = false
        for (ch in line) {
            when {
                ch == '"' -> inQuote = !inQuote
                ch == delim && !inQuote -> { out += cur.toString(); cur.clear() }
                else -> cur.append(ch)
            }
        }
        out += cur.toString()
        return out
    }
}
