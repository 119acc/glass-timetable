package com.glass.timetable.ui.tasks

import com.glass.timetable.ui.components.GlassListCard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Homework
import com.glass.timetable.ui.components.EmptyState
import com.glass.timetable.ui.components.rememberDatePicker
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiCheckbox
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun TasksScreen(vm: TimetableViewModel, onOpenSettings: () -> Unit) {
    val semester by vm.activeSemester.collectAsState()
    val homework by vm.homework.collectAsState()
    val exams by vm.exams.collectAsState()
    val pickDate = rememberDatePicker()

    var tab by remember { mutableStateOf(0) }
    var hwEditing by remember { mutableStateOf<Homework?>(null) }
    var hwVisible by remember { mutableStateOf(false) }
    var examEditing by remember { mutableStateOf<Exam?>(null) }
    var examVisible by remember { mutableStateOf(false) }

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "任务",
        subtitle = semester?.name,
        actions = {
            MochiIconButton(onClick = onOpenSettings) {
                MochiIonicon("settings", tint = MochiTheme.colorScheme.onSurface)
            }
            MochiIconButton(onClick = {
                if (tab == 0) { hwEditing = null; hwVisible = true }
                else { examEditing = null; examVisible = true }
            }) { MochiIonicon("add", tint = MochiTheme.colorScheme.primary) }
        },
    ) {
        item {
            MochiSegmentedControl(
                selectedIndex = tab,
                onSelect = { tab = it },
                items = listOf("作业", "考试").toImmutableList(),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        when (tab) {
            0 -> {
                val pending = homework.filter { !it.done }
                    .sortedWith(compareBy<Homework> { if (it.dueAt == 0L) 1 else 0 }.thenBy { it.dueAt })
                val done = homework.filter { it.done }.sortedByDescending { it.createdAt }
                if (homework.isNotEmpty()) item {
                    MochiListSection(header = "待完成", footer = "${pending.size} 项") {
                        GlassListCard {
                            if (pending.isEmpty()) {
                                MochiListRow("暂无待办作业")
                            } else {
                                pending.forEach { h ->
                                    MochiListRow(
                                        title = h.title,
                                        subtitle = if (h.dueAt > 0) "截止 ${WeekUtils.dateText(h.dueAt)}" else "无截止时间",
                                        leading = {
                                            MochiCheckbox(
                                                checked = false,
                                                onCheckedChange = { checked ->
                                                    if (checked) vm.toggleHomework(h.id, true)
                                                },
                                            )
                                        },
                                        trailing = { priorityDot(h.priority) },
                                        onClick = { hwEditing = h; hwVisible = true },
                                    )
                                }
                            }
                        }
                    }
                }
                if (done.isNotEmpty()) {
                    item {
                        MochiListSection(header = "已完成") {
                            GlassListCard {
                                done.forEach { h ->
                                    MochiListRow(
                                        title = h.title,
                                        leading = {
                                            MochiCheckbox(
                                                checked = true,
                                                onCheckedChange = { checked ->
                                                    if (!checked) vm.toggleHomework(h.id, false)
                                                },
                                            )
                                        },
                                        onClick = { hwEditing = h; hwVisible = true },
                                    )
                                }
                            }
                        }
                    }
                }
                if (homework.isEmpty()) item { EmptyState("还没有作业，点右上角添加", icon = "document") }
            }
            else -> {
                val sorted = exams.sortedBy { it.date }
                if (exams.isNotEmpty()) item {
                    MochiListSection(header = "考试安排", footer = "${sorted.size} 场") {
                        GlassListCard {
                            if (sorted.isEmpty()) {
                                MochiListRow("暂无考试安排")
                            } else {
                                sorted.forEach { e ->
                                    MochiListRow(
                                        title = e.title,
                                        subtitle = buildString {
                                            append(WeekUtils.dateText(e.date))
                                            if (e.startTime.isNotBlank()) append(" ${e.startTime}–${e.endTime}")
                                            if (e.classroom.isNotBlank()) append(" · ${e.classroom}")
                                        },
                                        leading = { MochiIonicon("alert", tint = MochiTheme.colorScheme.error) },
                                        chevron = true,
                                        onClick = { examEditing = e; examVisible = true },
                                    )
                                }
                            }
                        }
                    }
                }
                if (exams.isEmpty()) item { EmptyState("还没有考试安排", icon = "alert") }
            }
        }
        item { Spacer(Modifier.height(104.dp)) }
    }

    HomeworkEditorDialog(
        visible = hwVisible,
        editing = hwEditing,
        pickDate = pickDate,
        onDismiss = { hwVisible = false },
        onSave = { vm.upsertHomework(it); hwVisible = false },
        onDelete = { id -> vm.deleteHomework(id); hwVisible = false },
    )
    ExamEditorDialog(
        visible = examVisible,
        editing = examEditing,
        pickDate = pickDate,
        onDismiss = { examVisible = false },
        onSave = { vm.upsertExam(it); examVisible = false },
        onDelete = { id -> vm.deleteExam(id); examVisible = false },
    )
}

@Composable
private fun priorityDot(priority: Int) {
    val label = when (priority) { 2 -> "高"; 1 -> "中"; else -> "低" }
    val color = when (priority) {
        2 -> MochiTheme.colorScheme.error
        1 -> MochiTheme.colorScheme.primary
        else -> MochiTheme.colorScheme.tertiary
    }
    Text(label, color = color)
}

@Composable
private fun HomeworkEditorDialog(
    visible: Boolean,
    editing: Homework?,
    pickDate: (Long, (Long) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Homework) -> Unit,
    onDelete: ((Long) -> Unit)?,
) {
    if (!visible) return
    var draft by remember(editing) {
        mutableStateOf(editing ?: Homework(title = "", priority = 1))
    }
    val actions = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel) { onDismiss() },
        MochiDialogAction("保存", MochiDialogActionRole.Primary, enabled = draft.title.isNotBlank()) { onSave(draft) },
    ).let {
        if (editing != null && onDelete != null)
            (it + MochiDialogAction("删除", MochiDialogActionRole.Destructive) { onDelete(editing.id) }).toImmutableList()
        else it
    }
    ui.feice.mochi.basic.MochiDialog(visible, onDismiss, if (editing == null) "新增作业" else "编辑作业", actions) {
        MochiTextField(draft.title, { draft = draft.copy(title = it) }, placeholder = "作业标题")
        Spacer(Modifier.padding(top = 10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("截止日期", color = MochiTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            MochiButton(onClick = { pickDate(draft.dueAt) { draft = draft.copy(dueAt = it) } }) {
                Text(if (draft.dueAt > 0) WeekUtils.dateText(draft.dueAt) else "选择")
            }
            if (draft.dueAt > 0) {
                Spacer(Modifier.width(8.dp))
                MochiButton(onClick = { draft = draft.copy(dueAt = 0) }) { Text("清除") }
            }
        }
        Spacer(Modifier.padding(top = 10.dp))
        Text("优先级", color = MochiTheme.colorScheme.onSurfaceVariant)
        MochiSegmentedControl(
            selectedIndex = draft.priority,
            onSelect = { draft = draft.copy(priority = it) },
            items = listOf("低", "中", "高").toImmutableList(),
        )
        Spacer(Modifier.padding(top = 10.dp))
        MochiTextField(draft.note, { draft = draft.copy(note = it) }, placeholder = "备注（选填）", singleLine = false)
    }
}

@Composable
private fun ExamEditorDialog(
    visible: Boolean,
    editing: Exam?,
    pickDate: (Long, (Long) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Exam) -> Unit,
    onDelete: ((Long) -> Unit)?,
) {
    if (!visible) return
    var draft by remember(editing) {
        mutableStateOf(editing ?: Exam(title = "", date = System.currentTimeMillis()))
    }
    val actions = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel) { onDismiss() },
        MochiDialogAction("保存", MochiDialogActionRole.Primary, enabled = draft.title.isNotBlank()) { onSave(draft) },
    ).let {
        if (editing != null && onDelete != null)
            (it + MochiDialogAction("删除", MochiDialogActionRole.Destructive) { onDelete(editing.id) }).toImmutableList()
        else it
    }
    ui.feice.mochi.basic.MochiDialog(visible, onDismiss, if (editing == null) "新增考试" else "编辑考试", actions) {
        MochiTextField(draft.title, { draft = draft.copy(title = it) }, placeholder = "考试名称")
        Spacer(Modifier.padding(top = 10.dp))
        MochiTextField(draft.classroom, { draft = draft.copy(classroom = it) }, placeholder = "考场（选填）")
        Spacer(Modifier.padding(top = 10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("考试日期", color = MochiTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            MochiButton(onClick = { pickDate(draft.date) { draft = draft.copy(date = it) } }) {
                Text(WeekUtils.dateText(draft.date))
            }
        }
        Spacer(Modifier.padding(top = 10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MochiTextField(draft.startTime, { draft = draft.copy(startTime = it) }, modifier = Modifier.weight(1f), placeholder = "09:00")
            MochiTextField(draft.endTime, { draft = draft.copy(endTime = it) }, modifier = Modifier.weight(1f), placeholder = "11:00")
        }
        Spacer(Modifier.padding(top = 10.dp))
        MochiTextField(draft.note, { draft = draft.copy(note = it) }, placeholder = "备注（选填）", singleLine = false)
    }
}
