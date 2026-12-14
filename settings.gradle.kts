pluginManagement {
    repositories {
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/central")
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/central")
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}

rootProject.name = "glass-timetable"
include(":app")

// Mochi Compose 的修改版：上游 0.3.0 没暴露「清晰玻璃」档位，源码里通道却是齐的，
// 仓库内置一份并补上 Clear 样式（见 mochi-compose/build.gradle.kts 与 mochi-compose/NOTICE）。
include(":mochi-compose")
