package com.glass.timetable.ui.timetable

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.CourseCancellation
import com.glass.timetable.data.entity.CourseReschedule
import com.glass.timetable.data.entity.Period
import com.glass.timetable.ui.components.GlassPanel
import com.glass.timetable.ui.components.rememberTodayStartMillis
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme

/**
 * 课表页顶部的「下一节课」。
 *
 * 课表是「空间」视角：一屏七列，用户还得自己找今天那一列、再对着时间判断「现在该去哪」。
 * 这一行回答的是另一个问题：「现在」。
 *
 * 四条实现约束：
 * 1. **只在看本周时出现**。翻到第 12 周还顶着「下一节 高等数学」会误导 —— 那节课跟这一周无关。
 * 2. **今天上完了就往后看**。原来今天没有「正在上 / 12 小时内的下一节」就整块消失，
 *    结果晚上八点打开课表什么提示都没有 —— 而人这时候恰恰最想知道「明天第一节几点」。
 *    现在按 明天 → 后天 → … → 6 天后 顺序找第一节，实在一周都没课才不占位。
 * 3. **自己 tick，不惊动整页**。倒计时需要每分钟变一次，但课表页有几十块玻璃，
 *    整页每 20 秒重组一次会把整屏重采样。所以时间放在这个叶子节点的 `produceState` 里，
 *    只让这一行重组；父级传进来的列表都是稳定引用。
 * 4. **停课/调课要算进去**（[cancellations] / [reschedules]）：停了的课不能提示「还有 10 分钟」。
 */
@Composable
fun NextClassCard(
    semesterStart: Long,
    totalWeeks: Int,
    courses: List<Course>,
    periods: List<Period>,
    cancellations: List<CourseCancellation>,
    reschedules: List<CourseReschedule>,
    modifier: Modifier = Modifier,
) {
    val colors = MochiTheme.colorScheme
    // 今天 + 现在的分钟数：20 秒一跳，比「每分钟」宽一点，保证跨过整分时不会慢一整格。
    val todayStart = rememberTodayStartMillis()
    val nowMinutes by produceState(WeekUtils.nowMinutes()) {
        while (true) {
            delay(20_000L)
            value = WeekUtils.nowMinutes()
        }
    }

    val week = WeekUtils.currentWeek(semesterStart, totalWeeks)
    val weekday = WeekUtils.weekdayOf(todayStart)
    val startOf = periods.associate { it.number to WeekUtils.parseTime(it.startTime) }
    val endOf = periods.associate { it.number to WeekUtils.parseTime(it.endTime) }

    data class Slot(val course: Course, val weekday: Int, val start: Int, val end: Int, val room: String)

    /** 某一天（weekday）在这一周里的课，已扣掉停课、按调课修正过周几/节次/教室 */
    fun slotsOf(day: Int, weekOfDay: Int): List<Slot> {
        if (weekOfDay > totalWeeks) return emptyList()
        return courses
            .filter { it.weekday == day && it.occursInWeek(weekOfDay) }
            .mapNotNull { course ->
                if (cancellations.any { it.courseId == course.id && it.week == weekOfDay }) return@mapNotNull null
                val adjust = reschedules.firstOrNull { it.courseId == course.id && it.week == weekOfDay }
                val startPeriod = adjust?.startPeriod ?: course.startPeriod
                val endPeriod = adjust?.endPeriod ?: course.endPeriod
                // 调课可能改到别的星期几，那种「今天不上」要排除
                if (adjust != null && adjust.weekday != day) return@mapNotNull null
                val s = startOf[startPeriod] ?: return@mapNotNull null
                val e = endOf[endPeriod] ?: return@mapNotNull null
                if (s < 0 || e < 0) return@mapNotNull null
                Slot(
                    course = course,
                    weekday = day,
                    start = s,
                    end = e,
                    room = adjust?.classroom?.ifBlank { null } ?: course.classroom,
                )
            }
            .sortedBy { it.start }
    }

    val todaySlots = slotsOf(weekday, week)
    val current = todaySlots.firstOrNull { nowMinutes in it.start until it.end }
    val next = todaySlots.firstOrNull { it.start > nowMinutes }

    // 往后 6 天里第一节：跨周时周次 +1（周一的前一天算上一周，所以用 day <= weekday 判断）
    var laterSlot: Slot? = null
    var laterDays = 0
    if (current == null && next == null) {
        for (offset in 1..6) {
            val day = (weekday - 1 + offset) % 7 + 1
            val weekOfDay = if (day > weekday) week else week + 1
            val first = slotsOf(day, weekOfDay).firstOrNull() ?: continue
            laterSlot = first
            laterDays = offset
            break
        }
    }

    if (current == null && next == null && laterSlot == null) return

    val fallback = laterSlot
    val laterLabel = fallback?.let {
        when (laterDays) {
            1 -> "明天"
            2 -> "后天"
            else -> WeekUtils.dayName(it.weekday)
        }
    }
    val course = current?.course ?: next?.course ?: fallback!!.course
    val startText = when {
        current != null -> "正在上 · 到 ${timeText(current.end)}"
        next != null -> "${timeText(next.start)} 开始"
        else -> "$laterLabel ${timeText(fallback!!.start)}"
    }
    val roomText = current?.room ?: next?.room ?: fallback!!.room
    // 右侧倒计时统一按「还有多久」算：今天的直接用分钟差，未来的加上天数
    val remainMinutes = when {
        current != null -> current.end - nowMinutes
        next != null -> next.start - nowMinutes
        else -> fallback!!.start + laterDays * 1440 - nowMinutes
    }
    val remainText = if (current != null) "还剩 ${englishMinutes(remainMinutes)}" else "还有 ${englishMinutes(remainMinutes)}"

    GlassPanel(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        corner = 18.dp,
        tint = colors.primary.copy(alpha = 0.12f),
        fallback = colors.surface.copy(alpha = 0.88f),
        style = MochiGlassStyle.Regular,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MochiIonicon(
                if (current != null) "radio-button-on" else "time",
                tint = colors.primary,
                size = 16.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    course.name,
                    color = colors.onSurface,
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        startText,
                        color = colors.onSurfaceVariant,
                        style = TextStyle(fontSize = 12.sp),
                    )
                    if (roomText.isNotBlank()) {
                        Text(
                            " · $roomText",
                            color = colors.onSurfaceVariant,
                            style = TextStyle(fontSize = 12.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                remainText,
                color = colors.primary,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

private fun timeText(minutes: Int): String =
    "%02d:%02d".format(minutes / 60, minutes % 60)

/** 倒计时文案：60 分钟内给「35 分钟」，更远给「2 小时 10 分」 */
private fun englishMinutes(total: Int): String {
    val m = total.coerceAtLeast(0)
    return if (m < 60) "$m 分钟" else "${m / 60} 小时 ${m % 60} 分"
}
