package com.glass.timetable.ui.timetable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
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
    timeText: String?,
    classroomText: String?,
    adjustedThisWeek: Boolean,
    canceledThisWeek: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onReschedule: () -> Unit,
    onCancelWeek: () -> Unit,
) {
    if (!visible) return
    val colors = MochiTheme.colorScheme
    val canAdjust = course.id != 0L && course.occursInWeek(week)
    val hasRoom = !classroomText.isNullOrBlank()

    // 库的 DialogButtons 是「按下 tick + 松开 confirm」双震，自己画动作行只震一下。
    val haptics = rememberMochiHaptics()

    MochiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "课程详情",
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

            // —— 只影响这一周的一次性操作 ——
            if (canAdjust) {
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MochiButton(onClick = onReschedule, style = MochiButtonStyle.Tonal, minHeight = 36.dp) {
                        Text("本周调课", style = TextStyle(fontSize = 13.sp))
                    }
                    MochiButton(onClick = onCancelWeek, style = MochiButtonStyle.Tonal, minHeight = 36.dp) {
                        Text("本周停课", style = TextStyle(fontSize = 13.sp))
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
