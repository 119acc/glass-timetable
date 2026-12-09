package com.glass.timetable.ui.timetable

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.CourseCancellation
import com.glass.timetable.data.entity.CourseReschedule
import com.glass.timetable.data.entity.Period
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiGlass
import kotlin.math.max

private val labelWidth = 34.dp
private val cellHeight = 58.dp
private val headerHeight = 34.dp

/** 周课表分页容器：左右滑动切换周，页码状态由调用方持有。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeekPager(
    courses: List<Course>,
    periods: List<Period>,
    pagerState: androidx.compose.foundation.pager.PagerState,
    semesterStart: Long,
    onCellClick: (weekday: Int, period: Int) -> Unit,
    onCourseClick: (Course) -> Unit,
    modifier: Modifier = Modifier,
    cancellations: List<CourseCancellation> = emptyList(),
    reschedules: List<CourseReschedule> = emptyList(),
) {
    val maxPeriod = max(
        periods.maxOfOrNull { it.number } ?: 10,
        courses.maxOfOrNull { it.endPeriod } ?: 10
    ).coerceAtLeast(1)
    val gridHeight = headerHeight + cellHeight * maxPeriod
    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxWidth().height(gridHeight),
        beyondViewportPageCount = 1,
    ) { page ->
        WeekGrid(
            courses = courses,
            periods = periods,
            week = page + 1,
            semesterStart = semesterStart,
            onCellClick = onCellClick,
            onCourseClick = onCourseClick,
            canceledCourseIds = cancellations.filter { it.week == page + 1 }.map { it.courseId }.toSet(),
            reschedules = reschedules.filter { it.week == page + 1 },
        )
    }
}

@Composable
fun WeekGrid(
    courses: List<Course>,
    periods: List<Period>,
    week: Int,
    semesterStart: Long,
    onCellClick: (weekday: Int, period: Int) -> Unit,
    onCourseClick: (Course) -> Unit,
    modifier: Modifier = Modifier,
    canceledCourseIds: Set<Long> = emptySet(),
    reschedules: List<CourseReschedule> = emptyList(),
) {
    val maxPeriod = max(
        periods.maxOfOrNull { it.number } ?: 10,
        courses.maxOfOrNull { it.endPeriod } ?: 10
    ).coerceAtLeast(1)
    val adjustByCourse = reschedules.associateBy { it.courseId }
    val visible = courses.filter { it.occursInWeek(week) && it.id !in canceledCourseIds }
        .map { base ->
            val adjust = adjustByCourse[base.id]
            val display = if (adjust == null) base else base.copy(
                weekday = adjust.weekday,
                startPeriod = adjust.startPeriod,
                endPeriod = adjust.endPeriod,
                classroom = adjust.classroom.ifBlank { base.classroom },
            )
            display to (adjust != null)
        }
    val gridHeight = headerHeight + cellHeight * maxPeriod

    BoxWithConstraints(modifier.fillMaxWidth().height(gridHeight)) {
        val cellWidth = (maxWidth - labelWidth) / 7
        // 空单元格（接收点击）
        for (wd in 1..7) {
            for (p in 1..maxPeriod) {
                Box(
                    Modifier
                        .offset(x = labelWidth + cellWidth * (wd - 1), y = headerHeight + cellHeight * (p - 1))
                        .size(cellWidth, cellHeight)
                        .clickable { onCellClick(wd, p) }
                )
            }
        }
        // 节次时间标签
        periods.take(maxPeriod).forEach { pd ->
            Text(
                pd.number.toString(),
                Modifier.offset(x = 4.dp, y = headerHeight + cellHeight * (pd.number - 1) + 4.dp).width(labelWidth - 8.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
            Text(
                pd.startTime,
                Modifier.offset(x = 4.dp, y = headerHeight + cellHeight * (pd.number - 1) + 20.dp).width(labelWidth - 8.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                fontSize = 9.sp,
            )
        }
        // 星期表头（今天用主题色高亮，一眼定位所在列）
        val todayStart = WeekUtils.startOfDay(System.currentTimeMillis())
        for (wd in 1..7) {
            val dayMillis = WeekUtils.weekMonday(semesterStart, week) + (wd - 1).toLong() * 86400_000
            val isToday = WeekUtils.startOfDay(dayMillis) == todayStart
            Text(
                WeekUtils.dayName(wd),
                Modifier.offset(x = labelWidth + cellWidth * (wd - 1), y = 2.dp).width(cellWidth),
                color = if (isToday) MochiTheme.colorScheme.primary else MochiTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
            )
            Text(
                dayOfMonth(dayMillis),
                Modifier.offset(x = labelWidth + cellWidth * (wd - 1), y = 18.dp).width(cellWidth),
                color = if (isToday) MochiTheme.colorScheme.primary else MochiTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
        // 课程卡片
        visible.forEach { (c, adjusted) ->
            CourseCard(
                course = c,
                adjusted = adjusted,
                x = labelWidth + cellWidth * (c.weekday - 1),
                y = headerHeight + cellHeight * (c.startPeriod - 1),
                w = cellWidth,
                h = cellHeight * c.span,
                onClick = { onCourseClick(c) },
            )
        }
    }
}

@Composable
private fun CourseCard(course: Course, adjusted: Boolean, x: androidx.compose.ui.unit.Dp, y: androidx.compose.ui.unit.Dp, w: androidx.compose.ui.unit.Dp, h: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val tint = if (course.color != 0) Color(course.color) else MochiTheme.colorScheme.primary
    // 课程卡是密集的小色块：原先每个都用 MochiGlassSurface 做实时背景采样 + 模糊，
    // 满课表 20+ 张就是每帧 20+ 次毛玻璃，GPU 直接被拖垮；而卡片本身是不透明色块，
    // 模糊几乎看不见。这里改为半透明渐变 + 亮边的轻量玻璃（观感一致、零采样成本）。
    Box(Modifier.offset(x, y).size(w - 2.dp, h - 2.dp).padding(1.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(h - 2.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(tint.copy(alpha = 0.34f), tint.copy(alpha = 0.20f)),
                    )
                )
                .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .clickable(onClick = onClick),
        ) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        course.name,
                        color = MochiTheme.colorScheme.onSurface,
                        fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = if (course.span >= 2) 2 else 1,
                    )
                    if (course.span >= 2 && course.classroom.isNotBlank()) {
                        Text(
                            course.classroom,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                            fontSize = 9.sp, maxLines = 1,
                        )
                    }
                    if (course.span >= 3 && course.teacher.isNotBlank()) {
                        Text(
                            course.teacher,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                            fontSize = 9.sp, maxLines = 1,
                        )
                    }
                }
            }
            if (adjusted) {
                Text(
                    "调",
                    Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp),
                    color = tint,
                    fontSize = 9.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private fun dayOfMonth(millis: Long): String {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    return (c.get(java.util.Calendar.MONTH) + 1).toString() + "/" + c.get(java.util.Calendar.DAY_OF_MONTH)
}
