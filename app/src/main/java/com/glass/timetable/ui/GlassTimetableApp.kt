package com.glass.timetable.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import com.glass.timetable.ui.components.AnimatedBackground
import com.glass.timetable.ui.grades.GradesScreen
import com.glass.timetable.ui.imports.JiaowuImportScreen
import com.glass.timetable.ui.stats.StatsScreen
import com.glass.timetable.ui.tasks.TasksScreen
import com.glass.timetable.ui.theme.GlassTimetableTheme
import com.glass.timetable.ui.theme.LocalGlassSuspended
import com.glass.timetable.ui.theme.LocalWallpaperBackdrop
import com.glass.timetable.ui.settings.AcademicSettingsScreen
import com.glass.timetable.ui.settings.SettingsScreenHost
import com.glass.timetable.ui.settings.StyleSettingsScreen
import com.glass.timetable.ui.timetable.TimetableScreen
import com.glass.timetable.ui.today.TodayScreen
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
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
            val wallpaperImage by vm.settings.wallpaperImage.collectAsState()
            val bgSolid by vm.settings.bgSolid.collectAsState()
            // 全应用唯一的 backdrop：只录制背景层。页面里的玻璃卡片/课程块/浮层
            // 都通过 LocalMochiBackdrop 采样它，玻璃里才有真正被折射的背景内容。
            // 只录背景而不录页面内容，是为了避免「课程块折射自己」的递归和整页重录。
            val backdrop = rememberMochiBackdrop(MochiTheme.colorScheme.background)
            Box(Modifier.fillMaxSize()) {
                // 背景只负责被看见 + 作为玻璃的采样源，不再被任何页面级 backdrop 重复录制。
                AnimatedBackground(
                    Modifier.fillMaxSize().mochiBackdropSource(backdrop),
                    imagePath = wallpaperImage,
                    solid = bgSolid,
                )
                // 导航器一进入转场就挂起玻璃：卡片改磨砂实底，避免采样坐标错位拖出糊影
                val transitioning = nav.isTransitioning
                CompositionLocalProvider(
                    LocalGlassSuspended provides transitioning,
                    LocalMochiBackdrop provides backdrop,
                    // 单独记一份，让卡片/课程块可以「钉死」采样根层壁纸。
                    // 只给 LocalMochiBackdrop 的话，Mochi 的页面容器会插进自己的
                    // page source，切页时玻璃还在采样上一页的内容 —— 就是转场时
                    // 卡片上出现旧页面重影（一块糊、一块清）的原因。
                    LocalWallpaperBackdrop provides backdrop,
                ) {
                    // 关掉 NavHost 的整页 windowGlass：浮层玻璃会回退到当前页面的 backdrop
                    // （Mochi 的 overlayBackdropSource 支持 page source），不需要再录一遍整页。
                    MochiNavHost(
                        nav,
                        Modifier.fillMaxSize(),
                        windowGlass = false,
                        // 侧推页底下默认会铺一层不透明 groupedBackground，把背景盖住。
                        // 全应用只允许 AnimatedBackground 一处画底，这里必须透明。
                        spec = ui.feice.mochi.navigation.MochiNavDefaults.spec(
                            // 默认 push 是 0.42s 的 Page 弹簧、open/close 是 300ms：
                            // 点一下设置要等近半秒才落位，用起来「慢吞吞」。
                            // 这里整体收到 200~220ms —— 位移短了，观感反而更跟手。
                            push = MochiSprings.smooth(210, visibilityThreshold = 0.0005f),
                            open = MochiSprings.smooth(220, visibilityThreshold = 0.0005f),
                            close = MochiSprings.smooth(190, visibilityThreshold = 0.0005f),
                            cancel = MochiSprings.smooth(200, visibilityThreshold = 0.0005f),
                            openMove = MochiSprings.snappy(220, visibilityThreshold = 0.0005f),
                            closeMove = MochiSprings.snappy(200, visibilityThreshold = 0.0005f),
                            pushBackdrop = Color.Transparent,
                        ),
                    ) { route ->
                        // 转场期间给整页铺一层不透明底色。
                        // 页面的 scaffold 背景是 Transparent（为了让壁纸透出来），侧推时新页是半透明的，
                        // 下面那页还画着 —— 两页内容叠在一起，就是「主页残留一瞬间」的来源。
                        PageBackdrop(transitioning) {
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
    }
}

@Composable
private fun HomeTabs(vm: TimetableViewModel, onOpenSettings: () -> Unit, onOpenGrades: () -> Unit) {    val tabs = remember {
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

/**
 * 转场期间的页面底色。
 *
 * 页面 scaffold 背景是透明的（壁纸要从底下透出来），于是侧推时新页是「半透明地盖上去」，
 * 下面那页还在画 —— 两页文字/卡片叠在一起，观感就是「主页残留了一下，和设置页重叠」。
 * 这里在转场期间铺一层不透明底色，落位后用 150ms 淡出（换回壁纸的光斑），
 * 既不重叠，也不会在落地瞬间「啪」地跳一下。
 */
@Composable
private fun PageBackdrop(transitioning: Boolean, content: @Composable () -> Unit) {
    val bg = MochiTheme.colorScheme.background
    val veil by animateFloatAsState(
        targetValue = if (transitioning) 1f else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "pageBackdrop",
    )
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind { if (veil > 0f) drawRect(bg.copy(alpha = veil)) },
    ) {
        content()
    }
}
