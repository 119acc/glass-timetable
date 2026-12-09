package com.glass.timetable.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.glass.timetable.ui.components.AnimatedBackground
import com.glass.timetable.ui.components.HazeTabScaffold
import com.glass.timetable.ui.components.rememberHazeTabIndex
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
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.rememberMochiNavigator

@Composable
fun GlassTimetableApp() {
    val vm: TimetableViewModel = viewModel()
    GlassTimetableTheme(vm) {
        ProvideMochiOverscroll {
            val nav = rememberMochiNavigator("home")
            Box(Modifier.fillMaxSize()) {
                // 壁纸是唯一一层「实时模糊的素材」，放在所有 backdrop 取样来源之外：
                // 任何把 AnimatedBackground 录进取样来源的写法，都会让壁纸每 50ms 漂移一次，
                // 连带把整页内容重录一遍（Mochi 的玻璃就是这么被拖慢的）。
                AnimatedBackground(Modifier.fillMaxSize())
                MochiNavHost(nav, Modifier.fillMaxSize(), windowGlass = false) { route ->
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
    var index by rememberHazeTabIndex()
    // 每个标签自己的滚动位置：直接由这里持有（而不是页面内部 remember），
    // 「再点一次当前标签回到顶部」才有东西可滚。rememberLazyListState 本身是 saveable 的，
    // 转屏 / 进程重建后位置也还在。
    val timetableScroll = rememberLazyListState()
    val todayScroll = rememberLazyListState()
    val tasksScroll = rememberLazyListState()
    val statsScroll = rememberLazyListState()
    val listStates = remember(timetableScroll, todayScroll, tasksScroll, statsScroll) {
        listOf(timetableScroll, todayScroll, tasksScroll, statsScroll)
    }
    HazeTabScaffold(
        items = tabs,
        selectedIndex = index,
        onSelect = { index = it },
        listStates = listStates,
    ) { i ->
        when (i) {
            0 -> TimetableScreen(vm, onOpenSettings, timetableScroll)
            1 -> TodayScreen(vm, onOpenSettings, todayScroll)
            2 -> TasksScreen(vm, onOpenSettings, tasksScroll)
            else -> StatsScreen(vm, onOpenSettings, onOpenGrades, statsScroll)
        }
    }
}
