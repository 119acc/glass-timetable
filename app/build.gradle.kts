import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("keystore.properties")
if (keystorePropertiesFile.exists()) {
    keystoreProperties.load(FileInputStream(keystorePropertiesFile))
}

android {
    namespace = "com.glass.timetable"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.glass.timetable"
        minSdk = 26
        targetSdk = 36
        // 打公开版本包时用 -PversionNameOverride=1.1.0 -PversionCodeOverride=24 覆盖，
        // 这样 APK 里显示公开版本号，而仓库里的默认值继续独立递增，互不干扰。
        versionCode = (project.findProperty("versionCodeOverride") as String?)?.toInt() ?: 26
        versionName = (project.findProperty("versionNameOverride") as String?) ?: "1.10.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    // Room 迁移测试要读导出的 schema json，把它们打进 androidTest 的 assets
    sourceSets {
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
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

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.04.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    // Mochi Compose — iOS 26 style: liquid glass (AGSL), spring motion, G2 corners.
    // Stitches mature OSS modules: Kyant0/Capsule (G2 shapes), Kyant0/AndroidLiquidGlass
    // (backdrop capture), Cresto (overscroll spring), WebGL liquid shader recipe.
    // 走仓库内置的 Mochi Compose 修改版（上游 0.3.0 + 补的 Clear 清晰玻璃样式），不再用 Maven 版。
    implementation(project(":mochi-compose"))
    implementation("io.github.feice11:mochi-icons:0.3.0")

    // 农历 / 节气 / 传统节日（纯 Java，无 Android 依赖，仅用 java.util.Date）。
    // 只做日期换算与取名字，不联网、不碰日历 UI。
    implementation("cn.6tail:lunar:1.7.9")

    // Room: local SQLite persistence
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // JSON serialization for local backup / restore + immutable collections
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-collections-immutable:0.5.2")

    // Home screen widget (Jetpack Glance)
    implementation("androidx.glance:glance-appwidget:1.2.0")
    implementation("androidx.glance:glance-material3:1.2.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")

    // 仪器测试（真机 / 模拟器）：Room 迁移 + UI 冒烟
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.room:room-testing:2.8.5")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation(composeBom)
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

/**
 * Compose 编译器配置。
 *
 * [stabilityConfigurationFile]：把 java.time 的值类型登记成 stable（见项目根的
 * `compose_stability.conf`）。不登记的话，任何带 LocalDate 参数的 composable 都会被判成
 * 「不可跳过」—— 日历页拖动时 35 个格子每帧重组，主要就是这一条造成的。
 *
 * [reportsDestination]：编译后生成 `*-composables.txt`，能直接看到每个 composable
 * 是不是 skippable / restartable，用来核对优化有没有真的生效。
 */
composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("compose_stability.conf"))
    reportsDestination = layout.buildDirectory.dir("compose_reports")
}
