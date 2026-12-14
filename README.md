# Glass Timetable · 液态玻璃课程表

安卓课程表 App。Jetpack Compose + 液态玻璃 UI，本地优先，无账号、无广告、不联后台。

**[下载 APK](https://github.com/119acc/glass-timetable/releases/latest)** · [MIT 许可](LICENSE) · [第三方归属](THIRD-PARTY-NOTICES.md)

## 功能

- 周课表网格，单双周 / 周次范围 / 额外周次，左右滑动切周，今日高亮
- 长按拖动：拖整块改星期与节次，拖上下握把改起止节，冲突实时提示
- 单周停课 / 单周调课，也能按周段批量停课，只影响对应周次，小组件、提醒同步
- 液态玻璃三档：关 / 清晰 / 磨砂；清晰档可在「液态玻璃实验室」里用 5 套材质预设 + 7 个滑杆调折射、厚度、边光、色散、中心透镜、光源方向、按压涟漪，带实时预览玻璃
- 课程块有上缘折射高光与抬起辉光；转场中玻璃按帧实时取样
- 背景：7 种按主题色推导的形态样式（纯色 / 柔光 / 波纹 / 格栅 / 点阵 / 水波 / 星芒），也可选一张图铺满全屏
- 课程块三行同字号（课名 / 地点 / 教师），地点再长也不省略
- 12 组颜色池、尺寸、边框三态、对齐、背景图可调，改一项即时生效
- 作业 / 考试（逾期作业单独分组）、统计与 GPA（标准 4.0 / 五分制 / 4.3 制）
- 全局搜索：一次搜课程、作业、考试、日程、成绩
- 课表页「下一节课」卡片：显示下一节是什么课、几点、还有多久
- 日历页：月历带农历、节气与传统节日，「日程 / 节日 · 节气」两页签，点哪天都从那天开始
- 自定义日程与倒计时：未来 60 天的节日、节气、作业、考试、日程
- 备份恢复（含每天自动备份，留最近 5 份）、CSV 导入、ICS 导出、课表导图片、兼容拾光 JSON、教务一键导入
- 上课 / 作业 / 考试 / 日程四路独立提醒，各自设提前量，可发一条测试提醒；桌面小组件
- 设置里手动「检查更新」，多源并发查询，不后台联网、不轮询

## 开源模块

- [Mochi Compose](https://github.com/feice11/mochi-compose) 0.3.0 — Apache-2.0。本仓库以源码内置其修改版（`mochi-compose/`，补「清晰玻璃」档与转场实时取样，改动见 `mochi-compose/NOTICE`）；Mochi Icons 0.3.0 仍走 Maven（图标集为 Ionicons 8.1.0，MIT）
- [Capsule](https://github.com/Kyant0/Capsule) · [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) · Shapes — Apache-2.0（由 Mochi 拼接）
- AndroidX Compose / Room / Glance / Lifecycle · kotlinx-serialization — Apache-2.0
- [6tail Lunar](https://github.com/6tail/lunar-java) 1.7.9 — MIT，农历 / 节气 / 传统节日按天文历法实时推算，日历页的唯一来源
- [拾光课程表](https://github.com/ShiGuangSchedule/shiguangschedule) — Apache-2.0，仅样式与数据格式参照，本项目为 Kotlin 独立实现
- [拾光教务适配仓库](https://github.com/ShiGuangSchedule/shiguang_warehouse) — MIT，不打包，运行期按需拉取脚本

完整清单、许可证全文与商标说明见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。与 Apple、拾光课程表均无隶属关系，未使用 Apple 素材与字体。

## 技术栈

Kotlin 2.3 · Jetpack Compose（BOM 2025.04）+ 内置的 [Mochi Compose](https://github.com/feice11/mochi-compose) 修改版（0.3.0 基线）· Room 2.8 · Glance 1.2 · kotlinx-serialization · cn.6tail:lunar 1.7.9

minSdk 26 / targetSdk 36

## 构建

需要 JDK 21 与 Android SDK（platform 36、build-tools 36）。

```bash
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
```

打公开版本包（版本号用参数覆盖，见下）：

```bash
./gradlew :app:assembleRelease -PversionNameOverride=1.4.0 -PversionCodeOverride=28
```

## 版本号

公开版本（tag / Release）和源码默认的开发版本号分开计数，互不干扰：当前公开版 `v1.4.0`，源码默认 `1.10.3 / 26`。

用户看到的版本号只来自 Release 页；仓库里的 `1.10.x` 是开发过程中的计数，不对外。

## 隐私

- 数据全部存本机，不建后端、不托管、不上报。
- 只有两处联网：教务导入（WebView 里登录学校站点）、手动检查更新。
- 卸载即彻底清除，不留任何服务器端数据。

## 许可证

[MIT](LICENSE) © 2026 119acc
