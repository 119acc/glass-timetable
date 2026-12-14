package com.glass.timetable.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.glass.timetable.data.AcademicParser
import com.glass.timetable.data.AutoBackup
import com.glass.timetable.data.CourseImportResult
import com.glass.timetable.data.CsvParser
import com.glass.timetable.data.ShiguangFile
import com.glass.timetable.data.ShiguangJson
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.GlassSection
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme

/**
 * 「数据与备份」二级页。
 *
 * 上一版是九个视觉重量一样的按钮串成一条，看着像一堵墙，也分不清哪个是日常要用的。
 * 现在按「备份与恢复 / 导入 / 导出」三段摆：日常只碰第一段，导入导出是换设备或换 App 时才点。
 */
@Composable
fun DataSettingsScreen(
    vm: TimetableViewModel,
    onBack: () -> Unit,
    onOpenJiaowu: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pasteState by remember { mutableStateOf<PasteState?>(null) }
    var pendingImport by remember { mutableStateOf<CourseImportResult?>(null) }
    var pendingBackupText by remember { mutableStateOf<String?>(null) }
    var pendingShiguang by remember { mutableStateOf<ShiguangFile?>(null) }
    var showAutoBackups by remember { mutableStateOf(false) }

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

    val autoFiles = remember { AutoBackup.list(context) }
    val lastAuto = autoFiles.firstOrNull()

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "数据与备份",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item {
            GlassSection(
                header = "备份与恢复",
                footer = "所有数据仅保存在本地；自动备份每天一次，保留最近 5 份。",
            ) {
                GlassListCard {
                    MochiListButton("导出完整备份 (.json)", onClick = {
                        exportBackupLauncher.launch("glass-backup.json")
                    })
                    MochiListButton("从备份文件恢复", onClick = {
                        importBackupLauncher.launch(
                            arrayOf("application/json", "text/plain", "application/octet-stream"),
                        )
                    })
                    MochiListRow(
                        "从自动备份恢复",
                        subtitle = lastAuto?.let { "最近：${AutoBackup.label(it)}" } ?: "还没有自动备份",
                        chevron = true,
                        onClick = {
                            if (autoFiles.isEmpty()) toast(context, "还没有自动备份")
                            else showAutoBackups = true
                        },
                    )
                }
            }
        }

        item {
            GlassSection(
                header = "导入",
                footer = "导入前会先列出识别到的条数，替换还是合并由你选。",
            ) {
                GlassListCard {
                    MochiListButton("教务系统一键导入（适配脚本）", onClick = onOpenJiaowu)
                    MochiListButton("导入拾光课程表 JSON", onClick = {
                        importShiguangLauncher.launch(
                            arrayOf("application/json", "text/plain", "application/octet-stream"),
                        )
                    })
                    MochiListButton("粘贴教务课表（HTML / 文本表格）", onClick = {
                        pasteState = PasteState("导入教务课表", "粘贴教务系统导出的课表（HTML / 文本表格）") { text ->
                            val semId = vm.activeSemester.value?.id
                            if (semId == null) {
                                toast(context, "请先创建学期")
                                return@PasteState
                            }
                            val parsed = AcademicParser.parse(text, semId)
                            if (parsed.courses.isEmpty()) {
                                toast(context, "未识别到课程，请检查格式（跳过 ${parsed.skippedRows} 行）")
                                return@PasteState
                            }
                            pendingImport = parsed
                        }
                    })
                    MochiListButton("粘贴 CSV / TSV 课表", onClick = {
                        pasteState = PasteState(
                            "导入 CSV 课表",
                            "粘贴 CSV：课程名,教师,教室,星期,起始节,结束节,起始周,结束周,单双周",
                        ) { text ->
                            val semId = vm.activeSemester.value?.id
                            if (semId == null) {
                                toast(context, "请先创建学期")
                                return@PasteState
                            }
                            val parsed = CsvParser.parse(text, semId)
                            if (parsed.courses.isEmpty()) {
                                toast(context, "未识别到课程，请检查格式（跳过 ${parsed.skippedRows} 行）")
                                return@PasteState
                            }
                            pendingImport = parsed
                        }
                    })
                }
            }
        }

        item {
            GlassSection(header = "导出") {
                GlassListCard {
                    MochiListButton("导出通用课表 JSON（拾光兼容）", onClick = {
                        exportShiguangLauncher.launch("shiguangschedule.json")
                    })
                    MochiListButton("导出课表到日历 (.ics)", onClick = {
                        exportIcsLauncher.launch("glass-timetable.ics")
                    })
                }
            }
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

    if (showAutoBackups) {
        ui.feice.mochi.basic.MochiDialog(
            true,
            { showAutoBackups = false },
            "自动备份",
            persistentListOf(
                MochiDialogAction("关闭", MochiDialogActionRole.Cancel) { showAutoBackups = false },
            ),
        ) {
            Text(
                "每天一次，保留最近 5 份；文件在应用私有目录，卸载即删除。",
                Modifier.padding(bottom = 10.dp),
                color = MochiTheme.colorScheme.onSurfaceVariant,
            )
            GlassListCard {
                autoFiles.forEach { file ->
                    MochiListRow(
                        AutoBackup.label(file),
                        subtitle = "点击用这份备份恢复",
                        value = AutoBackup.sizeText(file),
                        chevron = true,
                        onClick = {
                            showAutoBackups = false
                            pendingBackupText = AutoBackup.read(file)
                        },
                    )
                }
            }
        }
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
