package com.glass.timetable.data

/** 通用 CSV / TSV 课程导入，复用教务表格的表头识别与错误统计。 */
object CsvParser {
    fun parse(text: String, semesterId: Long): CourseImportResult =
        AcademicParser.parse(text, semesterId)
}
