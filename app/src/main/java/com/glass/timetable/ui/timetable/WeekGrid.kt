package com.glass.timetable.ui.timetable

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.CourseCancellation
import com.glass.timetable.data.entity.CourseReschedule
import com.glass.timetable.data.entity.Period
import ui.feice.mochi.theme.MochiTheme
import kotlin.math.max

/*
 * 布局方案参考（只借鉴成熟做法，代码按本项目数据模型重写）：
 * - ShiGuangSchedule/shiguangschedule (Apache-2.0) ScheduleGrid.kt：
 *   单个 Layout 摆放课程块 + drawBehind 画网格线 + 冲突块分栏；
 * - 6lanshen-dongye/MySchedule (MIT) ScheduleScreen.kt：
 *   课程块显示「课程名@教室」、节次列显示起止时间、整周滑动一次只翻一周。
 *
 * 之前的实现是「每个格子一个 Box + offset 绝对定位」，改课程位置要手算像素，
 * 课程冲突直接互相盖住，节次列也没有结束时间。这里换成上面两套项目验证过的结构。
 */

private val TimeColumnWidth = 46.dp
private val HeaderHeight = 40.dp
private val DefaultCellHeight = 62.dp
private val DefaultBlockCorner = 10.dp
private val DefaultBlockGap = 3.dp
private val DayCount = 7

/** 周课表分页容器：左右滑动切换周，一次只翻一周。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeekPager(
    courses: List<Course>,
    periods: List<Period>,
    pagerState: PagerState,
    semesterStart: Long,
    onCellClick: (weekday: Int, period: Int) -> Unit,
    onCourseClick: (Course) -> Unit,
    modifier: Modifier = Modifier,
    cancellations: List<CourseCancellation> = emptyList(),
    reschedules: List<CourseReschedule> = emptyList(),
    cellHeight: Dp = DefaultCellHeight,
    blockCorner: Dp = DefaultBlockCorner,
    blockGap: Dp = DefaultBlockGap,
    blockAlpha: Float = 1f,
    showClassroom: Boolean = true,
    showTeacher: Boolean = true,
) {
    val maxPeriod = max(
        periods.maxOfOrNull { it.number } ?: 10,
        courses.maxOfOrNull { it.endPeriod } ?: 10,
    ).coerceAtLeast(1)
    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxWidth().height(HeaderHeight + cellHeight * maxPeriod),
        beyondViewportPageCount = 1,
        // 一次手势最多翻一周，避免快速一划跨好几周找不到位置
        flingBehavior = PagerDefaults.flingBehavior(
            state = pagerState,
            pagerSnapDistance = PagerSnapDistance.atMost(1),
        ),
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
            cellHeight = cellHeight,
            blockCorner = blockCorner,
            blockGap = blockGap,
            blockAlpha = blockAlpha,
            showClassroom = showClassroom,
            showTeacher = showTeacher,
        )
    }
}

/** 一节课程在网格里的最终位置；subIndex/subCount 用来把重叠课程并排显示 */
private data class GridBlock(
    val course: Course,
    val day: Int,
    val start: Int,
    val span: Int,
    val subIndex: Int = 0,
    val subCount: Int = 1,
    val adjusted: Boolean = false,
)

/** 把这一周的课程转成网格块，并按重叠关系分栏（拾光的做法）。 */
private fun buildBlocks(
    visible: List<Pair<Course, Boolean>>,
): List<GridBlock> {
    val blocks = visible.map { (course, adjusted) ->
        GridBlock(
            course = course,
            day = course.weekday,
            start = course.startPeriod,
            span = course.span,
            adjusted = adjusted,
        )
    }
    val result = mutableListOf<GridBlock>()
    for (day in 1..DayCount) {
        val dayBlocks = blocks.filter { it.day == day }.sortedWith(compareBy<GridBlock> { it.start }.thenBy { -it.span })
        if (dayBlocks.isEmpty()) continue
        // 传递闭包求重叠簇：同一簇里的课程并排，互不重叠的仍占满整格
        val clusters = dayBlocks.indices.map { i ->
            val cluster = mutableSetOf(i)
            var changed = true
            while (changed) {
                changed = false
                for (j in dayBlocks.indices) {
                    if (j in cluster) continue
                    val overlaps = cluster.any { k ->
                        val a = dayBlocks[k]
                        val b = dayBlocks[j]
                        a.start <= b.start + b.span - 1 && b.start <= a.start + a.span - 1
                    }
                    if (overlaps) {
                        cluster += j
                        changed = true
                    }
                }
            }
            cluster.toList().sorted()
        }
        dayBlocks.forEachIndexed { i, block ->
            val cluster = clusters[i]
            result += block.copy(
                subIndex = cluster.indexOf(i).coerceAtLeast(0),
                subCount = cluster.size,
            )
        }
    }
    return result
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
    cellHeight: Dp = DefaultCellHeight,
    blockCorner: Dp = DefaultBlockCorner,
    blockGap: Dp = DefaultBlockGap,
    blockAlpha: Float = 1f,
    showClassroom: Boolean = true,
    showTeacher: Boolean = true,
) {
    val maxPeriod = max(
        periods.maxOfOrNull { it.number } ?: 10,
        courses.maxOfOrNull { it.endPeriod } ?: 10,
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
    val blocks = buildBlocks(visible)
    val gridColor = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f)
    val todayStart = WeekUtils.startOfDay(System.currentTimeMillis())

    Column(modifier.fillMaxWidth()) {
        // ── 星期表头 ──
        Row(Modifier.fillMaxWidth().height(HeaderHeight)) {
            Box(Modifier.width(TimeColumnWidth))
            for (wd in 1..DayCount) {
                val dayMillis = WeekUtils.weekMonday(semesterStart, week) + (wd - 1).toLong() * 86_400_000L
                val isToday = WeekUtils.startOfDay(dayMillis) == todayStart
                Column(
                    Modifier
                        .weight(1f)
                        .height(HeaderHeight)
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isToday) MochiTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        WeekUtils.dayName(wd),
                        color = if (isToday) MochiTheme.colorScheme.primary else MochiTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    )
                    Text(
                        dayOfMonth(dayMillis),
                        color = if (isToday) MochiTheme.colorScheme.primary else MochiTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp,
                        fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }

        // ── 网格：节次列 + 一个 Layout 摆所有课程块 ──
        Row(Modifier.fillMaxWidth().height(cellHeight * maxPeriod)) {
            // 节次列：显示节号 + 起止时间
            Column(Modifier.width(TimeColumnWidth)) {
                for (p in 1..maxPeriod) {
                    val period = periods.firstOrNull { it.number == p }
                    Column(
                        Modifier
                            .height(cellHeight)
                            .padding(start = 6.dp, top = 5.dp),
                    ) {
                        Text(
                            p.toString(),
                            color = MochiTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 15.sp,
                        )
                        Text(
                            period?.startTime.orEmpty(),
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                        )
                        Text(
                            period?.endTime.orEmpty(),
                            color = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                        )
                    }
                }
            }

            Box(
                Modifier
                    .weight(1f)
                    .height(cellHeight * maxPeriod)
                    .drawBehind {
                        val dayWidth = size.width / DayCount
                        // 竖向实线（含最左、最右）
                        for (j in 0..DayCount) {
                            val x = j * dayWidth
                            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        }
                        // 横向虚线
                        val dash = PathEffect.dashPathEffect(floatArrayOf(9f, 9f), 0f)
                        for (i in 1..maxPeriod) {
                            val y = i * cellHeight.toPx()
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f, pathEffect = dash)
                        }
                    },
            ) {
                // 空格点击层：只放点击盒，不画任何东西。放在课程块下面，
                // 点到课程时由上面的卡片消费，点到空白才落到这一层。
                Column {
                    for (p in 1..maxPeriod) {
                        Row(Modifier.fillMaxWidth().height(cellHeight)) {
                            for (wd in 1..DayCount) {
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(cellHeight)
                                        .clickable { onCellClick(wd, p) },
                                )
                            }
                        }
                    }
                }
                Layout(
                    content = {
                        blocks.forEach { block ->
                            CourseBlock(
                                course = block.course,
                                adjusted = block.adjusted,
                                span = block.span,
                                corner = blockCorner,
                                gap = blockGap,
                                alpha = blockAlpha,
                                showClassroom = showClassroom,
                                showTeacher = showTeacher,
                                onClick = { onCourseClick(block.course) },
                            )
                        }
                    },
                ) { measurables, constraints ->
                    val dayWidth = constraints.maxWidth / DayCount.toFloat()
                    val placeables = measurables.mapIndexed { index, measurable ->
                        val block = blocks[index]
                        measurable.measure(
                            Constraints.fixed(
                                width = (dayWidth / block.subCount).toInt(),
                                height = (cellHeight * block.span).toPx().toInt(),
                            )
                        )
                    }
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeables.forEachIndexed { index, placeable ->
                            val block = blocks[index]
                            placeable.placeRelative(
                                x = ((block.day - 1) * dayWidth + block.subIndex * dayWidth / block.subCount).toInt(),
                                y = (cellHeight * (block.start - 1)).toPx().toInt(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseBlock(
    course: Course,
    adjusted: Boolean,
    span: Int,
    corner: Dp,
    gap: Dp,
    alpha: Float,
    showClassroom: Boolean,
    showTeacher: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (course.color != 0) Color(course.color) else MochiTheme.colorScheme.primary
    val shape = RoundedCornerShape(corner)
    Box(
        Modifier
            .padding(gap)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(tint.copy(alpha = 0.42f * alpha), tint.copy(alpha = 0.26f * alpha)),
                ),
            )
            .border(1.dp, tint.copy(alpha = 0.55f * alpha), shape)
            .clickable(onClick = onClick),
    ) {
        // 顶部色条：拾光 / MySchedule 都用一条实色把课程块从网格里立起来
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(tint.copy(alpha = alpha)),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 4.dp),
        ) {
            Text(
                text = if (!showClassroom || course.classroom.isBlank()) course.name else "${course.name}@${course.classroom}",
                color = MochiTheme.colorScheme.onSurface,
                fontSize = if (span <= 1) 10.sp else 11.sp,
                lineHeight = if (span <= 1) 12.sp else 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = if (span <= 1) 2 else 8,
                overflow = TextOverflow.Ellipsis,
            )
            if (showTeacher && span >= 2 && course.teacher.isNotBlank()) {
                Text(
                    course.teacher,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (adjusted) {
            Text(
                "调",
                Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp),
                color = tint,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun dayOfMonth(millis: Long): String {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    return (c.get(java.util.Calendar.MONTH) + 1).toString() + "/" + c.get(java.util.Calendar.DAY_OF_MONTH)
}
