package com.glass.timetable.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

class WeekUtilsTest {
    private lateinit var previousZone: TimeZone

    @Before
    fun setUp() {
        previousZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(previousZone)
    }

    @Test
    fun calculatesWeekAcrossDaylightSavingTransition() {
        val start = date(2026, 3, 2)
        val nextMonday = date(2026, 3, 9)

        assertEquals(2, WeekUtils.currentWeek(start, 20, nextMonday))
        assertEquals(nextMonday, WeekUtils.weekMonday(start, 2))
    }

    @Test
    fun validatesClockValues() {
        assertEquals(8 * 60 + 45, WeekUtils.parseTime("08:45"))
        assertEquals(-1, WeekUtils.parseTime("24:00"))
        assertEquals(-1, WeekUtils.parseTime("08:60"))
        assertEquals(-1, WeekUtils.parseTime("abc"))
    }

    private fun date(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
