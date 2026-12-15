package com.glass.timetable.ui.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.glass.timetable.data.CourseColors
import com.glass.timetable.data.GradeCalculator
import com.glass.timetable.data.GridStyle
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.ui.LocalTabPageActive
import com.glass.timetable.ui.components.AnimatedNumber
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.GlassSection
import com.glass.timetable.ui.components.GlassPanel
import com.glass.timetable.ui.components.rememberTodayStartMillis
import com.glass.timetable.viewmodel.TimetableViewModel
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme

/**
 * 统计页。
 *
 * 之前的版本是 6 张同尺寸小卡 + 一组柱子 + 两段列表，信息平铺、没有主次。
 * 现在按「先看结论，再看细节」排：
 * 1. 主卡：本周课时（大字）+ 与上周的差值 + 课程门数
 * 2. 一周分布：柱状图，今天高亮、柱顶带数值
 * 3. 课程构成：按课时占比的彩条 + 图例（颜色和课表里一致）
 * 4. 作业完成度：进度条
 * 5. 近期考试：倒计时列表
 * 6. 学业：GPA / 成绩记录
 */
@Composable
fun StatsScreen(vm: TimetableViewModel, onOpenSettings: () -> Unit, onOpenGrades: () -> Unit) {
    val courses by vm.courses.collectAsState()
    val homework by vm.homework.collectAsState()
    val exams by vm.exams.collectAsState()
    val grades by vm.grades.collectAsState()
    val cancellations by vm.cancellations.collectAsState()
    val reschedules by vm.reschedules.collectAsState()
    val currentWeek by vm.currentWeek.collectAsState()
    val semester by vm.activeSemester.collectAsState()
    val style by vm.settings.gridStyle.collectAsState()
    val scheme by vm.settings.gpaScheme.collectAsState()
    // 跨过零点后「今天高亮 / 考试倒计时」要跟着翻页，不能再读一次 currentTimeMillis 就定格
    val todayStart = rememberTodayStartMillis()

    val colors = MochiTheme.colorScheme
    val isDark = colors.isDark

    // 口径对齐课表网格 / 下一节课卡片：扣掉本周停课的课，应用本周调课（星期 / 节次 / 教室）。
    val canceledByWeek = remember(cancellations) {
        cancellations.groupBy({ it.week }, { it.courseId }).mapValues { it.value.toSet() }
    }
    val resByWeek = remember(reschedules) { reschedules.groupBy { it.week } }
    fun coursesOn(week: Int): List<Course> {
        val canceled = canceledByWeek[week].orEmpty()
        val resByCourse = resByWeek[week].orEmpty().associateBy { it.courseId }
        return courses.filter { it.occursInWeek(week) && it.id !in canceled }
            .map { base ->
                val adjust = resByCourse[base.id]
                if (adjust == null) base else base.copy(
                    weekday = adjust.weekday,
                    startPeriod = adjust.startPeriod,
                    endPeriod = adjust.endPeriod,
                    classroom = adjust.classroom.ifBlank { base.classroom },
                )
            }
    }

    val weekCourses = coursesOn(currentWeek)
    val weekHours = weekCourses.sumOf { it.span }
    val lastWeekHours = coursesOn(currentWeek - 1).sumOf { it.span }
    val distinctNames = courses.distinctBy { it.name }
    val totalCredits = distinctNames.sumOf { it.credits.toDouble() }
    val doneHw = homework.count { it.done }
    val gpa = GradeCalculator.weightedGpa(grades, scheme)
    val today = WeekUtils.weekdayOf(todayStart)
    val counts = (1..7).map { wd -> weekCourses.count { it.weekday == wd } }
    val todayIndex = (today - 1).coerceIn(0, 6)

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "统计",
        subtitle = semester?.name,
        actions = {
            MochiIconButton(onClick = onOpenSettings) {
                MochiIonicon("settings", tint = colors.onSurface)
            }
        },
    ) {
        // —— 主卡：本周课时 ——
        item {
            HeroCard(
                hours = weekHours,
                courseCount = weekCourses.distinctBy { it.name }.size,
                deltaVsLastWeek = weekHours - lastWeekHours,
                hasLastWeek = lastWeekHours > 0,
                week = currentWeek,
            )
        }

        // —— 一周分布 ——
        item {
            GlassSection(header = "一周分布", footer = "本周每天的课时数，今天高亮") {
                GlassListCard {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        if (weekCourses.isEmpty()) {
                            Text(
                                "本周还没有课程安排",
                                color = colors.onSurfaceVariant,
                                style = TextStyle(fontSize = 12.sp),
                            )
                        } else {
                            WeekdayBars(counts, todayIndex)
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                listOf("一", "二", "三", "四", "五", "六", "日").forEachIndexed { i, d ->
                                    Text(
                                        d,
                                        Modifier.weight(1f),
                                        color = if (i == todayIndex) colors.primary else colors.onSurfaceVariant,
                                        style = TextStyle(
                                            fontSize = 11.sp,
                                            fontWeight = if (i == todayIndex) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // —— 课程构成 ——
        item {
            val parts = remember(weekCourses) { compositionOf(weekCourses) }
            GlassSection(header = "课程构成", footer = "按本周课时占比，颜色与课表一致") {
                GlassListCard {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        if (parts.isEmpty()) {
                            Text(
                                "暂无可统计的课程",
                                color = colors.onSurfaceVariant,
                                style = TextStyle(fontSize = 12.sp),
                            )
                        } else {
                            CompositionBar(parts, style, isDark)
                            Spacer(Modifier.height(12.dp))
                            parts.forEach { part ->
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(CourseColors.displayTint(part.course, style, isDark, mono = colors.primary)),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        part.name,
                                        Modifier.weight(1f),
                                        color = colors.onSurface,
                                        style = TextStyle(fontSize = 13.sp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${part.hours} 节",
                                        color = colors.onSurfaceVariant,
                                        style = TextStyle(fontSize = 12.sp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // —— 作业与考试 ——
        item {
            GlassSection(header = "作业与考试") {
                GlassListCard {
                    HomeworkBlock(done = doneHw, total = homework.size)
                    val upcoming = exams
                        .filter { it.date >= todayStart }
                        .sortedBy { it.date }
                        .take(3)
                    if (upcoming.isEmpty()) {
                        MochiListRow("近期考试", value = "暂无")
                    } else {
                        upcoming.forEach { exam ->
                            val days = ((exam.date - todayStart) / 86_400_000L).toInt()
                            MochiListRow(
                                exam.title,
                                value = when (days) {
                                    0 -> "今天"
                                    1 -> "明天"
                                    else -> "$days 天后"
                                },
                                subtitle = WeekUtils.dateText(exam.date),
                            )
                        }
                    }
                }
            }
        }

        // —— 学业 ——
        item {
            GlassSection(header = "学业", footer = "共 ${courses.size} 条排课 · ${totalCredits.toInt()} 学分") {
                GlassListCard {
                    MochiListRow(
                        "GPA（${scheme.label}）",
                        value = "%.2f".format(gpa),
                        subtitle = "按学分加权计算",
                        chevron = true,
                        onClick = onOpenGrades,
                    )
                    MochiListRow(
                        "成绩记录",
                        value = "${grades.size} 门",
                        chevron = true,
                        onClick = onOpenGrades,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(104.dp)) }
    }
}

/** 主卡：本周课时大字 + 环比 + 迷你分布 */
@Composable
private fun HeroCard(
    hours: Int,
    courseCount: Int,
    deltaVsLastWeek: Int,
    hasLastWeek: Boolean,
    week: Int,
) {
    val colors = MochiTheme.colorScheme
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        // 116dp 而不是 132dp：底下那排迷你柱已经删了（和「一周分布」是同一份数据，重复了两遍）
        Box(Modifier.fillMaxWidth().height(116.dp)) {
            GlassPanel(
                modifier = Modifier.fillMaxSize(),
                corner = 22.dp,
                tint = colors.primary.copy(alpha = 0.14f),
                fallback = colors.surface.copy(alpha = 0.86f),
                style = MochiGlassStyle.Thick,
            ) {}
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            // 0 → 目标值滚上来：切周 / 勾完作业回到这页时能看出「这个数变了」
                            AnimatedNumber(
                                value = hours.toFloat(),
                                style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold),
                                color = colors.onSurface,
                            )
                            Text(
                                " 节",
                                Modifier.padding(bottom = 7.dp),
                                color = colors.onSurfaceVariant,
                                style = TextStyle(fontSize = 14.sp),
                            )
                        }
                        Text(
                            "第 $week 周 · $courseCount 门课",
                            color = colors.onSurfaceVariant,
                            style = TextStyle(fontSize = 12.sp),
                        )
                    }
                    if (hasLastWeek) {
                        val up = deltaVsLastWeek >= 0
                        Text(
                            if (up) "+$deltaVsLastWeek" else "$deltaVsLastWeek",
                            Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(colors.primary.copy(alpha = 0.22f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            color = colors.primary,
                            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 周分布柱状图：柱顶标数值、今天实色。
 *
 * 之前非今天的柱子只给了 0.42/0.22 的透明度，压在浅色卡上几乎看不见高度差，
 * 得盯着看才分得清哪根高 —— 现在柱子加粗、透明度提到 0.62/0.42，并在每根柱子上方标出节数。
 */
@Composable
private fun WeekdayBars(counts: List<Int>, todayIndex: Int) {
    val colors = MochiTheme.colorScheme
    val lineColor = colors.onSurfaceVariant.copy(alpha = 0.12f)
    // 首次进入这一页时柱子从 0 长上去，七根依次错开一点（stagger），像是被「画」出来的。
    //
    // **必须跟着 LocalTabPageActive 走，不能写 LaunchedEffect(Unit)**：TabPages 会在启动后
    // 后台预热还没访问过的页（组合 + 排版，不绘制），`Unit` 版本在预热那一刻就把 520ms 跑完了，
    // 用户真点过来看到的是终态 —— 也就是「柱子一动不动」。
    //
    // 切回来时重新播一遍（先 snapTo(0)）：用户是来看这一页的数据的，重新长一次比静止着强。
    // 切走时不归零 —— 那会在淡出的那 100ms 里看到柱子瞬间消失。
    //
    // 数值本身另有时间线（见下面的 bars）：换周时每根柱子从旧高度补间到新高度，
    // 而不是整片从 0 重长 —— 那看起来像「这一页被重置了」。
    //
    // 读 grow.value 的地方在 Canvas 的 draw lambda 里，是「延迟读取」：整个生长过程
    // 只让这块 Canvas 重绘，不会每帧重组 Column / 七个 Text。
    val active = LocalTabPageActive.current
    val grow = remember { Animatable(0f) }
    // 每根柱子自己的数值。之前柱高直接读 counts，切周的时候七根柱子是一帧跳过去的 ——
    // 整片「重置」的观感就是这么来的。现在柱子各自持有 Animatable：
    // 回来时先对齐到目标值、由 grow 统一播「长出来」；停在这一页时数据变了，则从旧高度补间到新高度。
    val bars = remember { List(7) { Animatable(0f) } }
    var shownCounts by remember { mutableStateOf(counts) }
    LaunchedEffect(active) {
        bars.forEachIndexed { i, a -> a.snapTo(counts.getOrElse(i) { 0 }.toFloat()) }
        shownCounts = counts
        if (!active) return@LaunchedEffect
        grow.snapTo(0f)
        grow.animateTo(1f, tween(BarGrowMs, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(counts) {
        // 换周 / 新排了课一类的数据变化：从旧值过渡，不从 0 重长
        if (counts == shownCounts) return@LaunchedEffect
        shownCounts = counts
        coroutineScope {
            counts.forEachIndexed { i, c ->
                bars.getOrNull(i)?.let { a -> launch { a.animateTo(c.toFloat(), tween(BarValueMs, easing = FastOutSlowInEasing)) } }
            }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            counts.forEachIndexed { i, c ->
                // 标签跟着柱高一起数：只在数值变化的那 ~400ms 里重组这几行小字，
                // 生长动画期间 bars 已经是对齐过的目标值，不会每帧重组
                val shown = bars.getOrNull(i)?.value?.roundToInt() ?: 0
                Text(
                    if (c == 0 && shown == 0) "·" else "$shown",
                    Modifier.weight(1f),
                    color = if (i == todayIndex) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.85f),
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = if (i == todayIndex) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            // 纵向刻度按**目标值**的最大值定，不看补间中的高度：否则柱子往上涨的时候
            // 分母跟着涨，七根柱子会一起缩一下，看着像在抖
            val max = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
            val slot = size.width / 7f
            val barW = slot * 0.42f
            val top = 6f
            val bottom = size.height - 2f
            // 两条参考线足够读出量级
            for (i in 0..1) {
                val y = top + (bottom - top) * i
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            counts.forEachIndexed { i, c ->
                val x = slot * i + (slot - barW) / 2f
                // 槽底跟着柱子一起亮起来：先有一道浅槽，柱子在槽里长。
                // 槽底也乘 grow 的话，前几帧整片柱子区是空的，看着像「没渲染出来」。
                val slotAlpha = 0.05f * (0.35f + 0.65f * grow.value)
                drawRoundRect(
                    color = colors.onSurface.copy(alpha = slotAlpha),
                    topLeft = Offset(x, top),
                    size = Size(barW, bottom - top),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
                // 每根错开 7%：progress 乘 1.5 让最后一根也赶在 grow 到 1 之前收尾
                val p = (grow.value * 1.5f - i * 0.07f).coerceIn(0f, 1f)
                val v = bars.getOrNull(i)?.value ?: c.toFloat()
                // 0 节的那天留一根 4px 的短桩（表示「这一天存在但没课」），
                // 补间走到 0 之后才切成短桩，中途不会突然跳到 4px
                val full = when {
                    v <= 0.01f && c == 0 -> 4f
                    v <= 0.01f -> 0f
                    else -> ((v / max) * (bottom - top)).coerceAtLeast(4f)
                }
                val h = full * p
                if (h <= 0f) return@forEachIndexed
                drawRoundRect(
                    brush = if (i == todayIndex) {
                        Brush.verticalGradient(
                            listOf(colors.primary, colors.primary.copy(alpha = 0.82f)),
                            endY = bottom - h,
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(colors.primary.copy(alpha = 0.62f), colors.primary.copy(alpha = 0.42f)),
                            endY = bottom - h,
                        )
                    },
                    topLeft = Offset(x, bottom - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
        }
    }
}

/**
 * 柱状图 / 构成彩条的生长时长。
 *
 * 520 试过一版，用户反馈「有点快」—— 七根柱子错开的时间差被压得太紧，看着像「弹出来」而不是「长出来」。
 * 720 让每根之间有大约 50ms 的间隔，眼睛能跟上「一根接一根」的节奏。
 */
private const val BarGrowMs = 720

/**
 * 数据变化（换周、补排课）时柱高补间的时长。
 *
 * 比 [BarGrowMs] 短：那 720ms 是「刚进这一页，画面长出来」的出场动画；
 * 换周只是数值更新，拖满同样的时间会显得页面在忙。
 */
private const val BarValueMs = 420

/** 课程构成彩条：按课时占比分配宽度 */
private data class CompositionPart(val name: String, val hours: Int, val course: Course)

private fun compositionOf(courses: List<Course>): List<CompositionPart> =
    courses.groupBy { it.name.trim() }
        .map { (name, list) -> CompositionPart(name, list.sumOf { it.span }, list.first()) }
        .sortedByDescending { it.hours }
        .take(5)

@Composable
private fun CompositionBar(parts: List<CompositionPart>, style: GridStyle, isDark: Boolean) {
    val colors = MochiTheme.colorScheme
    // 和柱子同一条时间线：这一页露出来时整条一起「展开」，两块图形不同步会显得散。
    // 同样跟着 LocalTabPageActive 走（原因见 WeekdayBars）。
    val active = LocalTabPageActive.current
    val appear = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        appear.snapTo(0f)
        appear.animateTo(1f, tween(BarGrowMs, easing = FastOutSlowInEasing))
    }
    Row(
        Modifier
            .fillMaxWidth()
            // 12dp 太细了，颜色压在那一条里发灰；加高到 18dp、圆角跟着放大，色块才立得住
            .height(18.dp)
            // graphicsLayer 放在 clip **前面**（外层）：先把整条裁成圆角矩形，再整体缩放，
            // 圆角才跟着一起动。反过来写的话裁切边界不动、内容缩进里面，两端会露出空隙。
            //
            // 只做「整条淡入 + 从 94% 展开到 100%」，不逐段动 weight：weight 一变就每帧重排，
            // 五个色块重排的代价换不来多少观感，宽度在动的时候圆角还会被挤扁。
            .graphicsLayer {
                alpha = appear.value
                scaleX = 0.94f + 0.06f * appear.value
            }
            .clip(RoundedCornerShape(9.dp)),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        parts.forEach { part ->
            Box(
                Modifier
                    .weight(part.hours.toFloat().coerceAtLeast(1f))
                    .fillMaxHeight()
                    .background(CourseColors.displayTint(part.course, style, isDark, mono = colors.primary)),
            )
        }
    }
}

/** 作业完成度：一条进度条 + 计数 */
@Composable
private fun HomeworkBlock(done: Int, total: Int) {
    val colors = MochiTheme.colorScheme
    // 勾完一项作业再回到这一页，进度条是从原位置推过去的，不是直接跳到新长度
    val target = if (total == 0) 0f else done.toFloat() / total
    val ratio by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(BarValueMs, easing = FastOutSlowInEasing),
        label = "homeworkRatio",
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("作业完成", Modifier.weight(1f), color = colors.onSurface, style = TextStyle(fontSize = 15.sp))
            Text(
                if (total == 0) "暂无作业" else "$done / $total",
                color = colors.onSurfaceVariant,
                style = TextStyle(fontSize = 13.sp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(colors.onSurface.copy(alpha = 0.14f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(5.dp))
                    .background(Brush.horizontalGradient(listOf(colors.primary, colors.primary.copy(alpha = 0.78f)))),
            )
        }
        if (total > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                "完成 ${(ratio * 100).toInt()}%",
                color = colors.onSurfaceVariant,
                style = TextStyle(fontSize = 11.sp),
            )
        }
    }
}
