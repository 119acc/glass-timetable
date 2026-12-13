package com.glass.timetable.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 自定义日程（用户在日历页手动加的条目：社团活动、看病、回家……）。
 *
 * 和作业 / 考试分开存，是因为语义不同：作业有「完成」概念、考试和课程绑定，
 * 而日程只是一个带时间的备忘，允许不提醒、也可以提前任意分钟提醒。
 * 日历格上它们是第三种标记点，倒计时列表里也归到「日程」那一页，不和节日节气混在一起。
 */
@Entity(tableName = "schedule_events", indices = [Index("date")])
data class ScheduleEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** 当天 00:00 的 epoch millis（只在当天内比较，跨天靠这个字段排序） */
    val date: Long = 0,
    /** "HH:mm"，空字符串表示全天日程 */
    val startTime: String = "",
    val endTime: String = "",
    val note: String = "",
    /** 提前多少分钟提醒，0 = 到点提醒 */
    val remindLead: Int = 30,
    val remindEnabled: Boolean = true,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)
