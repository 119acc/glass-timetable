package com.glass.timetable.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import com.glass.timetable.ui.components.AnimatedBackground
import com.glass.timetable.ui.grades.GradesScreen
import com.glass.timetable.ui.imports.JiaowuImportScreen
import com.glass.timetable.ui.stats.StatsScreen
import com.glass.timetable.ui.tasks.TasksScreen
import com.glass.timetable.ui.theme.GlassTimetableTheme
import com.glass.timetable.ui.settings.AcademicSettingsScreen
import com.glass.timetable.ui.settings.SettingsScreenHost
import com.glass.timetable.ui.timetable.TimetableScreen
import com.glass.timetable.ui.today.TodayScreen
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState
import ui.feice.mochi.theme.MochiTheme
import androidx.compose.ui.unit.dp

@Composable
fun GlassTimetableApp() {
    val vm: TimetableViewModel = viewModel()
    GlassTimetableTheme(vm) {
        ProvideMochiOverscroll {
            val nav = rememberMochiNavigator("home")
            // 液态玻璃背景来源：把 AnimatedBackground 录制进 backdrop，所有玻璃组件实时取样模糊。
            // 来源与玻璃消费者必须是兄弟节点（来源在下、玻璃在上），不能把玻璃画进来源里。
            val backdrop = rememberMochiBackdrop(MochiTheme.colorScheme.background)
            Box(Modifier.fillMaxSize()) {
                AnimatedBackground(Modifier.fillMaxSize().mochiBackdropSource(backdrop))
                CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                    MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                        when (route) {
                            "home" -> HomeTabs(
                                vm,
                                onOpenSettings = { nav.push("settings") },
                                onOpenGrades = { nav.push("grades") },
                            )
                            "grades" -> GradesScreen(vm, onBack = { nav.pop() })
                            "settings" -> SettingsScreenHost(
                                vm,
                                onBack = { nav.pop() },
                                onManageAcademic = { nav.push("academic") },
                                onOpenJiaowu = { nav.push("jiaowu") },
                            )
                            "academic" -> AcademicSettingsScreen(vm, onBack = { nav.pop() })
                            "jiaowu" -> JiaowuImportScreen(vm, onBack = { nav.pop() })
                            else -> Text("未找到页面")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTabs(vm: TimetableViewModel, onOpenSettings: () -> Unit, onOpenGrades: () -> Unit) {
    val tabs = remember {
        persistentListOf(
            MochiTabItem(
                label = "课表",
                selectedIcon = { tint -> MochiIonicon("calendar", tint = tint, style = MochiIconStyle.Filled) },
            ) { tint -> MochiIonicon("calendar", tint = tint) },
            MochiTabItem(
                label = "今日",
                selectedIcon = { tint -> MochiIonicon("today", tint = tint, style = MochiIconStyle.Filled) },
            ) { tint -> MochiIonicon("today", tint = tint) },
            MochiTabItem(
                label = "任务",
                selectedIcon = { tint -> MochiIonicon("list", tint = tint, style = MochiIconStyle.Filled) },
            ) { tint -> MochiIonicon("list", tint = tint) },
            MochiTabItem(
                label = "统计",
                selectedIcon = { tint -> MochiIonicon("stats-chart", tint = tint, style = MochiIconStyle.Filled) },
            ) { tint -> MochiIonicon("stats-chart", tint = tint) },
        )
    }
    val state = rememberMochiTabScaffoldState()
    // itemWidth 从默认 92dp 降到 76dp：4 个 Tab × 76 = 304，加上 TabBar 两侧 padding 在 360dp 宽屏里不会被压缩截断文字
    val behavior = MochiTabBarDefaults.behavior(itemWidth = 76.dp)
    // 玻璃标签栏默认用中性灰选中块；改成主题色半透明高亮 + 主题色图标，和整体液态玻璃配色统一。
    // container 压一层高不透明表面色：把玻璃采样到的底部灰蓝底色提亮，避免整条栏发脏灰。
    val tabColors = MochiTabBarDefaults.colors(
        container = MochiTheme.colorScheme.surface.copy(alpha = 0.85f),
        indicator = MochiTheme.colorScheme.primary.copy(alpha = 0.22f),
        selectedContent = MochiTheme.colorScheme.primary,
        content = MochiTheme.colorScheme.onSurfaceVariant,
    )
    MochiTabScaffold(
        items = tabs,
        state = state,
        behavior = behavior,
        colors = tabColors,
        // 页面底必须是一层浅色半透明底：完全透明时标签栏的玻璃取样到的是空像素，会被染成深灰。
        // 提到 90% 表面色，让底部玻璃采样到干净浅色，标签栏不再发脏灰。
        background = MochiTheme.colorScheme.surface.copy(alpha = 0.90f),
    ) { index ->
        when (index) {
            0 -> TimetableScreen(vm, onOpenSettings)
            1 -> TodayScreen(vm, onOpenSettings)
            2 -> TasksScreen(vm, onOpenSettings)
            else -> StatsScreen(vm, onOpenSettings, onOpenGrades)
        }
    }
}
