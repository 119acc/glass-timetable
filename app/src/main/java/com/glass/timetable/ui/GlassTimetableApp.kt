package com.glass.timetable.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.glass.timetable.ui.settings.StyleSettingsScreen
import com.glass.timetable.ui.timetable.TimetableScreen
import com.glass.timetable.ui.today.TodayScreen
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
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
            val wallpaper by vm.settings.wallpaper.collectAsState()
            val wallpaperImage by vm.settings.wallpaperImage.collectAsState()
            val wallpaperDim by vm.settings.wallpaperDim.collectAsState()
            Box(Modifier.fillMaxSize()) {
                // 壁纸只负责被看见，不再录进任何 backdrop。
                // 之前它被包在根级 mochiBackdropSource 里，每 50ms 漂移一次就把整页重录一遍；
                // 而 TabScaffold / 标题栏自己已经会录制页面内容，根级这一层纯属重复。
                AnimatedBackground(
                    Modifier.fillMaxSize(),
                    preset = wallpaper,
                    imagePath = wallpaperImage,
                    dim = wallpaperDim,
                )
                // 关掉 NavHost 的整页 windowGlass：浮层玻璃会回退到当前页面的 backdrop
                // （Mochi 的 overlayBackdropSource 支持 page source），不需要再录一遍整页。
                MochiNavHost(
                    nav,
                    Modifier.fillMaxSize(),
                    windowGlass = false,
                    // 侧推页底下默认会铺一层不透明 groupedBackground，把壁纸盖住。
                    // 全应用只允许 AnimatedBackground 一处画底，这里必须透明。
                    spec = ui.feice.mochi.navigation.MochiNavDefaults.spec(
                        pushBackdrop = Color.Transparent,
                    ),
                ) { route ->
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
                            onOpenStyle = { nav.push("style") },
                        )
                        "style" -> StyleSettingsScreen(vm, onBack = { nav.pop() })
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
        // 页面底透明，让壁纸透出来——课表外观里的「壁纸」预设才有意义。
        // 玻璃标签栏取样的是这一层的页面内容 + 底色，透明时取样到的是壁纸，观感更统一。
        background = Color.Transparent,
    ) { index ->
        when (index) {
            0 -> TimetableScreen(vm, onOpenSettings)
            1 -> TodayScreen(vm, onOpenSettings)
            2 -> TasksScreen(vm, onOpenSettings)
            else -> StatsScreen(vm, onOpenSettings, onOpenGrades)
        }
    }
}
