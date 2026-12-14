package com.glass.timetable.ui.timetable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.CourseReschedule
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogScrollContent
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/** 单周调课对话框：只修改当前查看这一周的时间与教室，不动课程的常规设置。 */
@Composable
fun RescheduleDialog(
    visible: Boolean,
    course: Course,
    week: Int,
    maxPeriod: Int,
    existing: CourseReschedule?,
    onDismiss: () -> Unit,
    onSave: (weekday: Int, startPeriod: Int, endPeriod: Int, classroom: String) -> Unit,
    onRestore: () -> Unit,
) {
    if (!visible) return
    var weekday by remember(existing, week) { mutableStateOf(existing?.weekday ?: course.weekday) }
    var startPeriod by remember(existing, week) { mutableStateOf(existing?.startPeriod ?: course.startPeriod) }
    var endPeriod by remember(existing, week) { mutableStateOf(existing?.endPeriod ?: course.endPeriod) }
    var classroom by remember(existing, week) {
        mutableStateOf(existing?.classroom?.ifBlank { course.classroom } ?: course.classroom)
    }
    val mp = maxOf(maxPeriod, startPeriod, endPeriod).coerceAtLeast(1)

    // 库的 DialogButtons 双震（按下 tick + 松开 confirm），动作按钮自己画。
    val haptics = rememberMochiHaptics()

    ui.feice.mochi.basic.MochiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "本周调课 · 第 $week 周",
        // 表单类弹窗：点外面关闭（内容超出可视区时按钮会被推到滚动区外面）
        dismissOnOutsideTap = true,
        actions = persistentListOf<MochiDialogAction>(),
    ) {
        MochiDialogScrollContent(Modifier.heightIn(max = 460.dp)) {
            Text(
                "原时间：${WeekUtils.dayName(course.weekday)} 第 ${course.startPeriod}-${course.endPeriod} 节" +
                    if (course.classroom.isNotBlank()) " · ${course.classroom}" else "",
                Modifier.padding(bottom = 10.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
            Text("调到星期", Modifier.padding(bottom = 4.dp), color = MochiTheme.colorScheme.onSurfaceVariant)
            MochiSegmentedControl(
                selectedIndex = weekday - 1,
                onSelect = { weekday = it + 1 },
                items = listOf("一", "二", "三", "四", "五", "六", "日").toImmutableList(),
            )
            Spacer(Modifier.height(6.dp))

            Text("起始节次  第 $startPeriod 节", Modifier.padding(bottom = 4.dp), color = MochiTheme.colorScheme.onSurfaceVariant)
            MochiSlider(
                value = startPeriod.toFloat(),
                onValueChange = {
                    val newStart = it.toInt().coerceIn(1, mp)
                    startPeriod = newStart
                    if (endPeriod < newStart) endPeriod = newStart
                },
                valueRange = 1f..mp.toFloat(),
                steps = (mp - 1).coerceAtLeast(0),
            )

            Text("结束节次  第 $endPeriod 节", Modifier.padding(bottom = 4.dp), color = MochiTheme.colorScheme.onSurfaceVariant)
            MochiSlider(
                value = endPeriod.toFloat(),
                onValueChange = { endPeriod = it.toInt().coerceIn(startPeriod, mp) },
                valueRange = 1f..mp.toFloat(),
                steps = (mp - 1).coerceAtLeast(0),
            )

            Text("教室", Modifier.padding(top = 6.dp, bottom = 4.dp), color = MochiTheme.colorScheme.onSurfaceVariant)
            MochiTextField(classroom, { classroom = it }, placeholder = "例如：教2-301")

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MochiButton(
                    onClick = { haptics.confirm(); onDismiss() },
                    style = MochiButtonStyle.Text,
                    modifier = Modifier.weight(1f),
                    minHeight = 40.dp,
                ) { Text("取消") }
                MochiButton(
                    onClick = { haptics.confirm(); onSave(weekday, startPeriod, endPeriod, classroom) },
                    modifier = Modifier.weight(1f),
                    minHeight = 40.dp,
                ) { Text("保存调整") }
                if (existing != null) {
                    MochiButton(
                        onClick = { haptics.confirm(); onRestore() },
                        style = MochiButtonStyle.Text,
                        modifier = Modifier.weight(1f),
                        minHeight = 40.dp,
                    ) { Text("恢复原时间") }
                }
            }
        }
    }
}
