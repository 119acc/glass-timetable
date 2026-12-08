# Glass Timetable

个人安卓课程表 App：Jetpack Compose + 液态玻璃 UI，本地优先，无广告、无账号体系。

## 当前阶段：Stage 0 骨架（scaffold）

- 纯 Android（minSdk 26 / Android 8.0），Kotlin + Jetpack Compose + Material 3。
- 已搭好 Gradle 工程、主题、周网格示例页、玻璃卡片示例。
- 本阶段只验证 UI 骨架、玻璃效果方案和网格布局；业务数据库、提醒、小组件在后续阶段接入。

## 计划分期

- **Stage 0**：玻璃主题 + 动效 + 周网格技术验证 Demo。
- **Stage 1 MVP**：Room 本地课表、课程增删改、作息学期、JSON 备份、ICS 导出、提醒勿扰、首个小组件。
- **Stage 2**：Excel/CSV 导入、口令/二维码、作业任务、考试安排、日历写入、外观系统、补齐小组件。
- **Stage 3 可选**：教务适配、WebDAV 备份、学分进度、AI 转课表、打包发布。

## 技术选型

| 层 | 选择 |
|---|---|
| 语言 | Kotlin |
| UI | Jetpack Compose, Material 3 |
| 本地存储 | Room（Stage 1 接入） |
| 状态 | Coroutines + Flow, ViewModel |
| 玻璃材质 | 待定：Mochi Compose / LiquidGlass / backdrop / Liquid；Stage 0 做依赖与性能对比 |
| 小组件 | Jetpack Glance（Stage 1 接入） |

## 隐私与边界

- 一期全部本地存储；不建后端、不登录、不托管教务账号密码。
- 仓库只放代码；个人课表数据不提交到 Git。
- GPL 参考项目只借鉴功能思路，不直接复制其源码；引入第三方库前核对 License。
