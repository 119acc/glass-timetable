# Glass Timetable · 液态玻璃课程表

个人安卓课程表 App：Jetpack Compose + **液态玻璃（Liquid Glass）UI**，iOS 26 风格动态特效，本地优先，无广告、无账号、无强制联网。

**下载**：[最新 Release APK](https://github.com/119acc/glass-timetable/releases/latest)（Android 8.0+，侧载安装） · **许可**：[MIT](LICENSE) · **第三方归属**：[THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)

以 **MIT** 许可开源。在成熟开源模块基础上拼接而成，不重复造轮子 —— 每一项的来源和许可证都在 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) 里逐条列出：

| 组件 | 许可证 | 用在哪 |
|---|---|---|
| [Mochi Compose 0.3.0](https://github.com/feice11/mochi-compose) | Apache-2.0 | iOS 26 风格 Compose 设计系统：AGSL 液态玻璃、实时背景采样毛玻璃、弹簧动效、G2 圆角、超大标题导航 |
| Mochi Icons 0.3.0（内含 Ionicons 8.1.0） | Apache-2.0 / MIT | 图标集 |
| Kyant0 Capsule · Backdrop · Shapes | Apache-2.0 | G2 形状、backdrop 捕获（由 Mochi 拼接） |
| AndroidX Compose / Room 2.8 / Glance 1.2 | Apache-2.0 | UI、本地持久化、桌面小组件 |
| kotlinx-serialization / collections-immutable | Apache-2.0 | JSON 备份、不可变集合 |
| [拾光课程表](https://github.com/ShiGuangSchedule/shiguangschedule) | Apache-2.0 | **仅样式与数据格式参照**，Kotlin 独立实现，不依赖其产物 |
| [拾光教务适配仓库](https://github.com/ShiGuangSchedule/shiguang_warehouse) | MIT | 不打包；运行期按需从上游拉取脚本执行 |

> 没有 GPL / AGPL / 商业授权组件，没有 Apple 素材与字体。第三方归属的完整说明、许可证全文与免责条款见 **[THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)**。

## 版本号

**公开发布版本和本地开发流水号分开计数，两者不互相对应。**

| | 用途 | 当前 |
|---|---|---|
| 公开版本 | GitHub Release / git tag，从 `v1.0.0` 起独立递增；打出来的 APK 里也写这个号 | `v1.0.0` |
| 本地开发流水号 | `app/build.gradle.kts` 里的默认 `versionName` / `versionCode`，记录这台机器上的迭代 | `1.10.0` / `23` |

打公开版本包时用参数覆盖（仓库里的默认值保持不变）：

```bash
# versionCode 保持单调递增，保证能覆盖安装上一版
./gradlew :app:assembleRelease -PversionNameOverride=1.0.0 -PversionCodeOverride=23
```

所以：`v1.1.0` 的 APK 里就写 `1.1.0`，而源码默认版本号继续按本地节奏走，两者互不干扰。


## 功能

### 课表
- 周课表网格视图：按星期 × 节次排布，支持单双周、周次范围、额外周次。
- 左右滑动切换周，顶部箭头 / 「本周」快捷跳转，今日高亮。
- 课程增删改：课程名、教师、教室、星期、起止节次、单双周、周次范围、备注、颜色、学分。
- 自定义课程颜色（内置取色器）与一键复制课程；新建课程按课程名自动配色。
- 编辑时实时提示时间冲突（同天节次重叠且存在共同上课周）。
- 单周停课 / 恢复：课程编辑中可临时停掉某一周（假期、教师请假），课表、今日页、小组件与提醒同步生效。
- 单周调课：把某周的某节课临时改到其它星期 / 节次 / 教室，课表标记「调」，点击可恢复原时间。
- **长按拖动 / 拉伸**：长按课程块抬起（带阴影与上下握把），拖整块改星期与节次，拖上下握把改起止节次；拖到冲突时段会提示，单周调课块拖动只改当周。
- 作息节次与学期设置（起始日期、总周数、自动计算当前周）。

### 个性化（参照拾光课程表的样式体系）
- **颜色池**：12 组浅色/深色成对配色，课程存颜色池下标；改一组颜色，所有引用它的课程立刻换色。单门课也可单独取色或恢复自动配色。
- **尺寸**：节次高度、时间列宽度、星期栏高度、圆角、块间距、块内边距、不透明度、文字缩放全部可调。
- **轮廓**：无边框 / 实线 / 虚线三态，另有课程块文字颜色、页面文字颜色、水平与垂直居中、显示开始时间、去掉 `@`。
- **页面**：5 / 7 天、一周起始日、日期显示、节次时间列与时间文字、网格线。
- **自定义背景图**：从相册选图（长边降采样到 2048 存到应用私有目录），居中裁切铺满，配可调的压暗与上下柔光膜保证文字可读；不设图时回落到极光 / 暖霞 / 冷海 / 纯色氛围。
- 所有改动整份样式序列化为一个 `GridStyle` JSON 落盘，改一项即时生效；设置页顶部有和真实课表共用绘制代码的迷你预览。

### 今日 / 任务 / 统计
- **今日**：今日课程（已结束 / 进行中 / 待上 状态高亮）、今日截止作业、近期考试。
- **任务**：作业（标题、关联课程、截止时间、备注、优先级、完成勾选）与考试（课程、教室、日期、起止时间、备注）管理。
- **统计**：总学分、课程门数、本周课时、作业完成数、考试数，附星期课时分布柱状图。
- **成绩与 GPA**：记录课程成绩与学分，自动计算加权平均分与 4.0 制 GPA，支持新增 / 编辑 / 删除。

### 数据导入导出
- 完整备份 / 恢复（课程、作业、考试、成绩、停课与调课记录、学期、节次），通过系统文件选择器保存与读取 JSON。
- 兼容**拾光课程表 JSON**：可导入其导出的课程文件（同步学期起始、总周数与作息），也可导出通用格式。
- CSV / TSV 课程批量导入（粘贴文本）。
- **教务系统一键导入（适配脚本）**：内置拾光适配仓库，搜索学校 → 在 WebView 内登录教务 → 点击「一键导入」，适配脚本自动抓取课程、学期起始日期、总周数与作息并写入课表。
- 教务系统表格解析导入（复制 HTML / 文本表格内容粘贴，自动识别列）。
- ICS 日历文件导出（课程按周展开 + 考试），保存到系统文件。
- 一键把当前周课表导出为 PNG 图片并分享。

### 外观与提醒
- 6 种主题色种子 + 玻璃强度调节 + 减弱动态效果开关。
- 外观模式：跟随系统 / 浅色 / 深色手动切换。
- 上课 / 作业截止提醒：`AlarmManager` 精确闹钟，开机后自动重排，提醒提前量可调。
- 手动**检查更新**：设置 → 关于点一下才请求一次 GitHub Releases，对比版本号后可直接跳下载；不后台轮询、不统计上报。
- 桌面小组件（Glance）：展示今日课程列表，跟随系统深浅色，点击打开应用，数据变更即时刷新。
- 液态玻璃背景：缓慢漂移的彩色光斑，所有玻璃卡片与导航栏实时采样模糊。
- 全局液态玻璃：根层录制壁纸作为 backdrop，课程块、设置页与各页卡片都通过 `LocalMochiBackdrop` 采样它，玻璃里能真正透出背景；课程块另有上缘折射亮线与抬起时的彩色辉光。玻璃强度调到「关闭」时全部回退纯色。

## 技术栈

| 层 | 选择 |
|---|---|
| 语言 | Kotlin 2.3 |
| UI | Jetpack Compose（BOM 2025.04）+ Mochi Compose 0.3.0 |
| 本地存储 | Room 2.8（KSP） |
| 状态 | Coroutines + Flow / StateFlow，ViewModel |
| 小组件 | Jetpack Glance 1.2 |
| 序列化 | kotlinx-serialization-json |
| minSdk / targetSdk / compileSdk | 26 / 36 / 36 |

## 构建

需要 JDK 21 与 Android SDK（platform 36、build-tools 36）。

```bash
# 本地有 Android SDK 时写入 local.properties：
echo "sdk.dir=/path/to/android-sdk" > local.properties

./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

> 在受限网络环境下，Gradle 依赖解析需要代理。项目 `gradle.properties` 已预留
> `systemProp.http.proxyHost / systemProp.https.proxyHost` 配置位，按需填入即可。

## 工程结构

```
app/src/main/java/com/glass/timetable/
├── data/          Room 实体、DAO、仓库、备份模型、拾光 JSON 兼容、导入导出解析、默认数据
├── notify/        提醒调度（AlarmManager）、通知接收器、开机重排
├── widget/        Glance 桌面小组件
├── ui/
│   ├── components/  AnimatedBackground（动态光斑 / 自定义背景图）、EmptyState、DatePicker、ShareImage（课表图片分享）
│   ├── timetable/   周课表网格 + 周切换 Pager + 课程块绘制（CourseBlockSurface）+ 课程编辑器 + 长按拖动/拉伸
│   ├── today/       今日页
│   ├── tasks/       作业 / 考试
│   ├── stats/       统计 + 成绩入口
│   ├── grades/      成绩与 GPA
│   ├── settings/    设置 + 个性化（GridStyle 样式面板、颜色池、背景图）
│   └── theme/       主题（主题色、明暗模式、玻璃材质、减弱动效）
├── viewmodel/    TimetableViewModel
├── GlassApp.kt / MainActivity.kt
```

## 隐私与边界

- 全部数据本地存储；不建后端、不托管数据。
- 教务导入在系统 WebView 内登录学校教务站点，账号密码只提交给学校，应用不读取、不保存、不上传。
- 教务适配脚本来自 [ShiGuangSchedule/shiguang_warehouse](https://github.com/ShiGuangSchedule/shiguang_warehouse)（MIT），运行时可从 GitHub 拉取最新适配；无法直连时请自备网络环境。
- 仓库只放代码；个人课表数据不提交到 Git（`*.db`、`*.db-wal`、`*.db-shm`、`databases/` 均已忽略）。
- 运行期依赖全部为 Apache-2.0 或 MIT（JUnit 仅测试期使用，EPL-1.0），逐项列举见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。

## 许可证

本项目代码以 [MIT License](LICENSE) 发布，Copyright (c) 2026 119acc。

随包分发的第三方组件各自保留其原许可证（Apache-2.0 / MIT / EPL-1.0），全文与归属见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。提交 PR 即表示同意以 MIT 授权你的贡献。
