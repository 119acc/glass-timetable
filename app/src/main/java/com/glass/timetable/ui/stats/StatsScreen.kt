package com.glass.timetable.ui.stats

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.CourseColors
import com.glass.timetable.data.GradeCalculator
import com.glass.timetable.data.GridStyle
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.theme.LocalGlassSuspended
import com.glass.timetable.viewmodel.TimetableViewModel
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiGlass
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
    val currentWeek by vm.currentWeek.collectAsState()
    val semester by vm.activeSemester.collectAsState()
    val style by vm.settings.gridStyle.collectAsState()

    val colors = MochiTheme.colorScheme
    val isDark = colors.isDark

    val weekCourses = courses.filter { it.occursInWeek(currentWeek) }
    val weekHours = weekCourses.sumOf { it.span }
    val lastWeekHours = courses.filter { it.occursInWeek(currentWeek - 1) }.sumOf { it.span }
    val distinctNames = courses.distinctBy { it.name }
    val totalCredits = distinctNames.sumOf { it.credits.toDouble() }
    val doneHw = homework.count { it.done }
    val gpa = GradeCalculator.weightedGpa(grades)
    val today = WeekUtils.weekdayOf(System.currentTimeMillis())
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
                counts = counts,
                todayIndex = todayIndex,
            )
        }

        // —— 一周分布 ——
        item {
            MochiListSection(header = "一周分布", footer = "本周每天的课时数，今天高亮") {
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
            MochiListSection(header = "课程构成", footer = "按本周课时占比，颜色与课表一致") {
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
            MochiListSection(header = "作业与考试") {
                GlassListCard {
                    HomeworkBlock(done = doneHw, total = homework.size)
                    val upcoming = exams
                        .filter { it.date >= WeekUtils.startOfDay(System.currentTimeMillis()) }
                        .sortedBy { it.date }
                        .take(3)
                    if (upcoming.isEmpty()) {
                        MochiListRow("近期考试", value = "暂无")
                    } else {
                        upcoming.forEach { exam ->
                            val days = ((exam.date - WeekUtils.startOfDay(System.currentTimeMillis())) / 86_400_000L).toInt()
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
            MochiListSection(header = "学业", footer = "共 ${courses.size} 条排课 · ${totalCredits.toInt()} 学分") {
                GlassListCard {
                    MochiListRow(
                        "GPA（4.0 制）",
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
    counts: List<Int>,
    todayIndex: Int,
) {
    val colors = MochiTheme.colorScheme
    val suspended = LocalGlassSuspended.current
    val material = MochiGlass(
        style = MochiGlassStyle.Thick,
        tint = colors.primary.copy(alpha = 0.14f),
        adaptive = false,
        fallback = colors.surface.copy(alpha = 0.86f),
    )
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Box(Modifier.fillMaxWidth().height(132.dp)) {
            if (!suspended) {
                MochiGlassSurface(
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 22.dp,
                    material = material,
                ) {}
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.surface.copy(alpha = 0.92f)),
                )
            }
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                "$hours",
                                color = colors.onSurface,
                                style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold),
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
                Spacer(Modifier.weight(1f))
                MiniBars(counts, todayIndex, Modifier.fillMaxWidth().height(28.dp))
            }
        }
    }
}

/** 主卡底部那排小柱子：只看形状，不做刻度 */
@Composable
private fun MiniBars(counts: List<Int>, todayIndex: Int, modifier: Modifier = Modifier) {
    val colors = MochiTheme.colorScheme
    Canvas(modifier) {
        if (counts.isEmpty()) return@Canvas
        val max = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
        val slot = size.width / counts.size
        val barW = slot * 0.42f
        counts.forEachIndexed { i, c ->
            val h = (c.toFloat() / max).coerceAtLeast(0.14f) * size.height
            drawRoundRect(
                color = if (i == todayIndex) colors.primary else colors.primary.copy(alpha = 0.46f),
                topLeft = Offset(slot * i + (slot - barW) / 2f, size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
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
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            counts.forEachIndexed { i, c ->
                Text(
                    if (c == 0) "·" else "$c",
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
                // 槽底：没课的那天也留一小截，看得出「这天是 0」而不是数据缺了
                drawRoundRect(
                    color = colors.onSurface.copy(alpha = 0.05f),
                    topLeft = Offset(x, top),
                    size = Size(barW, bottom - top),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
                val h = if (c == 0) 4f else (c.toFloat() / max) * (bottom - top)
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
    Row(
        Modifier
            .fillMaxWidth()
            // 12dp 太细了，颜色压在那一条里发灰；加高到 18dp、圆角跟着放大，色块才立得住
            .height(18.dp)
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
    val ratio = if (total == 0) 0f else done.toFloat() / total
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
