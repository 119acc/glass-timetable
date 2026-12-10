package com.glass.timetable.ui.today

import com.glass.timetable.ui.components.GlassListCard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.viewmodel.TimetableViewModel
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun TodayScreen(vm: TimetableViewModel, onOpenSettings: () -> Unit) {
    val semester by vm.activeSemester.collectAsState()
    val periods by vm.periods.collectAsState()
    val courses by vm.courses.collectAsState()
    val cancellations by vm.cancellations.collectAsState()
    val reschedules by vm.reschedules.collectAsState()
    val homework by vm.homework.collectAsState()
    val exams by vm.exams.collectAsState()
    val currentWeek by vm.currentWeek.collectAsState()

    val now = System.currentTimeMillis()
    val todayWd = WeekUtils.weekdayOf(now)
    val nowMin = WeekUtils.nowMinutes()
    val periodByNum = periods.associateBy { it.number }

    val canceledIds = cancellations.filter { it.week == currentWeek }.map { it.courseId }.toSet()
    val rescheduleByCourse = reschedules.filter { it.week == currentWeek }.associateBy { it.courseId }
    val todayCourses = courses
        .filter { it.occursInWeek(currentWeek) && it.id !in canceledIds }
        .map { c ->
            val r = rescheduleByCourse[c.id]
            if (r == null) c else c.copy(
                weekday = r.weekday,
                startPeriod = r.startPeriod,
                endPeriod = r.endPeriod,
                classroom = r.classroom.ifBlank { c.classroom },
            )
        }
        .filter { it.weekday == todayWd }
        .sortedBy { it.startPeriod }

    val dueToday = homework.filter {
        !it.done && it.dueAt > 0 && WeekUtils.startOfDay(it.dueAt) == WeekUtils.startOfDay(now)
    }.sortedBy { it.dueAt }

    val upcomingExams = exams.filter { it.date >= WeekUtils.startOfDay(now) }
        .sortedBy { it.date }.take(5)

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "今日",
        subtitle = buildString {
            append(WeekUtils.dateText(now))
            semester?.let { append(" · ${it.name}") }
        },
        actions = {
            MochiIconButton(onClick = onOpenSettings) {
                MochiIonicon("settings", tint = MochiTheme.colorScheme.onSurface)
            }
        },
    ) {
        item {
            MochiListSection(
                header = "今日课程",
                // 空状态已经把「没有课」说清楚了，再挂一个「共 0 节」只会显得重复
                footer = if (todayCourses.isEmpty()) null else "共 ${todayCourses.size} 节",
            ) {
                GlassListCard {
                    if (todayCourses.isEmpty()) {
                        MochiListRow("今天没有课，享受空闲时光吧 ☕")
                    } else {
                        todayCourses.forEach { c ->
                            val sp = periodByNum[c.startPeriod]
                            val ep = periodByNum[c.endPeriod]
                            val startMin = sp?.let { WeekUtils.parseTime(it.startTime) }
                            val endMin = ep?.let { WeekUtils.parseTime(it.endTime) }
                            val status = when {
                                startMin == null || endMin == null -> ""
                                endMin > 0 && endMin <= nowMin -> "已结束"
                                startMin >= 0 && startMin <= nowMin -> "进行中"
                                startMin > nowMin -> "待上"
                                else -> ""
                            }
                            val time = "${sp?.startTime ?: ""}–${ep?.endTime ?: ""}"
                            MochiListRow(
                                title = c.name,
                                subtitle = buildString {
                                    append(time)
                                    if (c.classroom.isNotBlank()) append(" · ${c.classroom}")
                                },
                                leading = {
                                    MochiIonicon(
                                        "school",
                                        tint = if (status == "进行中") MochiTheme.colorScheme.primary
                                        else MochiTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                trailing = {
                                    Text(status, color = if (status == "进行中") MochiTheme.colorScheme.primary else MochiTheme.colorScheme.onSurfaceVariant)
                                },
                            )
                        }
                    }
                }
            }
        }

        if (dueToday.isNotEmpty()) {
            item {
                MochiListSection(header = "今日截止作业") {
                    GlassListCard {
                        dueToday.forEach { h ->
                            MochiListRow(
                                title = h.title,
                                subtitle = "截止 ${clock(h.dueAt)}",
                                leading = { MochiIonicon("document", tint = MochiTheme.colorScheme.tertiary) },
                            )
                        }
                    }
                }
            }
        }

        if (upcomingExams.isNotEmpty()) {
            item {
                MochiListSection(header = "近期考试") {
                    GlassListCard {
                        upcomingExams.forEach { e ->
                            MochiListRow(
                                title = e.title,
                                subtitle = buildString {
                                    append(WeekUtils.dateText(e.date))
                                    if (e.startTime.isNotBlank()) append(" ${e.startTime}")
                                    if (e.classroom.isNotBlank()) append(" · ${e.classroom}")
                                },
                                leading = { MochiIonicon("alert", tint = MochiTheme.colorScheme.error) },
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(104.dp)) }
    }
}

private fun clock(millis: Long): String {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    return "%02d:%02d".format(c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE))
}
