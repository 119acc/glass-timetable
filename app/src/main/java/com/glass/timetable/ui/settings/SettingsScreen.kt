package com.glass.timetable.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.glass.timetable.BuildConfig
import com.glass.timetable.data.AutoBackup
import com.glass.timetable.ui.components.GlassListCard
import com.glass.timetable.ui.components.GlassSection
import com.glass.timetable.ui.theme.ThemePalette
import com.glass.timetable.viewmodel.TimetableViewModel
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold

/**
 * 设置首页 = 索引，只回答「现在是什么状态」。
 *
 * 上一版把六个板块平铺在一页里（最长的时候五屏多）：外观和背景本来是同一件事却被拆开，
 * 数据区九个按钮同一个视觉重量，关于区八行静态信息占掉整屏底部 —— 想改什么得先往下滚着找。
 * 现在按 iOS 设置的做法收成六行，每行右边直接写当前值，细节全部下沉到二级页：
 * 外观（含背景）、提醒、数据与备份、关于。
 */
@Composable
fun SettingsScreenHost(
    vm: TimetableViewModel,
    onBack: () -> Unit,
    onManageAcademic: () -> Unit,
    onOpenStyle: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenData: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val context = LocalContext.current
    val themeIndex by vm.settings.themeIndex.collectAsState()
    val glassStrength by vm.settings.glassStrength.collectAsState()
    val activeSemester by vm.activeSemester.collectAsState()
    val classReminders by vm.settings.classRemindersEnabled.collectAsState()
    val homeworkReminders by vm.settings.homeworkRemindersEnabled.collectAsState()
    val examReminders by vm.settings.examRemindersEnabled.collectAsState()
    val eventReminders by vm.settings.eventRemindersEnabled.collectAsState()
    // 自动备份只看目录里的文件名，一次 IO 就够；remember 住，别每次重组都列目录
    val lastAuto = remember { AutoBackup.list(context).firstOrNull() }

    // 右侧那列是「摘要」，不是设置项本身：一眼能看出开没开、开的哪档、最近备份到什么时候
    val appearanceValue = "${ThemePalette.nameAt(themeIndex)} · ${glassLabel(glassStrength)}"
    val openReminders = listOf(classReminders, homeworkReminders, examReminders, eventReminders).count { it }
    val reminderValue = if (openReminders == 0) "全部关闭" else "已开 $openReminders 类"
    val dataValue = lastAuto?.let { "备份 ${AutoBackup.label(it)}" } ?: "还没有备份"

    MochiLazyLargeTitleScaffold(
        background = Color.Transparent,
        title = "设置",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item {
            // 三段而不是一大块：iOS 设置的做法是「几条一组、每组一张卡、组上有小标题」，
            // 一屏之内用分组而不是分隔线来区分语义，扫起来比一条长长的列表快。
            GlassSection(header = "课表") {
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

        item {
            GlassSection(
                header = "通用",
                footer = "所有数据都存在本机，没有账号、没有联网同步。",
            ) {
                GlassListCard {
                    MochiListRow(
                        "外观",
                        value = appearanceValue,
                        subtitle = "主题色、深浅模式、液态玻璃、背景",
                        chevron = true,
                        onClick = onOpenAppearance,
                    )
                    MochiListRow(
                        "提醒",
                        value = reminderValue,
                        subtitle = "上课、作业、考试、日程",
                        chevron = true,
                        onClick = onOpenReminders,
                    )
                    MochiListRow(
                        "数据与备份",
                        value = dataValue,
                        subtitle = "导入导出、自动备份、教务导入",
                        chevron = true,
                        onClick = onOpenData,
                    )
                }
            }
        }

        item {
            GlassSection(header = "关于") {
                GlassListCard {
                    MochiListRow(
                        "关于本应用",
                        value = BuildConfig.VERSION_NAME,
                        subtitle = "更新检查、技术栈、开源说明",
                        chevron = true,
                        onClick = onOpenAbout,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(32.dp)) }
    }
}

/** 索引页右侧的玻璃档位摘要：三个字太长，档位名 + 前缀更短也更像状态。 */
private fun glassLabel(strength: Int): String = when (strength) {
    0 -> "玻璃关"
    1 -> "清晰"
    else -> "磨砂"
}
