plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

/**
 * Mochi Compose 的本地 fork（上游 0.3.0，Apache-2.0）。
 *
 * 只为一个目的：上游把「清晰玻璃（clear）」的渲染通道铺全了 —— 着色器里有 uCapOn 取样夹紧、
 * 有 HighlightClear 高光矩阵、clear 玻璃还特意不参与滚动降采样 —— 但 0.3.0 里没有任何一处
 * 构造 clear = true 的配方，MochiGlassStyle 也只暴露 Regular(8pt) / Thick(16pt) 两档磨砂。
 * 公开 API 调不出「背景清晰、只留折射和边光」的玻璃，所以把源码拉进来补一个 Clear 样式。
 *
 * 除这一处外不改上游代码，便于将来对回上游版本。
 */
android {
    namespace = "ui.feice.mochi"
    compileSdk = 36

    defaultConfig {
        minSdk = 23
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
        )
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.04.01")
    api(composeBom)

    // 库里公开 API 的签名用到这些类型，必须是 api：用 implementation 的话，
    // app 模块拿到 MochiGlass / Backdrop 时会因为看不到基类型而编译失败。
    api("androidx.compose.ui:ui")
    api("androidx.compose.ui:ui-graphics")
    api("androidx.compose.foundation:foundation")
    api("io.github.kyant0:capsule:2.1.3")
    api("io.github.kyant0:backdrop:1.0.6")
    api("org.jetbrains.kotlinx:kotlinx-collections-immutable:0.5.2")
    api("com.materialkolor:material-color-utilities:4.1.1")
    api("androidx.activity:activity-compose:1.10.1")
}
