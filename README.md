# Glass Timetable · 液态玻璃课程表

安卓课程表 App。Jetpack Compose + 液态玻璃 UI，本地优先，无账号、无广告、不联后台。

**[下载 APK](https://github.com/119acc/glass-timetable/releases/latest)** · [MIT 许可](LICENSE) · [第三方归属](THIRD-PARTY-NOTICES.md)

## 功能

- 周课表网格，单双周 / 周次范围 / 额外周次，左右滑动切周，今日高亮
- 长按拖动：拖整块改星期与节次，拖上下握把改起止节，冲突实时提示
- 单周停课 / 单周调课，只影响当周，今日页、小组件、提醒同步
- 液态玻璃：卡片实时采样壁纸，课程块有上缘折射高光与抬起辉光
- 课程块三行同字号（课名 / 地点 / 教师），地点再长也不省略
- 12 组颜色池、尺寸、边框三态、对齐、背景图可调，改一项即时生效
- 今日、作业 / 考试、统计与 GPA
- 备份恢复、CSV 导入、ICS 导出、课表导图片、兼容拾光 JSON、教务一键导入
- 上课与作业提醒、桌面小组件
- 设置里手动「检查更新」，不后台联网

## 技术栈

Kotlin 2.3 · Jetpack Compose（BOM 2025.04）+ [Mochi Compose](https://github.com/feice11/mochi-compose) 0.3.0 · Room 2.8 · Glance 1.2 · kotlinx-serialization

minSdk 26 / targetSdk 36

## 构建

需要 JDK 21 与 Android SDK（platform 36、build-tools 36）。

```bash
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
```

打公开版本包（版本号用参数覆盖，见下）：

```bash
./gradlew :app:assembleRelease -PversionNameOverride=1.0.0 -PversionCodeOverride=23
```

## 版本号

公开版本（tag / Release）和本地开发流水号分开计数，互不干扰：当前公开版 `v1.0.0`，源码默认 `1.10.0 / 23`。

## 隐私

- 数据全部存本机，不建后端、不托管、不上报。
- 只有两处联网：教务导入（WebView 里登录学校站点）、手动检查更新。
- 第三方组件均为 Apache-2.0 / MIT，逐项见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。与 Apple、拾光课程表均无隶属关系，未使用 Apple 素材。

## 许可证

[MIT](LICENSE) © 2026 119acc
