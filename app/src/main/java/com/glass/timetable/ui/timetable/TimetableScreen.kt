package com.glass.timetable.ui.timetable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.entity.Course
import com.glass.timetable.ui.components.EmptyState
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun TimetableScreen(vm: TimetableViewModel, onOpenSettings: () -> Unit) {
    val semester by vm.activeSemester.collectAsState()
    val periods by vm.periods.collectAsState()
    val courses by vm.courses.collectAsState()
    val currentWeek by vm.currentWeek.collectAsState()

    val semId = semester?.id ?: 0L
    val start = semester?.startDate ?: 0L
    val totalWeeks = semester?.totalWeeks ?: 20
    val maxPeriod = maxOf(periods.maxOfOrNull { it.number } ?: 11, courses.maxOfOrNull { it.endPeriod } ?: 11)

    var week by remember { mutableStateOf(currentWeek) }
    LaunchedEffect(currentWeek) { week = currentWeek }

    var editing by remember { mutableStateOf<Course?>(null) }
    var editorVisible by remember { mutableStateOf(false) }

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "课表",
        subtitle = semester?.name,
        actions = {
            MochiIconButton(onClick = onOpenSettings) {
                MochiIonicon("settings", tint = MochiTheme.colorScheme.onSurface)
            }
        },
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                MochiIconButton(onClick = { week = (week - 1).coerceAtLeast(1) }) {
                    MochiIonicon("chevron-back", tint = MochiTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(12.dp))
                Text("第 $week 周", color = MochiTheme.colorScheme.onSurface)
                Spacer(Modifier.width(12.dp))
                MochiIconButton(onClick = { week = (week + 1).coerceAtMost(totalWeeks) }) {
                    MochiIonicon("chevron-forward", tint = MochiTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(12.dp))
                if (week != currentWeek) {
                    MochiButton(onClick = { week = currentWeek }) { Text("本周") }
                }
            }
        }

        if (semester == null) {
            item { EmptyState("还没有学期，去设置里导入或新建吧") }
        } else {
            item {
                WeekGrid(
                    courses = courses,
                    periods = periods,
                    week = week,
                    semesterStart = start,
                    onCellClick = { wd, p ->
                        editing = Course(
                            semesterId = semId,
                            name = "",
                            weekday = wd,
                            startPeriod = p,
                            endPeriod = p,
                            weekStart = 1,
                            weekEnd = totalWeeks,
                        )
                        editorVisible = true
                    },
                    onCourseClick = { c -> editing = c; editorVisible = true },
                )
            }
            item {
                Text(
                    "点击空白格添加课程，点击卡片编辑 · 共 ${courses.size} 条排课",
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    CourseEditorDialog(
        visible = editorVisible,
        editing = editing,
        semesterId = semId,
        maxPeriod = maxPeriod,
        totalWeeks = totalWeeks,
        onDismiss = { editorVisible = false },
        onSave = {
            vm.upsertCourse(it)
            editorVisible = false
        },
        onDelete = { id ->
            vm.deleteCourse(id)
            editorVisible = false
        },
    )
}
