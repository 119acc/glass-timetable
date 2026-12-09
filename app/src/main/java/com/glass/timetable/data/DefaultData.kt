package com.glass.timetable.data

import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import java.util.Calendar

/** 首次启动只创建可编辑的学期与作息，不向正式数据混入示例课程或任务。 */
object DefaultData {
    fun defaultPeriods(): List<Period> = listOf(
        Period(1, "08:00", "08:45", "第一节"),
        Period(2, "08:55", "09:40", "第二节"),
        Period(3, "10:00", "10:45", "第三节"),
        Period(4, "10:55", "11:40", "第四节"),
        Period(5, "14:00", "14:45", "第五节"),
        Period(6, "14:55", "15:40", "第六节"),
        Period(7, "16:00", "16:45", "第七节"),
        Period(8, "16:55", "17:40", "第八节"),
        Period(9, "19:00", "19:45", "第九节"),
        Period(10, "19:55", "20:40", "第十节"),
        Period(11, "20:50", "21:35", "第十一节"),
    )

    /** 取当前日期所在周的周一 00:00，作为新建学期的默认起点。 */
    fun thisWeekMonday(): Long {
        val calendar = Calendar.getInstance()
        calendar.firstDayOfWeek = Calendar.MONDAY
        calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    fun defaultSemester(): Semester {
        val now = Calendar.getInstance()
        val year = now.get(Calendar.YEAR)
        val month = now.get(Calendar.MONTH)
        val isFirstTerm = month >= Calendar.AUGUST || month <= Calendar.JANUARY
        val academicStartYear = if (month >= Calendar.AUGUST) year else year - 1
        val startDate = if (isFirstTerm) {
            mondayOnOrBefore(academicStartYear, Calendar.SEPTEMBER, 1)
        } else {
            mondayOnOrBefore(year, Calendar.FEBRUARY, 1)
        }
        return Semester(
            name = "$academicStartYear-${academicStartYear + 1} 学年${if (isFirstTerm) "第一学期" else "第二学期"}",
            startDate = startDate,
            totalWeeks = 20,
            isActive = true,
        )
    }

    private fun mondayOnOrBefore(year: Int, month: Int, day: Int): Long {
        val calendar = Calendar.getInstance().apply {
            set(year, month, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        while (calendar.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
            calendar.add(Calendar.DAY_OF_YEAR, -1)
        }
        return calendar.timeInMillis
    }
}
