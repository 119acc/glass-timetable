# Glass Timetable · 液态玻璃课程表

个人安卓课程表 App：Jetpack Compose + **液态玻璃（Liquid Glass）UI**，iOS 26 风格动态特效，本地优先，无广告、无账号、无强制联网。

在成熟开源模块基础上拼接而成，不重复造轮子：

- **Mochi Compose 0.3.0**（`io.github.feice11:mochi-compose`）— 专为 iOS 26 风格打造的 Compose 设计系统：AGSL 液态玻璃、实时背景采样毛玻璃、弹簧动效、G2 圆角、超大标题导航。
- 上游拼接的成熟模块：Kyant0/Capsule（G2 形状）、Kyant0/AndroidLiquidGlass（backdrop 捕获）、Cresto（overscroll 弹簧）。
- **Room 2.8** 本地持久化、**Jetpack Glance 1.2** 桌面小组件、**kotlinx-serialization** JSON 备份。

## 功能

### 课表
- 周课表网格视图：按星期 × 节次排布，支持单双周、周次范围、额外周次。
- 课程增删改：课程名、教师、教室、星期、起止节次、单双周、周次范围、备注、颜色、学分。
- 周次切换（上一周 / 下一周 / 回到本周），今日高亮。
- 作息节次与学期设置（起始日期、总周数、自动计算当前周）。

### 今日 / 任务 / 统计
- **今日**：今日课程（已结束 / 进行中 / 待上 状态高亮）、今日截止作业、近期考试。
- **任务**：作业（标题、关联课程、截止时间、备注、优先级、完成勾选）与考试（课程、教室、日期、起止时间、备注）管理。
- **统计**：总学分、课程门数、本周课时、作业完成数、考试数，附星期课时分布柱状图。

### 数据导入导出
- 本地 JSON 备份 / 恢复（课程、作业、考试、学期、节次），通过系统分享面板导出。
- CSV / TSV 课程批量导入（粘贴文本）。
- 教务系统表格解析导入（复制 HTML / 文本表格内容粘贴，自动识别列）。
- ICS 日历文件导出（课程按周展开 + 考试），通过系统分享发送。

### 外观与提醒
- 6 种主题色种子 + 玻璃强度调节 + 减弱动态效果开关。
- 上课 / 作业截止提醒：`AlarmManager` 精确闹钟，开机后自动重排，提醒提前量可调。
- 桌面小组件（Glance）：展示今日课程列表，数据变更即时刷新。
- 液态玻璃背景：缓慢漂移的彩色光斑，所有玻璃卡片与导航栏实时采样模糊。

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

需要 JDK 17 与 Android SDK（platform 36、build-tools 36）。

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
├── data/          Room 实体、DAO、仓库、备份模型、导入导出解析、默认数据
├── notify/        提醒调度（AlarmManager）、通知接收器、开机重排
├── widget/        Glance 桌面小组件
├── ui/
│   ├── components/  AnimatedBackground（动态光斑）、EmptyState、DatePicker
│   ├── timetable/   周课表网格 + 课程编辑器
│   ├── today/       今日页
│   ├── tasks/       作业 / 考试
│   ├── stats/       统计
│   ├── settings/    设置
│   └── theme/       主题（主题色、玻璃材质、减弱动效）
├── viewmodel/    TimetableViewModel
├── GlassApp.kt / MainActivity.kt
```

## 隐私与边界

- 全部数据本地存储；不建后端、不登录、不托管教务账号密码。
- 仓库只放代码；个人课表数据不提交到 Git（`databases/`、`*.db` 已忽略）。
- 第三方库均为 Apache-2.0 / 兼容许可证。
