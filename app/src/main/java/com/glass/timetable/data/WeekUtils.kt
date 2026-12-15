package com.glass.timetable.data

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Locale

object WeekUtils {
    /** 给定学期起始（第 1 周周一 00:00）与总周数，计算今天是第几周（1-based），越界夹紧。 */
    fun currentWeek(startDate: Long, totalWeeks: Int, now: Long = System.currentTimeMillis()): Int {
        val zone = ZoneId.systemDefault()
        val start = Instant.ofEpochMilli(startDate).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val week = ChronoUnit.WEEKS.between(start, today).toInt() + 1
        return week.coerceIn(1, totalWeeks)
    }

    /** 返回第 week 周的周一 00:00 epoch millis，按本地日历处理夏令时。 */
    fun weekMonday(startDate: Long, week: Int): Long {
        val zone = ZoneId.systemDefault()
        return Instant.ofEpochMilli(startDate).atZone(zone).toLocalDate()
            .plusWeeks((week - 1).toLong())
            .atStartOfDay(zone).toInstant().toEpochMilli()
    }

    /** 1=周一 .. 7=周日。 */
    fun weekdayOf(millis: Long): Int {
        val c = Calendar.getInstance(Locale.CHINA).apply { timeInMillis = millis }
        val dow = c.get(Calendar.DAY_OF_WEEK) // 1=Sunday..7=Saturday
        return if (dow == Calendar.SUNDAY) 7 else dow - 1
    }

    fun dayName(weekday: Int): String = when (weekday) {
        1 -> "周一"
        2 -> "周二"
        3 -> "周三"
        4 -> "周四"
        5 -> "周五"
        6 -> "周六"
        7 -> "周日"
        else -> ""
    }

    /** "HH:mm" → 分钟数（0..1439），失败返回 -1。 */
    fun parseTime(s: String): Int {
        val parts = s.split(":")
        if (parts.size != 2) return -1
        val h = parts[0].toIntOrNull() ?: return -1
        val m = parts[1].toIntOrNull() ?: return -1
        if (h !in 0..23 || m !in 0..59) return -1
        return h * 60 + m
    }

    /**
     * 日程起止校验（宽松）：每边可单独留空；两边都填了才要求结束晚于开始。
     * 用于自定义日程 —— 允许只填开始或只填结束。
     */
    fun timeRangeValid(start: String, end: String): Boolean {
        val s = parseTime(start.trim())
        val e = parseTime(end.trim())
        val startOk = start.isBlank() || s >= 0
        val endOk = end.isBlank() || e >= 0
        val orderOk = start.isBlank() || end.isBlank() || e > s
        return startOk && endOk && orderOk
    }

    /**
     * 考试起止校验（严格）：两边都留空算全天；否则必须两边都是合法 HH:mm，
     * 且结束晚于开始。只填一边视为非法。
     */
    fun examTimeRangeValid(start: String, end: String): Boolean {
        if (start.isBlank() && end.isBlank()) return true
        val s = parseTime(start.trim())
        val e = parseTime(end.trim())
        return s >= 0 && e >= 0 && e > s
    }

    fun nowMinutes(): Int {
        val c = Calendar.getInstance()
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    fun startOfDay(millis: Long): Long {
        val c = Calendar.getInstance().apply { timeInMillis = millis }
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun startOfWeek(millis: Long): Long {
        val c = Calendar.getInstance().apply { timeInMillis = millis }
        c.firstDayOfWeek = Calendar.MONDAY
        c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun dateText(millis: Long): String {
        val c = Calendar.getInstance(Locale.CHINA).apply { timeInMillis = millis }
        return String.format(
            Locale.CHINA, "%d月%d日 %s",
            c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), dayName(weekdayOf(millis))
        )
    }
}
