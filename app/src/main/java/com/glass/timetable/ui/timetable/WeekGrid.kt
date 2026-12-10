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
import androidx.compose.ui.graphics.lerp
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
 * 布局方案参考：
 * - ShiGuangSchedule/shiguangschedule (Apache-2.0) ScheduleGrid.kt：单个 Layout + 冲突分栏
 * - 6lanshen-dongye/MySchedule (MIT) ScheduleScreen.kt：name@location、起止时间、一次翻一周
 * 个性化参数（5/7 天、起始日、时间列、网格线、字号、内容样式、配色）按拾光的课表配置思路落实。
 */

private val TimeColumnWidth = 46.dp
private val HeaderHeight = 40.dp
private val DefaultCellHeight = 62.dp
private val DefaultBlockCorner = 10.dp
private val DefaultBlockGap = 3.dp

/** 一周实际显示的星期，1=周一 .. 7=周日；顺序即列顺序 */
private val AllDays = (1..7).toList()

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
    displayDays: List<Int> = AllDays,
    cellHeight: Dp = DefaultCellHeight,
    blockCorner: Dp = DefaultBlockCorner,
    blockGap: Dp = DefaultBlockGap,
    blockAlpha: Float = 1f,
    showTimeColumn: Boolean = true,
    showGridLines: Boolean = true,
    fontScale: Float = 1f,
    contentStyle: Int = 1,
    colorMode: Int = 0,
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
            displayDays = displayDays,
            cellHeight = cellHeight,
            blockCorner = blockCorner,
            blockGap = blockGap,
            blockAlpha = blockAlpha,
            showTimeColumn = showTimeColumn,
            showGridLines = showGridLines,
            fontScale = fontScale,
            contentStyle = contentStyle,
            colorMode = colorMode,
            showClassroom = showClassroom,
            showTeacher = showTeacher,
        )
    }
}

private data class GridBlock(
    val course: Course,
    val day: Int,
    val start: Int,
    val span: Int,
    val subIndex: Int = 0,
    val subCount: Int = 1,
    val adjusted: Boolean = false,
)

/** 只处理当前显示的星期；重叠课程按传递闭包分栏 */
private fun buildBlocks(
    visible: List<Pair<Course, Boolean>>,
    displayDays: List<Int>,
): List<GridBlock> {
    val shown = visible.filter { it.first.weekday in displayDays }
    val blocks = shown.map { (course, adjusted) ->
        GridBlock(course, course.weekday, course.startPeriod, course.span, adjusted = adjusted)
    }
    val result = mutableListOf<GridBlock>()
    for (day in displayDays) {
        val dayBlocks = blocks.filter { it.day == day }.sortedWith(compareBy<GridBlock> { it.start }.thenBy { -it.span })
        if (dayBlocks.isEmpty()) continue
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
            result += block.copy(subIndex = cluster.indexOf(i).coerceAtLeast(0), subCount = cluster.size)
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
    displayDays: List<Int> = AllDays,
    cellHeight: Dp = DefaultCellHeight,
    blockCorner: Dp = DefaultBlockCorner,
    blockGap: Dp = DefaultBlockGap,
    blockAlpha: Float = 1f,
    showTimeColumn: Boolean = true,
    showGridLines: Boolean = true,
    fontScale: Float = 1f,
    contentStyle: Int = 1,
    colorMode: Int = 0,
    showClassroom: Boolean = true,
    showTeacher: Boolean = true,
) {
    val days = displayDays.ifEmpty { AllDays }
    val dayCount = days.size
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
    val blocks = buildBlocks(visible, days)
    val gridColor = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f)
    val todayStart = WeekUtils.startOfDay(System.currentTimeMillis())

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(HeaderHeight)) {
            if (showTimeColumn) Box(Modifier.width(TimeColumnWidth))
            days.forEach { wd ->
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
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth().height(cellHeight * maxPeriod)) {
            if (showTimeColumn) {
                Column(Modifier.width(TimeColumnWidth)) {
                    for (p in 1..maxPeriod) {
                        val period = periods.firstOrNull { it.number == p }
                        Column(Modifier.height(cellHeight).padding(start = 6.dp, top = 5.dp)) {
                            Text(p.toString(), color = MochiTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 15.sp)
                            Text(period?.startTime.orEmpty(), color = MochiTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, lineHeight = 11.sp)
                            Text(period?.endTime.orEmpty(), color = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), fontSize = 9.sp, lineHeight = 11.sp)
                        }
                    }
                }
            }

            Box(
                Modifier
                    .weight(1f)
                    .height(cellHeight * maxPeriod)
                    .then(
                        if (showGridLines) {
                            Modifier.drawBehind {
                                val dayWidth = size.width / dayCount
                                val rowPx = cellHeight.toPx()
                                for (j in 0..dayCount) {
                                    val x = j * dayWidth
                                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                                }
                                val dash = PathEffect.dashPathEffect(floatArrayOf(9f, 9f), 0f)
                                for (i in 1..maxPeriod) {
                                    val y = i * rowPx
                                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f, pathEffect = dash)
                                }
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Column {
                    for (p in 1..maxPeriod) {
                        Row(Modifier.fillMaxWidth().height(cellHeight)) {
                            days.forEach { wd ->
                                Box(Modifier.weight(1f).height(cellHeight).clickable { onCellClick(wd, p) })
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
                                fontScale = fontScale,
                                contentStyle = contentStyle,
                                colorMode = colorMode,
                                showClassroom = showClassroom,
                                showTeacher = showTeacher,
                                onClick = { onCourseClick(block.course) },
                            )
                        }
                    },
                ) { measurables, constraints ->
                    val dayWidth = constraints.maxWidth / dayCount.toFloat()
                    val placeables = measurables.mapIndexed { index, measurable ->
                        val block = blocks[index]
                        measurable.measure(
                            Constraints.fixed(
                                width = (dayWidth / block.subCount).toInt(),
                                height = (cellHeight * block.span).toPx().toInt(),
                            ),
                        )
                    }
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeables.forEachIndexed { index, placeable ->
                            val block = blocks[index]
                            val col = days.indexOf(block.day).coerceAtLeast(0)
                            placeable.placeRelative(
                                x = (col * dayWidth + block.subIndex * dayWidth / block.subCount).toInt(),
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
    fontScale: Float,
    contentStyle: Int,
    colorMode: Int,
    showClassroom: Boolean,
    showTeacher: Boolean,
    onClick: () -> Unit,
) {
    val rawTint = if (course.color != 0) Color(course.color) else MochiTheme.colorScheme.primary
    val tint = when (colorMode) {
        1 -> lerp(rawTint, MochiTheme.colorScheme.surface, 0.45f)
        3 -> MochiTheme.colorScheme.primary
        else -> rawTint
    }
    val vivid = colorMode == 2
    val a = alpha * if (vivid) 1.25f else if (colorMode == 1) 0.8f else 1f
    val shape = RoundedCornerShape(corner)
    val s = fontScale.coerceIn(0.8f, 1.3f)

    Box(
        Modifier
            .padding(gap)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        tint.copy(alpha = (0.42f * a).coerceAtMost(1f)),
                        tint.copy(alpha = (0.26f * a).coerceAtMost(1f)),
                    ),
                ),
            )
            .border(1.dp, tint.copy(alpha = (0.55f * a).coerceAtMost(1f)), shape)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(tint.copy(alpha = a.coerceAtMost(1f))))
        Column(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 4.dp)) {
            val title = when {
                contentStyle == 0 -> course.name
                !showClassroom || course.classroom.isBlank() -> course.name
                else -> "${course.name}@${course.classroom}"
            }
            Text(
                title,
                color = MochiTheme.colorScheme.onSurface,
                fontSize = (if (span <= 1) 10f * s else 11f * s).sp,
                lineHeight = (if (span <= 1) 12f * s else 14f * s).sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = if (contentStyle == 2) 4 else if (span <= 1) 2 else 8,
                overflow = TextOverflow.Ellipsis,
            )
            if (contentStyle == 2 && showClassroom && course.classroom.isNotBlank()) {
                Text(course.classroom, color = MochiTheme.colorScheme.onSurfaceVariant, fontSize = (9f * s).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (showTeacher && contentStyle > 0 && span >= 2 && course.teacher.isNotBlank()) {
                Text(course.teacher, color = MochiTheme.colorScheme.onSurfaceVariant, fontSize = (9f * s).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (contentStyle == 2 && span >= 3) {
                Text(course.weeksLabel(), color = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f), fontSize = (8f * s).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (adjusted) {
            Text("调", Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp), color = tint, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun dayOfMonth(millis: Long): String {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    return (c.get(java.util.Calendar.MONTH) + 1).toString() + "/" + c.get(java.util.Calendar.DAY_OF_MONTH)
}
