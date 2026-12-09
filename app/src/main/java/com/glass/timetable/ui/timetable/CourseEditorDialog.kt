package com.glass.timetable.ui.timetable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.glass.timetable.data.CourseColors
import com.glass.timetable.data.CourseConflicts
import com.glass.timetable.data.entity.Course
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogScrollContent
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.picker.MochiColorWell
import ui.feice.mochi.theme.MochiTheme

/**
 * 课程新增 / 编辑对话框：液态玻璃风格，字段用 Mochi 表单组件。
 */
@Composable
fun CourseEditorDialog(
    visible: Boolean,
    editing: Course?,
    semesterId: Long,
    maxPeriod: Int,
    totalWeeks: Int,
    courses: List<Course> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
    onDuplicate: ((Course) -> Unit)? = null,
    shownWeek: Int? = null,
    onCancelThisWeek: (() -> Unit)? = null,
    onRescheduleThisWeek: (() -> Unit)? = null,
) {
    if (!visible) return
    var draft by remember(editing) {
        mutableStateOf(
            editing ?: Course(
                semesterId = semesterId,
                name = "",
                weekday = 1,
                startPeriod = 1,
                endPeriod = 2,
                weekStart = 1,
                weekEnd = totalWeeks.coerceAtLeast(1),
            )
        )
    }
    val mp = maxPeriod.coerceAtLeast(1)
    val tw = totalWeeks.coerceAtLeast(1)
    val conflicts = CourseConflicts.find(draft, courses, tw)
    val existing = editing?.takeIf { it.id != 0L }

    val actions: ImmutableList<MochiDialogAction> = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel) { onDismiss() },
        MochiDialogAction("保存", MochiDialogActionRole.Primary, enabled = draft.name.isNotBlank()) {
            onSave(
                draft.copy(
                    endPeriod = draft.endPeriod.coerceAtLeast(draft.startPeriod),
                    color = if (draft.color != 0) draft.color else CourseColors.autoFor(draft.name.trim()),
                )
            )
        },
    ).let {
        if (existing != null && onDuplicate != null) {
            (it + MochiDialogAction("复制", MochiDialogActionRole.Default) { onDuplicate(existing) }).toImmutableList()
        } else it
    }.let {
        if (existing != null && onDelete != null) {
            (it + MochiDialogAction("删除", MochiDialogActionRole.Destructive) { onDelete(existing.id) }).toImmutableList()
        } else it
    }

    ui.feice.mochi.basic.MochiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = if (editing == null || editing.id == 0L) "新增课程" else "编辑课程",
        actions = actions,
    ) {
        MochiDialogScrollContent(Modifier.heightIn(max = 460.dp)) {
            FieldLabel("课程名称")
        MochiTextField(draft.name, { draft = draft.copy(name = it) }, placeholder = "例如：高等数学")

        FieldLabel("任课教师")
        MochiTextField(draft.teacher, { draft = draft.copy(teacher = it) }, placeholder = "选填")

        FieldLabel("上课地点")
        MochiTextField(draft.classroom, { draft = draft.copy(classroom = it) }, placeholder = "例如：教1-201")

        FieldLabel("星期")
        MochiSegmentedControl(
            selectedIndex = draft.weekday - 1,
            onSelect = { draft = draft.copy(weekday = it + 1) },
            items = listOf("一", "二", "三", "四", "五", "六", "日").toImmutableList(),
        )
        Spacer(Modifier.height(6.dp))

        FieldLabel("起始节次  第 ${draft.startPeriod} 节")
        MochiSlider(
            value = draft.startPeriod.toFloat(),
            onValueChange = {
                val newStart = it.toInt().coerceIn(1, mp)
                // 起始节次超过结束节次时联动上推结束节次，避免出现 start > end 的非法状态。
                draft = draft.copy(startPeriod = newStart, endPeriod = draft.endPeriod.coerceAtLeast(newStart))
            },
            valueRange = 1f..mp.toFloat(),
            steps = (mp - 1).coerceAtLeast(0),
        )
        FieldLabel("结束节次  第 ${draft.endPeriod} 节")
        MochiSlider(
            value = draft.endPeriod.toFloat(),
            onValueChange = { draft = draft.copy(endPeriod = it.toInt().coerceIn(draft.startPeriod, mp)) },
            valueRange = 1f..mp.toFloat(),
            steps = (mp - 1).coerceAtLeast(0),
        )

        FieldLabel("周次  ${draft.weekStart}–${draft.weekEnd}")
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("起 ${draft.weekStart}", color = MochiTheme.colorScheme.onSurfaceVariant)
                MochiSlider(
                    value = draft.weekStart.toFloat(),
                    onValueChange = { draft = draft.copy(weekStart = it.toInt().coerceIn(1, draft.weekEnd)) },
                    valueRange = 1f..tw.toFloat(),
                    steps = (tw - 1).coerceAtLeast(0),
                )
            }
            Spacer(Modifier.padding(horizontal = 6.dp))
            Column(Modifier.weight(1f)) {
                Text("止 ${draft.weekEnd}", color = MochiTheme.colorScheme.onSurfaceVariant)
                MochiSlider(
                    value = draft.weekEnd.toFloat(),
                    onValueChange = { draft = draft.copy(weekEnd = it.toInt().coerceIn(draft.weekStart, tw)) },
                    valueRange = 1f..tw.toFloat(),
                    steps = (tw - 1).coerceAtLeast(0),
                )
            }
        }

        FieldLabel("单双周")
        MochiSegmentedControl(
            selectedIndex = draft.weekParity,
            onSelect = { draft = draft.copy(weekParity = it) },
            items = listOf("每周", "单周", "双周").toImmutableList(),
        )

        if (existing != null && shownWeek != null && (onCancelThisWeek != null || onRescheduleThisWeek != null)) {
            FieldLabel("本周安排（第 $shownWeek 周）")
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "仅影响本周",
                    Modifier.weight(1f),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
                if (onRescheduleThisWeek != null) {
                    MochiButton(onClick = onRescheduleThisWeek) { Text("调课") }
                }
                if (onCancelThisWeek != null) {
                    MochiButton(onClick = onCancelThisWeek) { Text("停课") }
                }
            }
        }

        if (conflicts.isNotEmpty()) {
            Text(
                "时间冲突：与「${conflicts.joinToString("、") { it.name }}」在同一时段上课",
                Modifier.padding(top = 10.dp),
                color = MochiTheme.colorScheme.error,
            )
        }

        FieldLabel("备注")
        MochiTextField(draft.note, { draft = draft.copy(note = it) }, placeholder = "选填", singleLine = false)

        FieldLabel("课程颜色")
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MochiColorWell(
                color = Color(if (draft.color != 0) draft.color else CourseColors.autoFor(draft.name)),
                onColorChange = { draft = draft.copy(color = it.toArgb()) },
                title = "课程颜色",
                supportsAlpha = false,
                size = 34.dp,
            )
            Text(
                if (draft.color == 0) "自动配色（按课程名）" else "已自定义",
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
            if (draft.color != 0) {
                MochiButton(onClick = { draft = draft.copy(color = 0) }) { Text("自动") }
            }
        }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text,
        Modifier.padding(top = 10.dp, bottom = 4.dp),
        color = MochiTheme.colorScheme.onSurfaceVariant,
    )
}
