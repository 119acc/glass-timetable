# 第三方组件与许可声明

本项目自身代码以 **MIT** 许可发布（见 [LICENSE](LICENSE)）。下面按「随包分发的二进制依赖 / 图标 / 设计参照 / 商标」四类，逐项列出用到的东西、来源和许可证。

一句话结论：**没有 GPL / AGPL / 商业授权组件，没有复制粘贴的闭源代码，没有 Apple 素材。** 所有运行期依赖都是 Apache-2.0 或 MIT。

---

## 1. 运行期依赖（以 AAR 形式构建进 APK）

| 组件 | 版本 | 许可证 | 上游 |
|---|---|---|---|
| Mochi Compose（源码内置，[mochi-compose/](mochi-compose/)） | 上游 0.3.0 + 本项目修改 | Apache-2.0 | https://github.com/feice11/mochi-compose |
| Mochi Icons (`io.github.feice11:mochi-icons`) | 0.3.0 | Apache-2.0 | 同上（图标集见第 2 节） |
| Capsule (`io.github.kyant0:capsule`) | 2.1.3 | Apache-2.0 | https://github.com/Kyant0/Capsule |
| Backdrop (`io.github.kyant0:backdrop`) | 1.0.6 | Apache-2.0 | https://github.com/Kyant0/AndroidLiquidGlass |
| Shapes (`io.github.kyant0:shapes`) | 1.2.0 | Apache-2.0 | https://github.com/Kyant0/Capsule |
| AndroidX：Compose BOM / ui / foundation / material3 / material-icons-core | BOM 2025.04.01 | Apache-2.0 | https://developer.android.com/jetpack |
| AndroidX：Room（runtime / ktx / compiler） | 2.8.5 | Apache-2.0 | https://developer.android.com/jetpack/androidx/releases/room |
| AndroidX：Glance（appwidget / material3） | 1.2.0 | Apache-2.0 | https://developer.android.com/jetpack/androidx/releases/glance |
| AndroidX：core-ktx / activity-compose / lifecycle-* | 1.15.0 / 1.10.1 / 2.8.7 | Apache-2.0 | https://developer.android.com/jetpack |
| kotlinx-serialization-json | 1.13.0 | Apache-2.0 | https://github.com/Kotlin/kotlinx.serialization |
| kotlinx-collections-immutable | 0.5.2 | Apache-2.0 | https://github.com/Kotlin/kotlinx.collections.immutable |
| 6tail Lunar（`cn.6tail:lunar`） | 1.7.9 | MIT | https://github.com/6tail/lunar-java |
| JUnit 4（仅单元测试，不进 APK） | 4.13.2 | Eclipse Public License 1.0 | https://junit.org/junit4/ |

说明：`mochi-compose` 内部拼接了 Kyant0 的 Capsule / AndroidLiquidGlass 与 Cresto 的 overscroll 弹簧实现，这些上游同为 Apache-2.0，随 Mochi 一起以 Apache-2.0 分发。

**关于 `mochi-compose` 的修改（Apache-2.0 第 4 条声明）**：本仓库以源码形式内置 Mochi Compose 0.3.0（`mochi-compose/`），并相对上游做了两处修改：①新增 `MochiGlassStyle.Clear` 清晰玻璃档与 `MochiClearTuning` 可调参数（接上上游已有但未暴露的 clear 渲染通道，供「液态玻璃实验室」使用）；②转场取样策略（开头约 90ms 冻结取样、其后按帧重采；取样层先铺不透明底色；移除快照烘焙路径）。逐条改动与对应文件写在 [mochi-compose/NOTICE](mochi-compose/NOTICE)，许可证全文见 [mochi-compose/LICENSE](mochi-compose/LICENSE)。除此之外的文件与上游 0.3.0 一致，上游版权归 feice11 所有。

**关于 `cn.6tail:lunar`（日历页的历法来源）**：本项目日历页的农历日期、二十四节气、传统节日（春节 / 除夕 / 端午 / 七夕 / 中秋 / 重阳 / 腊八 / 小年等），以及月历格子里那行小字，全部由这个库计算得出。它是纯 Java 实现、不依赖 Android、不联网、不内置年表，按天文历法推算，任意年份都能算（所以不需要每年更新节日表）。本项目只调用它的日期换算与命名接口（`Solar` / `Lunar`），没有修改其源码；库以 MIT 分发，版权归原作者 6tail 所有。

## 2. 图标：Ionicons 8.1.0（MIT）

`mochi-icons` 以矢量表形式分发 Ionicons 图标集，许可证为 MIT：

```
The MIT License (MIT)

Copyright (c) 2015-present Ionic (http://ionic.io/)

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in
all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
THE SOFTWARE.
```

## 3. 设计参照与格式兼容（未整段复制上游源码）

| 上游 | 许可证 | 本项目用到什么 |
|---|---|---|
| [ShiGuangSchedule/shiguangschedule](https://github.com/ShiGuangSchedule/shiguangschedule)（拾光课程表） | Apache-2.0 | **样式体系与数据格式的参照**：`GridStyle` 的字段划分、颜色池 + 课程存颜色下标的方案、课程块「无 / 实线 / 虚线」三态边框、周课表网格的排版思路。均为本项目用 Kotlin 重新实现，`app/build.gradle.kts` 不依赖其任何产物。 |
| [ShiGuangSchedule/shiguang_warehouse](https://github.com/ShiGuangSchedule/shiguang_warehouse) | MIT | **不打包、不分发**：教务适配脚本在用户点击时可从上游仓库拉取（jsDelivr / GitHub），在系统 WebView 内执行。脚本版权归上游各脚本作者所有。 |

关于 Apache-2.0 的第 4 条（保留声明 / 标注修改）：本项目未从上游整文件复制源码；若后续贡献者引入与上游一致的实现片段，**必须**在该文件头保留原始版权声明、注明「modified from …」并附 Apache-2.0 全文（本仓库已附：[licenses/Apache-2.0.txt](licenses/Apache-2.0.txt)）。

## 4. 商标与免责

- 本项目与 **Apple Inc. 无关**。「Liquid Glass / 液态玻璃」在这里只描述一种视觉风格（实时背景采样、折射高光、弹簧动效）。项目**未使用** Apple 的任何素材、字体、SF Symbols 或系统镜像，所有玻璃、圆角、动效都是 Compose 里自己画的。
- 本项目与 **拾光课程表（ShiGuangSchedule）无隶属关系**，仅为 JSON 格式兼容与样式思路参照，不代表其立场，也未获得其背书。
- 教务系统导入在**你自己设备的 WebView** 内登录学校站点，账号密码只提交给学校服务器，应用不读取、不保存、不上传。第三方适配脚本的行为由上游负责，使用前请确认符合你所在学校的使用条款。
- 项目按 MIT 分发，不提供任何担保；因使用本软件导致的课表错误、漏课等后果由使用者自行承担。

## 5. 许可证全文在哪

| 许可证 | 位置 |
|---|---|
| MIT（本项目代码） | [LICENSE](LICENSE) |
| Apache-2.0（Mochi / Kyant0 / AndroidX / kotlinx 及本节提到的上游） | [licenses/Apache-2.0.txt](licenses/Apache-2.0.txt) |
| MIT（Ionicons、shiguang_warehouse、6tail Lunar） | 本文第 2 节；shiguang_warehouse 与 6tail lunar 的全文见各自[仓库](https://github.com/ShiGuangSchedule/shiguang_warehouse/blob/main/LICENSE) / [LICENSE](https://github.com/6tail/lunar-java/blob/master/LICENSE) |
| EPL-1.0（JUnit，仅测试） | https://www.eclipse.org/legal/epl-v10.html |
