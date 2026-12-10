package com.glass.timetable.ui.settings

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.glass.timetable.BuildConfig
import com.glass.timetable.data.AcademicParser
import com.glass.timetable.data.CourseImportResult
import com.glass.timetable.data.CsvParser
import com.glass.timetable.data.ShiguangFile
import com.glass.timetable.data.ShiguangJson
import com.glass.timetable.ui.theme.ThemePalette
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun SettingsScreenHost(
    vm: TimetableViewModel,
    onBack: () -> Unit,
    onManageAcademic: () -> Unit,
    onOpenJiaowu: () -> Unit,
) {
    SettingsScreen(vm, onBack, onManageAcademic, onOpenJiaowu)
}

@Composable
private fun SettingsScreen(
    vm: TimetableViewModel,
    onBack: () -> Unit,
    onManageAcademic: () -> Unit,
    onOpenJiaowu: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val themeIndex by vm.settings.themeIndex.collectAsState()
    val themeMode by vm.settings.themeMode.collectAsState()
    val glassStrength by vm.settings.glassStrength.collectAsState()
    val reduceMotion by vm.settings.reduceMotion.collectAsState()
    val remindersEnabled by vm.settings.remindersEnabled.collectAsState()
    val reminderLead by vm.settings.reminderLead.collectAsState()
    val activeSemester by vm.activeSemester.collectAsState()
    val cellHeight by vm.settings.cellHeight.collectAsState()
    val blockCorner by vm.settings.blockCorner.collectAsState()
    val blockGap by vm.settings.blockGap.collectAsState()
    val blockAlpha by vm.settings.blockAlpha.collectAsState()
    val showClassroom by vm.settings.showClassroom.collectAsState()
    val showTeacher by vm.settings.showTeacher.collectAsState()
    val wallpaper by vm.settings.wallpaper.collectAsState()
    val showWeekends by vm.settings.showWeekends.collectAsState()
    val weekStartSunday by vm.settings.weekStartSunday.collectAsState()
    val showTimeColumn by vm.settings.showTimeColumn.collectAsState()
    val showGridLines by vm.settings.showGridLines.collectAsState()
    val fontScale by vm.settings.fontScale.collectAsState()
    val contentStyle by vm.settings.contentStyle.collectAsState()
    val colorMode by vm.settings.colorMode.collectAsState()

    var pasteState by remember { mutableStateOf<PasteState?>(null) }
    var pendingImport by remember { mutableStateOf<CourseImportResult?>(null) }
    var pendingBackupText by remember { mutableStateOf<String?>(null) }
    var pendingShiguang by remember { mutableStateOf<ShiguangFile?>(null) }

    fun saveTo(uri: android.net.Uri, content: suspend () -> String) {
        scope.launch {
            val text = content()
            if (text.isBlank()) {
                toast(context, "导出失败：暂无可导出的数据")
            } else if (writeText(context, uri, text)) {
                toast(context, "已保存")
            } else {
                toast(context, "保存失败")
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { saveTo(it) { vm.exportBackup() } } }
    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            scope.launch {
                val text = readText(context, it)
                if (text.isBlank()) toast(context, "读取失败：文件为空或无法访问")
                else pendingBackupText = text
            }
        }
    }
    val importShiguangLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            scope.launch {
                val file = ShiguangJson.decode(readText(context, it))
                if (file == null || file.courses.isEmpty()) {
                    toast(context, "未识别到课程，请确认是拾光课程表 JSON 文件")
                } else {
                    pendingShiguang = file
                }
            }
        }
    }
    val exportShiguangLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { saveTo(it) { vm.exportShiguang() } } }
    val exportIcsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/calendar")
    ) { uri -> uri?.let { saveTo(it) { vm.exportCalendar() } } }

    val notifEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        (context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true)

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "设置",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item {
            MochiListSection(header = "课表") {
                MochiListCard {
                    MochiListRow(
                        "学期与作息",
                        value = activeSemester?.name.orEmpty(),
                        subtitle = "新建、切换学期，编辑上课节次",
                        chevron = true,
                        onClick = onManageAcademic,
                    )
                }
            }
        }

        // —— 课表布局 ——
        item {
            MochiListSection(header = "课表布局", footer = "直接改变列数与网格密度，返回课表立即生效") {
                MochiListCard {
                    MochiListRow("显示天数", subtitle = if (showWeekends) "周一至周日" else "仅工作日")
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = if (showWeekends) 1 else 0,
                            onSelect = { vm.settings.setShowWeekends(it == 1) },
                            items = persistentListOf("5 天", "7 天"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiListRow("一周开始于", subtitle = if (weekStartSunday) "周日" else "周一")
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = if (weekStartSunday) 1 else 0,
                            onSelect = { vm.settings.setWeekStartSunday(it == 1) },
                            items = persistentListOf("周一", "周日"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiListSliderRow(
                        value = cellHeight.toFloat(),
                        onValueChange = { vm.settings.setCellHeight(it.toInt()) },
                        valueRange = 40f..110f,
                        steps = 13,
                        title = "节次高度",
                        valueText = "$cellHeight dp",
                    )
                    MochiListRow(
                        "显示节次时间列",
                        trailing = { MochiSwitch(checked = showTimeColumn, onCheckedChange = { vm.settings.setShowTimeColumn(it) }) },
                    )
                    MochiListRow(
                        "显示网格线",
                        trailing = { MochiSwitch(checked = showGridLines, onCheckedChange = { vm.settings.setShowGridLines(it) }) },
                    )
                }
            }
        }

        // —— 课程块 ——
        item {
            MochiListSection(header = "课程块", footer = "上方预览随设置实时变化") {
                MochiListCard {
                    CourseBlockPreview(
                        corner = blockCorner.dp,
                        gap = blockGap.dp,
                        alpha = blockAlpha / 100f,
                        fontScale = fontScale / 100f,
                        contentStyle = contentStyle,
                        colorMode = colorMode,
                    )
                    MochiListRow("内容样式", subtitle = listOf("精简", "标准", "详细")[contentStyle])
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = contentStyle,
                            onSelect = { vm.settings.setContentStyle(it) },
                            items = persistentListOf("精简", "标准", "详细"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiListRow("配色", subtitle = listOf("原色", "柔和", "鲜明", "单色")[colorMode])
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = colorMode,
                            onSelect = { vm.settings.setColorMode(it) },
                            items = persistentListOf("原色", "柔和", "鲜明", "单色"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiListSliderRow(
                        value = blockCorner.toFloat(),
                        onValueChange = { vm.settings.setBlockCorner(it.toInt()) },
                        valueRange = 0f..24f,
                        steps = 5,
                        title = "圆角",
                        valueText = "$blockCorner dp",
                    )
                    MochiListSliderRow(
                        value = blockGap.toFloat(),
                        onValueChange = { vm.settings.setBlockGap(it.toInt()) },
                        valueRange = 0f..12f,
                        steps = 5,
                        title = "间距",
                        valueText = "$blockGap dp",
                    )
                    MochiListSliderRow(
                        value = blockAlpha.toFloat(),
                        onValueChange = { vm.settings.setBlockAlpha(it.toInt()) },
                        valueRange = 40f..100f,
                        steps = 5,
                        title = "浓度",
                        valueText = "$blockAlpha%",
                    )
                    MochiListSliderRow(
                        value = fontScale.toFloat(),
                        onValueChange = { vm.settings.setFontScale(it.toInt()) },
                        valueRange = 80f..130f,
                        steps = 4,
                        title = "文字大小",
                        valueText = "$fontScale%",
                    )
                    MochiListRow(
                        "显示教室",
                        trailing = { MochiSwitch(checked = showClassroom, onCheckedChange = { vm.settings.setShowClassroom(it) }) },
                    )
                    MochiListRow(
                        "显示教师",
                        trailing = { MochiSwitch(checked = showTeacher, onCheckedChange = { vm.settings.setShowTeacher(it) }) },
                    )
                }
            }
        }

        // —— 壁纸 ——
        item {
            MochiListSection(header = "壁纸", footer = "纯色只画一层不透明底色，不再叠加光斑或渐染") {
                MochiListCard {
                    WallpaperPreview(preset = wallpaper)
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
            }
        }

        // —— 外观 ——
        item {
            MochiListSection(header = "外观") {
                MochiListCard {
                    MochiListRow("主题色", value = ThemePalette.nameAt(themeIndex))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ThemePalette.all.forEachIndexed { i, seed ->
                            Swatch(seed.color, selected = i == themeIndex) { vm.settings.setTheme(i) }
                        }
                    }
                    MochiListRow("外观模式")
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = themeMode,
                            onSelect = { vm.settings.setThemeMode(it) },
                            items = persistentListOf("跟随系统", "浅色", "深色"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiListSliderRow(
                        value = glassStrength.toFloat(),
                        onValueChange = { vm.settings.setGlassStrength(it.toInt()) },
                        valueRange = 0f..3f,
                        steps = 3,
                        title = "玻璃强度",
                        valueText = listOf("关闭", "低", "中", "高")[glassStrength],
                    )
                    MochiListRow(
                        "减少动态效果",
                        trailing = {
                            MochiSwitch(checked = reduceMotion, onCheckedChange = { vm.settings.setReduceMotion(it) })
                        },
                    )
                }
            }
        }

        // —— 提醒 ——
        item {
            MochiListSection(header = "提醒") {
                MochiListCard {
                    MochiListRow(
                        "上课 / 作业提醒",
                        trailing = {
                            MochiSwitch(checked = remindersEnabled, onCheckedChange = {
                                vm.settings.setRemindersEnabled(it)
                                vm.triggerReminderReschedule()
                            })
                        },
                    )
                    MochiListSliderRow(
                        value = reminderLead.toFloat(),
                        onValueChange = { vm.settings.setReminderLead(it.toInt()) },
                        onValueChangeFinished = { vm.triggerReminderReschedule() },
                        valueRange = 0f..120f,
                        steps = 11,
                        title = "提前提醒",
                        valueText = "$reminderLead 分钟",
                    )
                    if (!notifEnabled) {
                        MochiListRow(
                            "开启通知权限",
                            subtitle = "提醒需要通知权限",
                            chevron = true,
                            onClick = { openAppNotificationSettings(context) },
                        )
                    }
                    if (!canExact) {
                        MochiListRow(
                            "授予精确闹钟权限",
                            subtitle = "让提醒准时触发",
                            chevron = true,
                            onClick = { openExactAlarmSettings(context) },
                        )
                    }
                }
            }
        }

        // —— 数据 ——
        item {
            MochiListSection(header = "数据与导入导出", footer = "所有数据仅保存在本地") {
                MochiListCard {
                    MochiListButton("导出完整备份 (.json)", onClick = {
                        exportBackupLauncher.launch("glass-backup.json")
                    })
                    MochiListButton("从备份文件恢复", onClick = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    })
                    MochiListButton("导入拾光课程表 JSON", onClick = {
                        importShiguangLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    })
                    MochiListButton("导出通用课表 JSON（拾光兼容）", onClick = {
                        exportShiguangLauncher.launch("shiguangschedule.json")
                    })
                    MochiListButton("教务系统一键导入（适配脚本）", onClick = onOpenJiaowu)
                    MochiListButton("导入教务系统课表", onClick = {
                        pasteState = PasteState("导入教务课表", "粘贴教务系统导出的课表（HTML / 文本表格）") { text ->
                            val semId = vm.activeSemester.value?.id
                            if (semId == null) { toast(context, "请先创建学期"); return@PasteState }
                            val parsed = AcademicParser.parse(text, semId)
                            if (parsed.courses.isEmpty()) {
                                toast(context, "未识别到课程，请检查格式（跳过 ${parsed.skippedRows} 行）")
                                return@PasteState
                            }
                            pendingImport = parsed
                        }
                    })
                    MochiListButton("导入 CSV / TSV 课表", onClick = {
                        pasteState = PasteState("导入 CSV 课表", "粘贴 CSV：课程名,教师,教室,星期,起始节,结束节,起始周,结束周,单双周") { text ->
                            val semId = vm.activeSemester.value?.id
                            if (semId == null) { toast(context, "请先创建学期"); return@PasteState }
                            val parsed = CsvParser.parse(text, semId)
                            if (parsed.courses.isEmpty()) {
                                toast(context, "未识别到课程，请检查格式（跳过 ${parsed.skippedRows} 行）")
                                return@PasteState
                            }
                            pendingImport = parsed
                        }
                    })
                    MochiListButton("导出课表到日历 (.ics)", onClick = {
                        exportIcsLauncher.launch("glass-timetable.ics")
                    })
                }
            }
        }

        // —— 关于 ——
        item {
            MochiListSection(header = "关于") {
                MochiListCard {
                    MochiListRow("应用名称", value = "液态玻璃课程表")
                    MochiListRow("版本", value = BuildConfig.VERSION_NAME)
                    MochiListRow("UI 组件", value = "Mochi Compose (iOS 26 风格)", subtitle = "液态玻璃 · 弹簧动效 · G2 圆角")
                    MochiListRow("数据存储", value = "Room (本地 SQLite)")
                    MochiListRow(
                        "开源许可",
                        subtitle = "Apache License 2.0",
                        chevron = true,
                        onClick = { openUrl(context, "https://github.com/feice11/mochi-compose") },
                    )
                }
            }
        }
        item {
            Text(
                "Made with Liquid Glass ✦ 本地优先 · 无账号 · 无广告",
                Modifier.padding(16.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
        item { Spacer(Modifier.height(32.dp)) }
    }

    pasteState?.let { st ->
        PasteDialog(
            title = st.title,
            hint = st.hint,
            onDismiss = { pasteState = null },
            onConfirm = { text -> pasteState = null; st.onConfirm(text) },
        )
    }

    pendingBackupText?.let { text ->
        val actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel) { pendingBackupText = null },
            MochiDialogAction("恢复并覆盖", MochiDialogActionRole.Destructive) {
                pendingBackupText = null
                scope.launch {
                    val ok = vm.importBackup(text)
                    toast(context, if (ok) "备份已恢复" else "恢复失败：备份格式错误")
                }
            },
        )
        ui.feice.mochi.basic.MochiDialog(true, { pendingBackupText = null }, "恢复完整备份", actions) {
            Text("恢复会替换本机全部学期、课程、作业与考试数据。")
            Text(
                "确认已备份当前数据后再继续。",
                Modifier.padding(top = 8.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    pendingShiguang?.let { file ->
        val actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel) { pendingShiguang = null },
            MochiDialogAction("替换当前课表", MochiDialogActionRole.Destructive) {
                pendingShiguang = null
                scope.launch {
                    val ok = vm.importShiguang(file, replaceExisting = true)
                    toast(context, if (ok) "已替换为 ${file.courses.size} 门课程" else "导入失败")
                }
            },
            MochiDialogAction("合并导入", MochiDialogActionRole.Primary) {
                pendingShiguang = null
                scope.launch {
                    val ok = vm.importShiguang(file, replaceExisting = false)
                    toast(context, if (ok) "已合并 ${file.courses.size} 门课程" else "导入失败")
                }
            },
        )
        ui.feice.mochi.basic.MochiDialog(true, { pendingShiguang = null }, "导入拾光课程表", actions) {
            Text("识别到 ${file.courses.size} 门课程。")
            file.config?.let { config ->
                Text(
                    "学期起始 ${config.semesterStartDate} · 共 ${config.semesterTotalWeeks} 周",
                    Modifier.padding(top = 8.dp),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (file.timeSlots.isNotEmpty()) {
                Text(
                    "将同步 ${file.timeSlots.size} 个作息节次（全局生效）。",
                    Modifier.padding(top = 8.dp),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "合并会保留现有课程；替换会先清空当前学期的课程。",
                Modifier.padding(top = 8.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    pendingImport?.let { result ->
        val actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel) { pendingImport = null },
            MochiDialogAction("替换当前课表", MochiDialogActionRole.Destructive) {
                pendingImport = null
                scope.launch {
                    val ok = vm.importCourses(result.courses, replaceExisting = true)
                    toast(context, if (ok) "已替换为 ${result.courses.size} 条排课" else "导入失败，原课表未修改")
                }
            },
            MochiDialogAction("合并导入", MochiDialogActionRole.Primary) {
                pendingImport = null
                scope.launch {
                    val ok = vm.importCourses(result.courses, replaceExisting = false)
                    toast(context, if (ok) "已合并 ${result.courses.size} 条排课" else "导入失败，请重试")
                }
            },
        )
        ui.feice.mochi.basic.MochiDialog(true, { pendingImport = null }, "确认导入", actions) {
            Text("识别到 ${result.courses.size} 条排课，当前学期已有 ${vm.courses.value.size} 条。")
            if (result.skippedRows > 0) {
                Text(
                    "有 ${result.skippedRows} 行格式不完整，未导入。",
                    Modifier.padding(top = 8.dp),
                    color = MochiTheme.colorScheme.error,
                )
            }
            Text(
                "合并会保留现有课程；替换会先清空当前学期的课程。",
                Modifier.padding(top = 8.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
            result.courses.take(3).forEach { course ->
                Text(
                    "${course.name} · 周${course.weekday} · ${course.startPeriod}-${course.endPeriod}节",
                    Modifier.padding(top = 6.dp),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private data class PasteState(val title: String, val hint: String, val onConfirm: (String) -> Unit)

@Composable
private fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    // 选中态：外层细环 + 内圈留白，色块本身不缩水也不被粗黑边压住，比直接描边更精致。
    Box(
        Modifier
            .size(40.dp)
            .then(
                if (selected) {
                    Modifier.border(2.dp, MochiTheme.colorScheme.onSurface.copy(alpha = 0.35f), CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(if (selected) 28.dp else 32.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

@Composable
private fun PasteDialog(
    title: String,
    hint: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    val actions = persistentListOf(
        MochiDialogAction("取消", MochiDialogActionRole.Cancel) { onDismiss() },
        MochiDialogAction("导入", MochiDialogActionRole.Primary, enabled = text.isNotBlank()) { onConfirm(text) },
    )
    ui.feice.mochi.basic.MochiDialog(true, onDismiss, title, actions) {
        MochiTextField(text, { text = it }, placeholder = hint, singleLine = false, maxLines = 10)
    }
}

private suspend fun readText(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
    }.getOrDefault("")
}

private suspend fun writeText(context: Context, uri: Uri, content: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val stream = context.contentResolver.openOutputStream(uri) ?: return@runCatching false
        stream.bufferedWriter().use { it.write(content) }
        true
    }.getOrDefault(false)
}

private fun toast(context: Context, msg: String) =
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

private fun openAppNotificationSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** 课程块实时预览：直接复用设置里的圆角/间距/浓度/字号/内容/配色，避免「滑了看不出变化」 */
@Composable
private fun CourseBlockPreview(
    corner: androidx.compose.ui.unit.Dp,
    gap: androidx.compose.ui.unit.Dp,
    alpha: Float,
    fontScale: Float,
    contentStyle: Int,
    colorMode: Int,
) {
    val colors = MochiTheme.colorScheme
    val raw = colors.primary
    val tint = if (colorMode == 1) Color(0xFF9AA8C7) else if (colorMode == 3) colors.primary else raw
    val a = alpha * if (colorMode == 2) 1.25f else if (colorMode == 1) 0.8f else 1f
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(2) { i ->
            Box(
                Modifier
                    .weight(1f)
                    .height(62.dp)
                    .padding(gap)
                    .clip(RoundedCornerShape(corner))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                tint.copy(alpha = (0.42f * a).coerceAtMost(1f)),
                                tint.copy(alpha = (0.26f * a).coerceAtMost(1f)),
                            ),
                        ),
                    )
                    .border(1.dp, tint.copy(alpha = (0.55f * a).coerceAtMost(1f)), RoundedCornerShape(corner)),
            ) {
                Box(Modifier.fillMaxWidth().height(3.dp).background(tint.copy(alpha = a.coerceAtMost(1f))))
                Column(Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                    androidx.compose.material3.Text(
                        if (i == 0) "高等数学@A301" else "线性代数@B205",
                        color = colors.onSurface,
                        fontSize = (10f * fontScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    if (contentStyle > 0) {
                        androidx.compose.material3.Text(
                            if (i == 0) "张老师" else "李老师",
                            color = colors.onSurfaceVariant,
                            fontSize = (9f * fontScale).sp,
                            maxLines = 1,
                        )
                    }
                    if (contentStyle == 2) {
                        androidx.compose.material3.Text(
                            "第1-16周",
                            color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                            fontSize = (8f * fontScale).sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** 壁纸预览：和真实壁纸用同样的配色，纯色就是一块绝对单色 */
@Composable
private fun WallpaperPreview(preset: Int) {
    val colors = MochiTheme.colorScheme
    val base = if (preset == 3) {
        if (colors.isDark) Color(0xFF0C0E12) else Color.White
    } else {
        colors.background
    }
    val top = when (preset) {
        1 -> Color(0xFFFF9F0A)
        2 -> Color(0xFF0A84FF)
        3 -> base
        else -> colors.primary
    }
    val bottom = when (preset) {
        1 -> Color(0xFFFF375F)
        2 -> Color(0xFF64D2FF)
        3 -> base
        else -> colors.tertiary
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(76.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (preset == 3) Brush.verticalGradient(listOf(base, base))
                else Brush.verticalGradient(listOf(top.copy(alpha = 0.55f), base, bottom.copy(alpha = 0.45f))),
            ),
    )
}
