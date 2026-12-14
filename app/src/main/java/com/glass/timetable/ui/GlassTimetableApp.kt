package com.glass.timetable.ui

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import com.glass.timetable.BuildConfig
import com.glass.timetable.data.UpdateCheck
import com.glass.timetable.data.UpdateChecker
import com.glass.timetable.data.UpdateInfo
import com.glass.timetable.ui.components.UpdateDialog
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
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
import ui.feice.mochi.basic.MochiTabBarSearch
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
import com.glass.timetable.ui.calendar.CalendarScreen
import com.glass.timetable.ui.grades.GradesScreen
import com.glass.timetable.ui.imports.JiaowuImportScreen
import com.glass.timetable.ui.stats.StatsScreen
import com.glass.timetable.ui.search.SearchScreen
import com.glass.timetable.ui.tasks.TasksScreen
import com.glass.timetable.ui.theme.BackgroundPreset
import com.glass.timetable.ui.theme.GlassTimetableTheme
import com.glass.timetable.ui.theme.LocalGlassStrength
import com.glass.timetable.ui.theme.LocalWallpaperBackdrop
import com.glass.timetable.ui.theme.PageGlassScope
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import com.glass.timetable.ui.settings.AboutSettingsScreen
import com.glass.timetable.ui.settings.AcademicSettingsScreen
import com.glass.timetable.ui.settings.AppearanceSettingsScreen
import com.glass.timetable.ui.settings.DataSettingsScreen
import com.glass.timetable.ui.settings.GlassLabScreen
import com.glass.timetable.ui.settings.ReminderSettingsScreen
import com.glass.timetable.ui.settings.SettingsScreenHost
import com.glass.timetable.ui.settings.StyleSettingsScreen
import com.glass.timetable.ui.timetable.TimetableScreen
import com.glass.timetable.viewmodel.TimetableViewModel
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.navigation.MochiNavDefaults
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.mochiHideWhenCovered
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.MochiTheme
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * 侧推 / 标签切换的转场时长（毫秒）。刻意用固定时长的 tween 而不是弹簧：Mochi 的 isTransitioning
 * 跟着弹簧的 isRunning 走，弹簧尾巴（visibilityThreshold 调到 0.02 也照样）会拖到
 * 0.4~0.5 秒，冻结跟着拖长，就成了「转场明明结束了，玻璃才慢慢盖上来」。
 * tween 到点精确结束，位移落地的同一帧 isTransitioning 翻 false，玻璃立刻回来。
 *
 * 只有**侧推**（真正带横向位移、必须跟手的那条路径）用这个短时长。
 */
private const val NavTransitionMs = 150
private val NavEasing = androidx.compose.animation.core.FastOutSlowInEasing

/**
 * 模态弹入 / 退回的时长（毫秒）。
 *
 * 模态页没有横向位移，只有「0.84→1 缩放 + 淡入」，150ms 根本看不清发生了什么 ——
 * 肉眼看就是「闪一下换成新页」，动效全被吞掉了。这里单独给一组更长的时长：
 * 打开 380ms、关闭 240ms（退回明显更快，符合「进入慢、退出快」的系统节奏）。
 * 380 不是随手加的：整页缩放（0.84→1）+ 内容二次入场（0.94→1，见 ModalPageEntrance）
 * 两段要能各自被看见，短于 350ms 时后一段会被前一段吃掉一半，只剩「变大」一种感觉。
 *
 * 注意这是**动画本身**的时长，不是「点了以后要等」：Mochi 在动画开始前会先等新页
 * 组合/排版/绘制完成（awaitFrameSettle），那段时间是页面首次组合的真实成本，
 * 和这里的时长无关。想让它开口更利落，只能在打开前少画几层（见 PageBackdrop 的单页 veil）。
 */
private const val NavModalOpenMs = 360
private const val NavModalCloseMs = 240

/**
 * 模态页内容的二次入场（Mochi 的整页缩放之上再叠一层）。
 *
 * Mochi 那一层是「整页 0.84→1 + 按进度淡入」，只有一根曲线：页面一边长大一边变实，
 * 读起来像「原地放大」。这里再给内容一段「从下往上落 12dp」，两层叠起来，
 * 内容是从略低的位置被「推」进最终尺寸 —— 有纵深，更像 iOS 的「下一页被推上来」。
 *
 * **位移用 [Modifier.offset] 而不是再套一层 graphicsLayer**：
 * 转场期间一页上本来就叠着好几层整屏离屏图层（导航的转场缓存、标题脚手架的背景录制、
 * 滚动边缘模糊），每多一层，每帧就多一次全屏合成。之前这里用的是缩放 + graphicsLayer，
 * 于是 380ms 里每帧要多做一次「整屏纹理重采样」—— 快机上还能吃住，
 * 慢一点的机器就是用户说的「弹入有一点点卡顿」。
 * offset 只改摆放位置，不产生图层、不重采样，同样能读出「被推上来」的纵深，
 * 而且在排版阶段读取、只让摆放失效，不会连带重组。
 *
 * 两个细节：
 * - **每一页是独立的组合**（Mochi 按 entry 的 id 做 key），所以这里只在「这一页刚挂载」时播一次。
 *   往回退的时候下层页早就挂着了（转场期间 Mochi 一直留着它组合），不会再播 —— 否则关闭动画
 *   （页面缩回去）和入场（内容重新落位）会叠成两次位移。
 * - 先空等两帧再开跑：Mochi 要等新页组合/排版完才开始整页缩放（见 awaitFrameSettle），
 *   内容的这段如果起跑太早，会在整页还没动时就落到位，两段就叠不出纵深了。
 */
/**
 * 内容比容器晚两帧起跑（见 ModalPageEntrance 里的 withFrameNanos），
 * 所以时长要相应扣掉这两帧，两条动画才会**同时落位**。
 * 之前容器 380ms、内容 340ms，收尾那 40ms 里容器还在缩、内容已经停了 ——
 * 看着就是「快到位时忽然顿一下」，这是设置页转场最不 iOS 的地方。
 */
private const val ModalStartFrames = 2
private const val FrameMs = 17L
private const val ModalContentInMs = (NavModalOpenMs - ModalStartFrames * FrameMs).toInt()

/** 内容自身的上浮量：容器在缩放，内容再抬一点点，落位时才有「压实」的手感 */
private val ModalContentRise = 14.dp

@Composable
private fun ModalPageEntrance(
    route: String,
    content: @Composable () -> Unit,
) {
    // 主页（课表/日历/任务/统计的容器）不走模态，直接从 1 开始。
    //
    // key 带上 route：NavHost 为每个 route 各留一棵子树，正常情况下这个 remember 只会
    // 初始化一次；但一旦某个槽位被复用（同一位置换了 route），不带 key 的 remember 会把
    // 上一个页面的 1f 带过来 —— 新页于是**永远不播入场**，看着就是「直接出现」。
    // 带上 key 后每个 route 各拿一份新的 Animatable，无论如何都会从 0 走一遍。
    val enter = remember(route) { Animatable(if (route == "home") 1f else 0f) }
    LaunchedEffect(route) {
        if (route == "home") return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        enter.animateTo(1f, tween(ModalContentInMs, easing = LinearOutSlowInEasing))
    }
    val risePx = with(LocalDensity.current) { ModalContentRise.toPx() }
    Box(
        Modifier
            .fillMaxSize()
            // 每帧都算（不是「小于 1 才设」）：最后一帧正好停在 1 时也要把位移写回 0。
            // 在 offset 的 lambda 里读 enter.value 是「延迟读取」，只让摆放失效，不触发重组。
            .offset { IntOffset(0, ((1f - enter.value) * risePx).roundToInt()) },
    ) { content() }
}

/**
 * 进入用减速曲线（LinearOutSlowIn = 先快后慢）：缩放和淡入在头 40% 就走完大半，
 * 剩下 60% 的时间用来「压实」最后那一小段 —— 收尾慢下来，动效才看得见。
 *
 * 退出反过来用加速曲线（FastOutLinearIn）：手指一抬就尽快把这一页带走。
 * 淡出是「新旧两页叠在一起」的过程，拖得越久越像双曝；加速退场能把这段糊的时间压到最短，
 * 观感是「一下就退干净了」，而不是「上一页从半透明的设置页里慢慢透出来」。
 */
private val NavModalEnterEasing = androidx.compose.animation.core.LinearOutSlowInEasing
private val NavModalExitEasing = androidx.compose.animation.core.FastOutLinearInEasing

/**
 * 模态式转场用的「来源 key」：**故意不登记对应的 mochiNavSource**，让 Mochi 走它
 * 「来源丢失」时的兜底几何（NavGeometry.frame 的 src == null 分支：0.84→1 居中缩放 + 淡入，
 * **无横向位移**，position 始终在屏幕内）。
 *
 * 为什么不用默认侧推：侧推会把新页先放到屏幕右缘外、画好一帧再滑入。那一帧里玻璃在屏幕外，
 * 采样背景时被窗口边界截断，内容被压成一条彩色竖带（蓝绿橙粉 = 背景光斑），
 * 而 Mochi 又把整页离屏缓存后逐帧平移 —— 这条竖带就跟着转场一路带着走。
 * 改成原地缩放淡入后，新页从第一帧起就在屏幕中心（0.84 屏），玻璃采样始终落在窗口内，
 * 竖带根本不会产生；观感是 iOS 那种模态弹入，和设置页这种列表页也搭。
 */
private const val NavModalSource = "__glass_modal__"

@Composable
fun GlassTimetableApp() {
    val vm: TimetableViewModel = viewModel()
    val context = LocalContext.current
    // 启动时静默查一次更新（12 小时冷却），有新版本就弹一个**可关闭**的提示。
    // 提醒过一次就不再纠缠：用户关掉之后同一个版本不会再弹，等下一个版本才有下一次。
    var pendingUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    LaunchedEffect(Unit) {
        val settings = vm.settings
        val now = System.currentTimeMillis()
        if (now - settings.lastUpdateCheckAt() < 12L * 60 * 60 * 1000) return@LaunchedEffect
        when (val r = runCatching { UpdateChecker.check() }.getOrNull()) {
            is UpdateCheck.Found -> {
                // 只有真的问到结果才记冷却；网络失败不占这 12 小时，下次启动再试
                settings.markUpdateChecked(now)
                if (r.info.version != settings.skippedUpdateVersion()) pendingUpdate = r.info
            }
            UpdateCheck.UpToDate -> settings.markUpdateChecked(now)
            else -> Unit
        }
    }
    pendingUpdate?.let { info ->
        UpdateDialog(
            info = info,
            currentVersion = BuildConfig.VERSION_NAME,
            dismissLabel = "以后再说",
            onDismiss = {
                // 「以后再说」= 这个版本别再自动提了，不然每次启动都弹一次就成了催更
                vm.settings.skipUpdate(info.version)
                pendingUpdate = null
            },
            onDownload = {
                pendingUpdate = null
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl ?: info.pageUrl))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            },
        )
    }
    GlassTimetableTheme(vm) {
        ProvideMochiOverscroll {
            val nav = rememberMochiNavigator("home")
            val wallpaperImage by vm.settings.wallpaperImage.collectAsState()
            val bgPresetIndex by vm.settings.bgPreset.collectAsState()
            val bgPreset = BackgroundPreset.of(bgPresetIndex)
            // 壁纸解码与光斑相位提到这一层：转场时每一页都要在自己身上画一份**完全一样**的背景，
            // 解码结果和相位不共享的话，两份背景对不上，转场结束会「跳」一下。
            val bgImage = rememberBackgroundImage(wallpaperImage)
            val glassStrength = LocalGlassStrength.current
            // 只有「没开玻璃 + 柔光」才让光斑动：这层是玻璃的采样源，一动就要整窗重录
            val bgPhase = rememberBackgroundPhase(
                animate = glassStrength <= 0f && bgPreset == BackgroundPreset.Glow,
            )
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
                    preset = bgPreset,
                )
                // 转场信号只用于 PageBackdrop：转场期间每页自己铺一份背景（避免两页叠加），落位收起。
                // 这里传的是 lambda 而不是读出来的 Boolean：在顶层读 nav.isTransitioning 会让整个
                // GlassTimetableApp 在转场开始/结束各重组一次，连带 HomeTabs 和四个标签页全部跟着重组；
                // 放进 PageBackdrop 里读，就只有那一层背景需要重组，页面的 lambda 身份不变，子树整棵跳过。
                CompositionLocalProvider(
                    LocalMochiBackdrop provides backdrop,
                    // 单独记一份，让卡片/课程块可以「钉死」采样根层壁纸。
                    // 只给 LocalMochiBackdrop 的话，Mochi 的页面容器会插进自己的
                    // page source，切页时玻璃还在采样上一页的内容 —— 就是转场时
                    // 卡片上出现旧页面重影（一块糊、一块清）的原因。
                    LocalWallpaperBackdrop provides backdrop,
                    // 转场不冻结玻璃：玻璃全程直接采样真实壁纸层，一打开就是玻璃，
                    // 没有「实色/磨砂面板先盖上来、停稳后才变成玻璃」那一段可见的覆盖过程。
                    // 翻了整整一轮「冻结」机制之后确认：库自己的 GlassScroll（滚动降分辨率）
                    // 和 motionKey（刚性位移复用取样）已经覆盖了这件事，外面再冻一次只是
                    // 把几十块玻璃的节点整批拆装一遍，那才是卡顿本身。
                ) {
                    // 首帧门：第一帧内容照常组合、照常绘制（只是不可见），
                    // 让玻璃的采样层先录上一帧背景、着色器先编好，露出来的时候直接就是玻璃态。
                    // 不做这一步的话，第一帧的玻璃筛不到任何背景内容，看着像一块纯色板，
                    // 过几百毫秒才「变成」玻璃 —— 就是「一打开没加载出来」的观感。
                    //
                    // **一帧就够**：根层背景（AnimatedBackground）是 NavHost 前面的兄弟节点，
                    // 它在这一帧里先录 backdrop、页面随后才画，所以第一帧的玻璃已经能筛到背景。
                    var contentVisible by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        withFrameNanos { }
                        contentVisible = true
                    }
                    // 关掉 NavHost 的整页 windowGlass：浮层玻璃会回退到当前页面的 backdrop
                    // （Mochi 的 overlayBackdropSource 支持 page source），不需要再录一遍整页。
                    MochiNavHost(
                        nav,
                        // 门开之后把这层去掉：常驻一个整屏离屏图层没必要，还要多一次全屏合成
                        Modifier.fillMaxSize().then(
                            if (contentVisible) Modifier else Modifier.graphicsLayer { alpha = 0f },
                        ),
                        windowGlass = false,
                        // 侧推页底下默认会铺一层不透明 groupedBackground，把背景盖住。
                        // 全应用只允许 AnimatedBackground 一处画底，这里必须透明。
                        spec = MochiNavDefaults.spec(
                            // 定长缓动，不用弹簧：弹簧再怎么调 visibilityThreshold，
                            // isRunning 尾巴仍拖到 400ms+，冻结被迫跟着拖 → 玻璃晚到。
                            // tween 到点精确结束：页面一落位，isTransitioning 立刻 false，
                            // 冻结同帧解除，玻璃就地恢复，不会「先纯色 0.5 秒」。
                            // push 是侧推专用（150ms，跟手）；open / close 才是模态页那条路，
                            // 给足 340 / 220ms，缩放淡入才看得清是「弹进来」而不是「闪一下」。
                            push = tween(NavTransitionMs, easing = NavEasing),
                            open = tween(NavModalOpenMs, easing = NavModalEnterEasing),
                            close = tween(NavModalCloseMs, easing = NavModalExitEasing),
                            cancel = tween(NavModalCloseMs, easing = NavModalExitEasing),
                            openMove = tween(NavModalOpenMs, easing = NavModalEnterEasing),
                            closeMove = tween(NavModalCloseMs, easing = NavModalExitEasing),
                            // 下层页只压暗、不缩小（underScale 保持默认 1f）。
                            // 之前试过 0.93 让背景缩一档，观感确实更像 sheet，但代价是
                            // 每帧都要给下层页生成一条圆角裁切路径，而且侧滑返回起手那一瞬间
                            // 下层页会从「不画」突然变成「画 + 裁 + 缩放」，肉眼就是闪一下。
                            // 现在改用更深的压暗来表达层次：一次纯色矩形，几乎零成本。
                            sourceScrim = Color.Black.copy(
                                alpha = if (ui.feice.mochi.theme.MochiTheme.colorScheme.isDark) 0.68f else 0.46f,
                            ),
                            // 侧滑返回时栈顶页缩到多小。Mochi 默认 0.86 —— 手指才划一点点，
                            // 页面就缩掉一小圈，四周一起露出上一页，看着像「还没退就闪了一下」。
                            // 0.93 只退一档，既保留「可以往回划」的提示，又不至于把上一页整块亮出来。
                            backScale = 0.93f,
                            pushBackdrop = Color.Transparent,
                            // 模态式转场（带 from 来源、但来源不存在）会走 `opening` 分支铺 spec.backdrop，
                            // 默认是黑底；这里设透明，转场时露出底下那份 AnimatedBackground，不闪黑。
                            backdrop = Color.Transparent,
                        ),
                    ) { route ->
                        // 转场期间每页自己画一份同样的背景（而不是铺一层纯色）。
                        // 页面 scaffold 背景是 Transparent（为了让壁纸透出来），侧推时新页是半透明的，
                        // 下面那页还在画 —— 两页内容叠在一起，就是「主页残留一瞬间」的来源。
                        // 以前这里铺纯色，代价是转场期间整块背景从渐变变成纯色，落位后再淡回去，
                        // 看起来像「有东西盖上去又拿走」。画同一份背景就没有这个过渡。
                        PageBackdrop(
                            nav = nav,
                            route = route,
                            image = bgImage,
                            phase = bgPhase,
                            preset = bgPreset,
                        ) {
                            ModalPageEntrance(route = route) {
                                when (route) {
                                    "home" -> HomeTabs(
                                        vm,
                                        onOpenSettings = { nav.push("settings", from = NavModalSource) },
                                        onOpenGrades = { nav.push("grades", from = NavModalSource) },
                                        onOpenSearch = { nav.push("search", from = NavModalSource) },
                                    )
                                    // 二级页没有底部标签栏，整页都包上：关掉顶栏按钮那档玻璃，
                                    // 免得每帧把整页正文录进离屏图层。
                                    else -> PageGlassScope {
                                        when (route) {
                                            "grades" -> GradesScreen(vm, onBack = { nav.pop() })
                                            "search" -> SearchScreen(vm, onBack = { nav.pop() })
                                            "settings" -> SettingsScreenHost(
                                                vm,
                                                onBack = { nav.pop() },
                                                onManageAcademic = { nav.push("academic", from = NavModalSource) },
                                                onOpenStyle = { nav.push("style", from = NavModalSource) },
                                                onOpenAppearance = { nav.push("settings-appearance", from = NavModalSource) },
                                                onOpenReminders = { nav.push("settings-reminders", from = NavModalSource) },
                                                onOpenData = { nav.push("settings-data", from = NavModalSource) },
                                                onOpenAbout = { nav.push("settings-about", from = NavModalSource) },
                                            )
                                            "settings-appearance" -> AppearanceSettingsScreen(
                                                vm,
                                                onBack = { nav.pop() },
                                                onOpenGlassLab = { nav.push("lab", from = NavModalSource) },
                                            )
                                            "settings-reminders" -> ReminderSettingsScreen(vm, onBack = { nav.pop() })
                                            "settings-data" -> DataSettingsScreen(
                                                vm,
                                                onBack = { nav.pop() },
                                                onOpenJiaowu = { nav.push("jiaowu", from = NavModalSource) },
                                            )
                                            "settings-about" -> AboutSettingsScreen(onBack = { nav.pop() })
                                            "style" -> StyleSettingsScreen(vm, onBack = { nav.pop() })
                                            "lab" -> GlassLabScreen(vm, onBack = { nav.pop() })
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
        }
    }
}

@Composable
private fun HomeTabs(
    vm: TimetableViewModel,
    onOpenSettings: () -> Unit,
    onOpenGrades: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val glassStrength = LocalGlassStrength.current
    val tabs = remember {
        persistentListOf(
            // 课表用网格、日历用带日期的日历：原来课表是 calendar、日历是 today，
            // 两个都是「一个方框里几道线」，并排放在 dock 上几乎分不出来。
            MochiTabItem(
                label = "课表",
                selectedIcon = { tint -> MochiIonicon("grid", tint = tint, style = MochiIconStyle.Filled) },
            ) { tint -> MochiIonicon("grid", tint = tint) },
            MochiTabItem(
                label = "日历",
                selectedIcon = { tint -> MochiIonicon("calendar-number", tint = tint, style = MochiIconStyle.Filled) },
            ) { tint -> MochiIonicon("calendar-number", tint = tint) },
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
    // 标签切换不额外震动：库的 TabBarState.run 在「按住滑过标签」时已经给过 tick，
    // 这里再补一下「选中 click」的话，一次切换会震两次，太吵。
    var barPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    // itemWidth 76 → 64：右边要并一颗独立的搜索圆钮（iOS 26 那条「搜索不是 tab」的做法）。
    // 4 × 64 = 256，加圆钮 48 与间距，再收窄两侧 padding（24 → 12），360dp 宽的屏才放得下；
    // 保持 76 会被系统压扁、截断标签。库的行为是「项少时整条按 itemWidth 变窄并居中」，
    // 所以缩 itemWidth 是正路，不是硬塞。
    val behavior = MochiTabBarDefaults.behavior(itemWidth = 64.dp)
    // 玻璃标签栏默认用中性灰选中块；改成主题色半透明高亮 + 主题色图标，和整体液态玻璃配色统一。
    // container 压在玻璃上面：磨砂档需要它把采样到的底部灰蓝提亮、避免发脏，所以给到 0.85；
    // 清晰档给 0.35 —— 那一档整页都是通透的，栏再糊一块 0.85 的白就成唯一一块实心板了。
    // 关闭液态玻璃那一档没有采样、也没有模糊，只剩这层白：0.35 在花壁纸上等于没底，字是浮着的，
    // 所以要单独给一档更实的 0.72 —— 仍然能透出底色，但不是「看得见壁纸纹路」那种透。
    val barContainerAlpha = when (glassStrength) {
        0 -> 0.72f
        1 -> 0.35f
        else -> 0.85f
    }
    val tabColors = MochiTabBarDefaults.colors(
        container = MochiTheme.colorScheme.surface.copy(alpha = barContainerAlpha),
        indicator = MochiTheme.colorScheme.primary.copy(alpha = 0.22f),
        selectedContent = MochiTheme.colorScheme.primary,
        content = MochiTheme.colorScheme.onSurfaceVariant,
    )
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalMochiBottomBarInset provides with(density) { barPx.toDp() }) {
            // 材质作用域只包一次（原先是每页各包一次）：四个标签页各持一份
            // MochiMaterialsScope 的话，材质一变（切主题色 / 开关玻璃）就有四个 static 局部变量
            // 同时翻，四处子树各自重建。提到这一层只有一个，标签栏是这里的兄弟节点，不受影响。
            PageGlassScope {
                TabPages(
                    selected = selected,
                    modifier = Modifier
                        .fillMaxSize()
                        // 页面底透明，让壁纸透出来——课表外观里的「壁纸」预设才有意义。
                        // **这里不加 mochiBackdropSource**：那会给整页再套一层「每帧重录整页」的
                        // 采样层，四个标签页的每一帧滚动都要多付一次全屏录制 + 合成。
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    pageCount = tabs.size,
                ) { index ->
                    when (index) {
                        0 -> TimetableScreen(vm, onOpenSettings)
                        1 -> CalendarScreen(vm, onOpenSettings)
                        2 -> TasksScreen(vm, onOpenSettings)
                        else -> StatsScreen(vm, onOpenSettings, onOpenGrades)
                    }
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
            scrollBehavior = scrollBehavior,
            onReselect = { scrollBehavior.expand() },
            // 搜索是「右侧独立圆钮」，不是第五个标签：点了 push 一整页搜索，所以 active 永远是 false。
            // 不做原地展开 —— 结果分五组，半个屏幕高的浮层既看不全，还要再套一层玻璃采样。
            search = MochiTabBarSearch(
                active = false,
                onActiveChange = { if (it) onOpenSearch() },
                query = "",
                onQueryChange = {},
                placeholder = "搜索",
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                // 量的是含留白的整块高度；收起时的位移不影响它，正文底部不跟着跳
                .onSizeChanged { barPx = it.height }
                .mochiHideWhenCovered()
                .padding(horizontal = 12.dp, vertical = 12.dp),
        )
    }
}

/**
 * 转场期间的页面底。
 *
 * 页面 scaffold 背景是透明的（壁纸要从底下透出来），于是转场时新页是「半透明地盖上去」，
 * 下面那页还在画 —— 两页文字/卡片叠在一起，观感就是「主页残留了一下，和设置页重叠」。
 *
 * 这里不铺纯色，而是**再画一份同样的背景**：和根层那份共用同一个壁纸位图与光斑相位，
 * 逐像素一致，所以出现和撤掉都看不出接缝，也不会出现「先纯色、再回到动态背景」的跳变。
 *
 * 三条关键约束：
 * - **只有「正被看到的那一层」需要这份底**。谁需要，取决于这一页在转场里的角色：
 *   正在进来的新页要（它半透明，得挡住下面的页）；正在退出的那页也要（它在最上面）；
 *   而被露出来的那页**不能要** —— 它铺了这份底，自己的内容就被自己的背景盖住，
 *   退出动画放完那一刻再突然出现，就是「退出时渲染参差」。
 *   一屏背景是这个 App 里最贵的一笔（三团 340dp 径向渐变大圆 + 壁纸），
 *   转场时从「根层 + 两页」三份降到「根层 + 一页」两份。
 * - **这份底要反向补偿整页缩放**。没有来源的模态页，Mochi 是把整页图层按
 *   `1 → 0.84`（关）/ `0.84 → 1`（开）缩放的，画在页面里的背景会跟着一起缩。
 *   但玻璃采样的是钉在根层的那份壁纸（[LocalWallpaperBackdrop]），**不跟着缩** ——
 *   背景缩了、折射没缩，两者在每一块玻璃的边上都差一点点，就是「参差」。
 *   所以这里按同一个进度乘一个 `1/k` 抵消掉：缩放由外层吃掉，背景永远是屏幕对齐的，
 *   只是被裁进那个正在变小/变大的圆角矩形里。
 * - **判断放在组合期，缩放放在绘制期**：「要不要这份底」只跟 push/pop 有关，不是每帧变的量，
 *   在组合里算一次就行（转场开始/结束各重组一次，和以前一样）；进度是每帧变的，
 *   必须留在 graphicsLayer 的 lambda 里读，否则整页（连同课表/列表）每帧重组一次。
 */
@Composable
private fun PageBackdrop(
    nav: MochiNavigator,
    route: String,
    image: ImageBitmap?,
    phase: Float,
    preset: BackgroundPreset,
    content: @Composable () -> Unit,
) {
    // 组合期判断：读的都是 push/pop 才变的量（栈内容、有没有页在退），不会每帧触发
    val veil = if (nav.isTransitioning) {
        val stack = nav.backStack
        route !in stack || (stack.lastOrNull() == route && !nav.isClosing)
    } else {
        false
    }
    Box(Modifier.fillMaxSize()) {
        // 非转场期、以及「被露出来」的那页完全不组合，不占一分绘制成本
        if (veil) {
            AnimatedBackground(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // 抵消外层的整页缩放 + 位移（见上面的说明）。
                        // 用 Mochi 给的**真实矩形**而不是「按进度算」：返回手势拖到一半、
                        // 转场中途掉头，这些情况下进度和实际缩放不是一条线性关系，
                        // 只有几何自己知道最后画在哪。读它只会让这一层失效，不触发重组。
                        val r = nav.screenRectOf(route)
                        val w = size.width
                        if (r != null && w > 0f && r.width > 0f) {
                            val s = r.width / w
                            if (s > 0.001f && s != 1f) {
                                // 外层是「以左上角为原点缩放 + 平移到 rect.left/top」，
                                // 这里反着来：先缩 1/s，再把左上角挪回屏幕原点
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                                scaleX = 1f / s
                                scaleY = 1f / s
                                translationX = -r.left / s
                                translationY = -r.top / s
                            }
                        }
                    },
                image = image,
                phase = phase,
                preset = preset,
            )
        }
        content()
    }
}
