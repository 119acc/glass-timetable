package com.glass.timetable.ui.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.CourseConflicts
import com.glass.timetable.data.GridStyle
import com.glass.timetable.data.entity.Course
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogScrollContent
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.picker.MochiColorWell
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 课程新增 / 编辑对话框。
 *
 * 排版原则：**一屏看完，不用往下滑**。
 * 原来的表单是十几个字段竖着排（每个滑杆还各占两行），高度 600dp 以上，
 * 改个节次要先滑半屏、还容易摸到别的字段。现在：
 * - 名称整行；教师 / 地点并排（都用不到整行）
 * - 颜色池压成一行小圆点
 * - 节次、周次这类「几个整数」的字段改用 ± 步进器，一行就能并排放起止
 * - 备注缩成一行，冲突提示只在真冲突时插一条
 */
@Composable
fun CourseEditorDialog(
    visible: Boolean,
    editing: Course?,
    semesterId: Long,
    maxPeriod: Int,
    totalWeeks: Int,
    courses: List<Course> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
    onDuplicate: ((Course) -> Unit)? = null,
    shownWeek: Int? = null,
    onCancelThisWeek: (() -> Unit)? = null,
    onRescheduleThisWeek: (() -> Unit)? = null,
) {
    if (!visible) return
    var draft by remember(editing) {
        mutableStateOf(
            editing ?: Course(
                semesterId = semesterId,
                name = "",
                weekday = 1,
                startPeriod = 1,
                endPeriod = 2,
                weekStart = 1,
                weekEnd = totalWeeks.coerceAtLeast(1),
            )
        )
    }
    val mp = maxPeriod.coerceAtLeast(1)
    val tw = totalWeeks.coerceAtLeast(1)
    val conflicts = CourseConflicts.find(draft, courses, tw)
    val existing = editing?.takeIf { it.id != 0L }

    // 库的 DialogButtons 是「按下 tick + 松开 confirm」，一次点击震两下；
    // 而且每个动作各占一整行，四个动作把弹窗撑得老高。
    // 这里不用它的 actions：动作按钮自己画在一行里，只留「选中」那一下震动。
    val haptics = rememberMochiHaptics()

    MochiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = if (editing == null || editing.id == 0L) "新增课程" else "编辑课程",
        actions = persistentListOf<MochiDialogAction>(),
    ) {
        // 兜底滚动：小屏 + 键盘弹起时仍可滚，正常尺寸下内容一屏放得下（不会出现滚动条）
        MochiDialogScrollContent(Modifier.heightIn(max = 460.dp)) {
            MochiTextField(
                draft.name,
                { draft = draft.copy(name = it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "课程名称，例如 高等数学",
            )

            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MochiTextField(
                    draft.teacher,
                    { draft = draft.copy(teacher = it) },
                    modifier = Modifier.weight(1f),
                    placeholder = "教师",
                )
                MochiTextField(
                    draft.classroom,
                    { draft = draft.copy(classroom = it) },
                    modifier = Modifier.weight(1f),
                    placeholder = "地点",
                )
            }

            Spacer(Modifier.height(10.dp))
            ColorDotRow(draft) { draft = it }

            Spacer(Modifier.height(10.dp))
            MochiSegmentedControl(
                selectedIndex = draft.weekday - 1,
                onSelect = { draft = draft.copy(weekday = it + 1) },
                items = listOf("一", "二", "三", "四", "五", "六", "日").toImmutableList(),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(8.dp))
            // 节次：起 / 止 两个步进器并排，比两条滑杆省一半高度，也能精确点
            StepperRow(
                label = "节次",
                startValue = draft.startPeriod,
                endValue = draft.endPeriod,
                startRange = 1..mp,
                endRange = draft.startPeriod..mp,
                onStart = { draft = draft.copy(startPeriod = it, endPeriod = draft.endPeriod.coerceAtLeast(it)) },
                onEnd = { draft = draft.copy(endPeriod = it) },
                suffix = "节",
            )

            Spacer(Modifier.height(4.dp))
            StepperRow(
                label = "周次",
                startValue = draft.weekStart,
                endValue = draft.weekEnd,
                startRange = 1..draft.weekEnd,
                endRange = draft.weekStart..tw,
                onStart = { draft = draft.copy(weekStart = it) },
                onEnd = { draft = draft.copy(weekEnd = it) },
                suffix = "周",
            )

            Spacer(Modifier.height(8.dp))
            MochiSegmentedControl(
                selectedIndex = draft.weekParity,
                onSelect = { draft = draft.copy(weekParity = it) },
                items = listOf("每周", "单周", "双周").toImmutableList(),
                modifier = Modifier.fillMaxWidth(),
            )

            if (conflicts.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "与「${conflicts.joinToString("、") { it.name }}」时段重叠",
                    color = MochiTheme.colorScheme.error,
                    style = TextStyle(fontSize = 12.sp),
                )
            }

            if (existing != null && shownWeek != null && (onCancelThisWeek != null || onRescheduleThisWeek != null)) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "第 $shownWeek 周",
                        Modifier.weight(1f),
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                        style = TextStyle(fontSize = 12.sp),
                    )
                    if (onRescheduleThisWeek != null) {
                        MochiButton(onClick = onRescheduleThisWeek, minHeight = 32.dp) {
                            Text("调课", style = TextStyle(fontSize = 12.sp))
                        }
                    }
                    if (onCancelThisWeek != null) {
                        MochiButton(onClick = onCancelThisWeek, minHeight = 32.dp) {
                            Text("停课", style = TextStyle(fontSize = 12.sp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            MochiTextField(
                draft.note,
                { draft = draft.copy(note = it) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "备注（选填）",
            )

            // 动作区自己画：库的 DialogButtons 是「按下 tick + 松开 confirm」双震，
            // 而且每个动作各占一整行（四个动作就占 220dp，这才是弹窗过长的主因）。
            // 现在保存独占一行，其余三个挤一行，每个点击只给一下「选中」震动。
            Spacer(Modifier.height(10.dp))
            MochiButton(
                onClick = {
                    haptics.confirm()
                    onSave(draft.copy(endPeriod = draft.endPeriod.coerceAtLeast(draft.startPeriod)))
                },
                enabled = draft.name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                minHeight = 44.dp,
            ) { Text("保存") }

            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MochiButton(
                    onClick = { haptics.confirm(); onDismiss() },
                    style = MochiButtonStyle.Text,
                    modifier = Modifier.weight(1f),
                    minHeight = 34.dp,
                ) { Text("取消", style = TextStyle(fontSize = 13.sp)) }
                if (existing != null && onDuplicate != null) {
                    MochiButton(
                        onClick = { haptics.confirm(); onDuplicate(existing) },
                        style = MochiButtonStyle.Text,
                        modifier = Modifier.weight(1f),
                        minHeight = 34.dp,
                    ) { Text("复制", style = TextStyle(fontSize = 13.sp)) }
                }
                if (existing != null && onDelete != null) {
                    MochiButton(
                        onClick = { haptics.confirm(); onDelete(existing.id) },
                        style = MochiButtonStyle.Text,
                        modifier = Modifier.weight(1f),
                        minHeight = 34.dp,
                    ) {
                        Text(
                            "删除",
                            color = MochiTheme.colorScheme.error,
                            style = TextStyle(fontSize = 13.sp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 一行放完 12 个颜色池 + 一个自定义色。
 * 每个点 22dp，13 个一共 286dp，360dp 宽的屏塞得下。
 */
@Composable
private fun ColorDotRow(draft: Course, onChange: (Course) -> Unit) {
    val colors = MochiTheme.colorScheme
    val isDark = colors.isDark
    val tones = GridStyle.DefaultPalette
    val current = when {
        draft.color != 0 -> Color(draft.color)
        draft.colorIndex >= 0 -> tones.getOrElse(draft.colorIndex) { tones.first() }
            .let { if (isDark) Color(it.dark) else Color(it.light) }
        else -> tones[firstAutoTone(draft)].let { if (isDark) Color(it.dark) else Color(it.light) }
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        tones.forEachIndexed { index, tone ->
            val tint = if (isDark) Color(tone.dark) else Color(tone.light)
            val selected = draft.color == 0 && draft.colorIndex == index
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(tint)
                    .then(if (selected) Modifier.border(2.dp, colors.onSurface.copy(alpha = 0.55f), CircleShape) else Modifier)
                    .clickable { onChange(draft.copy(colorIndex = index, color = 0)) },
            )
        }
        // 自定义色：小圆圈里放当前色，点开取色器
        Box(Modifier.size(22.dp).clip(CircleShape).border(1.dp, colors.onSurface.copy(alpha = 0.18f), CircleShape)) {
            MochiColorWell(
                color = current,
                onColorChange = { onChange(draft.copy(color = it.toArgb(), colorIndex = -1)) },
                title = "自定义颜色",
                supportsAlpha = false,
                size = 22.dp,
            )
        }
    }
}

/** 还没分配颜色时，预览用的那格（和课表里自动取色一致） */
private fun firstAutoTone(course: Course): Int =
    com.glass.timetable.data.CourseColors.autoIndexFor(course.name)

/**
 * 「节次 1 — 2」「周次 5 — 16」这种一行两个步进器。
 * 步进器比滑杆更适合「几个整数」的字段：不用瞄准，点一下就是一格。
 */
@Composable
private fun StepperRow(
    label: String,
    startValue: Int,
    endValue: Int,
    startRange: IntRange,
    endRange: IntRange,
    onStart: (Int) -> Unit,
    onEnd: (Int) -> Unit,
    suffix: String,
) {
    val colors = MochiTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            Modifier.widthIn(min = 36.dp),
            color = colors.onSurfaceVariant,
            style = TextStyle(fontSize = 12.sp),
        )
        Stepper(startValue, startRange, onStart, suffix, Modifier.weight(1f))
        Text("–", Modifier.padding(horizontal = 6.dp), color = colors.onSurfaceVariant)
        Stepper(endValue, endRange, onEnd, suffix, Modifier.weight(1f))
    }
}

@Composable
private fun Stepper(
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    suffix: String,
    modifier: Modifier = Modifier,
) {
    val colors = MochiTheme.colorScheme
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        MochiIconButton(
            onClick = { if (value > range.first) onChange(value - 1) },
            enabled = value > range.first,
            size = 30.dp,
        ) {
            MochiIonicon("remove", tint = colors.primary)
        }
        Text(
            "$value$suffix",
            Modifier.weight(1f),
            color = colors.onSurface,
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center),
        )
        MochiIconButton(
            onClick = { if (value < range.last) onChange(value + 1) },
            enabled = value < range.last,
            size = 30.dp,
        ) {
            MochiIonicon("add", tint = colors.primary)
        }
    }
}
