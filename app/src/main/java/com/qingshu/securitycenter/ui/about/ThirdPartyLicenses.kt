package com.qingshu.securitycenter.ui.about

/**
 * 第三方开源组件许可清单。
 *
 * ⚠️ 本文件由脚本生成，请勿手工维护：`python scripts/gen_licenses.py`
 * 新增 / 升级依赖后必须重新生成，否则 `--check` 校验会失败。
 *
 * 数据源为 `./gradlew :app:dependencies --configuration releaseRuntimeClasspath`
 * （即实际打进 release APK 的运行时类路径，含全部传递依赖），
 * 协议名取自各组件发布在 Maven 仓库中的 POM `<licenses>` 声明并归一化为 SPDX 短名。
 *
 * 生成口径：
 *  - 只收录 release 运行时依赖，不含 testImplementation / debugImplementation（如 ui-tooling）；
 *  - 不含项目自有模块（qup / udb AAR）与 Android 系统框架；
 *  - 不含 BOM（compose-bom、kotlinx-*-bom）等仅做版本约束、不产生代码的声明；
 *  - 同一库的平台变体（`-android` / `-jvm`）已合并为一条。
 */
internal object ThirdPartyLicenses {

    val sections: List<LicenseSection> = listOf(
        LicenseSection(
            title = "AndroidX / Jetpack",
            entries = listOf(
                LicenseEntry("activity", "androidx.activity", "1.13.0", "Apache-2.0", proprietary = false),
                LicenseEntry("activity-compose", "androidx.activity", "1.13.0", "Apache-2.0", proprietary = false),
                LicenseEntry("activity-ktx", "androidx.activity", "1.13.0", "Apache-2.0", proprietary = false),
                LicenseEntry("animation", "androidx.compose.animation", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("animation-core", "androidx.compose.animation", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("annotation", "androidx.annotation", "1.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("annotation-experimental", "androidx.annotation", "1.5.0", "Apache-2.0", proprietary = false),
                LicenseEntry("appcompat", "androidx.appcompat", "1.7.0", "Apache-2.0", proprietary = false),
                LicenseEntry("appcompat-resources", "androidx.appcompat", "1.7.0", "Apache-2.0", proprietary = false),
                LicenseEntry("autofill", "androidx.autofill", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("biometric", "androidx.biometric", "1.2.0-alpha05", "Apache-2.0", proprietary = false),
                LicenseEntry("camera-camera2", "androidx.camera", "1.6.2", "Apache-2.0", proprietary = false),
                LicenseEntry("camera-camera2-pipe", "androidx.camera", "1.6.2", "Apache-2.0", proprietary = false),
                LicenseEntry("camera-core", "androidx.camera", "1.6.2", "Apache-2.0 / BSD-3-Clause", proprietary = false),
                LicenseEntry("camera-lifecycle", "androidx.camera", "1.6.2", "Apache-2.0", proprietary = false),
                LicenseEntry("camera-video", "androidx.camera", "1.6.2", "Apache-2.0", proprietary = false),
                LicenseEntry("camera-view", "androidx.camera", "1.6.2", "Apache-2.0", proprietary = false),
                LicenseEntry("collection", "androidx.collection", "1.6.0", "Apache-2.0", proprietary = false),
                LicenseEntry("collection-ktx", "androidx.collection", "1.6.0", "Apache-2.0", proprietary = false),
                LicenseEntry("concurrent-futures", "androidx.concurrent", "1.1.0", "Apache-2.0", proprietary = false),
                LicenseEntry("concurrent-futures-ktx", "androidx.concurrent", "1.1.0", "Apache-2.0", proprietary = false),
                LicenseEntry("core", "androidx.core", "1.18.0", "Apache-2.0", proprietary = false),
                LicenseEntry("core-backported-fixes", "androidx.core", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("core-common", "androidx.arch.core", "2.2.0", "Apache-2.0", proprietary = false),
                LicenseEntry("core-ktx", "androidx.core", "1.18.0", "Apache-2.0", proprietary = false),
                LicenseEntry("core-runtime", "androidx.arch.core", "2.2.0", "Apache-2.0", proprietary = false),
                LicenseEntry("core-splashscreen", "androidx.core", "1.0.1", "Apache-2.0", proprietary = false),
                LicenseEntry("core-viewtree", "androidx.core", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("cursoradapter", "androidx.cursoradapter", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("customview", "androidx.customview", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("customview-poolingcontainer", "androidx.customview", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("datastore", "androidx.datastore", "1.1.1", "Apache-2.0", proprietary = false),
                LicenseEntry("datastore-core", "androidx.datastore", "1.1.1", "Apache-2.0", proprietary = false),
                LicenseEntry("datastore-core-okio", "androidx.datastore", "1.1.1", "Apache-2.0", proprietary = false),
                LicenseEntry("datastore-preferences", "androidx.datastore", "1.1.1", "Apache-2.0", proprietary = false),
                LicenseEntry("datastore-preferences-core", "androidx.datastore", "1.1.1", "Apache-2.0", proprietary = false),
                LicenseEntry("documentfile", "androidx.documentfile", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("drawerlayout", "androidx.drawerlayout", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("dynamicanimation", "androidx.dynamicanimation", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("emoji2", "androidx.emoji2", "1.4.0", "Apache-2.0", proprietary = false),
                LicenseEntry("emoji2-views-helper", "androidx.emoji2", "1.4.0", "Apache-2.0", proprietary = false),
                LicenseEntry("exifinterface", "androidx.exifinterface", "1.4.2", "Apache-2.0", proprietary = false),
                LicenseEntry("featurecombinationquery", "androidx.camera.featurecombinationquery", "1.6.2", "Apache-2.0", proprietary = false),
                LicenseEntry("foundation", "androidx.compose.foundation", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("foundation-layout", "androidx.compose.foundation", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("fragment", "androidx.fragment", "1.9.0", "Apache-2.0", proprietary = false),
                LicenseEntry("graphics-path", "androidx.graphics", "1.0.1", "Apache-2.0", proprietary = false),
                LicenseEntry("interpolator", "androidx.interpolator", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("legacy-support-core-utils", "androidx.legacy", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-common", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-common-java8", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-livedata", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-livedata-core", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-livedata-core-ktx", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-process", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-runtime", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-runtime-compose", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-runtime-ktx", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-service", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-viewmodel", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-viewmodel-compose", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-viewmodel-ktx", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("lifecycle-viewmodel-savedstate", "androidx.lifecycle", "2.10.0", "Apache-2.0", proprietary = false),
                LicenseEntry("loader", "androidx.loader", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("localbroadcastmanager", "androidx.localbroadcastmanager", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("material-ripple", "androidx.compose.material", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("material3", "androidx.compose.material3", "1.4.0", "Apache-2.0", proprietary = false),
                LicenseEntry("media3-common", "androidx.media3", "1.9.0", "Apache-2.0", proprietary = false),
                LicenseEntry("media3-container", "androidx.media3", "1.9.0", "Apache-2.0", proprietary = false),
                LicenseEntry("media3-muxer", "androidx.media3", "1.9.0", "Apache-2.0", proprietary = false),
                LicenseEntry("navigation-common", "androidx.navigation", "2.9.8", "Apache-2.0", proprietary = false),
                LicenseEntry("navigation-compose", "androidx.navigation", "2.9.8", "Apache-2.0", proprietary = false),
                LicenseEntry("navigation-runtime", "androidx.navigation", "2.9.8", "Apache-2.0", proprietary = false),
                LicenseEntry("navigationevent", "androidx.navigationevent", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("navigationevent-compose", "androidx.navigationevent", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("print", "androidx.print", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("profileinstaller", "androidx.profileinstaller", "1.4.0", "Apache-2.0", proprietary = false),
                LicenseEntry("resourceinspection-annotation", "androidx.resourceinspection", "1.0.1", "Apache-2.0", proprietary = false),
                LicenseEntry("room-common", "androidx.room", "2.8.5", "Apache-2.0", proprietary = false),
                LicenseEntry("room-ktx", "androidx.room", "2.8.5", "Apache-2.0", proprietary = false),
                LicenseEntry("room-runtime", "androidx.room", "2.8.5", "Apache-2.0", proprietary = false),
                LicenseEntry("runtime", "androidx.compose.runtime", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("runtime-annotation", "androidx.compose.runtime", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("runtime-retain", "androidx.compose.runtime", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("runtime-saveable", "androidx.compose.runtime", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("savedstate", "androidx.savedstate", "1.4.0", "Apache-2.0", proprietary = false),
                LicenseEntry("savedstate-compose", "androidx.savedstate", "1.4.0", "Apache-2.0", proprietary = false),
                LicenseEntry("savedstate-ktx", "androidx.savedstate", "1.4.0", "Apache-2.0", proprietary = false),
                LicenseEntry("sqlite", "androidx.sqlite", "2.6.2", "Apache-2.0", proprietary = false),
                LicenseEntry("sqlite-framework", "androidx.sqlite", "2.6.2", "Apache-2.0", proprietary = false),
                LicenseEntry("startup-runtime", "androidx.startup", "1.1.1", "Apache-2.0", proprietary = false),
                LicenseEntry("tracing", "androidx.tracing", "2.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("tracing-ktx", "androidx.tracing", "2.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("transition", "androidx.transition", "1.6.0", "Apache-2.0", proprietary = false),
                LicenseEntry("ui", "androidx.compose.ui", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("ui-geometry", "androidx.compose.ui", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("ui-graphics", "androidx.compose.ui", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("ui-text", "androidx.compose.ui", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("ui-tooling-preview", "androidx.compose.ui", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("ui-unit", "androidx.compose.ui", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("ui-util", "androidx.compose.ui", "1.11.3", "Apache-2.0", proprietary = false),
                LicenseEntry("vectordrawable", "androidx.vectordrawable", "1.1.0", "Apache-2.0", proprietary = false),
                LicenseEntry("vectordrawable-animated", "androidx.vectordrawable", "1.1.0", "Apache-2.0", proprietary = false),
                LicenseEntry("versionedparcelable", "androidx.versionedparcelable", "1.1.1", "Apache-2.0", proprietary = false),
                LicenseEntry("viewfinder-core", "androidx.camera.viewfinder", "1.5.1", "Apache-2.0", proprietary = false),
                LicenseEntry("viewpager", "androidx.viewpager", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("window", "androidx.window", "1.5.0", "Apache-2.0", proprietary = false),
                LicenseEntry("window-core", "androidx.window", "1.5.0", "Apache-2.0", proprietary = false),
                LicenseEntry("work-runtime", "androidx.work", "2.9.1", "Apache-2.0", proprietary = false),
                LicenseEntry("work-runtime-ktx", "androidx.work", "2.9.1", "Apache-2.0", proprietary = false),
            )
        ),
        LicenseSection(
            title = "Kotlin 语言与官方库",
            entries = listOf(
                LicenseEntry("annotations", "org.jetbrains", "23.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("atomicfu", "org.jetbrains.kotlinx", "0.28.0", "Apache-2.0", proprietary = false),
                LicenseEntry("kotlin-android-extensions-runtime", "org.jetbrains.kotlin", "1.9.22", "Apache-2.0", proprietary = false),
                LicenseEntry("kotlin-bom", "org.jetbrains.kotlin", "1.8.0", "Apache-2.0", proprietary = false),
                LicenseEntry("kotlin-parcelize-runtime", "org.jetbrains.kotlin", "1.9.22", "Apache-2.0", proprietary = false),
                LicenseEntry("kotlin-reflect", "org.jetbrains.kotlin", "1.8.21", "Apache-2.0", proprietary = false),
                LicenseEntry("kotlin-stdlib", "org.jetbrains.kotlin", "2.2.21", "Apache-2.0", proprietary = false),
                LicenseEntry("kotlin-stdlib-jdk7", "org.jetbrains.kotlin", "1.8.21", "Apache-2.0", proprietary = false),
                LicenseEntry("kotlin-stdlib-jdk8", "org.jetbrains.kotlin", "1.8.21", "Apache-2.0", proprietary = false),
                LicenseEntry("kotlinx-coroutines", "org.jetbrains.kotlinx", "1.11.0", "Apache-2.0", proprietary = false),
                LicenseEntry("kotlinx-coroutines-core", "org.jetbrains.kotlinx", "1.11.0", "Apache-2.0", proprietary = false),
                LicenseEntry("kotlinx-coroutines-play-services", "org.jetbrains.kotlinx", "1.11.0", "Apache-2.0", proprietary = false),
                LicenseEntry("kotlinx-serialization-core", "org.jetbrains.kotlinx", "1.7.3", "Apache-2.0", proprietary = false),
                LicenseEntry("kotlinx-serialization-json", "org.jetbrains.kotlinx", "1.7.3", "Apache-2.0", proprietary = false),
            )
        ),
        LicenseSection(
            title = "Compose 多平台运行时（JetBrains）",
            entries = listOf(
                LicenseEntry("material3", "org.jetbrains.compose.material3", "1.6.11", "Apache-2.0", proprietary = false),
                LicenseEntry("runtime", "org.jetbrains.compose.runtime", "1.9.0", "Apache-2.0", proprietary = false),
                LicenseEntry("ui", "org.jetbrains.compose.ui", "1.6.11", "Apache-2.0", proprietary = false),
            )
        ),
        LicenseSection(
            title = "网络与序列化（Square）",
            entries = listOf(
                LicenseEntry("converter-moshi", "com.squareup.retrofit2", "2.11.0", "Apache-2.0", proprietary = false),
                LicenseEntry("logging-interceptor", "com.squareup.okhttp3", "4.12.0", "Apache-2.0", proprietary = false),
                LicenseEntry("moshi", "com.squareup.moshi", "1.15.1", "Apache-2.0", proprietary = false),
                LicenseEntry("moshi-kotlin", "com.squareup.moshi", "1.15.1", "Apache-2.0", proprietary = false),
                LicenseEntry("okhttp", "com.squareup.okhttp3", "4.12.0", "Apache-2.0", proprietary = false),
                LicenseEntry("okio", "com.squareup.okio", "3.7.0", "Apache-2.0", proprietary = false),
                LicenseEntry("retrofit", "com.squareup.retrofit2", "2.11.0", "Apache-2.0", proprietary = false),
            )
        ),
        LicenseSection(
            title = "Google 服务与 ML Kit",
            entries = listOf(
                LicenseEntry("barcode-scanning", "com.google.mlkit", "17.3.0", "ML Kit 服务条款（专有）", proprietary = true),
                LicenseEntry("barcode-scanning-common", "com.google.mlkit", "17.0.0", "ML Kit 服务条款（专有）", proprietary = true),
                LicenseEntry("common", "com.google.mlkit", "18.11.0", "ML Kit 服务条款（专有）", proprietary = true),
                LicenseEntry("firebase-annotations", "com.google.firebase", "16.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("firebase-components", "com.google.firebase", "16.1.0", "Apache-2.0", proprietary = false),
                LicenseEntry("firebase-encoders", "com.google.firebase", "16.1.0", "Apache-2.0", proprietary = false),
                LicenseEntry("firebase-encoders-json", "com.google.firebase", "17.1.0", "Apache-2.0", proprietary = false),
                LicenseEntry("image", "com.google.android.odml", "1.0.0-beta1", "Android SDK License（专有）", proprietary = true),
                LicenseEntry("play-services-base", "com.google.android.gms", "18.5.0", "Android SDK License（专有）", proprietary = true),
                LicenseEntry("play-services-basement", "com.google.android.gms", "18.4.0", "Android SDK License（专有）", proprietary = true),
                LicenseEntry("play-services-mlkit-barcode-scanning", "com.google.android.gms", "18.3.1", "ML Kit 服务条款（专有）", proprietary = true),
                LicenseEntry("play-services-tasks", "com.google.android.gms", "18.2.0", "Android SDK License（专有）", proprietary = true),
                LicenseEntry("transport-api", "com.google.android.datatransport", "2.2.1", "Apache-2.0", proprietary = false),
                LicenseEntry("transport-backend-cct", "com.google.android.datatransport", "2.3.3", "Apache-2.0", proprietary = false),
                LicenseEntry("transport-runtime", "com.google.android.datatransport", "2.2.6", "Apache-2.0", proprietary = false),
                LicenseEntry("vision-common", "com.google.mlkit", "17.3.0", "ML Kit 服务条款（专有）", proprietary = true),
                LicenseEntry("vision-interfaces", "com.google.mlkit", "16.3.0", "ML Kit 服务条款（专有）", proprietary = true),
            )
        ),
        LicenseSection(
            title = "主题与配色",
            entries = listOf(
                LicenseEntry("colormath", "com.github.ajalt.colormath", "3.6.0", "MIT", proprietary = false),
                LicenseEntry("material-color-utilities", "com.materialkolor", "2.0.0", "MIT", proprietary = false),
                LicenseEntry("material-kolor", "com.materialkolor", "2.0.0", "MIT", proprietary = false),
            )
        ),
        LicenseSection(
            title = "数据库加密",
            entries = listOf(
                LicenseEntry("sqlcipher", "net.zetetic", "4.17.0", "BSD（Zetetic）", proprietary = false),
            )
        ),
        LicenseSection(
            title = "其他开源库",
            entries = listOf(
                LicenseEntry("auto-value-annotations", "com.google.auto.value", "1.6.3", "Apache-2.0", proprietary = false),
                LicenseEntry("checker-qual", "org.checkerframework", "3.43.0", "MIT", proprietary = false),
                LicenseEntry("dagger", "com.google.dagger", "2.59", "Apache-2.0", proprietary = false),
                LicenseEntry("error_prone_annotations", "com.google.errorprone", "2.28.0", "Apache-2.0", proprietary = false),
                LicenseEntry("failureaccess", "com.google.guava", "1.0.2", "Apache-2.0", proprietary = false),
                LicenseEntry("guava", "com.google.guava", "33.3.1-android", "Apache-2.0", proprietary = false),
                LicenseEntry("j2objc-annotations", "com.google.j2objc", "3.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("jakarta.inject-api", "jakarta.inject", "2.0.1", "Apache-2.0", proprietary = false),
                LicenseEntry("javax.inject", "javax.inject", "1", "Apache-2.0", proprietary = false),
                LicenseEntry("jspecify", "org.jspecify", "1.0.0", "Apache-2.0", proprietary = false),
                LicenseEntry("jsr305", "com.google.code.findbugs", "3.0.2", "Apache-2.0", proprietary = false),
                LicenseEntry("listenablefuture", "com.google.guava", "9999.0-empty-to-avoid-conflict-with-guava", "Apache-2.0", proprietary = false),
                LicenseEntry("poko-annotations", "dev.drewhamilton.poko", "0.17.1", "Apache-2.0", proprietary = false),
            )
        ),
    )

    /** 清单条目总数（按合并平台变体后计）。 */
    val totalCount: Int get() = sections.sumOf { it.entries.size }
}

/** 一个分组（按组件来源划分）下的许可条目集合。 */
internal data class LicenseSection(
    val title: String,
    val entries: List<LicenseEntry>
)

/**
 * 一个第三方组件的许可信息。
 *
 * @param name 库名（Maven artifactId，平台变体后缀已去除）
 * @param group Maven groupId
 * @param version 实际解析到的版本
 * @param license 归一化后的协议名，如 Apache-2.0 / MIT / BSD
 * @param proprietary 是否为非开源的专有组件（如 Google Play 服务、ML Kit）
 */
internal data class LicenseEntry(
    val name: String,
    val group: String,
    val version: String,
    val license: String,
    val proprietary: Boolean = false
)
