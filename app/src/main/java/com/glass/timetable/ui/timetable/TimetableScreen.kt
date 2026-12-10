package com.glass.timetable.ui.timetable

import androidx.compose.animation.core.spring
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
import android.widget.Toast
import com.glass.timetable.data.CourseConflicts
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
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme

/** 周切换的滚动弹簧：默认的 pager 动画偏软，翻一周要 400ms 才停稳。 */
private val WeekScrollSpec = spring<Float>(
    dampingRatio = 0.92f,
    stiffness = 900f,
    visibilityThreshold = 0.5f,
)

@Composable
fun TimetableScreen(vm: TimetableViewModel, onOpenSettings: () -> Unit) {
    val semester by vm.activeSemester.collectAsState()
    val periods by vm.periods.collectAsState()
    val courses by vm.courses.collectAsState()
    val cancellations by vm.cancellations.collectAsState()
    val reschedules by vm.reschedules.collectAsState()
    val currentWeek by vm.currentWeek.collectAsState()
    val style by vm.settings.gridStyle.collectAsState()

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
    // 点课程块的第一站是「看这节课」，不是「改这节课」
    var detail by remember { mutableStateOf<Course?>(null) }
    // 长按周胶囊 → 快捷跳周面板
    var quickPick by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        MochiLazyCompactTitleScaffold(
            background = Color.Transparent,
            // 紧凑标题栏：原来的一整块大标题（约 90dp）把课表往下压了快一格，
            // 而「这是课表」这件事标签栏第一项已经写着了，标题只保留一行 inline 小字 + 两个操作。
            title = "课表",
            contentSpacing = 8.dp,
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
                WeekSwitcher(
                    shownWeek = shownWeek,
                    currentWeek = currentWeek,
                    totalWeeks = totalWeeks,
                    offsetFraction = { pagerState.currentPageOffsetFraction },
                    onPrev = {
                        scope.launch { pagerState.animateScrollToPage((shownWeek - 2).coerceAtLeast(0), animationSpec = WeekScrollSpec) }
                    },
                    onNext = {
                        scope.launch {
                            pagerState.animateScrollToPage(
                                shownWeek.coerceAtMost(totalWeeks - 1),
                                animationSpec = WeekScrollSpec,
                            )
                        }
                    },
                    onToday = {
                        scope.launch {
                            pagerState.animateScrollToPage((currentWeek - 1).coerceAtLeast(0), animationSpec = WeekScrollSpec)
                        }
                    },
                    onLongPress = { quickPick = true },
                )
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
                            style = style,
                            isDark = MochiTheme.colorScheme.isDark,
                            onCourseMoved = { course, wd, from, to, adjusted ->
                                val moved = course.copy(weekday = wd, startPeriod = from, endPeriod = to)
                                val conflicts = CourseConflicts.find(moved, courses, totalWeeks)
                                if (conflicts.isNotEmpty()) {
                                    Toast.makeText(
                                        context,
                                        "已移动，但与「${conflicts.first().name}」时段重叠",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                                if (adjusted) {
                                    vm.setReschedule(course, shownWeek, wd, from, to, course.classroom)
                                } else {
                                    vm.upsertCourse(moved)
                                }
                            },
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
                                // 先看详情，要不要改由详情里的「编辑 / 本周调课 / 本周停课」决定。
                                // 直接弹编辑表单等于替用户预设了「我要改」，还容易误触改坏排课。
                                detail = courses.firstOrNull { it.id == clicked.id } ?: clicked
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
                        "点击空白格添加，点击卡片查看详情，长按卡片可拖动 / 上下拉伸调整时间 · 共 ${courses.size} 条排课",
                        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            // 为悬浮标签栏 + 手势条留出底部空间，避免最后一行内容被遮挡。
            item { Spacer(Modifier.height(104.dp)) }
        }

        WeekQuickPicker(
            visible = quickPick,
            shownWeek = shownWeek,
            currentWeek = currentWeek,
            totalWeeks = totalWeeks,
            onPick = { w ->
                quickPick = false
                scope.launch {
                    // 跨十几周用 scrollToPage 直接落位：连续翻页动画要点好几秒，比手点还慢
                    pagerState.scrollToPage((w - 1).coerceIn(0, totalWeeks.coerceAtLeast(1) - 1))
                }
            },
            onDismiss = { quickPick = false },
        )
    }

    val detailCourse = detail
    if (detailCourse != null) {
        val adjusted = reschedules.firstOrNull { it.courseId == detailCourse.id && it.week == shownWeek }
        val periodsStart = periods.firstOrNull { it.number == detailCourse.startPeriod }?.startTime
        val periodsEnd = periods.firstOrNull { it.number == detailCourse.endPeriod }?.endTime
        CourseDetailDialog(
            visible = true,
            course = detailCourse,
            week = shownWeek,
            timeText = if (periodsStart != null && periodsEnd != null) "$periodsStart - $periodsEnd" else null,
            classroomText = adjusted?.classroom?.ifBlank { null } ?: detailCourse.classroom.ifBlank { null },
            adjustedThisWeek = adjusted != null,
            canceledThisWeek = cancellations.any { it.courseId == detailCourse.id && it.week == shownWeek },
            onDismiss = { detail = null },
            onEdit = {
                editing = detailCourse
                editorVisible = true
                detail = null
            },
            onReschedule = {
                rescheduleCourse = detailCourse
                rescheduleVisible = true
                detail = null
            },
            onCancelWeek = {
                vm.cancelCourseWeek(detailCourse, shownWeek)
                detail = null
            },
        )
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
