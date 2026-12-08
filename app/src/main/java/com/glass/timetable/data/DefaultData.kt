package com.glass.timetable.data

import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Homework
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import java.util.Calendar

/** 首次启动填充一套示例数据，让液态玻璃界面的展示效果立即可见。 */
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

    /** 取当前日期所在周的周一 00:00 作为学期起点。 */
    fun thisWeekMonday(): Long {
        val c = Calendar.getInstance()
        c.firstDayOfWeek = Calendar.MONDAY
        c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun defaultSemester(): Semester = Semester(
        name = "2026-2027 学年第一学期",
        startDate = thisWeekMonday(),
        totalWeeks = 20,
        isActive = true,
    )

    fun sampleCourses(semesterId: Long): List<Course> {
        val c = { name: String, teacher: String, room: String, wd: Int, sp: Int, ep: Int,
                  color: Int, credits: Float, parity: Int ->
            Course(
                semesterId = semesterId, name = name, teacher = teacher, classroom = room,
                weekday = wd, startPeriod = sp, endPeriod = ep, weekStart = 1, weekEnd = 18,
                weekParity = parity, color = color, credits = credits,
            )
        }
        val palette = listOf(0xFFE57373, 0xFF81C784, 0xFF64B5F6, 0xFFFFB74D, 0xFFBA68C8, 0xFF4DD0E1)
        return listOf(
            c("高等数学", "王建国", "教1-201", 1, 1, 2, palette[0].toInt(), 4f, 0),
            c("大学英语", "李娜", "教2-305", 1, 3, 4, palette[1].toInt(), 3f, 0),
            c("数据结构", "张伟", "实验楼-A402", 1, 5, 6, palette[2].toInt(), 4f, 0),
            c("线性代数", "陈静", "教1-103", 2, 1, 2, palette[3].toInt(), 3f, 0),
            c("操作系统", "刘洋", "教3-501", 2, 3, 4, palette[4].toInt(), 4f, 0),
            c("体育", "赵磊", "操场", 2, 7, 8, palette[5].toInt(), 1f, 1),
            c("计算机网络", "孙倩", "教2-210", 3, 1, 2, palette[2].toInt(), 4f, 0),
            c("软件工程", "周明", "教3-412", 3, 3, 4, palette[4].toInt(), 3f, 0),
            c("高等数学", "王建国", "教1-201", 3, 5, 6, palette[0].toInt(), 4f, 0),
            c("毛概", "吴芳", "教1-308", 4, 1, 2, palette[1].toInt(), 2f, 0),
            c("数据库原理", "郑浩", "实验楼-B201", 4, 3, 4, palette[3].toInt(), 4f, 0),
            c("算法分析", "冯雪", "教3-609", 4, 5, 6, palette[5].toInt(), 3f, 2),
            c("大学英语", "李娜", "教2-305", 5, 1, 2, palette[1].toInt(), 3f, 0),
            c("编译原理", "褚健", "教3-311", 5, 3, 4, palette[0].toInt(), 4f, 0),
            c("人工智能导论", "韩冰", "教3-701", 5, 5, 6, palette[2].toInt(), 2f, 0),
        )
    }

    fun sampleHomework(now: Long = System.currentTimeMillis()): List<Homework> = listOf(
        Homework(title = "数据结构：二叉树遍历", dueAt = now + 86400_000L * 2, priority = 2, note = "完成习题 5.1-5.6"),
        Homework(title = "高等数学：第五章练习", dueAt = now + 86400_000L, priority = 1),
        Homework(title = "英语作文：My Campus Life", dueAt = now + 86400_000L * 4, priority = 1),
        Homework(title = "操作系统实验报告", dueAt = 0, priority = 0, note = "无截止，提前完成"),
    )

    fun sampleExams(now: Long = System.currentTimeMillis()): List<Exam> = listOf(
        Exam(title = "高等数学期中考试", classroom = "教1-201", date = now + 86400_000L * 14, startTime = "09:00", endTime = "11:00"),
        Exam(title = "英语四级", classroom = "教2-305", date = now + 86400_000L * 21, startTime = "09:00", endTime = "11:20"),
    )
}
