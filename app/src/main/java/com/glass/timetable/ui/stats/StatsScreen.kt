package com.glass.timetable.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.viewmodel.TimetableViewModel
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme

@Composable
fun StatsScreen(vm: TimetableViewModel, onOpenSettings: () -> Unit) {
    val courses by vm.courses.collectAsState()
    val homework by vm.homework.collectAsState()
    val exams by vm.exams.collectAsState()
    val currentWeek by vm.currentWeek.collectAsState()
    val semester by vm.activeSemester.collectAsState()

    val weekCourses = courses.filter { it.occursInWeek(currentWeek) }
    val weekCount = weekCourses.size
    val weekHours = weekCourses.sumOf { it.span }
    val totalCredits = courses.distinctBy { it.name }.sumOf { it.credits.toDouble() }
    val doneHw = homework.count { it.done }
    val upcomingExams = exams.count { it.date >= WeekUtils.startOfDay(System.currentTimeMillis()) }

    val counts = (1..7).map { wd -> weekCourses.count { it.weekday == wd } }

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "统计",
        subtitle = semester?.name,
        actions = {
            ui.feice.mochi.basic.MochiIconButton(onClick = onOpenSettings) {
                MochiIonicon("settings", tint = MochiTheme.colorScheme.onSurface)
            }
        },
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatCard(Modifier.weight(1f), "本周课程", "$weekCount", "calendar", MochiTheme.colorScheme.primary)
                StatCard(Modifier.weight(1f), "本周课时", "$weekHours", "time", MochiTheme.colorScheme.tertiary)
                StatCard(Modifier.weight(1f), "总学分", "%.1f".format(totalCredits), "school", MochiTheme.colorScheme.secondary)
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatCard(Modifier.weight(1f), "作业完成", "$doneHw/${homework.size}", "checkmark-circle", MochiTheme.colorScheme.primary)
                StatCard(Modifier.weight(1f), "近期考试", "$upcomingExams", "alert", MochiTheme.colorScheme.error)
            }
        }

        item {
            MochiListSection(header = "本周课程分布", footer = "第 $currentWeek 周") {
                MochiListCard {
                    Column(Modifier.padding(16.dp)) {
                        WeekdayBars(counts)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                            listOf("一", "二", "三", "四", "五", "六", "日").forEach {
                                Text(it, color = MochiTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        item {
            MochiListSection(header = "概览") {
                MochiListCard {
                    MochiListRow("排课总条数", value = "${courses.size}")
                    MochiListRow("涉及课程", value = "${courses.distinctBy { it.name }.size} 门")
                    MochiListRow("作业总数", value = "${homework.size}")
                    MochiListRow("考试总数", value = "${exams.size}")
                }
            }
        }
    }
}

@Composable
private fun StatCard(modifier: Modifier, label: String, value: String, icon: String, tint: androidx.compose.ui.graphics.Color) {
    MochiGlassSurface(
        modifier = modifier,
        cornerRadius = 18.dp,
        material = MochiGlass(tint = tint.copy(alpha = 0.12f)),
    ) {
        Column(Modifier.padding(vertical = 14.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            MochiIonicon(icon, tint = tint)
            Text(value, color = MochiTheme.colorScheme.onSurface)
            Text(label, color = MochiTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeekdayBars(counts: List<Int>) {
    val color = MochiTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val max = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
        val slot = size.width / 7f
        val barW = slot * 0.5f
        counts.forEachIndexed { i, c ->
            val h = (c.toFloat() / max) * (size.height - 12f)
            drawRoundRect(
                color = color.copy(alpha = 0.75f),
                topLeft = Offset(slot * i + (slot - barW) / 2f, size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(6f, 6f),
            )
        }
    }
}
