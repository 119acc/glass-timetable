// Top-level build file — Glass Timetable
// Toolchain aligned with Mochi Compose 0.3.0 (AGP 8.13 / Kotlin 2.3 / Compose BOM 2025.04).
plugins {
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.3.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.0" apply false
    id("com.google.devtools.ksp") version "2.3.0" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.3.0" apply false
}

/**
 * 把 Maven 上的 mochi-compose 换成仓库里的本地 fork。
 *
 * `mochi-icons` 的 AAR 自己声明了 `io.github.feice11:mochi-compose:0.3.0` 依赖；不替换的话，
 * 本地 module 与 Maven 那份会同时进 classpath —— 同一个 `ui.feice.mochi.*` 类出现两份，
 * 编译期报重复类、运行期可能干脆拿到旧实现。这里统一重定向到 :mochi-compose。
 */
allprojects {
    configurations.all {
        resolutionStrategy.dependencySubstitution {
            substitute(module("io.github.feice11:mochi-compose"))
                .using(project(":mochi-compose"))
                .because("本地 fork 补了 Clear（清晰玻璃）样式，见 mochi-compose/build.gradle.kts")
        }
    }
}
