package com.glass.timetable.ui.timetable

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import com.glass.timetable.data.CourseConflicts
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.ui.components.EmptyState
import com.glass.timetable.ui.components.GlassPanel
import com.glass.timetable.ui.components.shareTimetableImage
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlin.math.abs
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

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
    // 数据库第一次查询回来了没有。没回来之前什么都不画 ——
    // 所有列表流的初始值都是 empty，直接画就会先闪一遍「还没有学期 / 还没有课程」，
    // 冷启动时能看见半秒的错误状态，比空着更难受。
    val ready by vm.ready.collectAsState()

    val semId = semester?.id ?: 0L
    val start = semester?.startDate ?: 0L
    val totalWeeks = semester?.totalWeeks ?: 20
    val maxPeriod = maxOf(periods.maxOfOrNull { it.number } ?: 11, courses.maxOfOrNull { it.endPeriod } ?: 11)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val timetableLayer = rememberGraphicsLayer()

    // ready 之前 currentWeek 还是 initialValue=1，pager 若此刻创建会锁死在第 1 周，
    // 等数据到了再 scrollToPage 就有一帧「第 1 周 → 本周」的跳变。
    // ready 翻转时重建 pager，initialPage 直接用已经算好的本周，第一眼就是本周。
    // ready 之后不再变化，用户手动翻的周次不会被重置。
    val pagerState = key(ready) {
        rememberPagerState(
            initialPage = (currentWeek - 1).coerceAtLeast(0),
            pageCount = { totalWeeks.coerceAtLeast(1) },
        )
    }
    // 学期 / 当前周加载完成后跳到本周；**只跳一次**。
    //
    // 之前是 LaunchedEffect(currentWeek, ...)：currentWeek 是按日期算出来的，跨过午夜它会自己变，
    // 那一下就把正在看第 8 周的人硬拽回本周，而且是 scrollToPage 的硬跳、没有过渡。
    // 现在只在 ready 翻转（数据第一次到位）或换学期时对齐一次，之后要回本周有胶囊上的「本周」按钮。
    var alignedWeek by remember(semId, ready) { mutableStateOf(false) }
    LaunchedEffect(ready, currentWeek, totalWeeks) {
        if (!ready || alignedWeek) return@LaunchedEffect
        val target = (currentWeek - 1).coerceIn(0, totalWeeks.coerceAtLeast(1) - 1)
        pagerState.scrollToPage(target)
        alignedWeek = true
    }
    val shownWeek = pagerState.currentPage + 1

    // 翻周落位后给一下确认触感。不挂 settledPage：它在手势结束、吸附动画还没跑完的窗口就可能翻值，
    // 短脉冲已经结束、页面却还在滑，感觉像「还没划过去震就停了」。这里等三个条件同时成立：
    // 滚动已停、偏移归 0、所在周真的变了；冷启动对齐本周那次程序化跳转不震。
    val haptics = rememberMochiHaptics()
    var lastLandedPage by remember(pagerState) { mutableStateOf(pagerState.currentPage) }
    var armed by remember(pagerState) { mutableStateOf(false) }
    LaunchedEffect(pagerState) {
        snapshotFlow {
            Triple(pagerState.isScrollInProgress, pagerState.currentPageOffsetFraction, pagerState.currentPage)
        }.collect { (scrolling, frac, page) ->
            if (scrolling) {
                armed = true
            } else if (armed && abs(frac) < 0.02f) {
                if (page != lastLandedPage) {
                    lastLandedPage = page
                    haptics.confirm()
                }
                armed = false
            }
        }
    }

    var editing by remember { mutableStateOf<Course?>(null) }
    var editorVisible by remember { mutableStateOf(false) }
    var rescheduleCourse by remember { mutableStateOf<Course?>(null) }
    var rescheduleVisible by remember { mutableStateOf(false) }
    // 点课程块的第一站是「看这节课」，不是「改这节课」
    var detail by remember { mutableStateOf<Course?>(null) }
    // 长按周胶囊 → 快捷跳周面板
    var quickPick by remember { mutableStateOf(false) }
    // 导出课表图片用的离屏图层。**只在分享那一瞬间录制**：
    // 每帧都 record 整片网格，是上下滑动「发涩」的主要来源之一
    // （一屏十几块玻璃 + 整页内容每帧重录一遍）。
    var capturing by remember { mutableStateOf(false) }
    // 自己持有列表状态：分享时需要知道当前滚到哪，也方便以后做「滚回今天」。
    val listState = rememberLazyListState()
    // 真等久了（冷启动开库）才出转圈：正常情况下 ready 一两帧就到了，
    // 立刻画转圈反而会闪一下。
    var slowLoading by remember { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (!ready) {
            delay(220)
            if (!ready) slowLoading = true
        } else {
            slowLoading = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        MochiLazyCompactTitleScaffold(
            background = Color.Transparent,
            // 列表状态由本页持有，只为了能把「正在上下滚」这个信号交给课程块
            listState = listState,
            // 紧凑标题栏：原来的一整块大标题（约 90dp）把课表往下压了快一格，
            // 而「这是课表」这件事标签栏第一项已经写着了，标题只保留一行 inline 小字 + 两个操作。
            title = "课表",
            contentSpacing = 8.dp,
            actions = {
                MochiIconButton(
                    enabled = semester != null && courses.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            capturing = true
                            // 等两帧：第一帧把内容录进图层，第二帧确保录制完成
                            withFrameNanos { }
                            withFrameNanos { }
                            shareTimetableImage(context, timetableLayer)
                            capturing = false
                        }
                    },
                ) {
                    MochiIonicon("share", tint = MochiTheme.colorScheme.onSurface)
                }
                MochiIconButton(onClick = onOpenSettings) {
                    MochiIonicon("settings", tint = MochiTheme.colorScheme.onSurface)
                }
            },
        ) {
            item {
                // 数据没到之前占住同样的高度（周胶囊 46dp + 上下 2dp），
                // 免得内容出现时整页往下跳一格。
                if (!ready) {
                    Spacer(Modifier.height(50.dp))
                } else {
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
            }

            if (!ready) {
                // 等数据库第一轮查询：先空着，等久了才出转圈（见上面的 slowLoading）
                if (slowLoading) {
                    item {
                        Box(
                            Modifier.fillMaxWidth().height(220.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            MochiActivityIndicator()
                        }
                    }
                }
            } else if (semester == null) {
                item { EmptyState("还没有学期，去设置里导入或新建吧") }
            } else {
                // 「下一节课」只在看本周时有意义：翻到第 12 周还顶着今天的倒计时会误导。
                // 放在周胶囊下面而不是最上面 —— 胶囊是页面锚点，位置不该被这条卡片顶下去。
                // `semester` 是 by 委托的局部变量，编译器不给它做 smart cast，先落到普通 val 上。
                val sem = semester
                if (sem != null) {
                    // 灵动岛式弹入/弹出：卡片 item 一直占着，显隐由「当前滑到的位置离本周多远」实时驱动，
                    // 翻周拖拽过程中就跟着涨缩，不用等落位。高度从 0 涨到卡片自然高，下面课表整体下移；
                    // 收起时整体上移。自然高度只在完全展开时采样，收起过程中冻结，避免矮约束反过来把
                    // 量高压小形成反馈环。注意：LazyListScope 正文不是 @Composable，remember /
                    // animateFloatAsState / LocalDensity 必须放进 item{} 的 @Composable lambda 里。
                    item {
                        val targetIndex = (currentWeek - 1).coerceIn(0, totalWeeks.coerceAtLeast(1) - 1)
                        val currentPos = pagerState.currentPage + pagerState.currentPageOffsetFraction
                        val liveP = (1f - abs(currentPos - targetIndex)).coerceIn(0f, 1f)
                        var containerW by remember { mutableIntStateOf(0) }
                        var naturalH by remember { mutableIntStateOf(0) }
                        // 低阻尼弹簧：展开带一点过冲，像岛消息顶出来；刚度压住不拖泥带水。
                        val cardP by animateFloatAsState(
                            targetValue = liveP,
                            animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f),
                            label = "nextCard",
                        )
                        val density = LocalDensity.current
                        val risePx = with(density) { 10.dp.toPx() }
                        // 收起态对齐上面那颗周胶囊：172 宽、圆角 23 的窄胶囊；
                        // 高度直接收到 0 —— 收起时不预留胶囊高 slot，课表才能回到默认位置。
                        val pillW = 172.dp
                        val pillH = 46.dp
                        val expandedW = if (containerW > 0) with(density) { containerW.toDp() } else pillW
                        val expandedH = if (naturalH > 0) with(density) { naturalH.toDp() } else pillH

                        // 离屏松约束测量卡片自然高度：收起态的矮约束会反过来把量高压小，
                        // 所以单独放一份到屏幕外量尺寸，避免形成测量反馈环。
                        Box(
                            Modifier.layout { measurable, constraints ->
                                val loose = Constraints(maxWidth = constraints.maxWidth, maxHeight = Constraints.Infinity)
                                val placeable = measurable.measure(loose)
                                layout(0, 0) {
                                    placeable.place(-10000, -10000)
                                }
                            },
                        ) {
                            Box(Modifier.onSizeChanged { naturalH = it.height }) {
                                NextClassCard(
                                    semesterStart = sem.startDate,
                                    totalWeeks = sem.totalWeeks,
                                    courses = courses,
                                    periods = periods,
                                    cancellations = cancellations,
                                    reschedules = reschedules,
                                )
                            }
                        }

                        Box(
                            Modifier
                                .fillMaxWidth()
                                .onSizeChanged { containerW = it.width },
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Box(
                                Modifier
                                    .width(lerp(pillW, expandedW, cardP))
                                    .height(lerp(0.dp, expandedH, cardP))
                                    .clip(RoundedCornerShape(lerp(23.dp, 18.dp, cardP)))
                                    .alpha(cardP)
                                    .graphicsLayer {
                                        // 锚定顶边中点（对准周胶囊底边中点），只留一点点纵向回弹，
                                        // 不靠横向缩放 —— 避免把卡片文字挤扁。
                                        transformOrigin = TransformOrigin(0.5f, 0f)
                                        translationY = (1f - cardP) * risePx
                                    },
                            ) {
                                NextClassCard(
                                    semesterStart = sem.startDate,
                                    totalWeeks = sem.totalWeeks,
                                    courses = courses,
                                    periods = periods,
                                    cancellations = cancellations,
                                    reschedules = reschedules,
                                )
                            }
                        }
                    }
                }
                item {
                    Box(
                        Modifier.fillMaxWidth().drawWithContent {
                            if (capturing) {
                                timetableLayer.record { this@drawWithContent.drawContent() }
                                drawLayer(timetableLayer)
                            } else {
                                drawContent()
                            }
                        }
                    ) {
                        // 翻周不冻结玻璃：库的 GlassScroll（滚动期间降分辨率）和 motionKey
                        // （刚性位移复用取样）已经处理了运动中的开销，外面再冻一次只是把
                        // 几十块玻璃的节点整批拆装一遍 —— 那才是「起手卡一下」的来源。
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
                            GlassPanel(
                                modifier = Modifier.align(Alignment.Center).width(248.dp).height(86.dp),
                                corner = 20.dp,
                                tint = MochiTheme.colorScheme.primary.copy(alpha = 0.10f),
                                fallback = MochiTheme.colorScheme.surface.copy(alpha = 0.86f),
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
            totalWeeks = totalWeeks,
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
            onCancelWeeks = { weeks ->
                vm.cancelCourseWeeks(detailCourse, weeks)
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
