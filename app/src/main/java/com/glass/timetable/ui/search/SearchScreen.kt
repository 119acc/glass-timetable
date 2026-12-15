package com.glass.timetable.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.glass.timetable.data.GpaScheme
import com.glass.timetable.data.WeekUtils
import com.glass.timetable.data.entity.Course
import com.glass.timetable.data.entity.Exam
import com.glass.timetable.data.entity.Grade
import com.glass.timetable.data.entity.Homework
import com.glass.timetable.data.entity.ScheduleEvent
import com.glass.timetable.ui.components.EmptyState
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.GlassPanel
import com.glass.timetable.ui.components.GlassSection
import com.glass.timetable.ui.components.rememberTodayStartMillis
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogScrollContent
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiTheme

/**
 * 全局搜索。
 *
 * 之前全 App 只有教务导入里那个「搜学校」的输入框，课程/作业/考试/日程/成绩都只能靠翻页找。
 * 这里不引入数据库全文检索（数据量是一学期几十门课，内存里过滤足够，还省一次 FTS 表迁移），
 * 直接在当前学期那几路 StateFlow 上做 `contains`。
 *
 * 结果只读：点开是详情，编辑仍然回各自的页面 —— 搜索页不做第二套编辑器，
 * 免得以后改字段要改两处。
 */
@Composable
fun SearchScreen(vm: TimetableViewModel, onBack: () -> Unit) {
    val courses by vm.courses.collectAsState()
    val homework by vm.homework.collectAsState()
    val exams by vm.exams.collectAsState()
    val events by vm.events.collectAsState()
    val grades by vm.grades.collectAsState()
    val semester by vm.activeSemester.collectAsState()
    val scheme by vm.settings.gpaScheme.collectAsState()
    val todayStart = rememberTodayStartMillis()

    var query by rememberSaveable { mutableStateOf("") }
    var detail by remember { mutableStateOf<SearchHit?>(null) }

    // 进页面直接能打字：点 dock 圆钮的意图就是「我要搜」，不该再点一次输入框。
    // 要等页面转场先落位 —— 转场期间要焦点会被导航抢走，键盘弹起来又立刻收回去。
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        withFrameNanos { }
        delay(180L)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    val keyword = query.trim()
    val groups = remember(keyword, courses, homework, exams, events, grades, scheme, todayStart) {
        if (keyword.isEmpty()) emptyList()
        else buildGroups(keyword, courses, homework, exams, events, grades, scheme, todayStart)
    }
    val total = groups.sumOf { it.hits.size }

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "搜索",
        subtitle = semester?.name,
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item {
            SearchField(
                query = query,
                onQueryChange = { query = it },
                focusRequester = focusRequester,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
            )
        }

        if (keyword.isNotEmpty() && total == 0) {
            item { EmptyState("没有匹配「$keyword」的内容", icon = "search") }
        }

        groups.forEach { group ->
            item {
                GlassSection(header = group.header, footer = "${group.hits.size} 条") {
                    GlassListCard {
                        group.hits.forEach { hit ->
                            MochiListRow(
                                hit.title,
                                subtitle = hit.subtitle,
                                value = hit.value,
                                leading = { MochiIonicon(hit.icon, tint = MochiTheme.colorScheme.primary) },
                                chevron = true,
                                onClick = { detail = hit },
                            )
                        }
                    }
                }
            }
        }

        if (keyword.isEmpty()) {
            item {
                SearchHints(
                    examples = remember(courses, homework, exams) {
                        buildList {
                            addAll(courses.map { it.name }.filter { it.isNotBlank() }.distinct().take(3))
                            addAll(
                                homework.map { it.title }.filter { it.isNotBlank() }.distinct().take(2),
                            )
                            exams.firstOrNull()?.title?.takeIf { it.isNotBlank() }?.let { add(it) }
                        }.distinct().take(6)
                    },
                    onPick = { query = it },
                )
            }
        }

        item { Spacer(Modifier.height(104.dp)) }
    }

    detail?.let { hit ->
        MochiDialog(
            visible = true,
            onDismissRequest = { detail = null },
            title = hit.title,
            dismissOnOutsideTap = true,
            actions = persistentListOf(
                MochiDialogAction("关闭", MochiDialogActionRole.Cancel) { detail = null },
            ),
        ) {
            MochiDialogScrollContent {
                hit.detail.forEach { line ->
                    Text(
                        line,
                        Modifier.padding(vertical = 3.dp),
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 搜索框：库里的 MochiSearchBar 是给标题栏用的 36dp 尺寸，占位字在浅色背景上几乎看不清。
// 这里是整页的主角，按 50dp 圆角胶囊重做：玻璃打底 + 实色渐变提亮，占位字只留一行不折行。
// ---------------------------------------------------------------------------------------------

private val SearchFieldHeight = 50.dp

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val colors = MochiTheme.colorScheme
    GlassPanel(
        modifier = modifier.fillMaxWidth().height(SearchFieldHeight),
        corner = 25.dp,
        tint = colors.surface.copy(alpha = 0.42f),
        fallback = colors.surface.copy(alpha = 0.9f),
        style = MochiGlassStyle.Regular,
    ) {
        Row(
            Modifier.fillMaxSize().padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MochiIonicon("search", tint = colors.onSurfaceVariant, size = 19.dp)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        "搜索课程、作业、考试…",
                        color = colors.onSurfaceVariant,
                        style = TextStyle(fontSize = 16.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 16.sp, color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable { onQueryChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    MochiIonicon("close", tint = colors.onSurfaceVariant, size = 18.dp)
                }
            }
        }
    }
}

/** 空态：说明能搜什么，并给几个取自真实数据的词，点一下直接搜 */
@Composable
private fun SearchHints(examples: List<String>, onPick: (String) -> Unit) {
    val colors = MochiTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 26.dp)) {
        Text(
            "课程可以按名称、老师、教室搜；作业、考试、日程、成绩按标题搜。",
            color = colors.onSurfaceVariant,
            style = TextStyle(fontSize = 13.sp, lineHeight = 20.sp),
        )
        if (examples.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                examples.forEach { word ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.onSurface.copy(alpha = 0.07f))
                            .clickable { onPick(word) }
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                    ) {
                        Text(
                            word,
                            color = colors.onSurface,
                            style = TextStyle(fontSize = 14.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private data class SearchHit(
    val title: String,
    val subtitle: String?,
    val value: String?,
    val icon: String,
    val detail: List<String>,
)

private data class SearchGroup(val header: String, val hits: List<SearchHit>)

private fun buildGroups(
    keyword: String,
    courses: List<Course>,
    homework: List<Homework>,
    exams: List<Exam>,
    events: List<ScheduleEvent>,
    grades: List<Grade>,
    scheme: GpaScheme,
    todayStart: Long,
): List<SearchGroup> {
    fun String?.has(): Boolean = this?.contains(keyword, ignoreCase = true) == true

    // 同名课程的多个时间槽合成一条结果，省得「高数」搜出四条一模一样的行
    val courseHits = courses
        .filter { it.name.has() || it.teacher.has() || it.classroom.has() || it.note.has() }
        .groupBy { it.name }
        .values
        .map { slots ->
            val slot = slots.first()
            val whenText = slots.joinToString("、") {
                "${WeekUtils.dayName(it.weekday)} 第${it.startPeriod}-${it.endPeriod}节"
            }
            SearchHit(
                title = slot.name,
                subtitle = listOfNotNull(
                    whenText,
                    slot.classroom.takeIf { it.isNotBlank() },
                    slot.teacher.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                value = slot.weeksLabel(),
                icon = "grid",
                detail = listOfNotNull(
                    "教师：${slot.teacher.ifBlank { "未填写" }}",
                    "教室：${slot.classroom.ifBlank { "未填写" }}",
                    "时间：$whenText",
                    "周次：${slot.weeksLabel()}",
                    "学分：${trimNumber(slot.credits)}",
                    slot.note.takeIf { it.isNotBlank() }?.let { "备注：$it" },
                ),
            )
        }

    val homeworkHits = homework
        .filter { it.title.has() || it.note.has() }
        .sortedWith(compareBy<Homework> { it.done }.thenBy { if (it.dueAt == 0L) Long.MAX_VALUE else it.dueAt })
        .map { h ->
            val due = if (h.dueAt > 0) WeekUtils.dateText(h.dueAt) else "无截止时间"
            val late = h.dueAt in 1L until todayStart
            SearchHit(
                title = h.title,
                subtitle = buildList {
                    add("截止 $due")
                    if (late) add("已逾期")
                }.joinToString(" · "),
                value = if (h.done) "已完成" else priorityLabel(h.priority),
                icon = "document",
                detail = listOfNotNull(
                    "截止：$due",
                    "状态：${if (h.done) "已完成" else if (late) "已逾期" else "待完成"}",
                    "优先级：${priorityLabel(h.priority)}",
                    h.note.takeIf { it.isNotBlank() }?.let { "备注：$it" },
                ),
            )
        }

    val examHits = exams
        .filter { it.title.has() || it.classroom.has() || it.note.has() }
        .sortedBy { it.date }
        .map { e ->
            val days = ((e.date - todayStart) / 86_400_000L).toInt()
            SearchHit(
                title = e.title,
                subtitle = listOfNotNull(
                    WeekUtils.dateText(e.date),
                    "${e.startTime}–${e.endTime}".takeIf { e.startTime.isNotBlank() },
                    e.classroom.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                value = when {
                    days < 0 -> "已结束"
                    days == 0 -> "今天"
                    days == 1 -> "明天"
                    else -> "$days 天后"
                },
                icon = "alert",
                detail = listOfNotNull(
                    "日期：${WeekUtils.dateText(e.date)}",
                    "时间：${e.startTime.ifBlank { "未填写" }}${if (e.endTime.isNotBlank()) "–${e.endTime}" else ""}",
                    "考场：${e.classroom.ifBlank { "未填写" }}",
                    e.note.takeIf { it.isNotBlank() }?.let { "备注：$it" },
                ),
            )
        }

    val eventHits = events
        .filter { it.title.has() || it.note.has() }
        .sortedBy { it.date }
        .map { ev ->
            val timeText = if (ev.startTime.isBlank()) "全天" else "${ev.startTime}${if (ev.endTime.isNotBlank()) "–${ev.endTime}" else ""}"
            SearchHit(
                title = ev.title,
                subtitle = "${WeekUtils.dateText(ev.date)} · $timeText",
                value = if (ev.done) "已完成" else null,
                icon = "calendar-number",
                detail = listOfNotNull(
                    "日期：${WeekUtils.dateText(ev.date)}",
                    "时间：$timeText",
                    "状态：${if (ev.done) "已完成" else "未完成"}",
                    "提醒：${if (ev.remindEnabled) "提前 ${ev.remindLead} 分钟" else "已关闭"}",
                    ev.note.takeIf { it.isNotBlank() }?.let { "备注：$it" },
                ),
            )
        }

    val gradeHits = grades
        .filter { it.courseName.has() || it.note.has() }
        .sortedByDescending { it.score }
        .map { g ->
            SearchHit(
                title = g.courseName,
                subtitle = g.note.takeIf { it.isNotBlank() },
                value = "${trimNumber(g.score)} 分 · ${trimNumber(g.credits)} 学分",
                icon = "ribbon",
                detail = listOf(
                    "成绩：${trimNumber(g.score)}",
                    "学分：${trimNumber(g.credits)}",
                    "绩点：${"%.1f".format(scheme.gradePoint(g.score))}（${scheme.label}）",
                ),
            )
        }

    return listOf(
        SearchGroup("课程", courseHits),
        SearchGroup("作业", homeworkHits),
        SearchGroup("考试", examHits),
        SearchGroup("日程", eventHits),
        SearchGroup("成绩", gradeHits),
    ).filter { it.hits.isNotEmpty() }
}

private fun priorityLabel(priority: Int): String = when (priority) {
    2 -> "高优先级"
    1 -> "中优先级"
    else -> "低优先级"
}

private fun trimNumber(value: Float): String =
    if (value == value.toInt().toFloat()) value.toInt().toString() else "%.1f".format(value)
