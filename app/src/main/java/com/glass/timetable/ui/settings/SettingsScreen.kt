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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.glass.timetable.BuildConfig
import com.glass.timetable.data.AcademicParser
import com.glass.timetable.data.CourseImportResult
import com.glass.timetable.data.CsvParser
import com.glass.timetable.data.ShiguangFile
import com.glass.timetable.data.ShiguangJson
import com.glass.timetable.data.UpdateCheck
import com.glass.timetable.data.UpdateChecker
import com.glass.timetable.data.UpdateInfo
import com.glass.timetable.ui.components.UpdateDialog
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
    val classRemindersEnabled by vm.settings.classRemindersEnabled.collectAsState()
    val classReminderLead by vm.settings.classReminderLead.collectAsState()
    val homeworkRemindersEnabled by vm.settings.homeworkRemindersEnabled.collectAsState()
    val homeworkReminderLead by vm.settings.homeworkReminderLead.collectAsState()
    val examRemindersEnabled by vm.settings.examRemindersEnabled.collectAsState()
    val examReminderLead by vm.settings.examReminderLead.collectAsState()
    val eventRemindersEnabled by vm.settings.eventRemindersEnabled.collectAsState()
    val eventReminderLead by vm.settings.eventReminderLead.collectAsState()
    val reminderNext by vm.reminderNext.collectAsState()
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

    // 这两个都是 binder 调用（问 NotificationManager 要开关状态、问 AlarmManager 要精确闹钟权限），
    // 直接写在组合里等于「每次重组都跨进程问一次」—— 设置页滑一下滑杆、拨一个开关就会重组好几次，
    // 一开页面的那几帧正好撞在一起，观感就是「打开设置有点卡」。
    // 改成只在进入页面和从系统设置返回时各问一次。
    var notifEnabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var canExact by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                (context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true),
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
                canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                    (context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
                                // 换玻璃强度等于换一整套材质（MochiTheme 的 static 局部变量），
                                // 全场几十块玻璃会在同一帧里重建。和开关自己的动画挤在一帧，
                                // 就是「一点就顿一下」。推后一帧：先让开关动起来，重建落在下一帧。
                                // 一帧 ≈ 16ms，看不出延迟，但两件事不再抢同一帧。
                                onCheckedChange = { on ->
                                    val target = if (on) 2 else 0
                                    scope.launch {
                                        withFrameNanos { }
                                        vm.settings.setGlassStrength(target)
                                    }
                                },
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
            val reschedule = { vm.triggerReminderReschedule() }
            MochiListSection(
                header = "提醒",
                footer = "四类提醒互相独立：上课按分钟算（临出门），作业/考试/日程按小时算（留出真正能动手的时间）。单条日程还能在日历页里关掉自己的提醒。",
            ) {
                GlassListCard {
                    ReminderGroup(
                        title = "上课提醒",
                        subtitle = "课前提醒这节课在哪、几点上",
                        enabled = classRemindersEnabled,
                        onToggle = {
                            vm.settings.setClassRemindersEnabled(it)
                            reschedule()
                        },
                    ) {
                        // 上课是分钟级的事：滑杆比选项更合适（10 / 20 / 30 分钟都有意义）
                        StyleSliderRow(
                            title = "提前",
                            value = classReminderLead.toFloat(),
                            valueRange = 0f..120f,
                            steps = 11,
                            valueText = if (classReminderLead == 0) "上课时" else "$classReminderLead 分钟",
                            onValueChange = { vm.settings.setClassReminderLead(it.toInt()) },
                            onValueChangeFinished = reschedule,
                        )
                    }
                    ReminderGroup(
                        title = "作业提醒",
                        subtitle = "截止前留出能动手的时间",
                        enabled = homeworkRemindersEnabled,
                        onToggle = {
                            vm.settings.setHomeworkRemindersEnabled(it)
                            reschedule()
                        },
                    ) {
                        ReminderLeadChoice(
                            selected = homeworkReminderLead,
                            onSelect = {
                                vm.settings.setHomeworkReminderLead(it)
                                reschedule()
                            },
                        )
                    }
                    ReminderGroup(
                        title = "考试提醒",
                        subtitle = "开考前提醒考场和场次",
                        enabled = examRemindersEnabled,
                        onToggle = {
                            vm.settings.setExamRemindersEnabled(it)
                            reschedule()
                        },
                    ) {
                        ReminderLeadChoice(
                            selected = examReminderLead,
                            onSelect = {
                                vm.settings.setExamReminderLead(it)
                                reschedule()
                            },
                        )
                    }
                    ReminderGroup(
                        title = "日程提醒",
                        subtitle = "日历页新建的日程，按各自设定的提前量提醒",
                        enabled = eventRemindersEnabled,
                        onToggle = {
                            vm.settings.setEventRemindersEnabled(it)
                            reschedule()
                        },
                    ) {
                        ReminderLeadChoice(
                            selected = eventReminderLead,
                            onSelect = {
                                vm.settings.setEventReminderLead(it)
                                reschedule()
                            },
                        )
                    }
                    // 开了开关却完全看不到任何反馈，是「提醒没有效果」最常见的那种困惑：
                    // 排上了没有？下一次什么时候响？这里直接摊开说。
                    MochiListRow(
                        "下一条提醒",
                        subtitle = reminderNext?.let { "${reminderTimeText(it.triggerAt)} · ${it.title}" }
                            ?: "没有可提醒的内容（四类都关了、或学期已结束）",
                    )
                    MochiListButton("发送一条测试提醒", onClick = {
                        if (!notifEnabled) {
                            toast(context, "请先开启通知权限")
                            openAppNotificationSettings(context)
                        } else {
                            vm.sendTestReminder()
                            toast(context, "3 秒后应收到通知，没收到就点下面的权限项检查")
                        }
                    })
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
                        subtitle = "多源并发查询，不后台联网、不轮询",
                        chevron = true,
                        onClick = {
                            if (!checkingUpdate) {
                                checkingUpdate = true
                                scope.launch {
                                    when (val r = runCatching { UpdateChecker.check() }.getOrNull()) {
                                        is UpdateCheck.Found -> updateInfo = r.info
                                        UpdateCheck.UpToDate ->
                                            toast(context, "已是最新版 ${BuildConfig.VERSION_NAME}")
                                        is UpdateCheck.Failed -> toast(context, "检查失败：${r.reason}")
                                        null -> toast(context, "检查失败，请检查网络")
                                    }
                                    checkingUpdate = false
                                }
                            }
                        },
                    )
                    MochiListRow("UI 组件", value = "Mochi Compose (iOS 26 风格)", subtitle = "液态玻璃 · 弹簧动效 · G2 圆角")
                    // 日历页的农历、节气、传统节日全靠它算，既是功能说明也是致谢
                    MochiListRow(
                        "历法",
                        value = "6tail Lunar (MIT)",
                        subtitle = "农历 / 节气 / 传统节日按天文历法实时推算，不联网、不内置年表",
                    )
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
        // 作者与反馈：一行小字，不再各占一个整行 —— QQ 号本身只有 10 个字符，
        // 给它一条两行的列表行，信息密度和视觉重量完全不对等。
        item {
            Column(
                Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "作者 119acc",
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { openUrl(context, "https://github.com/119acc") }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        color = MochiTheme.colorScheme.primary,
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    )
                    Text(
                        "·",
                        Modifier.padding(horizontal = 7.dp),
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                        style = TextStyle(fontSize = 13.sp),
                    )
                    Text(
                        "QQ 2062159055",
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                copyToClipboard(context, "2062159055")
                                toast(context, "QQ 号已复制")
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        color = MochiTheme.colorScheme.primary,
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    )
                }
                Text(
                    "点作者名打开 GitHub，点 QQ 号复制",
                    Modifier.padding(top = 3.dp),
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    style = TextStyle(fontSize = 11.sp),
                )
            }
        }
        item {
            Text(
                "Made with Liquid Glass ✦ 本地优先 · 无账号 · 无广告",
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
                style = TextStyle(fontSize = 12.sp, textAlign = TextAlign.Center),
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
        UpdateDialog(
            info = info,
            currentVersion = BuildConfig.VERSION_NAME,
            // 手动检查是用户自己要看的，关掉就是关掉，不记「别再提示」
            dismissLabel = "关闭",
            onDismiss = { updateInfo = null },
            onDownload = {
                updateInfo = null
                // 有直链就直下 APK，没有就打开 Release 页面
                openUrl(context, info.apkUrl ?: info.pageUrl)
            },
        )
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
            LicenseLine("6tail Lunar（农历 / 节气 / 节日）", "MIT")
            LicenseLine("Mochi Compose / Icons", "Apache-2.0")
            LicenseLine("Capsule · Backdrop · Shapes", "Apache-2.0")
            LicenseLine("AndroidX Compose / Room / Glance", "Apache-2.0")
            LicenseLine("kotlinx-serialization", "Apache-2.0")
            LicenseLine("Ionicons 8.1.0", "MIT")
            LicenseLine("拾光课程表", "Apache-2.0 参照")
            LicenseLine("拾光教务适配脚本", "MIT 运行期拉取")
            Text(
                "致敬：Mochi Compose（feice11）提供了整套液态玻璃与动效；6tail Lunar（6tail）承担了全部农历、节气与传统节日的推算；拾光课程表（ShiGuangSchedule）公开了课程表样式体系与数据格式。没有这些开源项目，就没有这个 App。",
                Modifier.padding(top = 10.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
                style = TextStyle(fontSize = 12.sp),
            )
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

/**
 * 一条提醒的「开关 + 参数」。三路提醒结构一样，抽出来免得三份代码各自漂移。
 *
 * 关掉时把参数区一起收起来：留一个当前用不到的控件在列表里，只会让人以为它还在生效。
 */
@Composable
private fun ReminderGroup(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    content: @Composable () -> Unit,
) {
    MochiListRow(
        title,
        subtitle = if (enabled) subtitle else "已关闭",
        trailing = { MochiSwitch(checked = enabled, onCheckedChange = onToggle) },
    )
    if (enabled) content()
}

/** 作业 / 考试的提前量档位（分钟）。这两类按小时算，「30 分钟前提醒交作业」才有意义。 */
private val LeadChoices = listOf(30, 60, 180, 1440)
private val LeadChoiceLabels = persistentListOf("30 分钟", "1 小时", "3 小时", "1 天")

/**
 * 粗粒度提前量选档。
 *
 * 这里**故意不用滑杆**：作业/考试跨度是「半小时到一天」，映射到 0~1440 的滑杆上，
 * 默认的「1 小时」会贴在轨道最左边，看着像「几乎没设」，拖动又很难停在想要的位置。
 * 四个档位一眼看全、一点就到，才是这类粗量该有的形状。
 */
@Composable
private fun ReminderLeadChoice(selected: Int, onSelect: (Int) -> Unit) {
    // 老存档里可能是任意分钟数（比如 45），取最接近的一档来显示，不修改原值
    val index = LeadChoices.indices.minByOrNull { kotlin.math.abs(LeadChoices[it] - selected) } ?: 1
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        MochiSegmentedControl(
            selectedIndex = index,
            onSelect = { onSelect(LeadChoices[it]) },
            items = LeadChoiceLabels,
            modifier = Modifier.fillMaxWidth(),
        )
    }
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

/**
 * 「下一条提醒」的时间文案：今天 / 明天 / 本周内的星期几 / 更远的月日 + HH:mm。
 *
 * 不用绝对日期是因为大多数人只关心「还有多久」：写成「12月12日 周六 08:50」，
 * 还得自己心算今天几号、差几天。
 */
private fun reminderTimeText(at: Long): String {
    val c = java.util.Calendar.getInstance().apply { timeInMillis = at }
    val hm = String.format(java.util.Locale.CHINA, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE))
    val today = com.glass.timetable.data.WeekUtils.startOfDay(System.currentTimeMillis())
    val target = com.glass.timetable.data.WeekUtils.startOfDay(at)
    val days = ((target - today) / 86_400_000L).toInt()
    val day = when {
        days <= 0 -> "今天"
        days == 1 -> "明天"
        days < 7 -> com.glass.timetable.data.WeekUtils.dayName(com.glass.timetable.data.WeekUtils.weekdayOf(at))
        else -> com.glass.timetable.data.WeekUtils.dateText(at)
    }
    return "$day $hm"
}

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

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
    cm?.setPrimaryClip(android.content.ClipData.newPlainText("text", text))
}
