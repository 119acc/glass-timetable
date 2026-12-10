package com.glass.timetable.ui.settings

import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.StyleSliderRow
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
import androidx.compose.ui.text.TextStyle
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
import com.glass.timetable.data.UpdateChecker
import com.glass.timetable.data.UpdateInfo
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
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
fun SettingsScreenHost(
    vm: TimetableViewModel,
    onBack: () -> Unit,
    onManageAcademic: () -> Unit,
    onOpenJiaowu: () -> Unit,
    onOpenStyle: () -> Unit,
) {
    SettingsScreen(vm, onBack, onManageAcademic, onOpenJiaowu, onOpenStyle)
}

@Composable
private fun SettingsScreen(
    vm: TimetableViewModel,
    onBack: () -> Unit,
    onManageAcademic: () -> Unit,
    onOpenJiaowu: () -> Unit,
    onOpenStyle: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val themeIndex by vm.settings.themeIndex.collectAsState()
    val themeMode by vm.settings.themeMode.collectAsState()
    val glassStrength by vm.settings.glassStrength.collectAsState()
    val remindersEnabled by vm.settings.remindersEnabled.collectAsState()
    val reminderLead by vm.settings.reminderLead.collectAsState()
    val activeSemester by vm.activeSemester.collectAsState()

    var pasteState by remember { mutableStateOf<PasteState?>(null) }
    var pendingImport by remember { mutableStateOf<CourseImportResult?>(null) }
    var pendingBackupText by remember { mutableStateOf<String?>(null) }
    var pendingShiguang by remember { mutableStateOf<ShiguangFile?>(null) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }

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
            MochiListSection(
                header = "课表",
                footer = "这里只管课表本身；主题色、玻璃、背景在下面的「外观」和「背景」里，作用于整个 App。",
            ) {
                GlassListCard {
                    MochiListRow(
                        "学期与作息",
                        value = activeSemester?.name.orEmpty(),
                        subtitle = "新建、切换学期，编辑上课节次",
                        chevron = true,
                        onClick = onManageAcademic,
                    )
                    MochiListRow(
                        "课程表外观",
                        subtitle = "布局、网格尺寸、课程块外观、课程配色",
                        chevron = true,
                        onClick = onOpenStyle,
                    )
                }
            }
        }


        // —— 外观 ——
        item {
            MochiListSection(
                header = "外观",
                footer = "主题色决定按钮、选中态、滑杆的强调色，也决定背景的基调；液态玻璃作用于整个 App。",
            ) {
                GlassListCard {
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
                    MochiListRow("深浅模式")
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        MochiSegmentedControl(
                            selectedIndex = themeMode,
                            onSelect = { vm.settings.setThemeMode(it) },
                            items = persistentListOf("跟随系统", "浅色", "深色"),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    MochiListRow(
                        "液态玻璃",
                        subtitle = if (glassStrength > 0) "卡片、课程块实时采样背景" else "已关闭：卡片用磨砂实底，最省电",
                        trailing = {
                            MochiSwitch(
                                checked = glassStrength > 0,
                                onCheckedChange = { vm.settings.setGlassStrength(if (it) 2 else 0) },
                            )
                        },
                    )
                }
            }
        }

        // —— 背景 ——
        item { WallpaperSection(vm) }

        // —— 提醒 ——
        item {
            MochiListSection(header = "提醒") {
                GlassListCard {
                    MochiListRow(
                        "上课 / 作业提醒",
                        trailing = {
                            MochiSwitch(checked = remindersEnabled, onCheckedChange = {
                                vm.settings.setRemindersEnabled(it)
                                vm.triggerReminderReschedule()
                            })
                        },
                    )
                    StyleSliderRow(
                        title = "提前提醒",
                        value = reminderLead.toFloat(),
                        valueRange = 0f..120f,
                        steps = 11,
                        valueText = if (reminderLead == 0) "上课时" else "$reminderLead 分钟",
                        onValueChange = { vm.settings.setReminderLead(it.toInt()) },
                        onValueChangeFinished = { vm.triggerReminderReschedule() },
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
                GlassListCard {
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
                GlassListCard {
                    MochiListRow("应用名称", value = "液态玻璃课程表")
                    MochiListRow("版本", value = BuildConfig.VERSION_NAME)
                    // 只在用户点的时候请求一次 GitHub Releases，不做后台轮询
                    MochiListRow(
                        "检查更新",
                        value = if (checkingUpdate) "检查中…" else null,
                        subtitle = "手动查一次 GitHub，不后台联网",
                        chevron = true,
                        onClick = {
                            if (!checkingUpdate) {
                                checkingUpdate = true
                                scope.launch {
                                    runCatching { UpdateChecker.check() }
                                        .onSuccess { info ->
                                            if (info == null) {
                                                toast(context, "已是最新版 ${BuildConfig.VERSION_NAME}")
                                            } else {
                                                updateInfo = info
                                            }
                                        }
                                        .onFailure {
                                            toast(context, "检查失败，可能是网络问题")
                                        }
                                    checkingUpdate = false
                                }
                            }
                        },
                    )
                    MochiListRow("UI 组件", value = "Mochi Compose (iOS 26 风格)", subtitle = "液态玻璃 · 弹簧动效 · G2 圆角")
                    MochiListRow("数据存储", value = "Room (本地 SQLite)")
                    MochiListRow(
                        "开源说明",
                        subtitle = "本项目 MIT · 第三方 Apache-2.0 / MIT",
                        chevron = true,
                        onClick = { showLicenses = true },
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

    updateInfo?.let { info ->
        val actions = persistentListOf(
            MochiDialogAction("稍后", MochiDialogActionRole.Cancel) { updateInfo = null },
            MochiDialogAction("下载", MochiDialogActionRole.Primary) {
                updateInfo = null
                // 有直链就直下 APK，没有就打开 Release 页面
                openUrl(context, info.apkUrl ?: info.pageUrl)
            },
        )
        ui.feice.mochi.basic.MochiDialog(true, { updateInfo = null }, "发现新版本 ${info.version}", actions) {
            Text("当前 ${BuildConfig.VERSION_NAME} → 最新 ${info.version}")
            Text(
                "下载后直接覆盖安装，课表数据不受影响。",
                Modifier.padding(top = 8.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
            info.notes.lineSequence()
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .take(3)
                .forEach { line ->
                    Text(
                        line.trim().take(60),
                        Modifier.padding(top = 4.dp),
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
        }
    }

    if (showLicenses) {
        val actions = persistentListOf(
            MochiDialogAction("关闭", MochiDialogActionRole.Cancel) { showLicenses = false },
            MochiDialogAction("完整说明", MochiDialogActionRole.Primary) {
                showLicenses = false
                openUrl(context, "https://github.com/119acc/glass-timetable/blob/main/THIRD-PARTY-NOTICES.md")
            },
        )
        ui.feice.mochi.basic.MochiDialog(true, { showLicenses = false }, "开源说明", actions) {
            LicenseLine("本应用", "MIT")
            LicenseLine("Mochi Compose / Icons", "Apache-2.0")
            LicenseLine("Capsule · Backdrop · Shapes", "Apache-2.0")
            LicenseLine("AndroidX Compose / Room / Glance", "Apache-2.0")
            LicenseLine("kotlinx-serialization", "Apache-2.0")
            LicenseLine("Ionicons 8.1.0", "MIT")
            LicenseLine("拾光课程表", "Apache-2.0 参照")
            LicenseLine("拾光教务适配脚本", "MIT 运行期拉取")
            Text(
                "与 Apple Inc.、拾光课程表均无隶属关系，未使用 Apple 素材与字体。",
                Modifier.padding(top = 10.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
                style = TextStyle(fontSize = 12.sp),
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

@Composable
private fun LicenseLine(name: String, license: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            name,
            Modifier.weight(1f),
            color = MochiTheme.colorScheme.onSurface,
            style = TextStyle(fontSize = 13.sp),
        )
        Text(
            license,
            color = MochiTheme.colorScheme.onSurfaceVariant,
            style = TextStyle(fontSize = 13.sp),
        )
    }
}
