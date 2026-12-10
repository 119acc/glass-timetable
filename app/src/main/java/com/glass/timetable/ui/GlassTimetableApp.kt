package com.glass.timetable.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.rememberMochiTabBarScrollBehavior
import ui.feice.mochi.navigation.LocalMochiBottomBarInset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.viewmodel.compose.viewModel
import com.glass.timetable.ui.components.AnimatedBackground
import com.glass.timetable.ui.components.rememberBackgroundImage
import com.glass.timetable.ui.components.rememberBackgroundPhase
import com.glass.timetable.ui.grades.GradesScreen
import com.glass.timetable.ui.imports.JiaowuImportScreen
import com.glass.timetable.ui.stats.StatsScreen
import com.glass.timetable.ui.tasks.TasksScreen
import com.glass.timetable.ui.theme.GlassTimetableTheme
import com.glass.timetable.ui.theme.LocalGlassStrength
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
import ui.feice.mochi.navigation.mochiHideWhenCovered
import ui.feice.mochi.navigation.rememberMochiNavigator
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
            val glassStrength = LocalGlassStrength.current
            // 壁纸解码与光斑相位提到这一层：转场时每一页都要在自己身上画一份**完全一样**的背景，
            // 解码结果和相位不共享的话，两份背景对不上，转场结束会「跳」一下。
            val bgImage = rememberBackgroundImage(wallpaperImage)
            val bgPhase = rememberBackgroundPhase(animate = glassStrength <= 0f && !bgSolid)
            // 全应用唯一的 backdrop：只录制背景层。页面里的玻璃卡片/课程块/浮层
            // 都通过 LocalMochiBackdrop 采样它，玻璃里才有真正被折射的背景内容。
            // 只录背景而不录页面内容，是为了避免「课程块折射自己」的递归和整页重录。
            val backdrop = rememberMochiBackdrop(MochiTheme.colorScheme.background)
            Box(Modifier.fillMaxSize()) {
                // 背景只负责被看见 + 作为玻璃的采样源，不再被任何页面级 backdrop 重复录制。
                AnimatedBackground(
                    Modifier.fillMaxSize().mochiBackdropSource(backdrop),
                    image = bgImage,
                    phase = bgPhase,
                    solid = bgSolid,
                )
                // 导航器一进入转场就挂起玻璃：卡片改磨砂实底，避免采样坐标错位拖出糊影
                val transitioning = nav.isTransitioning
                CompositionLocalProvider(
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
                            push = MochiSprings.smooth(180, visibilityThreshold = 0.004f),
                            open = MochiSprings.smooth(190, visibilityThreshold = 0.004f),
                            close = MochiSprings.smooth(170, visibilityThreshold = 0.004f),
                            cancel = MochiSprings.smooth(175, visibilityThreshold = 0.004f),
                            openMove = MochiSprings.snappy(190, visibilityThreshold = 0.004f),
                            closeMove = MochiSprings.snappy(175, visibilityThreshold = 0.004f),
                            pushBackdrop = Color.Transparent,
                        ),
                    ) { route ->
                        // 转场期间每页自己画一份同样的背景（而不是铺一层纯色）。
                        // 页面 scaffold 背景是 Transparent（为了让壁纸透出来），侧推时新页是半透明的，
                        // 下面那页还在画 —— 两页内容叠在一起，就是「主页残留一瞬间」的来源。
                        // 以前这里铺纯色，代价是转场期间整块背景从渐变变成纯色，落位后再淡回去，
                        // 看起来像「有东西盖上去又拿走」。画同一份背景就没有这个过渡。
                        PageBackdrop(transitioning, bgImage, bgPhase, bgSolid) {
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
    // 不再用 MochiTabScaffold：它的页面转场（预热 + 0.42s 景深弹簧）不可配，切一次标签要等小半秒。
    // 这里自己拼 Scaffold —— 标签栏、底部留白、滚动收起这三件都是 public 的，页面转场交给 TabPages
    // 做 150ms 纯淡入淡出，观感立刻跟手。
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val scrollBehavior = rememberMochiTabBarScrollBehavior()
    // 玻璃标签栏的采样源：录这一层的页面内容，栏里的玻璃才有真正被折射的内容
    val backdrop = rememberMochiBackdrop(Color.Transparent)
    var barPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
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
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalMochiBottomBarInset provides with(density) { barPx.toDp() }) {
            TabPages(
                selected = selected,
                modifier = Modifier
                    .fillMaxSize()
                    // 页面底透明，让壁纸透出来——课表外观里的「壁纸」预设才有意义
                    .mochiBackdropSource(backdrop)
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
            ) { index ->
                when (index) {
                    0 -> TimetableScreen(vm, onOpenSettings)
                    1 -> TodayScreen(vm, onOpenSettings)
                    2 -> TasksScreen(vm, onOpenSettings)
                    else -> StatsScreen(vm, onOpenSettings, onOpenGrades)
                }
            }
        }
        MochiTabBar(
            selectedIndex = selected,
            onSelect = {
                selected = it
                scrollBehavior.expand()
            },
            items = tabs,
            colors = tabColors,
            behavior = behavior,
            backdrop = backdrop,
            scrollBehavior = scrollBehavior,
            onReselect = { scrollBehavior.expand() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                // 量的是含留白的整块高度；收起时的位移不影响它，正文底部不跟着跳
                .onSizeChanged { barPx = it.height }
                .mochiHideWhenCovered()
                .padding(horizontal = 24.dp, vertical = 12.dp),
        )
    }
}

/**
 * 转场期间的页面底。
 *
 * 页面 scaffold 背景是透明的（壁纸要从底下透出来），于是侧推时新页是「半透明地盖上去」，
 * 下面那页还在画 —— 两页文字/卡片叠在一起，观感就是「主页残留了一下，和设置页重叠」。
 *
 * 这里不铺纯色，而是**再画一份同样的背景**：和根层那份共用同一个壁纸位图与光斑相位，
 * 逐像素一致，所以落位后淡出时看不出接缝，也不会出现「先纯色、再回到动态背景」的跳变。
 * 同样的图叠同样的图，半透明混出来的还是同一张图，淡出过程本身就无感。
 */
@Composable
private fun PageBackdrop(
    transitioning: Boolean,
    image: ImageBitmap?,
    phase: Float,
    solid: Boolean,
    content: @Composable () -> Unit,
) {
    // 进场要「立刻」铺上（等 140ms 淡入的话，前几帧新页还是半透明的），
    // 退场才淡出 —— 落位后淡出时两份背景是完全一样的图，看不出接缝。
    val veil by animateFloatAsState(
        targetValue = if (transitioning) 1f else 0f,
        animationSpec = if (transitioning) snap() else tween(durationMillis = 140),
        label = "pageBackdrop",
    )
    Box(Modifier.fillMaxSize()) {
        // 落位后（veil→0）直接不组合，不占一分绘制成本
        if (veil > 0.002f) {
            AnimatedBackground(
                Modifier.fillMaxSize().graphicsLayer { alpha = veil },
                image = image,
                phase = phase,
                solid = solid,
            )
        }
        content()
    }
}
