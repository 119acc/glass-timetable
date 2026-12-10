package com.glass.timetable.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.GridStyle
import com.glass.timetable.data.entity.Course
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.StyleSliderRow
import com.glass.timetable.ui.timetable.CourseBlockSurface
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.picker.MochiColorWell
import ui.feice.mochi.theme.MochiTheme

/**
 * 「课程表外观」页：只管课表自己怎么排、课程块长什么样。
 *
 * 分工（这条线要清楚，别和主题混在一起）：
 * - 主题（设置 → 外观）：主题色、深浅模式、玻璃强度、动态效果、背景 → 影响整个 App
 * - 这里：布局（几天/从哪天开始/显示哪些信息）、网格尺寸、课程块外观、课程配色 → 只影响课表
 *
 * 所以背景图、氛围预设已经移到「设置 → 背景」，页面文字颜色留在这里（它只作用于课表页面）。
 */
@Composable
fun StyleSettingsScreen(vm: TimetableViewModel, onBack: () -> Unit) {
    val style by vm.settings.gridStyle.collectAsState()

    var paletteIndex by remember { mutableStateOf<Int?>(null) }
    var resetConfirm by remember { mutableStateOf(false) }

    fun update(block: (GridStyle) -> GridStyle) = vm.settings.updateStyle(block)

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "课程表外观",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        // —— 实时预览 ——
        item {
            MochiListSection(footer = "预览和课表用的是同一份绘制代码，改任何一项都即时生效") {
                GlassListCard {
                    StylePreview(style = style, isDark = MochiTheme.colorScheme.isDark)
                }
            }
        }

        // —— 布局与页面 ——
        item {
            MochiListSection(header = "课表页面", footer = "控制课表这一页显示什么：几天、从哪天开始、网格与文字。") {
                GlassListCard {
                    MochiListRow("显示天数", subtitle = if (style.showWeekends) "周一至周日" else "仅工作日")
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = if (style.showWeekends) 1 else 0,
                            onSelect = { v -> update { it.copy(showWeekends = v == 1) } },
                            items = persistentListOf("5 天", "7 天"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiListRow("一周开始于", subtitle = if (style.weekStartSunday) "周日" else "周一")
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = if (style.weekStartSunday) 1 else 0,
                            onSelect = { v -> update { it.copy(weekStartSunday = v == 1) } },
                            items = persistentListOf("周一", "周日"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiListRow("显示日期", subtitle = "星期栏里的 12/7 这类日期",
                        trailing = { MochiSwitch(checked = style.showDate, onCheckedChange = { v -> update { it.copy(showDate = v) } }) })
                    MochiListRow("显示时间列", subtitle = "左侧节次号与上下课时间",
                        trailing = { MochiSwitch(checked = style.timeColumn, onCheckedChange = { v -> update { it.copy(timeColumn = v) } }) })
                    // 依赖项：时间列关掉时，「时间列里显示上下课时间」这条根本不起作用，直接不显示
                    if (style.timeColumn) {
                        MochiListRow("时间列显示上下课时间", subtitle = "关掉只留节次号",
                            trailing = { MochiSwitch(checked = style.sectionTime, onCheckedChange = { v -> update { it.copy(sectionTime = v) } }) })
                    }
                    MochiListRow("显示网格线",
                        trailing = { MochiSwitch(checked = style.gridLines, onCheckedChange = { v -> update { it.copy(gridLines = v) } }) })
                    MochiListRow("页面文字颜色", subtitle = if (style.pageTextColor == null) "跟随主题" else "已自定义")
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MochiColorWell(
                            color = style.pageTextColor?.let { Color(it) } ?: MochiTheme.colorScheme.onSurface,
                            onColorChange = { update { s -> s.copy(pageTextColor = it.argb()) } },
                            title = "页面文字颜色",
                            supportsAlpha = false,
                            size = 32.dp,
                        )
                        Text(
                            if (style.pageTextColor == null) "跟随主题" else "已自定义",
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                        if (style.pageTextColor != null) {
                            Text(
                                "恢复",
                                Modifier.clickable { update { s -> s.copy(pageTextColor = null) } },
                                color = MochiTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // —— 网格尺寸 ——
        item {
            MochiListSection(header = "网格尺寸") {
                GlassListCard {
                    StyleSliderRow(
                        title = "节次高度",
                        value = style.cellHeight.toFloat(),
                        valueRange = 40f..120f,
                        steps = 15,
                        valueText = "${style.cellHeight} dp",
                        onValueChange = { v -> update { it.copy(cellHeight = v.toInt()) } },
                    )
                    StyleSliderRow(
                        title = "时间列宽度",
                        value = style.timeColumnWidth.toFloat(),
                        valueRange = 24f..80f,
                        steps = 13,
                        valueText = "${style.timeColumnWidth} dp",
                        onValueChange = { v -> update { it.copy(timeColumnWidth = v.toInt()) } },
                    )
                    StyleSliderRow(
                        title = "星期栏高度",
                        value = style.headerHeight.toFloat(),
                        valueRange = 30f..72f,
                        steps = 6,
                        valueText = "${style.headerHeight} dp",
                        onValueChange = { v -> update { it.copy(headerHeight = v.toInt()) } },
                    )
                }
            }
        }

        // —— 课程块 ——
        item {
            MochiListSection(header = "课程块", footer = "长按课程块抬起后可拖动改星期/节次，拖上下握把改起止节次") {
                GlassListCard {
                    MochiListRow("轮廓", subtitle = listOf("无边框", "实线", "虚线")[style.border.coerceIn(0, 2)])
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = style.border.coerceIn(0, 2),
                            onSelect = { v -> update { it.copy(border = v) } },
                            items = persistentListOf("无", "实线", "虚线"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    StyleSliderRow(
                        title = "圆角",
                        value = style.corner.toFloat(),
                        valueRange = 0f..24f,
                        steps = 23,
                        valueText = "${style.corner} dp",
                        onValueChange = { v -> update { it.copy(corner = v.toInt()) } },
                    )
                    StyleSliderRow(
                        title = "块间距",
                        value = style.outerPad.toFloat(),
                        valueRange = 0f..8f,
                        steps = 7,
                        valueText = "${style.outerPad} dp",
                        onValueChange = { v -> update { it.copy(outerPad = v.toInt()) } },
                    )
                    StyleSliderRow(
                        title = "块内边距",
                        value = style.innerPad.toFloat(),
                        valueRange = 0f..12f,
                        steps = 11,
                        valueText = "${style.innerPad} dp",
                        onValueChange = { v -> update { it.copy(innerPad = v.toInt()) } },
                    )
                    StyleSliderRow(
                        title = "不透明度",
                        value = style.alpha.toFloat(),
                        valueRange = 10f..100f,
                        steps = 17,
                        valueText = "${style.alpha}%",
                        onValueChange = { v -> update { it.copy(alpha = v.toInt()) } },
                    )
                    StyleSliderRow(
                        title = "文字大小",
                        value = style.fontScale.toFloat(),
                        valueRange = 50f..200f,
                        steps = 14,
                        valueText = "${style.fontScale}%",
                        onValueChange = { v -> update { it.copy(fontScale = v.toInt()) } },
                    )
                    MochiListRow("内容样式", subtitle = listOf("精简", "标准", "详细")[style.contentStyle.coerceIn(0, 2)])
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = style.contentStyle.coerceIn(0, 2),
                            onSelect = { v -> update { it.copy(contentStyle = v) } },
                            items = persistentListOf("精简", "标准", "详细"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiListRow(
                        "水平居中",
                        trailing = { MochiSwitch(checked = style.hCenter, onCheckedChange = { v -> update { it.copy(hCenter = v) } }) },
                    )
                    MochiListRow(
                        "垂直居中",
                        trailing = { MochiSwitch(checked = style.vCenter, onCheckedChange = { v -> update { it.copy(vCenter = v) } }) },
                    )
                    MochiListRow(
                        "块内显示开始时间",
                        trailing = { MochiSwitch(checked = style.showStartTime, onCheckedChange = { v -> update { it.copy(showStartTime = v) } }) },
                    )
                    MochiListRow(
                        "显示教室",
                        trailing = { MochiSwitch(checked = style.showClassroom, onCheckedChange = { v -> update { it.copy(showClassroom = v) } }) },
                    )
                    MochiListRow(
                        "显示教师",
                        trailing = { MochiSwitch(checked = style.showTeacher, onCheckedChange = { v -> update { it.copy(showTeacher = v) } }) },
                    )
                    // 同上：教室不显示时，「去掉教室前的 @」没有意义
                    if (style.showClassroom) {
                        MochiListRow(
                            "去掉教室前的 @",
                            trailing = { MochiSwitch(checked = style.removeAt, onCheckedChange = { v -> update { it.copy(removeAt = v) } }) },
                        )
                    }
                }
            }
        }

        // —— 课程配色 ——
        item {
            MochiListSection(
                header = "课程配色",
                footer = "只管课程块的颜色：12 组浅/深配色按课程分配，改一组会立刻影响引用它的所有课程。" +
                    "「设置 → 外观 → 主题色」管的是按钮和选中态的强调色，两者互不影响。",
            ) {
                GlassListCard {
                    MochiListRow(
                        "配色模式",
                        subtitle = listOf("原色", "柔和", "鲜明", "单色")[style.colorMode.coerceIn(0, 3)],
                    )
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = style.colorMode.coerceIn(0, 3),
                            onSelect = { v -> update { it.copy(colorMode = v) } },
                            items = persistentListOf("原色", "柔和", "鲜明", "单色"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiListRow("课程文字颜色", subtitle = if (style.courseTextColor == null) "跟随主题" else "已自定义")
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MochiColorWell(
                            color = style.courseTextColor?.let { Color(it) } ?: MochiTheme.colorScheme.onSurface,
                            onColorChange = { update { s -> s.copy(courseTextColor = it.argb()) } },
                            title = "课程文字颜色",
                            supportsAlpha = false,
                            size = 32.dp,
                        )
                        Text(
                            if (style.courseTextColor == null) "跟随主题" else "已自定义",
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                        if (style.courseTextColor != null) {
                            Text(
                                "恢复",
                                Modifier.clickable { update { s -> s.copy(courseTextColor = null) } },
                                color = MochiTheme.colorScheme.primary,
                            )
                        }
                    }
                    Text(
                        "颜色池（点一组改色）",
                        Modifier.padding(start = 16.dp, top = 10.dp, bottom = 6.dp),
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                    style.palette.chunked(6).forEachIndexed { rowIdx, tones ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            tones.forEachIndexed { i, tone ->
                                val index = rowIdx * 6 + i
                                PaletteSwatch(
                                    light = Color(tone.light),
                                    dark = Color(tone.dark),
                                    selected = false,
                                    onClick = { paletteIndex = index },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        // —— 重置 ——
        item {
            MochiListSection(footer = "只重置课表的排版与配色，不影响主题色、玻璃强度和背景。") {
                GlassListCard {
                    MochiListButton("恢复默认课表外观", onClick = { resetConfirm = true })
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }

    // —— 颜色池单色编辑 ——
    paletteIndex?.let { index ->
        val tone = style.palette.getOrNull(index)
        if (tone != null) {
            var light by remember(index) { mutableStateOf(Color(tone.light)) }
            var dark by remember(index) { mutableStateOf(Color(tone.dark)) }
            val actions = persistentListOf(
                MochiDialogAction("取消", MochiDialogActionRole.Cancel) { paletteIndex = null },
                MochiDialogAction("重置这组", MochiDialogActionRole.Default) {
                    val def = GridStyle.DefaultPalette.getOrNull(index)
                    if (def != null) {
                        update { s ->
                            s.copy(palette = s.palette.toMutableList().also { it[index] = def })
                        }
                    }
                    paletteIndex = null
                },
                MochiDialogAction("保存", MochiDialogActionRole.Primary) {
                    update { s ->
                        s.copy(
                            palette = s.palette.toMutableList().also {
                                it[index] = com.glass.timetable.data.DualTone(light.argb(), dark.argb())
                            },
                        )
                    }
                    paletteIndex = null
                },
            )
            ui.feice.mochi.basic.MochiDialog(true, { paletteIndex = null }, "颜色 ${index + 1}", actions) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MochiColorWell(
                            color = light,
                            onColorChange = { light = it },
                            title = "浅色",
                            supportsAlpha = false,
                            size = 40.dp,
                        )
                        Text("浅色模式", color = MochiTheme.colorScheme.onSurfaceVariant, style = TextStyle(fontSize = 12.sp))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        MochiColorWell(
                            color = dark,
                            onColorChange = { dark = it },
                            title = "深色",
                            supportsAlpha = false,
                            size = 40.dp,
                        )
                        Text("深色模式", color = MochiTheme.colorScheme.onSurfaceVariant, style = TextStyle(fontSize = 12.sp))
                    }
                }
                Text(
                    "改完保存，课表里所有用这组颜色的课程会立刻换色。",
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    style = TextStyle(fontSize = 12.sp),
                )
            }
        }
    }

    if (resetConfirm) {
        val actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel) { resetConfirm = false },
            MochiDialogAction("恢复默认", MochiDialogActionRole.Destructive) {
                vm.settings.resetStyle()
                resetConfirm = false
            },
        )
        ui.feice.mochi.basic.MochiDialog(true, { resetConfirm = false }, "恢复默认课表外观", actions) {
            Text("会把课表布局、网格尺寸、课程块外观、配色全部恢复成默认值。")
            Text(
                "主题色、玻璃强度、背景图不受影响。",
                Modifier.padding(top = 8.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PaletteSwatch(light: Color, dark: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(dark)
            .then(if (selected) Modifier.border(2.dp, MochiTheme.colorScheme.primary, CircleShape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(light))
    }
}

/**
 * 迷你课表预览：直接复用 CourseBlockSurface，样式和真课表完全一致。
 *
 * 关键点：**尺寸必须跟着 style 走**。
 * 之前 cell 写死 26dp、header 写死 18dp、时间列写死宽度 —— 拖「节次高度」「星期栏高度」
 * 预览纹丝不动，用户根本判断不了自己改了什么，只能回课表里看结果。
 * 现在按同一比例缩放，改成什么样预览立刻就是什么样。
 */
@Composable
private fun StylePreview(style: GridStyle, isDark: Boolean) {
    val days = style.displayDays
    val rows = 4
    // 0.4 / 0.46 是「预览尺度」：真课表 62dp 的格子在这里是 25dp，既保留比例又不至于占满屏
    val cell = (style.cellHeight * 0.40f).dp
    val header = (style.headerHeight * 0.46f).dp
    val timeW = if (style.timeColumn) (style.timeColumnWidth * 0.85f).dp else 0.dp
    val textTint = style.pageTextColor?.let { Color(it) } ?: MochiTheme.colorScheme.onSurfaceVariant
    val samples = remember(style.palette, days) {
        listOf(
            Course(name = "高等数学", classroom = "A301", teacher = "张老师", weekday = days[0], startPeriod = 1, endPeriod = 2, colorIndex = 0),
            Course(name = "线性代数", classroom = "B205", teacher = "李老师", weekday = days[1], startPeriod = 2, endPeriod = 3, colorIndex = 7),
            Course(name = "大学物理", classroom = "C102", weekday = days[minOf(2, days.lastIndex)], startPeriod = 3, endPeriod = 4, colorIndex = 4),
        )
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(header + cell * rows)
            .clip(RoundedCornerShape(14.dp)),
    ) {
        Box(Modifier.fillMaxSize()) {
            com.glass.timetable.ui.components.AnimatedBackground(Modifier.fillMaxSize())
            // 小尺寸预览里几团大半径光斑会叠成一块很深的紫，
            // 压一层表面色让预览底和外面的玻璃卡片保持同一调子。
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MochiTheme.colorScheme.surface.copy(alpha = 0.42f)),
            )
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val dayW = ((maxWidth - timeW) / days.size).coerceAtLeast(1.dp)

            // 网格线（含时间列分割线），和真课表同样是 1px 细线
            if (style.gridLines) {
                val lineColor = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(top = header)
                        .drawBehind {
                            val left = timeW.toPx()
                            val cw = dayW.toPx()
                            // 竖线：从时间列右边缘开始，一天一条
                            for (i in 0..days.size) {
                                val x = left + cw * i
                                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), 1f)
                            }
                            for (j in 0..rows) {
                                val y = cell.toPx() * j
                                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1f)
                            }
                        },
                )
            }

            // 星期栏
            Row(Modifier.fillMaxWidth().height(header), verticalAlignment = Alignment.CenterVertically) {
                if (style.timeColumn) {
                    Box(Modifier.width(timeW), contentAlignment = Alignment.Center) {
                        Text("节", style = TextStyle(fontSize = 8.sp), color = textTint)
                    }
                }
                days.forEach { d ->
                    Box(Modifier.width(dayW), contentAlignment = Alignment.Center) {
                        Text(
                            com.glass.timetable.data.WeekUtils.dayName(d),
                            style = TextStyle(fontSize = 9.sp),
                            color = textTint,
                        )
                    }
                }
            }

            // 时间列：节次号（开了上下课时间也只是换成时间，预览里放不下两行）
            if (style.timeColumn) {
                Column(Modifier.width(timeW).padding(top = header)) {
                    repeat(rows) { i ->
                        Box(Modifier.height(cell).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("${i + 1}", style = TextStyle(fontSize = 8.sp), color = textTint)
                        }
                    }
                }
            }

            samples.forEach { c ->
                val col = days.indexOf(c.weekday).coerceAtLeast(0)
                val span = (c.endPeriod - c.startPeriod + 1).coerceAtMost(rows)
                Box(
                    Modifier
                        .offset(x = timeW + dayW * col, y = header + cell * (c.startPeriod - 1))
                        .width(dayW)
                        .height(cell * span)
                        .padding(style.outerPad.dp),
                ) {
                    CourseBlockSurface(
                        course = c,
                        style = style.copy(fontScale = (style.fontScale * 0.72f).toInt()),
                        isDark = isDark,
                        span = span,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

private fun Color.argb(): Long = toArgb().toLong() and 0xFFFFFFFFL
