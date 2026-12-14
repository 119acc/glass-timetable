package com.glass.timetable.ui.timetable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogScrollContent
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 课程详情（只读）。
 *
 * 点课程块的第一个动作是「我想看清楚这节课」，而不是「我要改它」——
 * 直接弹编辑表单会把「改课」当成默认意图，也容易误触改坏排课。所以先给一张只读的详情卡：
 * 第一行课程名（和课表块里的层级一致），紧跟一行地点（定位图标 + 加粗），
 * 下面是时间、教师、周次、备注；真要改再点「编辑」，本周要调课 / 停课也有单独的入口。
 */
@Composable
fun CourseDetailDialog(
    visible: Boolean,
    course: Course,
    week: Int,
    totalWeeks: Int,
    timeText: String?,
    classroomText: String?,
    adjustedThisWeek: Boolean,
    canceledThisWeek: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onReschedule: () -> Unit,
    onCancelWeeks: (List<Int>) -> Unit,
) {
    if (!visible) return
    val colors = MochiTheme.colorScheme
    val canAdjust = course.id != 0L && course.occursInWeek(week)
    val hasRoom = !classroomText.isNullOrBlank()

    // 「停课」从单周扩成周段：停三周不该先翻到第 3 周再点三次。
    // 面板就地展开而不是再叠一个对话框 —— 两层 Dialog 抢返回键和遮罩，容易关错层。
    var rangeOpen by remember(course.id, week) { mutableStateOf(false) }
    var fromWeek by remember(course.id, week) { mutableIntStateOf(week) }
    var toWeek by remember(course.id, week) { mutableIntStateOf(week) }
    val lastWeek = totalWeeks.coerceAtLeast(1)
    val rangeWeeks = remember(course, fromWeek, toWeek) {
        if (fromWeek > toWeek) emptyList() else (fromWeek..toWeek).filter { course.occursInWeek(it) }
    }

    // 库的 DialogButtons 是「按下 tick + 松开 confirm」双震，自己画动作行只震一下。
    val haptics = rememberMochiHaptics()

    MochiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "课程详情",
        // 点外面就关：这是「看一眼」性质的弹窗，不该强迫用户找关闭按钮
        dismissOnOutsideTap = true,
        actions = persistentListOf<MochiDialogAction>(),
    ) {
        MochiDialogScrollContent(Modifier.heightIn(max = 420.dp)) {
            // —— 课程名：标题（第一行永远是它，和课表块里的层级一致）——
            Text(
                course.name,
                color = colors.onSurface,
                style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // —— 地点：紧跟其后的第二信息，但依然要一眼看到 ——
            // 用定位图标 + 加粗、正常正文字号，而不是缩成灰色小字：
            // 查课表的第一目的就是知道去哪上课，这里点开更是为了确认地点。
            if (hasRoom) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MochiIonicon("location", tint = colors.primary, size = 15.dp)
                    Text(
                        classroomText.orEmpty(),
                        Modifier.padding(start = 5.dp),
                        color = colors.onSurface,
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            DetailRow(
                "时间",
                buildString {
                    append(WeekUtils.dayName(course.weekday))
                    append(" 第 ${course.startPeriod}-${course.endPeriod} 节")
                    if (!timeText.isNullOrBlank()) append(" · $timeText")
                },
            )
            if (course.teacher.isNotBlank()) DetailRow("教师", course.teacher)
            DetailRow("周次", course.weeksLabel())
            if (course.note.isNotBlank()) DetailRow("备注", course.note)
            if (course.credits > 0f) DetailRow("学分", "${course.credits}")

            if (canceledThisWeek) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "第 $week 周已停课",
                    color = colors.error,
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                )
            } else if (adjustedThisWeek) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "第 $week 周已调课，时间 / 地点以课表为准",
                    color = colors.primary,
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                )
            }

            // —— 只影响某一周（或一段周）的操作 ——
            if (canAdjust) {
                Spacer(Modifier.height(14.dp))
                if (!rangeOpen) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MochiButton(onClick = onReschedule, style = MochiButtonStyle.Tonal, minHeight = 36.dp) {
                            Text("本周调课", style = TextStyle(fontSize = 13.sp))
                        }
                        MochiButton(
                            onClick = { rangeOpen = true },
                            style = MochiButtonStyle.Tonal,
                            minHeight = 36.dp,
                        ) { Text("停课…", style = TextStyle(fontSize = 13.sp)) }
                    }
                } else {
                    Text(
                        "停课范围",
                        color = colors.onSurfaceVariant,
                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    )
                    Spacer(Modifier.height(6.dp))
                    WeekStepper(
                        label = "从第",
                        week = fromWeek,
                        suffix = "周",
                        onMinus = { if (fromWeek > 1) fromWeek -= 1 },
                        onPlus = { if (fromWeek < lastWeek) fromWeek += 1 },
                    )
                    Spacer(Modifier.height(6.dp))
                    WeekStepper(
                        label = "到第",
                        week = toWeek,
                        suffix = "周",
                        onMinus = { if (toWeek > 1) toWeek -= 1 },
                        onPlus = { if (toWeek < lastWeek) toWeek += 1 },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            rangeWeeks.isEmpty() -> "这段时间没有这门课"
                            rangeWeeks.size == 1 -> "将停课 1 周（第 ${rangeWeeks.first()} 周）"
                            else -> "将停课 ${rangeWeeks.size} 周（第 ${rangeWeeks.first()}–${rangeWeeks.last()} 周）"
                        },
                        color = if (rangeWeeks.isEmpty()) colors.onSurfaceVariant else colors.error,
                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MochiButton(
                            onClick = { rangeOpen = false; fromWeek = week; toWeek = week },
                            style = MochiButtonStyle.Text,
                            minHeight = 36.dp,
                        ) { Text("取消", style = TextStyle(fontSize = 13.sp)) }
                        MochiButton(
                            onClick = { haptics.confirm(); onCancelWeeks(rangeWeeks) },
                            enabled = rangeWeeks.isNotEmpty(),
                            style = MochiButtonStyle.Tonal,
                            minHeight = 36.dp,
                        ) { Text("确认停课", style = TextStyle(fontSize = 13.sp)) }
                    }
                }
            }

            // —— 动作：库动作区双震，自己画 ——
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MochiButton(
                    onClick = { haptics.confirm(); onDismiss() },
                    style = MochiButtonStyle.Text,
                    modifier = Modifier.weight(1f),
                    minHeight = 40.dp,
                ) { Text("关闭") }
                MochiButton(
                    onClick = { haptics.confirm(); onEdit() },
                    modifier = Modifier.weight(1f),
                    minHeight = 40.dp,
                ) { Text("编辑") }
            }
        }
    }
}

@Composable
private fun WeekStepper(
    label: String,
    week: Int,
    suffix: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    val colors = MochiTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = colors.onSurfaceVariant, style = TextStyle(fontSize = 13.sp))
        Spacer(Modifier.width(8.dp))
        MochiButton(
            onClick = onMinus,
            style = MochiButtonStyle.Text,
            minHeight = 32.dp,
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) { Text("−", style = TextStyle(fontSize = 16.sp)) }
        Text(
            "$week",
            Modifier.padding(horizontal = 10.dp),
            color = colors.onSurface,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        )
        MochiButton(
            onClick = onPlus,
            style = MochiButtonStyle.Text,
            minHeight = 32.dp,
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) { Text("+", style = TextStyle(fontSize = 16.sp)) }
        Spacer(Modifier.width(6.dp))
        Text(suffix, color = colors.onSurfaceVariant, style = TextStyle(fontSize = 13.sp))
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            label,
            Modifier.padding(end = 12.dp),
            color = MochiTheme.colorScheme.onSurfaceVariant,
            style = TextStyle(fontSize = 13.sp),
        )
        Text(
            value,
            color = MochiTheme.colorScheme.onSurface,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
        )
    }
}
