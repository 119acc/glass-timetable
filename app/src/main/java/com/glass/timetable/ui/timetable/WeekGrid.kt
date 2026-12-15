package com.glass.timetable.ui.timetable

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.glass.timetable.data.GridStyle
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.CourseCancellation
import com.glass.timetable.data.entity.CourseReschedule
import com.glass.timetable.data.entity.Period
import ui.feice.mochi.effect.glass.LocalMochiGlassShadow
import ui.feice.mochi.theme.MochiTheme
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * 布局与交互方案参考（只借鉴结构，代码按本项目数据模型重写）：
 * - ShiGuangSchedule/shiguangschedule (Apache-2.0) ScheduleGrid.kt：单 Layout + 冲突分栏，
 *   长按抬起课程块 → 拖动 body 改星期/节次、拖上下手柄改起止节次，测量与摆放都在 Layout 里算偏移；
 * - 6lanshen-dongye/MySchedule (MIT) ScheduleScreen.kt：name@location、一次翻一周。
 * 样式参数来自 GridStyle（对应拾光 ScheduleGridStyle）。
 */

/** 拖拽状态：0 空闲，1 移动整块，2 拖上边，3 拖下边 */
private const val DRAG_NONE = 0
private const val DRAG_BODY = 1
private const val DRAG_TOP = 2
private const val DRAG_BOTTOM = 3

/** 课程块的玻璃不要外投影（见 WeekGrid 里 CompositionLocalProvider 处的说明）。
 *  必须是常量 lambda：每次重组新建一个，局部变量的值就变了，读取方会跟着重组。 */
private val NoGlassShadowFade: () -> Float = { 0f }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeekPager(
    courses: List<Course>,
    periods: List<Period>,
    pagerState: PagerState,
    semesterStart: Long,
    style: GridStyle,
    isDark: Boolean,
    onCellClick: (weekday: Int, period: Int) -> Unit,
    onCourseClick: (Course) -> Unit,
    onCourseMoved: (course: Course, weekday: Int, start: Int, end: Int, adjusted: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    cancellations: List<CourseCancellation> = emptyList(),
    reschedules: List<CourseReschedule> = emptyList(),
) {
    // 每次重组都扫一遍 courses 求 max 是 O(n)，滑动时 pager 页内容会反复组合，白算
    val maxPeriod = remember(periods, courses) {
        max(
            periods.maxOfOrNull { it.number } ?: 10,
            courses.maxOfOrNull { it.endPeriod } ?: 10,
        ).coerceAtLeast(1)
    }
    // 停课 / 调课按周切分一次就够了：原来放在 page lambda 里，每次重组每个页面都重新
    // filter + map + toSet 三遍，滑动时这些分配全落在主线程上。
    val canceledByWeek = remember(cancellations) {
        cancellations.groupBy({ it.week }, { it.courseId })
            .mapValues { it.value.toSet() }
    }
    val reschedulesByWeek = remember(reschedules) { reschedules.groupBy { it.week } }
    // 翻周交给 Pager，长按抬起后的拖动由 WeekGrid 自己 consume 掉，两者互不干扰
    HorizontalPager(
        state = pagerState,
        modifier = modifier
            .fillMaxWidth()
            .height(style.headerHeight.dp + style.cellHeight.dp * maxPeriod),
        beyondViewportPageCount = 1,
        flingBehavior = PagerDefaults.flingBehavior(
            state = pagerState,
            pagerSnapDistance = PagerSnapDistance.atMost(1),
        ),
    ) { page ->
        ProvideCourseTextMeasurer {
            WeekGrid(
                courses = courses,
                periods = periods,
                week = page + 1,
                semesterStart = semesterStart,
                style = style,
                isDark = isDark,
                onCellClick = onCellClick,
                onCourseClick = onCourseClick,
                onCourseMoved = onCourseMoved,
                canceledCourseIds = canceledByWeek[page + 1] ?: emptySet(),
                reschedules = reschedulesByWeek[page + 1] ?: emptyList(),
            )
        }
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
    style: GridStyle,
    isDark: Boolean,
    onCellClick: (weekday: Int, period: Int) -> Unit,
    onCourseClick: (Course) -> Unit,
    onCourseMoved: (course: Course, weekday: Int, start: Int, end: Int, adjusted: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    canceledCourseIds: Set<Long> = emptySet(),
    reschedules: List<CourseReschedule> = emptyList(),
) {
    val days = style.displayDays
    val dayCount = days.size
    val maxPeriod = remember(periods, courses) {
        max(
            periods.maxOfOrNull { it.number } ?: 10,
            courses.maxOfOrNull { it.endPeriod } ?: 10,
        ).coerceAtLeast(1)
    }
    // 节次表按 number 建索引：原来时间列和每个课程块都线性 firstOrNull 一遍
    val periodByNumber = remember(periods) { periods.associateBy { it.number } }

    val adjustByCourse = remember(reschedules) { reschedules.associateBy { it.courseId } }
    val visible = remember(courses, week, canceledCourseIds, adjustByCourse) {
        courses.filter { it.occursInWeek(week) && it.id !in canceledCourseIds }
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
    }
    // 只依赖内容（data class equals），拖动时 dragDX/dragDY 变化不会触发重算
    val blocks = remember(visible, days) { buildBlocks(visible, days) }

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val cellPx = with(density) { style.cellHeight.dp.toPx() }

    var gridWidth by remember { mutableIntStateOf(0) }
    var liftedId by remember { mutableStateOf<Long?>(null) }
    var dragMode by remember { mutableIntStateOf(DRAG_NONE) }
    var dragDX by remember { mutableFloatStateOf(0f) }
    var dragDY by remember { mutableFloatStateOf(0f) }

    fun resetDrag() {
        liftedId = null
        dragMode = DRAG_NONE
        dragDX = 0f
        dragDY = 0f
    }

    // 换周 / 换数据时清掉抬起态，避免上一页的漂浮块留在新周
    LaunchedEffect(week) { resetDrag() }

    val pageColor = style.pageTextColor?.let { Color(it) } ?: MochiTheme.colorScheme.onSurface
    val subColor = style.pageTextColor?.let { Color(it).copy(alpha = 0.62f) } ?: MochiTheme.colorScheme.onSurfaceVariant
    val gridColor = subColor.copy(alpha = 0.40f)
    val todayStart = WeekUtils.startOfDay(System.currentTimeMillis())
    // 虚线样式每帧重画都新建一次 PathEffect 会持续产生垃圾，提到 remember 里
    val rowDash = remember { PathEffect.dashPathEffect(floatArrayOf(9f, 9f), 0f) }

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(style.headerHeight.dp)) {
            if (style.timeColumn) Box(Modifier.width(style.timeColumnWidth.dp))
            days.forEach { wd ->
                val dayMillis = WeekUtils.weekMonday(semesterStart, week) + (wd - 1).toLong() * 86_400_000L
                val isToday = WeekUtils.startOfDay(dayMillis) == todayStart
                Column(
                    Modifier
                        .weight(1f)
                        .height(style.headerHeight.dp)
                        .padding(top = 4.dp, start = 1.dp, end = 1.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isToday) MochiTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        WeekUtils.dayName(wd),
                        color = if (isToday) MochiTheme.colorScheme.primary else pageColor,
                        fontSize = 12.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    )
                    if (style.showDate) {
                        Text(
                            dayOfMonth(dayMillis),
                            color = if (isToday) MochiTheme.colorScheme.primary else subColor,
                            fontSize = 10.sp,
                        )
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().height(style.cellHeight.dp * maxPeriod)) {
            if (style.timeColumn) {
                Column(Modifier.width(style.timeColumnWidth.dp)) {
                    for (p in 1..maxPeriod) {
                        val period = periodByNumber[p]
                        Column(Modifier.height(style.cellHeight.dp).padding(start = 6.dp, top = 5.dp)) {
                            Text(p.toString(), color = pageColor, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 15.sp)
                            if (style.sectionTime) {
                                Text(period?.startTime.orEmpty(), color = subColor, fontSize = 9.sp, lineHeight = 11.sp)
                                Text(period?.endTime.orEmpty(), color = subColor.copy(alpha = 0.7f), fontSize = 9.sp, lineHeight = 11.sp)
                            }
                        }
                    }
                }
            }

            Box(
                Modifier
                    .weight(1f)
                    .height(style.cellHeight.dp * maxPeriod)
                    .onSizeChanged { gridWidth = it.width }
                    // 点空格加课：不挂 per-cell clickable —— clickable 会消费 down，
                    // 把内嵌 HorizontalPager 的横向拖拽一起挡掉（翻周卡住的根因）。
                    // 这里改成根级手动 tap 检测：不 consume 任何事件，只有「没超 slop 的轻点」
                    // 才回调；一旦位移超 slop 就放手，把手势让给 Pager 翻周。
                    .pointerInput(dayCount, maxPeriod, blocks) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val slop = viewConfiguration.touchSlop
                            var moved = false
                            var up: PointerInputChange? = null
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) { up = ch; break }
                                if (kotlin.math.abs(ch.position.x - down.position.x) > slop ||
                                    kotlin.math.abs(ch.position.y - down.position.y) > slop
                                ) moved = true
                            }
                            if (moved) return@awaitEachGesture
                            val u = up ?: return@awaitEachGesture
                            val dw = size.width / dayCount.toFloat()
                            val col = (u.position.x / dw).toInt().coerceIn(0, dayCount - 1)
                            val period = (u.position.y / cellPx).toInt().coerceIn(1, maxPeriod)
                            val occupied = blocks.any { b ->
                                val bc = days.indexOf(b.day)
                                if (bc < 0) return@any false
                                val x0 = bc * dw
                                val y0 = (b.start - 1) * cellPx
                                u.position.x >= x0 && u.position.x <= x0 + dw &&
                                    u.position.y >= y0 && u.position.y <= y0 + b.span * cellPx
                            }
                            if (!occupied) onCellClick(days[col], period)
                        }
                    }
                    .then(
                        if (style.gridLines) {
                            Modifier.drawBehind {
                                val dayWidth = size.width / dayCount
                                val rowPx = style.cellHeight.dp.toPx()
                                for (j in 0..dayCount) {
                                    val x = j * dayWidth
                                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                                }
                                val dash = rowDash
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
                        Row(Modifier.fillMaxWidth().height(style.cellHeight.dp)) {
                            days.forEach { wd ->
                                Box(
                                    Modifier.weight(1f).height(style.cellHeight.dp)
                                )
                            }
                        }
                    }
                }
                Layout(
                    content = {
                        // 课程块的玻璃不要外投影。
                        // 投影不是一个「画不画」的小开关：它算进 LiquidFrame 的 reach 里，
                        // 决定这块玻璃的取样层 / 金字塔 / 面色层 / 收尾层各自要向外扩多少 ——
                        // 也就是说每块玻璃的 6~7 张离屏纹理都跟它一起变大，填充率和显存一起涨。
                        // 而课程块是贴在网格上的，本来就看不出投影（截图里块边缘是干净的）。
                        // 这里给 0，块的玻璃范围收窄一圈 —— 一屏十几块，省的是整屏的填充率。
                        CompositionLocalProvider(LocalMochiGlassShadow provides NoGlassShadowFade) {
                            blocks.forEach { block ->
                                // 按课程 id 保留节点：翻周时同一门课的块不重建，入场动画不重放；
                                // 只有新增的块（新 id）才走一遍淡入上浮。
                                key(block.course.id) {
                                    val enter = remember(block.course.id) { Animatable(0f) }
                                    LaunchedEffect(block.course.id) {
                                        enter.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
                                    }
                                val lifted = liftedId == block.course.id
                                val span = block.span
                                val startTime = periodByNumber[block.start]?.startTime
                                Box(
                                    Modifier
                                        .zIndex(if (lifted) 2f else 0f)
                                        // 入场只动图层透明度 + 纵向位移，不改布局尺寸，
                                        // 不会触发玻璃采样层重排。
                                        .graphicsLayer {
                                            alpha = enter.value
                                            translationY = (1f - enter.value) * with(density) { 8.dp.toPx() }
                                        }
                                        .padding(style.outerPad.dp)
                                        .then(
                                            if (lifted) {
                                                Modifier.shadow(10.dp, RoundedCornerShape(style.corner.dp), clip = false)
                                            } else {
                                                Modifier
                                            },
                                        )
                                    .pointerInput(block.course.id, block.start, block.span, style.cellHeight) {
                                        // 不拆成「点击 / 长按 / 拖动」三个 detector：
                                        // 长按成功后在同一手势流里接管拖动，Pager 才抢不走横向位移。
                                        val slop = viewConfiguration.touchSlop
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            // 已经抬起的块不用再等长按，直接可拖；再点一次收回
                                            val alreadyLifted = liftedId == block.course.id
                                            // 已抬起时，上下 18dp 留给缩放手柄，整块拖动不在这里抢事件
                                            val edge = 18.dp.toPx()
                                            if (alreadyLifted && (down.position.y < edge || down.position.y > size.height - edge)) {
                                                return@awaitEachGesture
                                            }
                                            val hold = if (alreadyLifted) down else awaitLongPressOrCancellation(down.id)
                                            if (hold == null) {
                                                val up = currentEvent.changes.firstOrNull { it.id == down.id }
                                                if (up != null && up.changedToUp()) onCourseClick(block.course)
                                                return@awaitEachGesture
                                            }
                                            if (!alreadyLifted) {
                                                liftedId = block.course.id
                                                dragMode = DRAG_NONE
                                                dragDX = 0f
                                                dragDY = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }

                                            var accX = 0f
                                            var accY = 0f
                                            var moving = false
                                            val dayW = gridWidth / dayCount.toFloat()
                                            val col = days.indexOf(block.day).coerceAtLeast(0)
                                            val maxStart = (maxPeriod - span + 1).coerceAtLeast(1)
                                            // 长按已成立，这个手势就归课程块：每个事件都 consume，把 Pager 饿死。
                                            // 若只在超 slop 后才 consume，Pager 会先吃掉那 8dp 位移并接管滚动。
                                            // 位移用 IgnoreConsumed 读，即使被别的节点消费也能拿到真实值。
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == hold.id } ?: break
                                                accX += change.positionChangeIgnoreConsumed().x
                                                accY += change.positionChangeIgnoreConsumed().y
                                                change.consume()
                                                if (!change.pressed) break
                                                if (!moving && (accX * accX + accY * accY) > slop * slop) moving = true
                                                if (moving) {
                                                    dragMode = DRAG_BODY
                                                    dragDX = if (dayW > 0f) {
                                                        accX.coerceIn(-col * dayW, (days.lastIndex - col) * dayW)
                                                    } else {
                                                        accX
                                                    }
                                                    dragDY = accY.coerceIn(
                                                        -(block.start - 1) * cellPx,
                                                        (maxStart - block.start) * cellPx,
                                                    )
                                                }
                                            }
                                            if (moving && dayW > 0f) {
                                                val dCol = (dragDX / dayW).roundToInt()
                                                val dRow = (dragDY / cellPx).roundToInt()
                                                val newCol = (col + dCol).coerceIn(0, days.lastIndex)
                                                val newStart = (block.start + dRow).coerceIn(1, maxStart)
                                                if (newCol != col || newStart != block.start) {
                                                    onCourseMoved(
                                                        block.course,
                                                        days[newCol],
                                                        newStart,
                                                        newStart + span - 1,
                                                        block.adjusted,
                                                    )
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                            // 拖动结束或「已抬起时又点一下」才收回；单纯长按则保持抬起，方便接着拉手柄
                                            if (moving || alreadyLifted) resetDrag()
                                        }
                                    },
                            ) {
                                CourseBlockSurface(
                                    course = block.course,
                                    style = style,
                                    isDark = isDark,
                                    span = span,
                                    adjusted = block.adjusted,
                                    lifted = lifted,
                                    startTime = startTime,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (lifted) {
                                    ResizeHandle(
                                        modifier = Modifier.align(Alignment.TopCenter),
                                        onStart = {
                                            dragMode = DRAG_TOP
                                            dragDY = 0f
                                        },
                                        onDrag = { dy -> dragDY += dy },
                                        onEnd = {
                                            val dRow = (dragDY / cellPx).roundToInt()
                                            val newStart = (block.start + dRow).coerceIn(1, block.start + span - 1)
                                            if (newStart != block.start) {
                                                onCourseMoved(
                                                    block.course,
                                                    block.day,
                                                    newStart,
                                                    block.start + span - 1,
                                                    block.adjusted,
                                                )
                                            }
                                            resetDrag()
                                        },
                                        onCancel = { resetDrag() },
                                    )
                                    ResizeHandle(
                                        modifier = Modifier.align(Alignment.BottomCenter),
                                        onStart = {
                                            dragMode = DRAG_BOTTOM
                                            dragDY = 0f
                                        },
                                        onDrag = { dy -> dragDY += dy },
                                        onEnd = {
                                            val dRow = (dragDY / cellPx).roundToInt()
                                            val newEnd = (block.start + span - 1 + dRow).coerceIn(block.start, maxPeriod)
                                            if (newEnd != block.start + span - 1) {
                                                onCourseMoved(block.course, block.day, block.start, newEnd, block.adjusted)
                                            }
                                            resetDrag()
                                        },
                                        onCancel = { resetDrag() },
                                    )
                                }
                                }
                                }
                            }
                        }
                    },
                ) { measurables, constraints ->
                    val dayWidth = constraints.maxWidth / dayCount.toFloat()
                    val minHeight = (cellPx * 0.6f).toInt()
                    // 拖上边时底端固定，顶端夹在网格内，避免拉出表头
                    fun topEdge(block: GridBlock): Float {
                        val bottom = cellPx * (block.start + block.span - 1)
                        return (cellPx * (block.start - 1) + dragDY).coerceIn(0f, bottom - minHeight)
                    }
                    val placeables = measurables.mapIndexed { index, measurable ->
                        val block = blocks[index]
                        val lifted = liftedId == block.course.id
                        val h = when {
                            lifted && dragMode == DRAG_TOP -> {
                                cellPx * (block.start + block.span - 1) - topEdge(block)
                            }
                            lifted && dragMode == DRAG_BOTTOM -> {
                                val maxH = (maxPeriod - block.start + 1) * cellPx
                                (cellPx * block.span + dragDY).coerceIn(minHeight.toFloat(), maxH)
                            }
                            else -> cellPx * block.span
                        }.toInt()
                        measurable.measure(
                            Constraints.fixed(
                                width = (dayWidth / block.subCount).toInt(),
                                height = h,
                            ),
                        )
                    }
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeables.forEachIndexed { index, placeable ->
                            val block = blocks[index]
                            val lifted = liftedId == block.course.id
                            val col = days.indexOf(block.day).coerceAtLeast(0)
                            var x = col * dayWidth + block.subIndex * dayWidth / block.subCount
                            var y = cellPx * (block.start - 1)
                            if (lifted && dragMode == DRAG_BODY) {
                                x += dragDX
                                y += dragDY
                            } else if (lifted && dragMode == DRAG_TOP) {
                                y = topEdge(block)
                            }
                            placeable.placeRelative(x.toInt(), y.toInt())
                        }
                    }
                }
            }
        }
    }
}

/** 抬起后上下两条小握把，拖动即改起止节次 */
@Composable
private fun ResizeHandle(
    modifier: Modifier = Modifier,
    onStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onEnd: () -> Unit,
    onCancel: () -> Unit,
) {
    // 回调要跟随重组更新，否则拖过一次后手柄仍按旧的起止节次算基准
    val callbacks = rememberUpdatedState(Triple(onStart, onDrag, onEnd))
    val cancel = rememberUpdatedState(onCancel)
    Box(
        modifier
            .widthIn(min = 44.dp)
            .height(16.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { callbacks.value.first() },
                    onDragEnd = { callbacks.value.third() },
                    onDragCancel = { cancel.value() },
                ) { change, drag ->
                    change.consume()
                    callbacks.value.second(drag.y)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(22.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MochiTheme.colorScheme.primary),
        )
    }
}

private fun dayOfMonth(millis: Long): String {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    return (c.get(java.util.Calendar.MONTH) + 1).toString() + "/" + c.get(java.util.Calendar.DAY_OF_MONTH)
}
