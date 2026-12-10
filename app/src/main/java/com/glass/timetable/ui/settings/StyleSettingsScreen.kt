package com.glass.timetable.ui.settings

import com.glass.timetable.ui.components.GlassListCard
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glass.timetable.data.GridStyle
import com.glass.timetable.data.entity.Course
import com.glass.timetable.ui.timetable.CourseBlockSurface
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.picker.MochiColorWell
import ui.feice.mochi.theme.MochiTheme
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * 个性化设置页。布局参照拾光「个性化」：顶部一块实时预览，下面是分组设置。
 * 所有改动写进 [GridStyle]（整份 JSON 落盘），预览与真实课表共用 [CourseBlockSurface]，
 * 所以「滑一下立刻看到变化」是真的即时，不是两套样式各自实现。
 */
@Composable
fun StyleSettingsScreen(vm: TimetableViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val style by vm.settings.gridStyle.collectAsState()
    val wallpaper by vm.settings.wallpaper.collectAsState()
    val wallpaperImage by vm.settings.wallpaperImage.collectAsState()
    val wallpaperDim by vm.settings.wallpaperDim.collectAsState()

    var paletteIndex by remember { mutableStateOf<Int?>(null) }
    var resetConfirm by remember { mutableStateOf(false) }

    fun update(block: (GridStyle) -> GridStyle) = vm.settings.updateStyle(block)

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val path = saveWallpaper(context, uri)
            if (path == null) {
                Toast.makeText(context, "图片读取失败", Toast.LENGTH_SHORT).show()
            } else {
                vm.settings.setWallpaperImage(path)
            }
        }
    }

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "个性化",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        // —— 实时预览 ——
        item {
            MochiListSection(footer = "预览和课表用的是同一份绘制代码，改任何一项都即时生效") {
                GlassListCard {
                    StylePreview(
                        style = style,
                        isDark = MochiTheme.colorScheme.isDark,
                        imagePath = wallpaperImage,
                        dim = wallpaperDim,
                        preset = wallpaper,
                    )
                    MochiListButton("恢复默认样式", onClick = { resetConfirm = true })
                }
            }
        }

        // —— 背景与页面 ——
        item {
            MochiListSection(header = "背景与页面", footer = "自定义背景图优先于氛围预设；长按不适用，点「移除」即可回到预设") {
                GlassListCard {
                    MochiListRow(
                        "自定义背景图",
                        value = if (!wallpaperImage.isNullOrBlank()) "已设置" else "未设置",
                        subtitle = "从相册选一张图，自动居中裁切铺满",
                    )
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Text(
                            "选择图片",
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { pickImage.launch("image/*") }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            color = MochiTheme.colorScheme.primary,
                        )
                        if (!wallpaperImage.isNullOrBlank()) {
                            Text(
                                "移除",
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        deleteWallpaper(context, wallpaperImage)
                                        vm.settings.setWallpaperImage(null)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                color = MochiTheme.colorScheme.error,
                            )
                        }
                    }
                    MochiListSliderRow(
                        value = wallpaperDim.toFloat(),
                        onValueChange = { vm.settings.setWallpaperDim(it.toInt()) },
                        valueRange = 0f..70f,
                        steps = 6,
                        title = "背景压暗",
                        valueText = "$wallpaperDim%",
                    )
                    if (wallpaperImage.isNullOrBlank()) {
                        MochiListRow("氛围", subtitle = listOf("极光", "暖霞", "冷海", "纯色")[wallpaper])
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                            MochiSegmentedControl(
                                selectedIndex = wallpaper,
                                onSelect = { vm.settings.setWallpaper(it) },
                                items = persistentListOf("极光", "暖霞", "冷海", "纯色"),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    MochiListRow("页面文字颜色")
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
                    MochiListRow(
                        "显示日期",
                        trailing = { MochiSwitch(checked = style.showDate, onCheckedChange = { v -> update { it.copy(showDate = v) } }) },
                    )
                    MochiListRow(
                        "节次时间列",
                        trailing = { MochiSwitch(checked = style.timeColumn, onCheckedChange = { v -> update { it.copy(timeColumn = v) } }) },
                    )
                    MochiListRow(
                        "节次时间文字",
                        trailing = { MochiSwitch(checked = style.sectionTime, onCheckedChange = { v -> update { it.copy(sectionTime = v) } }) },
                    )
                    MochiListRow(
                        "网格线",
                        trailing = { MochiSwitch(checked = style.gridLines, onCheckedChange = { v -> update { it.copy(gridLines = v) } }) },
                    )
                    MochiListRow(
                        "块内显示开始时间",
                        trailing = { MochiSwitch(checked = style.showStartTime, onCheckedChange = { v -> update { it.copy(showStartTime = v) } }) },
                    )
                }
            }
        }

        // —— 网格尺寸 ——
        item {
            MochiListSection(header = "网格尺寸") {
                GlassListCard {
                    MochiListSliderRow(
                        value = style.cellHeight.toFloat(),
                        onValueChange = { v -> update { it.copy(cellHeight = v.toInt()) } },
                        valueRange = 40f..120f,
                        steps = 15,
                        title = "节次高度",
                        valueText = "${style.cellHeight} dp",
                    )
                    MochiListSliderRow(
                        value = style.timeColumnWidth.toFloat(),
                        onValueChange = { v -> update { it.copy(timeColumnWidth = v.toInt()) } },
                        valueRange = 24f..80f,
                        steps = 13,
                        title = "时间列宽度",
                        valueText = "${style.timeColumnWidth} dp",
                    )
                    MochiListSliderRow(
                        value = style.headerHeight.toFloat(),
                        onValueChange = { v -> update { it.copy(headerHeight = v.toInt()) } },
                        valueRange = 30f..72f,
                        steps = 6,
                        title = "星期栏高度",
                        valueText = "${style.headerHeight} dp",
                    )
                }
            }
        }

        // —— 课程块 ——
        item {
            MochiListSection(header = "课程块") {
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
                    MochiListSliderRow(
                        value = style.corner.toFloat(),
                        onValueChange = { v -> update { it.copy(corner = v.toInt()) } },
                        valueRange = 0f..24f,
                        steps = 23,
                        title = "圆角",
                        valueText = "${style.corner} dp",
                    )
                    MochiListSliderRow(
                        value = style.outerPad.toFloat(),
                        onValueChange = { v -> update { it.copy(outerPad = v.toInt()) } },
                        valueRange = 0f..8f,
                        steps = 7,
                        title = "块间距",
                        valueText = "${style.outerPad} dp",
                    )
                    MochiListSliderRow(
                        value = style.innerPad.toFloat(),
                        onValueChange = { v -> update { it.copy(innerPad = v.toInt()) } },
                        valueRange = 0f..12f,
                        steps = 11,
                        title = "块内边距",
                        valueText = "${style.innerPad} dp",
                    )
                    MochiListSliderRow(
                        value = style.alpha.toFloat(),
                        onValueChange = { v -> update { it.copy(alpha = v.toInt()) } },
                        valueRange = 10f..100f,
                        steps = 17,
                        title = "不透明度",
                        valueText = "${style.alpha}%",
                    )
                    MochiListSliderRow(
                        value = style.fontScale.toFloat(),
                        onValueChange = { v -> update { it.copy(fontScale = v.toInt()) } },
                        valueRange = 50f..200f,
                        steps = 14,
                        title = "文字大小",
                        valueText = "${style.fontScale}%",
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
                        "显示教室",
                        trailing = { MochiSwitch(checked = style.showClassroom, onCheckedChange = { v -> update { it.copy(showClassroom = v) } }) },
                    )
                    MochiListRow(
                        "显示教师",
                        trailing = { MochiSwitch(checked = style.showTeacher, onCheckedChange = { v -> update { it.copy(showTeacher = v) } }) },
                    )
                    MochiListRow(
                        "去掉教室前的 @",
                        trailing = { MochiSwitch(checked = style.removeAt, onCheckedChange = { v -> update { it.copy(removeAt = v) } }) },
                    )
                }
            }
        }

        // —— 配色 ——
        item {
            MochiListSection(header = "配色", footer = "颜色池共 12 组浅/深配色，改一组会立刻影响所有引用它的课程") {
                GlassListCard {
                    MochiListRow("配色模式", subtitle = listOf("原色", "柔和", "鲜明", "单色")[style.colorMode.coerceIn(0, 3)])
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = style.colorMode.coerceIn(0, 3),
                            onSelect = { v -> update { it.copy(colorMode = v) } },
                            items = persistentListOf("原色", "柔和", "鲜明", "单色"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiListRow("课程文字颜色")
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
                        "颜色池",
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

        // —— 布局 ——
        item {
            MochiListSection(header = "布局", footer = "长按课程块抬起后可拖动改星期/节次，拖上下握把改起止节次") {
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
        ui.feice.mochi.basic.MochiDialog(true, { resetConfirm = false }, "恢复默认样式", actions) {
            Text("会把尺寸、圆角、边框、颜色池、文字颜色全部恢复成默认值。")
            Text(
                "自定义背景图会保留。",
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

/** 迷你课表预览：直接复用 CourseBlockSurface，样式和真课表完全一致 */
@Composable
private fun StylePreview(
    style: GridStyle,
    isDark: Boolean,
    imagePath: String?,
    dim: Int,
    preset: Int,
) {
    val days = style.displayDays
    val rows = 4
    val cell = 26.dp
    val header = 18.dp
    val samples = remember(style) {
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
            com.glass.timetable.ui.components.AnimatedBackground(
                Modifier.fillMaxSize(),
                preset = preset,
                imagePath = imagePath,
                dim = dim,
            )
            // 小尺寸预览里几团大半径光斑会叠成一块很深的紫，
            // 压一层表面色让预览底和外面的玻璃卡片保持同一调子。
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MochiTheme.colorScheme.surface.copy(alpha = 0.42f)),
            )
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val timeW = if (style.timeColumn) style.timeColumnWidth.dp else 0.dp
            val dayW = (maxWidth - timeW) / days.size
            // 网格线
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = header),
            ) {
                if (style.gridLines) {
                    val lineColor = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val cw = size.width / days.size
                                val rh = size.height / rows
                                for (i in 0..days.size) drawLine(lineColor, Offset(i * cw, 0f), Offset(i * cw, size.height), 1f)
                                for (j in 0..rows) drawLine(lineColor, Offset(0f, j * rh), Offset(size.width, j * rh), 1f)
                            },
                    )
                }
            }
            // 星期表头
            Row(Modifier.fillMaxWidth().height(header), verticalAlignment = Alignment.CenterVertically) {
                if (style.timeColumn) Box(Modifier.width(timeW))
                days.forEach { d ->
                    Box(Modifier.width(dayW), contentAlignment = Alignment.Center) {
                        Text(
                            com.glass.timetable.data.WeekUtils.dayName(d),
                            style = TextStyle(fontSize = 9.sp),
                            color = style.pageTextColor?.let { Color(it) } ?: MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            // 样课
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
                        style = style.copy(fontScale = (style.fontScale * 0.7f).toInt()),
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

/** 选图后按长边 2048 降采样存 JPEG，只保留最近一张 */
private suspend fun saveWallpaper(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longest = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longest > 0 && longest / sample > 2048) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return@runCatching null
        val dir = File(context.filesDir, "wallpaper").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "wallpaper_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        file.absolutePath
    }.getOrNull()
}

private fun deleteWallpaper(context: Context, path: String?) {
    if (path.isNullOrBlank()) return
    runCatching { File(path).delete() }
    runCatching { File(context.filesDir, "wallpaper").listFiles()?.forEach { it.delete() } }
}
