package com.glass.timetable.ui.grades

import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.GlassSection
import com.glass.timetable.ui.components.GlassPanel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import com.glass.timetable.data.GradeCalculator
import com.glass.timetable.data.GpaScheme
import com.glass.timetable.data.entity.Grade
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogScrollContent
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold

import ui.feice.mochi.theme.MochiTheme

@Composable
fun GradesScreen(vm: TimetableViewModel, onBack: () -> Unit) {
    val grades by vm.grades.collectAsState()
    val semester by vm.activeSemester.collectAsState()
    val scheme by vm.settings.gpaScheme.collectAsState()
    var editing by remember { mutableStateOf<Grade?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val gpa = GradeCalculator.weightedGpa(grades, scheme)
    val average = GradeCalculator.weightedAverage(grades)
    val credits = GradeCalculator.totalCredits(grades)

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "成绩与 GPA",
        subtitle = semester?.name,
        navigationIcon = { MochiBackButton(onClick = onBack) },
        actions = {
            MochiIconButton(onClick = { editing = null; showEditor = true }) {
                MochiIonicon("add", tint = MochiTheme.colorScheme.onSurface)
            }
        },
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ScoreCard(Modifier.weight(1f), "GPA", "%.2f".format(gpa), "ribbon", MochiTheme.colorScheme.primary)
                ScoreCard(Modifier.weight(1f), "加权平均", "%.1f".format(average), "analytics", MochiTheme.colorScheme.tertiary)
                ScoreCard(Modifier.weight(1f), "总学分", trimNumber(credits.toFloat()), "school", MochiTheme.colorScheme.secondary)
            }
        }

        item {
            GlassSection(header = "成绩记录", footer = "共 ${grades.size} 门 · 点击可编辑") {
                GlassListCard {
                    if (grades.isEmpty()) {
                        Text(
                            "还没有成绩记录，点击右上角 + 添加",
                            Modifier.padding(16.dp),
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    grades.forEach { grade ->
                        val value = "${trimNumber(grade.score)} 分 · ${trimNumber(grade.credits)} 学分"
                        if (grade.note.isBlank()) {
                            MochiListRow(
                                grade.courseName,
                                value = value,
                                chevron = true,
                                onClick = { editing = grade; showEditor = true },
                            )
                        } else {
                            MochiListRow(
                                grade.courseName,
                                value = value,
                                subtitle = grade.note,
                                chevron = true,
                                onClick = { editing = grade; showEditor = true },
                            )
                        }
                    }
                }
            }
        }

        // 换算规则放在表前面：表是「当前规则长什么样」，先能选、再看表，
        // 而不是像以前那样把一套写死的分档当说明书印在页尾。
        item {
            MochiSegmentedControl(
                selectedIndex = scheme.ordinal,
                onSelect = { vm.settings.setGpaScheme(GpaScheme.entries[it]) },
                items = GpaScheme.entries.map { it.label }.toImmutableList(),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        item {
            GlassSection(
                header = "绩点换算（${scheme.label}）",
                footer = "改规则会立刻重算上方 GPA，成绩本身不动",
            ) {
                GlassListCard {
                    scheme.table().forEach { (range, point) ->
                        MochiListRow(range, value = point)
                    }
                }
            }
        }
    }

    if (showEditor) {
        GradeEditorDialog(
            editing = editing,
            semesterId = semester?.id ?: 0L,
            scheme = scheme,
            onDismiss = { showEditor = false },
            onSave = {
                vm.upsertGrade(it)
                showEditor = false
            },
            onDelete = { id ->
                vm.deleteGrade(id)
                showEditor = false
            },
        )
    }
}

@Composable
private fun GradeEditorDialog(
    editing: Grade?,
    semesterId: Long,
    scheme: GpaScheme,
    onDismiss: () -> Unit,
    onSave: (Grade) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var draft by remember(editing) {
        mutableStateOf(editing ?: Grade(semesterId = semesterId, courseName = ""))
    }
    var creditsText by remember(editing) {
        mutableStateOf(editing?.let { trimNumber(it.credits) } ?: "0")
    }
    var scoreText by remember(editing) {
        mutableStateOf(editing?.let { trimNumber(it.score) } ?: "")
    }
    val score = scoreText.toFloatOrNull()
    val creditsValue = creditsText.toFloatOrNull() ?: 0f
    val valid = draft.courseName.isNotBlank() && score != null && score in 0f..100f && creditsValue in 0f..30f

    val actions = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel) { onDismiss() },
        MochiDialogAction("保存", MochiDialogActionRole.Primary, enabled = valid) {
            onSave(draft.copy(credits = creditsValue, score = score ?: 0f))
        },
    ).let {
        if (editing != null) {
            (it + MochiDialogAction("删除", MochiDialogActionRole.Destructive) { onDelete(editing.id) }).toImmutableList()
        } else {
            it
        }
    }

    MochiDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = if (editing == null) "添加成绩" else "编辑成绩",
        dismissOnOutsideTap = true,
        actions = actions,
    ) {
        MochiDialogScrollContent(Modifier.heightIn(max = 460.dp)) {
            Text("课程名称", Modifier.padding(top = 10.dp, bottom = 4.dp), color = MochiTheme.colorScheme.onSurfaceVariant)
            MochiTextField(draft.courseName, { draft = draft.copy(courseName = it) }, placeholder = "例如：高等数学")

            Text("学分", Modifier.padding(top = 10.dp, bottom = 4.dp), color = MochiTheme.colorScheme.onSurfaceVariant)
            MochiTextField(creditsText, { creditsText = it.filter { c -> c.isDigit() || c == '.' } }, placeholder = "例如：3")

            Text("成绩（0–100）", Modifier.padding(top = 10.dp, bottom = 4.dp), color = MochiTheme.colorScheme.onSurfaceVariant)
            MochiTextField(scoreText, { scoreText = it.filter { c -> c.isDigit() || c == '.' } }, placeholder = "例如：92")

            Text("备注", Modifier.padding(top = 10.dp, bottom = 4.dp), color = MochiTheme.colorScheme.onSurfaceVariant)
            MochiTextField(draft.note, { draft = draft.copy(note = it) }, placeholder = "选填")

            if (score != null && score in 0f..100f) {
                Text(
                    "对应绩点 ${"%.1f".format(GradeCalculator.gradePoint(score, scheme))}（${scheme.label}）",
                    Modifier.padding(top = 10.dp),
                    color = MochiTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ScoreCard(modifier: Modifier, label: String, value: String, icon: String, tint: Color) {
    GlassPanel(
        modifier = modifier.height(92.dp),
        corner = 18.dp,
        tint = tint.copy(alpha = 0.12f),
    ) {
        Column(Modifier.padding(vertical = 14.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            MochiIonicon(icon, tint = tint)
            Text(value, color = MochiTheme.colorScheme.onSurface)
            Text(label, color = MochiTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun trimNumber(value: Float): String =
    if (value == value.toInt().toFloat()) value.toInt().toString() else "%.1f".format(value)
