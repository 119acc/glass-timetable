package com.glass.timetable.ui.grades

import com.glass.timetable.ui.components.GlassListCard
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
import com.glass.timetable.data.entity.Grade
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogScrollContent
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme

@Composable
fun GradesScreen(vm: TimetableViewModel, onBack: () -> Unit) {
    val grades by vm.grades.collectAsState()
    val semester by vm.activeSemester.collectAsState()
    var editing by remember { mutableStateOf<Grade?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val gpa = GradeCalculator.weightedGpa(grades)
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
            MochiListSection(header = "成绩记录", footer = "共 ${grades.size} 门 · 点击可编辑") {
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

        item {
            MochiListSection(header = "绩点换算（4.0 制）") {
                GlassListCard {
                    MochiListRow("90 – 100", value = "4.0")
                    MochiListRow("85 – 89", value = "3.7")
                    MochiListRow("82 – 84", value = "3.3")
                    MochiListRow("78 – 81", value = "3.0")
                    MochiListRow("75 – 77", value = "2.7")
                    MochiListRow("72 – 74", value = "2.3")
                    MochiListRow("68 – 71", value = "2.0")
                    MochiListRow("64 – 67", value = "1.5")
                    MochiListRow("60 – 63", value = "1.0")
                    MochiListRow("60 以下", value = "0")
                }
            }
        }
    }

    if (showEditor) {
        GradeEditorDialog(
            editing = editing,
            semesterId = semester?.id ?: 0L,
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
                    "对应绩点 ${"%.1f".format(GradeCalculator.gradePoint(score))}",
                    Modifier.padding(top = 10.dp),
                    color = MochiTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ScoreCard(modifier: Modifier, label: String, value: String, icon: String, tint: Color) {
    MochiGlassSurface(
        modifier = modifier.height(92.dp),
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

private fun trimNumber(value: Float): String =
    if (value == value.toInt().toFloat()) value.toInt().toString() else "%.1f".format(value)
