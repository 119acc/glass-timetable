package com.glass.timetable.ui.settings

import com.glass.timetable.ui.components.GlassListCard
import android.widget.Toast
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.glass.timetable.data.DefaultData
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Period
import com.glass.timetable.data.entity.Semester
import com.glass.timetable.ui.components.rememberDatePicker
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AcademicSettingsScreen(vm: TimetableViewModel, onBack: () -> Unit) {
    val semesters by vm.semesters.collectAsState()
    val periods by vm.periods.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickDate = rememberDatePicker()
    var semesterEditor by remember { mutableStateOf<Semester?>(null) }
    var showNewSemester by remember { mutableStateOf(false) }
    var periodEditor by remember { mutableStateOf<Period?>(null) }
    var showNewPeriod by remember { mutableStateOf(false) }

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "学期与作息",
        navigationIcon = { MochiBackButton(onClick = onBack) },
        actions = {
            MochiIconButton(onClick = { showNewSemester = true }) {
                MochiIonicon("add", tint = MochiTheme.colorScheme.primary)
            }
        },
    ) {
        item {
            MochiListSection(header = "学期", footer = "点击学期切换当前课表，点击右侧图标编辑") {
                GlassListCard {
                    if (semesters.isEmpty()) MochiListRow("暂无学期")
                    semesters.forEach { semester ->
                        MochiListRow(
                            title = semester.name,
                            subtitle = "${fullDate(semester.startDate)} 开始 · ${semester.totalWeeks} 周",
                            value = if (semester.isActive) "当前" else "",
                            trailing = {
                                MochiIconButton(onClick = { semesterEditor = semester }) {
                                    MochiIonicon("create", tint = MochiTheme.colorScheme.primary)
                                }
                            },
                            onClick = { vm.setActiveSemester(semester.id) },
                        )
                    }
                    MochiListButton("新建学期", onClick = { showNewSemester = true })
                }
            }
        }
        item {
            MochiListSection(header = "作息节次", footer = "作息为全局设置，修改后会自动重排提醒") {
                GlassListCard {
                    if (periods.isEmpty()) MochiListRow("暂无节次")
                    periods.forEach { period ->
                        MochiListRow(
                            title = "第 ${period.number} 节${if (period.label.isBlank()) "" else " · ${period.label}"}",
                            subtitle = "${period.startTime}–${period.endTime}",
                            chevron = true,
                            onClick = { periodEditor = period },
                        )
                    }
                    MochiListButton("添加节次", onClick = { showNewPeriod = true })
                }
            }
        }
    }

    SemesterEditorDialog(
        visible = showNewSemester || semesterEditor != null,
        editing = semesterEditor,
        pickDate = pickDate,
        onDismiss = { showNewSemester = false; semesterEditor = null },
        onSave = {
            vm.upsertSemester(it.copy(startDate = WeekUtils.startOfWeek(it.startDate)))
            showNewSemester = false
            semesterEditor = null
        },
        onDelete = {
            vm.deleteSemester(it)
            semesterEditor = null
        },
    )

    val nextPeriodNumber = (periods.maxOfOrNull { it.number } ?: 0) + 1
    PeriodEditorDialog(
        visible = showNewPeriod || periodEditor != null,
        editing = periodEditor,
        number = periodEditor?.number ?: nextPeriodNumber,
        onDismiss = { showNewPeriod = false; periodEditor = null },
        onSave = { period ->
            val updated = periods.filter { it.number != period.number } + period
            vm.replacePeriods(updated.sortedBy { it.number })
            showNewPeriod = false
            periodEditor = null
        },
        onDelete = { number ->
            scope.launch {
                if (vm.isPeriodInUse(number)) {
                    Toast.makeText(context, "该节次仍被课程使用，请先调整相关课程", Toast.LENGTH_SHORT).show()
                } else {
                    vm.replacePeriods(periods.filterNot { it.number == number })
                    periodEditor = null
                }
            }
        },
    )
}

@Composable
private fun SemesterEditorDialog(
    visible: Boolean,
    editing: Semester?,
    pickDate: (Long, (Long) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Semester) -> Unit,
    onDelete: (Long) -> Unit,
) {
    if (!visible) return
    var draft by remember(editing) {
        mutableStateOf(editing ?: Semester(
            name = "",
            startDate = DefaultData.thisWeekMonday(),
            totalWeeks = 20,
        ))
    }
    val actions = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel) { onDismiss() },
        MochiDialogAction("保存", MochiDialogActionRole.Primary, enabled = draft.name.isNotBlank()) {
            onSave(draft.copy(name = draft.name.trim()))
        },
    ).let {
        if (editing == null) it else (it + MochiDialogAction("删除", MochiDialogActionRole.Destructive) {
            onDelete(editing.id)
        }).toImmutableList()
    }
    ui.feice.mochi.basic.MochiDialog(visible, onDismiss, if (editing == null) "新建学期" else "编辑学期", actions) {
        MochiTextField(draft.name, { draft = draft.copy(name = it) }, placeholder = "例如：2026-2027 学年第二学期")
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("第 1 周周一", color = MochiTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            MochiButton(onClick = { pickDate(draft.startDate) { draft = draft.copy(startDate = it) } }) {
                Text(fullDate(draft.startDate))
            }
        }
        Text(
            "总周数：${draft.totalWeeks} 周",
            Modifier.padding(top = 12.dp),
            color = MochiTheme.colorScheme.onSurfaceVariant,
        )
        MochiSlider(
            value = draft.totalWeeks.toFloat(),
            onValueChange = { draft = draft.copy(totalWeeks = it.toInt().coerceIn(1, 52)) },
            valueRange = 1f..52f,
            steps = 50,
        )
    }
}

@Composable
private fun PeriodEditorDialog(
    visible: Boolean,
    editing: Period?,
    number: Int,
    onDismiss: () -> Unit,
    onSave: (Period) -> Unit,
    onDelete: (Int) -> Unit,
) {
    if (!visible) return
    var draft by remember(editing, number) {
        mutableStateOf(editing ?: Period(number, "08:00", "08:45"))
    }
    val start = WeekUtils.parseTime(draft.startTime)
    val end = WeekUtils.parseTime(draft.endTime)
    val valid = start >= 0 && end > start
    val actions = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel) { onDismiss() },
        MochiDialogAction("保存", MochiDialogActionRole.Primary, enabled = valid) { onSave(draft) },
    ).let {
        if (editing == null) it else (it + MochiDialogAction("删除", MochiDialogActionRole.Destructive) {
            onDelete(editing.number)
        }).toImmutableList()
    }
    ui.feice.mochi.basic.MochiDialog(visible, onDismiss, "第 $number 节", actions) {
        MochiTextField(draft.label, { draft = draft.copy(label = it) }, placeholder = "名称（选填）")
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            MochiTextField(
                draft.startTime,
                { draft = draft.copy(startTime = it) },
                modifier = Modifier.weight(1f),
                placeholder = "08:00",
            )
            Spacer(Modifier.width(8.dp))
            MochiTextField(
                draft.endTime,
                { draft = draft.copy(endTime = it) },
                modifier = Modifier.weight(1f),
                placeholder = "08:45",
            )
        }
        Text(
            if (valid) "使用 24 小时制，例如 08:00" else "结束时间必须晚于开始时间",
            Modifier.padding(top = 8.dp),
            color = if (valid) MochiTheme.colorScheme.onSurfaceVariant else MochiTheme.colorScheme.error,
        )
    }
}

private fun fullDate(millis: Long): String =
    SimpleDateFormat("yyyy年M月d日", Locale.CHINA).format(Date(millis))
