package com.glass.timetable.ui.timetable

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.ui.components.EmptyState
import com.glass.timetable.ui.components.shareTimetableImage
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme

@Composable
fun TimetableScreen(vm: TimetableViewModel, onOpenSettings: () -> Unit) {
    val semester by vm.activeSemester.collectAsState()
    val periods by vm.periods.collectAsState()
    val courses by vm.courses.collectAsState()
    val cancellations by vm.cancellations.collectAsState()
    val reschedules by vm.reschedules.collectAsState()
    val currentWeek by vm.currentWeek.collectAsState()
    val cellHeightDp by vm.settings.cellHeight.collectAsState()
    val blockCornerDp by vm.settings.blockCorner.collectAsState()
    val blockGapDp by vm.settings.blockGap.collectAsState()
    val blockAlpha by vm.settings.blockAlpha.collectAsState()
    val showClassroom by vm.settings.showClassroom.collectAsState()
    val showTeacher by vm.settings.showTeacher.collectAsState()
    val showWeekends by vm.settings.showWeekends.collectAsState()
    val weekStartSunday by vm.settings.weekStartSunday.collectAsState()
    val showTimeColumn by vm.settings.showTimeColumn.collectAsState()
    val showGridLines by vm.settings.showGridLines.collectAsState()
    val fontScale by vm.settings.fontScale.collectAsState()
    val contentStyle by vm.settings.contentStyle.collectAsState()
    val colorMode by vm.settings.colorMode.collectAsState()
    val displayDays = remember(showWeekends, weekStartSunday) {
        when {
            !showWeekends -> (1..5).toList()
            weekStartSunday -> listOf(7, 1, 2, 3, 4, 5, 6)
            else -> (1..7).toList()
        }
    }

    val semId = semester?.id ?: 0L
    val start = semester?.startDate ?: 0L
    val totalWeeks = semester?.totalWeeks ?: 20
    val maxPeriod = maxOf(periods.maxOfOrNull { it.number } ?: 11, courses.maxOfOrNull { it.endPeriod } ?: 11)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val timetableLayer = rememberGraphicsLayer()

    val pagerState = rememberPagerState(
        initialPage = (currentWeek - 1).coerceAtLeast(0),
        pageCount = { totalWeeks.coerceAtLeast(1) },
    )
    // 学期 / 当前周加载完成后跳到本周；用户滑动只改变 pager，不会被反向重置。
    LaunchedEffect(currentWeek, totalWeeks) {
        val target = (currentWeek - 1).coerceIn(0, totalWeeks.coerceAtLeast(1) - 1)
        pagerState.scrollToPage(target)
    }
    val shownWeek = pagerState.currentPage + 1

    var editing by remember { mutableStateOf<Course?>(null) }
    var editorVisible by remember { mutableStateOf(false) }
    var rescheduleCourse by remember { mutableStateOf<Course?>(null) }
    var rescheduleVisible by remember { mutableStateOf(false) }

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "课表",
        subtitle = semester?.name,
        contentSpacing = 10.dp,
        actions = {
            MochiIconButton(
                enabled = semester != null && courses.isNotEmpty(),
                onClick = { scope.launch { shareTimetableImage(context, timetableLayer) } },
            ) {
                MochiIonicon("share", tint = MochiTheme.colorScheme.onSurface)
            }
            MochiIconButton(onClick = onOpenSettings) {
                MochiIonicon("settings", tint = MochiTheme.colorScheme.onSurface)
            }
        },
    ) {
        item {
            // 周切换收进一颗主题色玻璃胶囊：左右箭头不再各自一个大圆，和标题区、课表网格保持同一条中轴。
            val weekGlass = MochiGlass(
                tint = MochiTheme.colorScheme.primary.copy(alpha = 0.12f),
                adaptive = false,
                fallback = MochiTheme.colorScheme.surface.copy(alpha = 0.80f),
            )
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
                MochiGlassSurface(
                    // MochiGlassSurface 的内容按 matchParentSize 摆放，自身不会被子项撑开，必须给明确尺寸。
                    modifier = Modifier.align(Alignment.Center).width(168.dp).height(44.dp),
                    cornerRadius = 22.dp,
                    material = weekGlass,
                ) {
                    Row(
                        Modifier.height(44.dp).padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiIconButton(
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage((shownWeek - 2).coerceAtLeast(0))
                                }
                            },
                            style = MochiButtonStyle.Text,
                            size = 40.dp,
                        ) {
                            MochiIonicon("chevron-back", tint = MochiTheme.colorScheme.primary)
                        }
                        Text(
                            "第 $shownWeek 周",
                            Modifier.widthIn(min = 72.dp),
                            color = MochiTheme.colorScheme.onSurface,
                            style = TextStyle(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            ),
                        )
                        MochiIconButton(
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage(shownWeek.coerceAtMost(totalWeeks - 1))
                                }
                            },
                            style = MochiButtonStyle.Text,
                            size = 40.dp,
                        ) {
                            MochiIonicon("chevron-forward", tint = MochiTheme.colorScheme.primary)
                        }
                    }
                }
                if (shownWeek != currentWeek) {
                    MochiButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage((currentWeek - 1).coerceAtLeast(0))
                            }
                        },
                        style = MochiButtonStyle.Text,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    ) {
                        Text("本周", color = MochiTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (semester == null) {
            item { EmptyState("还没有学期，去设置里导入或新建吧") }
        } else {
            item {
                Box(
                    Modifier.fillMaxWidth().drawWithContent {
                        timetableLayer.record { this@drawWithContent.drawContent() }
                        drawLayer(timetableLayer)
                    }
                ) {
                    WeekPager(
                        courses = courses,
                        periods = periods,
                        pagerState = pagerState,
                        semesterStart = start,
                        cancellations = cancellations,
                        reschedules = reschedules,
                        displayDays = displayDays,
                        cellHeight = cellHeightDp.dp,
                        blockCorner = blockCornerDp.dp,
                        blockGap = blockGapDp.dp,
                        blockAlpha = blockAlpha / 100f,
                        showTimeColumn = showTimeColumn,
                        showGridLines = showGridLines,
                        fontScale = fontScale / 100f,
                        contentStyle = contentStyle,
                        colorMode = colorMode,
                        showClassroom = showClassroom,
                        showTeacher = showTeacher,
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
                        onCourseClick = { clicked ->
                            val base = courses.firstOrNull { it.id == clicked.id } ?: clicked
                            if (reschedules.any { it.courseId == base.id && it.week == shownWeek }) {
                                rescheduleCourse = base
                                rescheduleVisible = true
                            } else {
                                editing = base
                                editorVisible = true
                            }
                        },
                    )
                    // 整学期还没有任何课程时，在网格中央给一条轻量引导（不拦截点击，点空格仍可添加）。
                    if (courses.isEmpty()) {
                        MochiGlassSurface(
                            modifier = Modifier.align(Alignment.Center).width(248.dp).height(86.dp),
                            cornerRadius = 20.dp,
                            material = MochiGlass(
                                tint = MochiTheme.colorScheme.primary.copy(alpha = 0.10f),
                                adaptive = false,
                                fallback = MochiTheme.colorScheme.surface.copy(alpha = 0.86f),
                            ),
                        ) {
                            Column(
                                Modifier.fillMaxSize().padding(horizontal = 18.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    "还没有课程",
                                    color = MochiTheme.colorScheme.onSurface,
                                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                )
                                Text(
                                    "点击空白格添加，或到设置里导入",
                                    color = MochiTheme.colorScheme.onSurfaceVariant,
                                    style = TextStyle(fontSize = 12.sp),
                                )
                            }
                        }
                    }
                }
            }
            val canceledNames = cancellations
                .filter { it.week == shownWeek }
                .mapNotNull { c -> courses.firstOrNull { it.id == c.courseId }?.name }
            if (canceledNames.isNotEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "第 $shownWeek 周停课：${canceledNames.joinToString("、")}",
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                        MochiButton(onClick = { vm.restoreWeek(shownWeek) }) {
                            Text("恢复本周停课")
                        }
                    }
                }
            }
            val adjustedForWeek = reschedules.filter { it.week == shownWeek }
            if (adjustedForWeek.isNotEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        adjustedForWeek.forEach { r ->
                            val name = courses.firstOrNull { it.id == r.courseId }?.name
                            if (name != null) {
                                Text(
                                    "本周调课：$name → ${WeekUtils.dayName(r.weekday)} 第 ${r.startPeriod}-${r.endPeriod} 节" +
                                        if (r.classroom.isNotBlank()) " · ${r.classroom}" else "",
                                    color = MochiTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "点击空白格添加课程，点击卡片编辑 · 共 ${courses.size} 条排课",
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // 为悬浮标签栏 + 手势条留出底部空间，避免最后一行内容被遮挡。
        item { Spacer(Modifier.height(104.dp)) }
    }

    CourseEditorDialog(
        visible = editorVisible,
        editing = editing,
        semesterId = semId,
        maxPeriod = maxPeriod,
        totalWeeks = totalWeeks,
        courses = courses,
        onDismiss = { editorVisible = false },
        onSave = {
            vm.upsertCourse(it)
            editorVisible = false
        },
        onDelete = { id ->
            vm.deleteCourse(id)
            editorVisible = false
        },
        onDuplicate = { c ->
            vm.upsertCourse(c.copy(id = 0, name = "${c.name}（副本）"))
            editorVisible = false
        },
        shownWeek = shownWeek,
        onCancelThisWeek = editing
            ?.takeIf { it.id != 0L && it.occursInWeek(shownWeek) }
            ?.let { course ->
                {
                    vm.cancelCourseWeek(course, shownWeek)
                    editorVisible = false
                }
            },
        onRescheduleThisWeek = editing
            ?.takeIf { it.id != 0L && it.occursInWeek(shownWeek) }
            ?.let { course ->
                {
                    rescheduleCourse = course
                    rescheduleVisible = true
                    editorVisible = false
                }
            },
    )

    val target = rescheduleCourse
    if (target != null) {
        RescheduleDialog(
            visible = rescheduleVisible,
            course = target,
            week = shownWeek,
            maxPeriod = maxPeriod,
            existing = reschedules.firstOrNull { it.courseId == target.id && it.week == shownWeek },
            onDismiss = { rescheduleVisible = false },
            onSave = { weekday, start, end, classroom ->
                vm.setReschedule(target, shownWeek, weekday, start, end, classroom)
                rescheduleVisible = false
            },
            onRestore = {
                vm.restoreReschedule(target.id, shownWeek)
                rescheduleVisible = false
            },
        )
    }
}
