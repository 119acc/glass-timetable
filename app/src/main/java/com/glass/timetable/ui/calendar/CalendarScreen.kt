package com.glass.timetable.ui.calendar

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.CourseColors
import com.glass.timetable.data.DualTone
import com.glass.timetable.data.GridStyle
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Homework
import com.glass.timetable.data.entity.ScheduleEvent
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.rememberDatePicker
import com.glass.timetable.ui.components.rememberToday
import com.glass.timetable.viewmodel.TimetableViewModel
import com.nlf.calendar.Lunar
import com.nlf.calendar.Solar
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.navigation.LocalMochiBottomBarInset
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** 横向可翻的月份范围：当前月前后各 24 个月（共 49 页）。 */
private const val MONTHS_BACK = 24
private const val MONTHS_FORWARD = 24

/** 一个月最多 6 行（4 行的月份也存在：2 月 1 号正好是周一时）。 */
private const val MAX_ROWS = 6

/** 这个月排成几行（4~6）。行数按实际月份走，行高才是恒定的那一项。 */
private fun rowsOf(month: YearMonth): Int =
    ((month.atDay(1).dayOfWeek.value - 1) + month.lengthOfMonth() + 6) / 7

/** 展开态一周（一行）的高度。拉伸时行高变大，但字号不变。 */
private val WeekRowHeight = 58.dp

/** 拉伸到底时一行最多这么高（再高就该翻月了，一天也塞不下更多字）。 */
private val MaxWeekRowHeight = 128.dp

/**
 * 一天里到底排得下几行「小标识」：数字方块 38 + 农历 13 + 上下留白 2 = 53dp，
 * 每条标识 16 + 2 间距 = 18dp。排不下就是 0 —— 退回原来的小圆点。
 */
private fun markSlots(rowHeight: Dp): Int =
    ((rowHeight.value - 53f) / 18f).toInt().coerceIn(0, 3)

/** 倒计时分组卡里一行的高度（两行文字 + 留白），用来算「这一屏能放几行」。 */
private val AgendaRowHeight = 62.dp
private val AgendaRowPitch = AgendaRowHeight
/** 「还有 N 项」那一行的高度。 */
private val AgendaHintHeight = 26.dp
/** 面板顶部分段控件占掉的高度：控件本身 40dp + 下面 8dp 间距。 */
private val AgendaTabBarHeight = 48.dp
/** 列表面板顶边与上方摘要条之间的空隙（面板内部还有 6dp 顶部内边距，实际视觉约 20dp）。 */
private val PanelTopGap = 14.dp

/** 拖动松手时的四个停靠档位：列表铺满 / 一周 / 整月 / 拉伸。 */
private val PosStops = floatArrayOf(-2f, -1f, 0f, 1f)

/**
 * 松手回弹的规格：临界阻尼（dampingRatio = 1）+ 偏硬的刚度。
 * 之前用 DampingRatioMediumBouncy，收尾会轻微过冲再弹回来 —— 就是用户说的「还有弹性」。
 * 刚度取 620 而不是 StiffnessMediumLow(400)：400 收尾偏"软绵"，看着像被橡皮筋拉住。
 */
private const val SettleStiffness = 620f

/**
 * 刚度按「这一跳要走多远」取，而不是全程一个值：
 *   · 半档到一档（最常见：整月 ⇄ 一周）→ 780，收得又快又稳，像被吸过去
 *   · 两档（一口气从盖满回到整月）→ 520，软一点，避免长距离甩动时尾巴发飘
 * 临界阻尼不变，所以三种情况都不会过冲。
 */
private fun settleStiffness(distance: Float): Float = when {
    distance < 0.9f -> 780f
    distance < 1.6f -> SettleStiffness
    else -> 520f
}

/**
 * 把甩手的初速压到「临界阻尼也不会过冲」的上限以内。
 *
 * 临界阻尼系统的位移 x(t) = (x0 + (v0 + ω·x0)·t)·e^(-ωt)，
 * 只有 v0 > ω·|x0| 时才会越过目标点再荡回来。所以把 v0 夹在 0.55·ω·距离 以内，
 * 数学上就不可能过冲 —— 这是"完全没有弹性"的充分条件，而不是靠调参碰运气。
 */
private fun safeInitialVelocity(velocity: Float, distance: Float, stiffness: Float): Float {
    val omega = sqrt(stiffness)                // 单位质量下 ω = √k
    val limit = omega * distance * 0.55f
    return velocity.coerceIn(-limit, limit)
}

/**
 * 日历页（替换原来的「今日」）。
 *
 * 四档状态，**整屏**上下拖拽驱动（日历、农历、下面的倒计时卡片作为整体一起动）：
 *   上划 → 收缩成一周（保留选中日所在那一周，非当月时保留中间行）
 *   不动 → 展开整月
 *   下拉 → 拉伸（行高变大、字号不变，标记点换成带名字的小标识）
 *   再下拉 → 倒计时面板贴底长满整页，把日历盖掉（渐进渐出）
 *
 * 为什么自己排版而不是套现成日历库：能直接用的成品（kizitonwose 5.4k★、
 * mateusz800/Expandable-Compose-Calendar）都是「月/周两档切换」，没有连续拖拽；
 * 而且上一版用 kizitonwose 的 Fill 模式时，整月塞进「一周高」的盒子会被 LazyLayout
 * 按父约束布局并垂直居中，收缩后固定错行。日期网格用 java.time 算（月首偏移 + 6×7 格），
 * 不会出错，所以这里只借用成熟产品的**行为规格**：固定 6 行、今天实心、选中描边、整屏拖拽。
 * 农历/节气/节日仍走 cn.6tail:lunar。
 */
@Composable
fun CalendarScreen(vm: TimetableViewModel, onOpenSettings: () -> Unit) {
    val homework by vm.homework.collectAsState()
    val exams by vm.exams.collectAsState()
    val events by vm.events.collectAsState()
    val eventRemindersOn by vm.settings.eventRemindersEnabled.collectAsState()
    val defaultEventLead by vm.settings.eventReminderLead.collectAsState()

    val colors = MochiTheme.colorScheme
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val bottomInset = LocalMochiBottomBarInset.current
    val pickDate = rememberDatePicker()

    // 「今天」要能自己跨天：页面被 TabPages 一直留在组合里，如果只 remember 一次，
    // 挂过午夜后「今天」高亮还停在昨天、倒计时和「未来 60 天」也整体偏一天。
    // 现在统一走 rememberToday（睡到零点 + 回前台校准），页内不再自己开 30 秒轮询。
    val today = rememberToday()
    // 月份锚点跟着 today 走：一直挂着不重组，跨月那一夜锚点会停在旧月份。
    val thisMonth = YearMonth.from(today)
    var selectedEpochDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val selectedDate = LocalDate.ofEpochDay(selectedEpochDay)

    val pagerState = rememberPagerState(initialPage = MONTHS_BACK) {
        MONTHS_BACK + MONTHS_FORWARD + 1
    }
    // 翻月落位后给一下确认触感。同样等「滚动停 + 偏移归 0 + 月份变了」再震，
    // 不挂 settledPage，避免吸附动画还在跑时脉冲就已经结束。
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

    fun monthOf(page: Int): YearMonth = thisMonth.plusMonths((page - MONTHS_BACK).toLong())
    val visibleMonth = monthOf(pagerState.currentPage)

    // —— 形变 ——
    // pos: -2=列表面板盖满整屏  -1=日历只剩选中那一行  0=整月  +1=拉伸（出小标识）
    // 方向约定：往下拉 = 日历要更多空间（拉伸）；往上推 = 日历收起来、把空间让给列表。
    //
    // 关键：日历的**格子大小和字号全程不变**。上推不是把行压扁，而是像窗口一样整体往上滚，
    // 一行一行滚出网格顶边被裁掉，最后只剩选中日那一行 —— 三个状态下看到的格子长得一模一样，
    // 只是可见行数不同。抓手始终贴着网格底边，农历卡和列表跟着网格底边一起上移。
    // pos 单独留一个 State 引用：网格的位移要交给布局阶段（下面 shiftProvider）去读，
    // 这样拖动时只触发重排，不会让 35 个格子每帧重组一次。
    val posState = remember { mutableFloatStateOf(0f) }
    var pos by posState
    val stretch = pos.coerceIn(0f, 1f)
    val collapse = (-pos).coerceIn(0f, 1f)
    // 日历收成一行之后继续上推，面板才从底部长起来盖满整屏
    val expand = (-pos - 1f).coerceIn(0f, 1f)
    // 「盖满」那一档只在日历只剩一行时还装不下列表的情况下才给。
    // 平时日程只有三四条，收起来就全显示了，继续上推没有意义，所以到 -1 就停住。
    val canCover = remember { mutableStateOf(false) }

    // 当月占几行（4~6）。网格「窗口」高度随 collapse 收窄，但每行高度不变。
    val monthRows = rowsOf(visibleMonth)
    // 拉伸档只关心日历本身，下面那条「节日 · 节气 / 日程」露一条没有意义 —— 顺着 stretch 快速淡出。
    // 0.4 档 ≈ 80dp 拖动就消失完，比网格长高快，两个动作不会叠在一起晃。
    val panelFade = (1f - stretch / 0.4f).coerceIn(0f, 1f)
    val panelAlpha = panelFade * panelFade * (3f - 2f * panelFade)

    // 拉伸能拉多高：整屏高度扣掉「状态栏 + 顶栏 + 周标题 + 抓手 + 农历卡 + 分段控件 + 一行列表 + 底部浮动导航」
    // 整月档给 346dp：按「面板至少露出 分段控件(40) + 一行列表(62) + 提示(26)」倒推，
    // 5 行的月份 (914-346)/5 = 113dp 一行，正好还能排三行小标识（53 + 3×18 = 107）。
    // 拉伸档面板整个淡出（panelAlpha），不用再给它让位，改成只保证「农历卡底边落在浮动导航栏上方」：
    // 顶块固定部分 = 状态栏 + 顶栏 56 + 周标题 20 + 抓手 18 + 农历卡 66，再加底部安全区。
    // 不能收得比这更狠 —— 收过头网格会把农历卡顶到导航栏底下去。
    val pageHeight = LocalConfiguration.current.screenHeightDp.dp
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val chromeBase = 346.dp
    val chromeStretched = 184.dp + statusTop + bottomInset + 6.dp
    val chrome = chromeBase - (chromeBase - chromeStretched) * stretch
    val maxRowHeight = ((pageHeight - chrome) / monthRows).coerceIn(WeekRowHeight, MaxWeekRowHeight)
    val rowHeight = WeekRowHeight + (maxRowHeight - WeekRowHeight) * stretch
    // 网格「窗口」高度：整月是 rowHeight×行数，收起来只剩一行。
    // 注意这只是窗口高度，行高本身不变 —— 滚出窗口的行被裁掉，格子不会被压扁。
    val gridHeight = rowHeight * (1f + (monthRows - 1) * (1f - collapse))
    // 窗口里保留哪一行：当月留选中日那一行，翻到别的月份了留中间行。
    val keepRow = if (YearMonth.from(selectedDate) == visibleMonth) {
        rowOf(visibleMonth, selectedDate).coerceIn(0, monthRows - 1)
    } else {
        monthRows / 2
    }
    // 全程 -1..+2 三档，200dp 一档：一次整屏拖动正好从「盖满」扫到「拉伸」
    val dragSensitivity = with(density) { 200.dp.toPx() }
    val tracker = remember { VelocityTracker() }

    val homeworkByDay = remember(homework) {
        homework.filter { !it.done && it.dueAt > 0 }.groupBy { it.dueAt.toLocalDate() }
    }
    val examByDay = remember(exams) { exams.filter { it.date > 0 }.groupBy { it.date.toLocalDate() } }
    val eventByDay = remember(events) {
        events.filter { !it.done && it.date > 0 }.groupBy { it.date.toLocalDate() }
    }

    val festivals = remember(today) { buildFestivals(today) }
    val scheduleItems = remember(homework, exams, events, today) {
        buildSchedule(today, homework, exams, events)
    }
    // 面板恢复成「日程 / 节日 · 节气」两个页签（原来那一版布局），
    // 但两段列表的起点跟着选中的那一天走：点哪天，两个页签都从那天开始往后列。
    // 这就是「选中日实时变化」——它不该只是格子上一个高亮、也不该只在某一小段里生效。
    // 列表起点跟着选中日走；倒计时也以选中日为基准重算，
    // 否则点到未来某天，列表里还在显示「距今天还有几天」，对不上选中日。
    val scheduleFromDay = remember(scheduleItems, selectedEpochDay) {
        scheduleItems.filter { it.date >= selectedDate }
            .map { it.copy(countdownText = countdown(ChronoUnit.DAYS.between(selectedDate, it.date))) }
    }
    val festivalsFromDay = remember(festivals, selectedEpochDay) {
        festivals.filter { it.date >= selectedDate }
            .map { it.copy(countdownText = countdown(ChronoUnit.DAYS.between(selectedDate, it.date))) }
    }
    // 0 日程 / 1 节日 · 节气
    var agendaTab by rememberSaveable { mutableIntStateOf(0) }

    var editorVisible by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<ScheduleEvent?>(null) }

    // 选中日那天的三类内容：摘要条右侧的「N 项 / 无安排」用
    val dayHomework = remember(selectedEpochDay, homeworkByDay) { homeworkByDay[selectedDate].orEmpty() }
    val dayExams = remember(selectedEpochDay, examByDay) { examByDay[selectedDate].orEmpty() }
    val dayEvents = remember(selectedEpochDay, eventByDay) { eventByDay[selectedDate].orEmpty() }
    val dayCount = dayHomework.size + dayExams.size + dayEvents.size

    fun jumpTo(date: LocalDate) {
        selectedEpochDay = date.toEpochDay()
        val page = MONTHS_BACK + ChronoUnit.MONTHS.between(thisMonth, YearMonth.from(date)).toInt()
        if (page in 0..(MONTHS_BACK + MONTHS_FORWARD)) {
            scope.launch { pagerState.animateScrollToPage(page) }
        }
    }

    // 松手吸附：上一次吸附还没跑完就被新手势打断的话，先取消，否则两个动画会抢着写 pos，
    // 叠起来看着就是"抖一下再弹回来"。
    var settleJob by remember { mutableStateOf<Job?>(null) }
    // 手指按在网格上拖动时给抓手一点反馈（见下面「拖拽把手」），松手恢复
    val draggingState = remember { mutableStateOf(false) }
    fun settleTo(target: Float, rawVelocity: Float) {
        settleJob?.cancel()
        // 装不下才允许到 -2，否则最低只到 -1（收缩成一周）
        val minPos = if (canCover.value) -2f else -1f
        val to = target.coerceIn(minPos, 1f)
        val from = pos
        val distance = abs(to - from)
        if (distance < 0.002f) {
            pos = to
            return
        }
        // 刚度跟着距离走，初速上限也要用同一个刚度算，否则「零过冲」的推导不成立
        val stiffness = settleStiffness(distance)
        settleJob = scope.launch {
            animate(
                initialValue = from,
                targetValue = to,
                // 初速过上限就削平 —— 见 safeInitialVelocity 的注释，这是"零过冲"的硬保证
                initialVelocity = safeInitialVelocity(rawVelocity, distance, stiffness),
                animationSpec = spring(dampingRatio = 1f, stiffness = stiffness),
            ) { v, _ -> pos = v }
        }
    }

    // 内容多少（当前页签）决定「盖满」这一档还要不要给；换页签也要重新判一次，
    // 否则从「节日」切到更短的「日程」会停在一个空荡荡的盖满档里。
    LaunchedEffect(canCover.value, agendaTab) {
        if (!canCover.value && pos < -1f) settleTo(-1f, 0f)
    }

        // 这几个回调必须 remember 住：直接内联在调用处的话，每次重组都是新实例，
        // 下游（35 个格子 / 整个倒计时列表）的参数判定就成了「变了」——
        // 即使编译器把 MonthGrid 判成 skippable，也会被这几个 lambda 拖成每帧重组。
        val onSelectDay: (LocalDate) -> Unit = remember {
            { d -> selectedEpochDay = d.toEpochDay() }
        }
        val onAgendaTab: (Int) -> Unit = remember { { agendaTab = it } }
        // events 是随数据变化的普通值，直接捕获会过期，用 rememberUpdatedState 拿稳定的引用
        val eventsRef = rememberUpdatedState(events)
        val onEditEvent: (Long) -> Unit = remember {
            { id ->
                eventsRef.value.firstOrNull { it.id == id }?.let {
                    editingEvent = it
                    editorVisible = true
                }
            }
        }
        val onJumpTo: (AgendaItem) -> Unit = remember {
            { item ->
                jumpTo(item.date)
                // 「铺满」档里面日历是盖住的，点一条退回到一周档才能看见跳过去的那天
                if (posState.floatValue < -1f) settleTo(-1f, 0f)
            }
        }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            // 整屏拖拽：这一页任何位置上下划，都在拉动日历形变（列表不滚动，手势不打架）
            // 四档：-2 列表面板铺满（盖掉日历）/ -1 收成一周 / 0 整月 / +1 拉伸（出小标识）
            .pointerInput(monthRows) {
                // 起手时停在哪个档 → 松手后按「相对起手档走几档」决定落点，
                // 而不是按「离谁最近再 ±1」。后者只要手一快就多跳一档：
                // 从一周档轻轻一拉就直接窜到拉伸档，把中间的整月档跳过去了。
                var dragFromStop = 0f
                // 手指从起手划过的档数。不能直接用 pos 的差值 —— pos 到边界会被夹住，
                // 位移饱和以后那点差值就不够用了。
                var dragSwiped = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        draggingState.value = true
                        dragFromStop = PosStops.minBy { abs(it - pos) }
                        dragSwiped = 0f
                        tracker.resetTracking()
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        dragSwiped += dragAmount / dragSensitivity
                        val minPos = if (canCover.value) -2f else -1f
                        pos = (pos + dragAmount / dragSensitivity).coerceIn(minPos, 1f)
                    },
                    onDragEnd = {
                        draggingState.value = false
                        val velocity = tracker.calculateVelocity().y / dragSensitivity
                        tracker.resetTracking()
                        // 落点**只看划了多长**，速度再快也不补档：
                        //   不到 0.55 档（约 110dp）→ 原地不动
                        //   0.55 ~ 2.5 档        → 只走一档
                        //   2.5 档以上（约 500dp）→ 才允许一次跨两档
                        // 这样整月档和一周档就是两个硬卡点，快速一甩最多挪一格；
                        // 想让日历一口气从拉伸扫到一周，手上必须真的划过去半屏多。
                        // 速度只用来给吸附动画一个起手初速（safeInitialVelocity 会夹住，不会过冲）。
                        val steps = when {
                            abs(dragSwiped) >= 2.5f -> 2
                            abs(dragSwiped) >= 0.55f -> 1
                            else -> 0
                        }
                        val dir = if (dragSwiped > 0f) 1f else -1f
                        settleTo(dragFromStop + dir * steps, velocity)
                    },
                    onDragCancel = {
                        draggingState.value = false
                        tracker.resetTracking()
                        settleTo(dragFromStop, 0f)
                    },
                )
            },
    ) {
        val pageHeight = maxHeight
        // 顶块（顶栏 + 周标题 + 网格 + 抓手 + 农历行）实测高度：列表面板从它下面开始长。
        // 注意 topHeight 是**内容区**里的高度（下面那个 Column 带 statusBarsPadding），
        // 所以下面算面板位置时必须把 statusTop 加回去，否则面板会整体上移一整条状态栏，
        // 把农历卡底部压掉 —— 这就是"农历卡片被挡住"的根因。
        var topHeightPx by remember { mutableIntStateOf(0) }
        val topHeight = with(density) { topHeightPx.toDp() }
        // 面板顶边 = 顶块底边（含状态栏偏移）+ PanelTopGap，和农历卡之间留出明确空隙。
        // 面板底部那条浮动导航栏由面板内部 padding 让出来，不能在这里再扣一次。
        val panelFloor =
            (pageHeight - statusTop - topHeight - PanelTopGap).coerceAtLeast(0.dp)
        // expand 0→1：日历已经收成一行，面板再往上长满整屏（日历被完全盖住）
        val panelHeight = panelFloor + (pageHeight - panelFloor) * expand

        // —— 还要不要给「盖满」那一档？——
        // 直接问面板：按「日历收成一行」时剩下的高度排一遍，有排不下的内容才需要继续上推。
        // 上一版是拿「页签里总共几条」跟「能放几行」比，两个页签各算各的；现在两段合成一列，
        // 高度也各家不同（小标题 / 日程行 / 倒计时行），只能按真实排版算。
        // 面板顶部是分段控件（40dp）+ 8dp 间距，列表只剩这些高度可用
        val listRoom = (panelFloor - 6.dp - (bottomInset + 6.dp) - AgendaTabBarHeight)
            .coerceAtLeast(0.dp)
        // 盖满档那一屏能放多少行，就是列表的上限：不为了「看全」无限堆内容，
        // 更远的事情靠点日期/翻月去看。
        val rowsWhenCovered = (((maxHeight - (statusTop + 8.dp) - (bottomInset + 6.dp) -
            AgendaTabBarHeight - AgendaHintHeight) / AgendaRowPitch).toInt()).coerceAtLeast(1)
        val tabItems = if (agendaTab == 0) scheduleFromDay else festivalsFromDay
        val roomFit = fitList(listRoom, minOf(tabItems.size, rowsWhenCovered))
        SideEffect {
            if (topHeightPx > 0) canCover.value = roomFit.hidden > 0
        }

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Column(Modifier.onSizeChanged { topHeightPx = it.height }) {
        // —— 顶栏 ——
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${visibleMonth.monthValue}月",
                color = colors.onBackground,
                style = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                "${visibleMonth.year}",
                Modifier.alignByBaseline(),
                color = colors.onSurfaceVariant,
                style = TextStyle(fontSize = 13.sp),
            )
            Spacer(Modifier.weight(1f))
            MochiIconButton(onClick = {
                editingEvent = null
                editorVisible = true
            }) {
                MochiIonicon("add", tint = colors.primary)
            }
            TextButton(onClick = {
                selectedEpochDay = today.toEpochDay()
                scope.launch {
                    pos = 0f
                    pagerState.animateScrollToPage(MONTHS_BACK)
                }
            }) {
                Text("今天", color = colors.primary, style = TextStyle(fontSize = 13.sp))
            }
            MochiIconButton(onClick = onOpenSettings) {
                MochiIonicon("settings", tint = colors.onSurface)
            }
        }

        // —— 周标题 ——
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            DayOfWeek.values().forEach { dow ->
                Text(
                    dow.shortLabel(),
                    Modifier.weight(1f),
                    color = colors.onSurfaceVariant,
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }

        // —— 月历：一个「滑动窗口」——
        // 位移做成 lambda：只有 rowHeight / keepRow 变（拉伸、换月）才重建，
        // 拖动过程中每帧变化的值在 **布局阶段** 才读，MonthGrid 的参数一直是同一个 lambda 实例，
        // 于是那 35 个格子既不重组也不重新测量，只把这一层重新摆一下位置。
        val shiftProvider = remember(rowHeight, keepRow, density) {
            {
                val c = (-posState.floatValue).coerceIn(0f, 1f)
                -with(density) { (rowHeight * keepRow).toPx() } * c
            }
        }
        // 窗口：高度随 collapse 收成一行；里面的 pager 始终按「满月高度」测量、从顶部放置，
        // 再靠每页 MonthGrid 自己的 offset 上滑，行滚出窗口被裁掉 —— 格子大小和字号全程不变。
        // 这里必须用 Layout 手动放置：交给 Box 的话，五行高的子级落在只有一行高的父级里
        // 会被垂直居中，平移量白白抵掉两行（之前总是只留下 21-27 就是这个原因）。
        Layout(
            content = {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    // 只要日历还没被收起来，就允许横翻月份 —— 拉伸档同样能左右切月。
                    // 上推/下拉那套是外层的 detectVerticalDragGestures，只认垂直方向，
                    // 与 pager 的水平拖拽互不抢事件，所以不需要再按 stretch 关掉。
                    // 只要日历还没被收起来，就允许横翻月份 —— 拉伸档同样能左右切月。
                    // 上推/下拉那套是外层的 detectVerticalDragGestures，只认垂直方向，
                    // 与 pager 的水平拖拽互不抢事件，所以不需要再按 stretch 关掉。
                    userScrollEnabled = collapse < 0.04f,
                    beyondViewportPageCount = 1,
                    verticalAlignment = Alignment.Top,
                ) { page ->
                    MonthGrid(
                        month = monthOf(page),
                        rowHeight = rowHeight,
                        shift = shiftProvider,
                        today = today,
                        selectedDate = selectedDate,
                        homeworkByDay = homeworkByDay,
                        examByDay = examByDay,
                        eventByDay = eventByDay,
                        onSelect = onSelectDay,
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().height(gridHeight).clipToBounds(),
        ) { measurables, constraints ->
            val fullPx = (rowHeight * monthRows).roundToPx()
            val placeable = measurables.first().measure(
                Constraints(constraints.minWidth, constraints.maxWidth, fullPx, fullPx),
            )
            layout(constraints.maxWidth, gridHeight.roundToPx()) {
                placeable.placeRelative(0, 0)
            }
        }

        // 拖拽把手：按住时变宽、变亮一点，给一个「抓住了」的反馈。
        // 用 scaleX 而不是改 width —— 改 width 会让整列重新排版，缩放只动绘制层。
        // 注意这里**不加 by**：用 by 委托读，值一变就让 CalendarScreen 每帧重组一次，
        // 拖动时整页函数体跟着跑（这是把 jank 从 6% 推到 11% 的那笔开销）。
        // 保留 State、在 graphicsLayer 的 lambda 里读 —— 只让这一层的绘制参数失效。
        val grabberHold = animateFloatAsState(
            targetValue = if (draggingState.value) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 900f),
            label = "grabberHold",
        )
        Box(
            Modifier.fillMaxWidth().padding(vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .width(38.dp)
                    .height(4.dp)
                    .graphicsLayer {
                        val t = grabberHold.value
                        scaleX = 1f + 0.24f * t
                        // 变深靠整层 alpha：底色固定，省掉每帧重建一个 Color
                        alpha = 0.72f + 0.28f * t
                    }
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.onSurfaceVariant.copy(alpha = 0.52f)),
            )
        }

        // —— 选中日摘要条 ——
        // 上一版这里是一整张卡只写「冬月初六 + 干支」：农历日在网格里每格都有，干支一年也看不了两次，
        // 而「这天到底有几项安排」——那才是点进来想知道的事——反而不在卡上。
        // 现在压成一条：左边日期 + 星期 + 农历/节气，右边「N 项」。
        // 新建入口全页只留标题栏那一颗「+」—— 一处能加就够了，三处反而让人先想想点哪个。
        val detail = remember(selectedEpochDay) { lunarDetail(selectedDate) }
        val selectedFestival = remember(selectedEpochDay) {
            lunarLabel(selectedDate).takeIf { it.special }?.text
        }
        GlassListCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (selectedDate == today) "今天" else "${selectedDate.monthValue}月${selectedDate.dayOfMonth}日",
                            color = colors.onSurface,
                            style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            WeekUtils.dayName(selectedDate.dayOfWeek.value),
                            color = colors.onSurfaceVariant,
                            style = TextStyle(fontSize = 12.sp),
                        )
                        if (selectedFestival != null) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                selectedFestival,
                                color = colors.primary,
                                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    val lunarLine = listOf(
                        detail.title,
                        detail.subtitle.substringBefore(' ').replace("马年", "年"),
                    )
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    Text(
                        lunarLine.ifBlank { " " },
                        color = colors.onSurfaceVariant,
                        style = TextStyle(fontSize = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    if (dayCount > 0) "$dayCount 项" else "无安排",
                    Modifier.padding(start = 6.dp),
                    color = if (dayCount > 0) colors.primary else colors.onSurfaceVariant,
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                )
            }
        }
            }
        }

        // —— 倒计时面板：贴底生长，拉到底就把日历整个盖住 ——
        // 拉伸档整个淡出（panelAlpha）：那一段用户只看日历，底下留一条分段控件既挤又没用。
        if (panelAlpha > 0.01f) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    // 还没量到顶块高度时先不显示，避免第一帧糊满屏
                    .height(if (topHeightPx == 0) 0.dp else panelHeight)
                    .graphicsLayer { alpha = panelAlpha }
                    .clipToBounds(),
            ) {
                // 只在「日历已经收成一行、面板继续盖满整屏」这一段才需要遮罩：
                // 前面那一段日历是靠窗口裁剪露出来一半的，露出来的就是正常日历，不需要磨砂。
                // smoothstep：线性淡入在「刚开始盖」和「快盖满」两端都显得生硬，
                // 这条曲线起手慢半拍、中段加速、收尾贴合，盖上去像是一层实体压下来
                val veilRaw = (expand * 1.5f).coerceIn(0f, 1f)
                val veil = veilRaw * veilRaw * (3f - 2f * veilRaw)
                if (veil > 0.01f) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.08f to colors.surface.copy(alpha = 0.90f * veil),
                                    0.28f to colors.surface.copy(alpha = 0.97f * veil),
                                    1f to colors.surface.copy(alpha = 0.99f * veil),
                                ),
                            ),
                    )
                }
                AgendaPanel(
                    modifier = Modifier
                        .fillMaxSize()
                        // 盖满时这里是整屏的顶边，除了让开状态栏再多留一点，否则小标题贴着状态栏
                        .padding(top = 6.dp + (statusTop + 8.dp) * expand, bottom = bottomInset + 6.dp),
                    tab = agendaTab,
                    onTabChange = onAgendaTab,
                    schedule = scheduleFromDay,
                    festivals = festivalsFromDay,
                    maxRows = rowsWhenCovered,
                    onJump = onJumpTo,
                    onEditEvent = onEditEvent,
                    // 列表装不下时，「还有 N 项」点一下就继续上推把日历整块盖掉 ——
                    // 这是面板唯一不靠手势就能拿到更多行的地方
                    onExpand = { if (canCover.value) settleTo(-2f, 0f) },
                )
            }
        }
    }

    EventEditorDialog(
        visible = editorVisible,
        editing = editingEvent,
        defaultDate = selectedDate,
        defaultLead = defaultEventLead,
        reminderEnabledByDefault = eventRemindersOn,
        pickDate = pickDate,
        onDismiss = { editorVisible = false },
        onSave = { vm.upsertEvent(it); editorVisible = false },
        onDelete = { id -> vm.deleteEvent(id); editorVisible = false },
    )
}

/**
 * 一个月的网格：当月实际行数（4~6）× 7 列。
 *
 * 网格是**静态**的：行高只跟拉伸档的 `rowHeight` 走，上推盖住日历的时候它一动不动。
 * （早先这里是折叠：非保留行高度和透明度一起收敛到 0。折叠要连带动网格高度、抓手、
 * 农历卡和面板一起重排，是拖动掉帧和不协调感的主要来源，已整段删掉。）
 */
@Composable
private fun MonthGrid(
    month: YearMonth,
    rowHeight: Dp,
    shift: () -> Float,
    today: LocalDate,
    selectedDate: LocalDate,
    homeworkByDay: Map<LocalDate, List<Homework>>,
    examByDay: Map<LocalDate, List<Exam>>,
    eventByDay: Map<LocalDate, List<ScheduleEvent>>,
    onSelect: (LocalDate) -> Unit,
) {
    val firstDay = month.atDay(1)
    val lead = firstDay.dayOfWeek.value - 1 // 周一为 0
    val gridStart = firstDay.minusDays(lead.toLong())
    val rows = rowsOf(month)
    val slots = markSlots(rowHeight)

    // 42 个格子的农历和标记只在换月/数据变化时算一次。
    // 之前是在每帧重组里对每个格子调一遍 lunarLabel / marksOf（6tail 的 Lunar 不便宜），
    // 拖动时等于每帧做 42 次农历换算 —— 这是卡顿的一大来源。
    val days = remember(month, rows) {
        List(rows * 7) { gridStart.plusDays(it.toLong()) }
    }
    val lunarMap = remember(month) { days.associateWith { lunarLabel(it) } }
    val marksMap = remember(month, homeworkByDay, examByDay, eventByDay) {
        days.associateWith { marksOf(it, homeworkByDay, examByDay, eventByDay) }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .offset { IntOffset(0, shift().toInt()) },
    ) {
        for (r in 0 until rows) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
                    .clipToBounds(),
            ) {
                for (c in 0 until 7) {
                    val date = days[r * 7 + c]
                    DayCell(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        date = date,
                        inMonth = YearMonth.from(date) == month,
                        isToday = date == today,
                        selected = date == selectedDate,
                        lunar = lunarMap.getValue(date),
                        slots = slots,
                        marks = marksMap.getValue(date),
                        onSelect = onSelect,
                    )
                }
            }
        }
    }
}

private enum class MarkKind { Homework, Exam, Event }

/** 格子里的一个标记：行高够就渲染成带文字的小标识，不够就退回一个圆点。 */
private data class DayMark(val text: String, val kind: MarkKind)

/** 某一天要显示的所有标记，作业 → 考试 → 日程，顺序固定（和倒计时列表一致）。 */
private fun marksOf(
    date: LocalDate,
    homeworkByDay: Map<LocalDate, List<Homework>>,
    examByDay: Map<LocalDate, List<Exam>>,
    eventByDay: Map<LocalDate, List<ScheduleEvent>>,
): List<DayMark> {
    val hw = homeworkByDay[date].orEmpty()
    val ex = examByDay[date].orEmpty()
    val ev = eventByDay[date].orEmpty()
    if (hw.isEmpty() && ex.isEmpty() && ev.isEmpty()) return emptyList()
    return buildList(hw.size + ex.size + ev.size) {
        hw.forEach { add(DayMark(it.title, MarkKind.Homework)) }
        ex.forEach { add(DayMark(it.title, MarkKind.Exam)) }
        ev.forEach { add(DayMark(it.title, MarkKind.Event)) }
    }
}

/**
 * 日期格：大号数字 + 农历/节气小字 + 标记。
 *
 * 今天 = 实心主题色圆角方块（永远实心，一眼找到今天）；
 * 选中但不是今天 = 空心描边（点哪天就在哪天画个圈，不会和今天混淆）。
 * 标记两副面孔：行高只有 58dp 时是三个小圆点（作业=tertiary / 考试=error / 日程=secondary）；
 * 下拉拉伸把行高撑到 69dp 以上，就换成同色的小标识，直接写出名字（见 [MarkChip]）。
 */
@Composable
private fun DayCell(
    modifier: Modifier,
    date: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    selected: Boolean,
    lunar: LunarLabel,
    slots: Int,
    marks: List<DayMark>,
    onSelect: (LocalDate) -> Unit,
) {
    val colors = MochiTheme.colorScheme
    val isLightSurface = colors.surface.luminance() > 0.5f
    val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
    val filled = isToday
    val outlined = selected && !isToday

    val numberColor = when {
        !inMonth -> colors.onSurfaceVariant.copy(alpha = 0.32f)
        filled -> colors.onPrimary
        outlined -> colors.primary
        isWeekend || lunar.special -> colors.primary
        else -> colors.onSurface
    }
    // 农历小字和标记点都画在方块**下面**（页底上），不在实心方块里，
    // 所以今天这一格也不能用 onPrimary —— 白字印在白底上等于没有。
    val lunarColor = when {
        !inMonth -> colors.onSurfaceVariant.copy(alpha = 0.26f)
        outlined -> colors.primary.copy(alpha = 0.9f)
        lunar.special -> colors.primary
        isWeekend -> colors.primary.copy(alpha = 0.85f)
        else -> colors.onSurfaceVariant
    }

    // 固定槽位排版：数字 38 + 农历 13 + 标记 5（或若干条 16dp 小标识），写死高度不随字体度量漂移。
    // 早先是「42dp 方块 + 自动高度的农历 + 标记点」，三者加起来超过 58dp 的行高，
    // 标记被行底的 clipToBounds 裁掉（只有拉伸后才看得见）。
    // 顶部对齐（不是居中）：拉伸后行高不一样，居中的话有标识的那天会被整块顶上去，
    // 同一行的数字就不在一条线上了 —— 所以数字一律从行顶 2dp 开始，标识往下排。
    Box(
        // lambda 放在 DayCell 内部构造，父级重组时不会因为新的 lambda 实例而让整个格子失效
        modifier.clickable { onSelect(date) },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.padding(top = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.height(38.dp), contentAlignment = Alignment.Center) {
                when {
                    filled -> Box(
                        Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primary),
                    )
                    outlined -> Box(
                        Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                1.5.dp,
                                colors.primary.copy(alpha = 0.75f),
                                RoundedCornerShape(12.dp),
                            ),
                    )
                }
                Text(
                    date.dayOfMonth.toString(),
                    color = numberColor,
                    style = TextStyle(
                        fontSize = 21.sp,
                        fontWeight = if (filled || outlined) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                )
            }
            Box(Modifier.height(13.dp), contentAlignment = Alignment.Center) {
                if (lunar.text.isNotEmpty()) {
                    Text(
                        lunar.text,
                        color = lunarColor,
                        style = TextStyle(fontSize = 10.sp, lineHeight = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // 三字节日（平安夜 / 圣诞节）在窄格里会折行，压住下面的标记点
                        softWrap = false,
                    )
                }
            }
            val slotCount = if (inMonth) slots else 0
            when {
                // 行高不够 → 三个小圆点（展开态就是这个样子）
                slotCount == 0 -> Box(Modifier.height(5.dp), contentAlignment = Alignment.Center) {
                    if (marks.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (marks.any { it.kind == MarkKind.Homework }) Dot(colors.tertiary)
                            if (marks.any { it.kind == MarkKind.Exam }) Dot(colors.error)
                            if (marks.any { it.kind == MarkKind.Event }) Dot(colors.secondary)
                        }
                    }
                }
                // 拉伸后行高够 → 换成带名字的小标识，一条一行；排满了剩下的就不画了
                marks.isNotEmpty() -> {
                    Column(
                        Modifier.padding(top = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        marks.take(slotCount).forEach { mark ->
                            // 颜色按标题自动配，不用管是作业还是日程 —— 一眼能分开「哪条是哪条」
                            val (bg, fg) = chipColorsOf(mark.text, isLightSurface)
                            MarkChip(mark.text, bg, fg)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Dot(color: Color) {
    Box(
        Modifier
            .size(4.5.dp)
            .clip(CircleShape)
            .background(color),
    )
}

/**
 * 拉伸后替代小圆点的小标识：淡色底 + 深色字（深色主题反过来），一格宽约 54dp，
 * 放得下三四个汉字，超了省略号（用 softWrap=false 保证永远单行，不会把格子顶高）。
 */
@Composable
private fun MarkChip(text: String, background: Color, textColor: Color) {
    Box(
        Modifier
            .height(16.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(background)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = textColor,
            style = TextStyle(fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
        )
    }
}

/**
 * 倒计时面板：上面分段控件（日程 / 节日 · 节气），下面一张卡装列表。
 *
 * 这是原本那一版布局，两段各自成页签 —— 一条卡里只放一类东西，纵向预算只给一个列表，
 * 节日和日程不会挤在一起抢同一块高度。
 * 改的是内容起点：列表不再固定「未来 60 天」，而是**从选中日那天开始往后**，
 * 点哪天两个页签就都跟着挪到那天 —— 选中日终于对页面主体有因果，而不只是格子上一个高亮。
 *
 * 它是**贴底**的一块：高度由外面按拖拽进度给（从「剩下多少」到「整页」），
 * 所以往上长的时候，已经显示的行原地不动，新的从下面露出来 —— 这就是「渐进渐出」的来源。
 */
@Composable
private fun AgendaPanel(
    modifier: Modifier,
    tab: Int,
    onTabChange: (Int) -> Unit,
    schedule: List<AgendaItem>,
    festivals: List<AgendaItem>,
    maxRows: Int,
    onJump: (AgendaItem) -> Unit,
    onEditEvent: (Long) -> Unit,
    onExpand: () -> Unit,
) {
    val colors = MochiTheme.colorScheme
    Column(modifier) {
        MochiSegmentedControl(
            selectedIndex = tab,
            onSelect = onTabChange,
            items = listOf("日程", "节日 · 节气").toImmutableList(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
            val items = if (tab == 0) schedule else festivals
            // 上限 = 盖满那一屏放得下的行数；两段都按这个封顶，不再有「一直往下」的内容。
            val cap = minOf(items.size, maxRows)
            val fit = fitList(maxHeight, cap)
            // 页签分开以后两段不会互抢高度，所以在当前高度里能放几行就放几行，
            // 放不下的用「还有 N 项」说明（上限之内才计数，不承诺看不到的行）。
            val visible = fit.visible
            Column(Modifier.fillMaxSize()) {
                if (items.isEmpty()) {
                    PanelEmptyLine(
                        if (tab == 0) "这之后没有作业、考试或日程" else "这之后没有节日或节气"
                    )
                } else {
                    if (visible > 0) {
                        GlassListCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            Column(Modifier.fillMaxWidth()) {
                                items.take(visible).forEachIndexed { index, item ->
                                    AgendaListRow(
                                        item = item,
                                        showDivider = index > 0,
                                        onClick = { onJump(item) },
                                        onLongClick = if (tab == 0) {
                                            item.eventId?.let { id -> { onEditEvent(id) } }
                                        } else {
                                            null
                                        },
                                        muted = tab != 0,
                                    )
                                }
                            }
                        }
                    }
                    if (fit.hidden > 0) {
                        // 可点：继续上推把日历整块盖掉，换到更大的高度再看好几行。
                        // 面板里没有滚动手势（整屏拖拽归日历形变），这是当下唯一的"更多"入口。
                        Text(
                            "还有 ${fit.hidden} 项",
                            Modifier
                                .padding(start = 24.dp, top = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onExpand)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            color = colors.onSurfaceVariant,
                            style = TextStyle(fontSize = 12.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelEmptyLine(text: String) {
    Text(
        text,
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        color = MochiTheme.colorScheme.onSurfaceVariant,
        style = TextStyle(fontSize = 13.sp),
    )
}

/** 列表能放几行、溢出几条。面板外面判「盖满档」和面板自己排版共用这一份。 */
private class PanelFit(val visible: Int, val hidden: Int)

private fun fitList(room: Dp, count: Int): PanelFit {
    if (count == 0) return PanelFit(0, 0)
    val raw = (room / AgendaRowPitch).toInt().coerceAtLeast(0)
    if (count <= raw) return PanelFit(count, 0)
    // 装不下时要给「还有 N 项」留出它自己的高度（不是一整行，否则会空一条带）
    val fit = ((room - AgendaHintHeight) / AgendaRowPitch).toInt()
        .coerceAtLeast(0)
        .coerceAtMost(count)
    return PanelFit(fit, count - fit)
}

/**
 * 倒计时列表里的一行：左边标题 + 日期，右边「N 天」。分组卡里的行，几何对齐设置页。
 * 长按（只有自定义日程有）进编辑。
 *
 * [muted] 给节日 / 节气那段用：右边的天数是灰色小字，不是倒计时大字 ——
 * 它和「接下来」里那些要去做的事，一眼就能分开。
 */
@Composable
private fun AgendaListRow(
    item: AgendaItem,
    showDivider: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    muted: Boolean = false,
) {
    val colors = MochiTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier.clickable(onClick = onClick)
                },
            ),
    ) {
        if (showDivider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp)
                    .height(0.6.dp)
                    .background(colors.onSurfaceVariant.copy(alpha = 0.12f)),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(AgendaRowHeight)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    color = colors.onSurface,
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    item.subtitle,
                    color = colors.onSurfaceVariant,
                    style = TextStyle(fontSize = 12.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            // 「12天」拆成大字 + 小「天」；「今天」这种词不能拆 —— 拆了会变成大「今」配小「天」，
            // 看着像对齐坏了。只有纯天数才走大字。
            val dayPart = item.countdownText.removeSuffix("天")
            val numeric = dayPart.toIntOrNull() != null
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    if (numeric) dayPart else item.countdownText,
                    color = when {
                        muted -> colors.onSurfaceVariant
                        item.isToday -> colors.primary
                        else -> colors.onSurface
                    },
                    style = when {
                        muted -> TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal)
                        numeric -> TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Light)
                        // 「今天」/「N 天前」这种是词，不是数，用小一号的强调字
                        else -> TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    },
                )
                if (numeric) {
                    Text(
                        "天",
                        Modifier.alignByBaseline(),
                        color = colors.onSurfaceVariant,
                        style = TextStyle(fontSize = if (muted) 11.sp else 12.sp),
                    )
                }
            }
        }
    }
}

// —— 自动配色 ——

/** 标题 → 12 组配色里的一组：同一个标题永远同一个色（FNV 散列，中文也散得开）。 */
private fun toneOf(text: String): DualTone =
    GridStyle.DefaultPalette[CourseColors.autoIndexFor(text)]

/**
 * 小标识的「底 + 字」：浅色主题用浅档当底、深档当字（像系统日历的日程条），
 * 深色主题反过来。这样彩色底上的字始终清楚，不用再叠一层白。
 */
@Composable
private fun chipColorsOf(text: String, light: Boolean): Pair<Color, Color> {
    val tone = remember(text, light) { toneOf(text) }
    return if (light) {
        Color(tone.light).copy(alpha = 0.55f) to Color(tone.dark)
    } else {
        Color(tone.dark).copy(alpha = 0.72f) to Color(tone.light)
    }
}


/** 毫秒 → "HH:mm"（作业截止时间这类只显示钟点）。 */
private fun clockOf(millis: Long): String {
    val t = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime()
    return "%02d:%02d".format(t.hour, t.minute)
}

// —— 日程编辑 ——

private val leadOptions = listOf("不提醒", "到点", "15 分钟", "30 分钟", "1 小时", "1 天")
private val leadValues = listOf(-1, 0, 15, 30, 60, 1440)

@Composable
private fun EventEditorDialog(
    visible: Boolean,
    editing: ScheduleEvent?,
    defaultDate: LocalDate,
    defaultLead: Int,
    reminderEnabledByDefault: Boolean,
    pickDate: (Long, (Long) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (ScheduleEvent) -> Unit,
    onDelete: (Long) -> Unit,
) {
    if (!visible) return
    val defaultMillis = defaultDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    var draft by remember(editing, visible) {
        mutableStateOf(
            editing ?: ScheduleEvent(
                title = "",
                date = defaultMillis,
                remindEnabled = reminderEnabledByDefault,
                remindLead = defaultLead.coerceAtLeast(0),
            )
        )
    }
    val leadIndex = if (!draft.remindEnabled) 0
    else leadValues.indexOfFirst { it == draft.remindLead }.coerceAtLeast(1)

    val timeValid = WeekUtils.timeRangeValid(draft.startTime, draft.endTime)
    val actions = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel) { onDismiss() },
        MochiDialogAction("保存", MochiDialogActionRole.Primary, enabled = draft.title.isNotBlank() && timeValid) {
            onSave(draft)
        },
    ).let {
        if (editing != null) {
            (it + MochiDialogAction("删除", MochiDialogActionRole.Destructive) { onDelete(editing.id) })
                .toImmutableList()
        } else {
            it
        }
    }

    MochiDialog(visible, onDismiss, if (editing == null) "新建日程" else "编辑日程", actions, dismissOnOutsideTap = true) {
        MochiTextField(draft.title, { draft = draft.copy(title = it) }, placeholder = "日程标题")
        Spacer(Modifier.padding(top = 10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("日期", color = MochiTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            MochiButton(onClick = { pickDate(draft.date) { draft = draft.copy(date = it) } }) {
                Text(WeekUtils.dateText(draft.date))
            }
        }
        Spacer(Modifier.padding(top = 10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MochiTextField(
                draft.startTime,
                { draft = draft.copy(startTime = it) },
                modifier = Modifier.weight(1f),
                placeholder = "09:00",
            )
            MochiTextField(
                draft.endTime,
                { draft = draft.copy(endTime = it) },
                modifier = Modifier.weight(1f),
                placeholder = "11:00",
            )
        }
        Spacer(Modifier.padding(top = 4.dp))
        Text(
            if (timeValid) "时间留空 = 全天日程" else "需填 HH:mm，且结束时间晚于开始",
            color = if (timeValid) MochiTheme.colorScheme.onSurfaceVariant else MochiTheme.colorScheme.error,
            style = TextStyle(fontSize = 11.sp),
        )
        Spacer(Modifier.padding(top = 10.dp))
        Text("提醒", color = MochiTheme.colorScheme.onSurfaceVariant)
        MochiSegmentedControl(
            selectedIndex = leadIndex,
            onSelect = { idx ->
                val minutes = leadValues[idx]
                draft = if (minutes < 0) {
                    draft.copy(remindEnabled = false)
                } else {
                    draft.copy(remindEnabled = true, remindLead = minutes)
                }
            },
            items = leadOptions.toImmutableList(),
        )
        Spacer(Modifier.padding(top = 10.dp))
        MochiTextField(
            draft.note,
            { draft = draft.copy(note = it) },
            placeholder = "备注（选填）",
            singleLine = false,
        )
    }
}


// —— 网格几何 ——

/** 月首的星期偏移（周一为 0）。 */
private fun leadOf(month: YearMonth): Int = month.atDay(1).dayOfWeek.value - 1

/** 某一天落在第几行（0 起）。 */
private fun rowOf(month: YearMonth, date: LocalDate): Int =
    ((leadOf(month) + date.dayOfMonth - 1) / 7).coerceIn(0, MAX_ROWS - 1)

// —— 农历 & 日程数据 ——

private data class LunarLabel(val text: String, val special: Boolean)

private data class LunarDetail(val title: String, val subtitle: String)

private data class AgendaItem(
    val title: String,
    val subtitle: String,
    val countdownText: String,
    val date: LocalDate,
    val isToday: Boolean = false,
    /** 只有用户自己建的日程才有 id，长按可以进编辑（作业/考试在「任务」页里改）。 */
    val eventId: Long? = null,
)

/**
 * 公历节日白名单。
 *
 * 6tail 的 `Solar.festivals` 给得很全，但里面混着「消费者权益日」「光棍节」这类
 * 更像营销标签的东西，全放进来列表会变成一张杂乱的日历。
 * 这里只留「大家会真的当成一个日子来过 / 来记」的那些：
 * 法定节日 + 传统纪念日 + 有送礼/聚会行为的洋节（情人节、母亲节、父亲节、感恩节、万圣节前夜、平安夜、圣诞节）。
 * 母亲节 / 父亲节是「5 月第二个周日」「6 月第三个周日」，由库按年份算，不写死日期。
 */
private val solarFestivalWhitelist = setOf(
    // 法定与纪念日
    "元旦", "元旦节", "妇女节", "植树节", "劳动节", "青年节", "儿童节",
    "建党节", "建军节", "教师节", "国庆节", "国家公祭日",
    // 会过、会送礼的洋节
    "情人节", "愚人节", "母亲节", "父亲节", "万圣节前夜", "感恩节", "平安夜", "圣诞节",
)

private val lunarMonthCache = HashMap<YearMonth, Map<Int, LunarLabel>>()
private val lunarDetailCache = HashMap<LocalDate, LunarDetail>()
private val lunarDayCache = HashMap<LocalDate, LunarLabel>()

private fun lunarLabel(date: LocalDate): LunarLabel {
    val monthKey = YearMonth.from(date)
    val forMonth = lunarMonthCache.getOrPut(monthKey) {
        val map = HashMap<Int, LunarLabel>(32)
        for (d in 1..monthKey.lengthOfMonth()) map[d] = computeLunar(monthKey.atDay(d))
        map
    }
    return forMonth[date.dayOfMonth] ?: computeLunar(date)
}

/** 用于倒计时列表的「这天是不是节日/节气」，缓存一份避免重复算。 */
private fun lunarSpecial(date: LocalDate): LunarLabel =
    lunarDayCache.getOrPut(date) { computeLunar(date) }

private fun computeLunar(date: LocalDate): LunarLabel {
    return runCatching {
        val solar = Solar.fromYmd(date.year, date.monthValue, date.dayOfMonth)
        val lunar = solar.lunar

        lunar.festivals.firstOrNull()?.let { return@runCatching LunarLabel(it, true) }
        val jieQi = lunar.jieQi
        if (!jieQi.isNullOrBlank()) return@runCatching LunarLabel(jieQi, true)
        solar.festivals.firstOrNull { it in solarFestivalWhitelist }
            ?.let { return@runCatching LunarLabel(it, true) }

        val dayName = lunar.dayInChinese
        if (dayName == "初一") LunarLabel("${lunar.monthInChinese}月", false)
        else LunarLabel(dayName, false)
    }.getOrDefault(LunarLabel("", false))
}

private fun lunarDetail(date: LocalDate): LunarDetail {
    return lunarDetailCache.getOrPut(date) {
        runCatching {
            val millis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val lunar = Lunar.fromDate(java.util.Date(millis))
            LunarDetail(
                title = "${lunar.monthInChinese}月${lunar.dayInChinese}",
                subtitle = "${lunar.yearInGanZhi}${lunar.yearShengXiao}年 " +
                    "${lunar.monthInGanZhi}月 ${lunar.dayInGanZhi}日",
            )
        }.getOrDefault(LunarDetail("", ""))
    }
}

/** 未来 60 天的节日 / 节气（作业考试不混进来，那一类归「日程」页）。 */
private fun buildFestivals(today: LocalDate): List<AgendaItem> {
    val items = ArrayList<AgendaItem>()
    for (i in 0..59) {
        val d = today.plusDays(i.toLong())
        val lbl = lunarSpecial(d)
        if (!lbl.special) continue
        items += AgendaItem(
            title = lbl.text,
            subtitle = "${d.monthValue}月${d.dayOfMonth}日｜${WeekUtils.dayName(d.dayOfWeek.value)}",
            countdownText = countdown(i.toLong()),
            date = d,
            isToday = i == 0,
        )
    }
    return items
}

/** 未来 60 天里「要做什么」：作业截止、考试、自定义日程，按时间排一起。
 *  只收今天及以后 —— 已经过完的项（"3 天前"）留在列表里没有意义，直接不显示。 */
private fun buildSchedule(
    today: LocalDate,
    homework: List<Homework>,
    exams: List<Exam>,
    events: List<ScheduleEvent>,
): List<AgendaItem> {
    val items = ArrayList<AgendaItem>()

    homework.filter { !it.done && it.dueAt > 0 }.forEach { h ->
        val d = h.dueAt.toLocalDate()
        val days = ChronoUnit.DAYS.between(today, d)
        if (days in 0..59) {
            items += AgendaItem(
                title = h.title,
                subtitle = "${d.monthValue}月${d.dayOfMonth}日｜${WeekUtils.dayName(d.dayOfWeek.value)} · 作业截止",
                countdownText = countdown(days),
                date = d,
                isToday = days == 0L,
            )
        }
    }

    exams.forEach { e ->
        val d = e.date.toLocalDate()
        val days = ChronoUnit.DAYS.between(today, d)
        if (days in 0..59) {
            items += AgendaItem(
                title = e.title,
                subtitle = "${d.monthValue}月${d.dayOfMonth}日｜${WeekUtils.dayName(d.dayOfWeek.value)}" +
                    (if (e.startTime.isBlank()) " · 考试" else " ${e.startTime} · 考试"),
                countdownText = countdown(days),
                date = d,
                isToday = days == 0L,
            )
        }
    }

    events.filter { !it.done && it.date > 0 }.forEach { ev ->
        val d = ev.date.toLocalDate()
        val days = ChronoUnit.DAYS.between(today, d)
        if (days in 0..59) {
            items += AgendaItem(
                title = ev.title,
                subtitle = "${d.monthValue}月${d.dayOfMonth}日｜${WeekUtils.dayName(d.dayOfWeek.value)}" +
                    (if (ev.startTime.isBlank()) " · 全天" else " ${ev.startTime} · 日程"),
                countdownText = countdown(days),
                date = d,
                isToday = days == 0L,
                eventId = ev.id,
            )
        }
    }

    return items
        .distinctBy { it.date to it.title }
        .sortedWith(compareBy({ it.date }, { it.title }))
}

private fun countdown(days: Long): String = when {
    days < 0L -> "${-days}天前"
    days == 0L -> "今天"
    else -> "${days}天"
}

private fun DayOfWeek.shortLabel(): String = when (this) {
    DayOfWeek.MONDAY -> "一"
    DayOfWeek.TUESDAY -> "二"
    DayOfWeek.WEDNESDAY -> "三"
    DayOfWeek.THURSDAY -> "四"
    DayOfWeek.FRIDAY -> "五"
    DayOfWeek.SATURDAY -> "六"
    DayOfWeek.SUNDAY -> "日"
}

private fun Long.toLocalDate(): LocalDate =
    java.time.Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
