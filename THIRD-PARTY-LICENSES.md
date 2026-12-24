# 第三方开源组件许可清单

> 本文件由 `scripts/gen_licenses.py` 自动生成，请勿手工修改；
> 新增 / 升级依赖后请运行 `python scripts/gen_licenses.py` 重新生成。
>
> 本程序以 **Apache-2.0** 许可分发，完整文本见仓库根目录 `LICENSE`，归属声明见 `NOTICE`。
> 以下为 release 运行时所依赖的第三方组件及其协议（含全部传递依赖）。

## 许可类型统计

> 协议名称同时给出**英文（SPDX 标识）**与**中文译名**两栏，便于对照。

| 协议（英文 / SPDX） | 中文名称 | 性质 | 组件数 |
|---|---|---|---:|
| Apache-2.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 | 152 |
| MIT | MIT 许可证（MIT License） | 开源 | 4 |
| Apache-2.0 / BSD-3-Clause | 阿帕奇许可证 2.0 / BSD 三条款许可证（双协议） | 开源 | 1 |
| BSD（Zetetic） | BSD 许可证（Zetetic 版，SQLCipher 社区版） | 开源 | 1 |
| ML Kit 服务条款（专有） | ML Kit 服务条款（专有，Google） | 专有 | 6 |
| Android SDK License（专有） | Android SDK 许可（专有，Google） | 专有 | 4 |

> 共 168 个组件，其中 10 个为 Google 专有组件（按其服务条款分发，非开源许可）。

## 组件清单

### AndroidX / Jetpack

| 组件 | Maven 坐标 | 版本 | 协议（中文 / 英文） | 性质 |
|---|---|---|---|---|
| activity | androidx.activity | 1.13.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| activity-compose | androidx.activity | 1.13.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| activity-ktx | androidx.activity | 1.13.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| animation | androidx.compose.animation | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| animation-core | androidx.compose.animation | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| annotation | androidx.annotation | 1.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| annotation-experimental | androidx.annotation | 1.5.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| appcompat | androidx.appcompat | 1.7.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| appcompat-resources | androidx.appcompat | 1.7.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| autofill | androidx.autofill | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| biometric | androidx.biometric | 1.2.0-alpha05 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| camera-camera2 | androidx.camera | 1.6.2 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| camera-camera2-pipe | androidx.camera | 1.6.2 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| camera-core | androidx.camera | 1.6.2 | 阿帕奇许可证 2.0 / BSD 三条款许可证（双协议） | 开源 |
| camera-lifecycle | androidx.camera | 1.6.2 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| camera-video | androidx.camera | 1.6.2 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| camera-view | androidx.camera | 1.6.2 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| collection | androidx.collection | 1.6.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| collection-ktx | androidx.collection | 1.6.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| concurrent-futures | androidx.concurrent | 1.1.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| concurrent-futures-ktx | androidx.concurrent | 1.1.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| core | androidx.core | 1.18.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| core-backported-fixes | androidx.core | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| core-common | androidx.arch.core | 2.2.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| core-ktx | androidx.core | 1.18.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| core-runtime | androidx.arch.core | 2.2.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| core-splashscreen | androidx.core | 1.0.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| core-viewtree | androidx.core | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| cursoradapter | androidx.cursoradapter | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| customview | androidx.customview | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| customview-poolingcontainer | androidx.customview | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| datastore | androidx.datastore | 1.1.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| datastore-core | androidx.datastore | 1.1.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| datastore-core-okio | androidx.datastore | 1.1.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| datastore-preferences | androidx.datastore | 1.1.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| datastore-preferences-core | androidx.datastore | 1.1.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| documentfile | androidx.documentfile | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| drawerlayout | androidx.drawerlayout | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| dynamicanimation | androidx.dynamicanimation | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| emoji2 | androidx.emoji2 | 1.4.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| emoji2-views-helper | androidx.emoji2 | 1.4.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| exifinterface | androidx.exifinterface | 1.4.2 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| featurecombinationquery | androidx.camera.featurecombinationquery | 1.6.2 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| foundation | androidx.compose.foundation | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| foundation-layout | androidx.compose.foundation | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| fragment | androidx.fragment | 1.9.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| graphics-path | androidx.graphics | 1.0.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| interpolator | androidx.interpolator | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| legacy-support-core-utils | androidx.legacy | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-common | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-common-java8 | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-livedata | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-livedata-core | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-livedata-core-ktx | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-process | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-runtime | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-runtime-compose | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-runtime-ktx | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-service | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-viewmodel | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-viewmodel-compose | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-viewmodel-ktx | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| lifecycle-viewmodel-savedstate | androidx.lifecycle | 2.10.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| loader | androidx.loader | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| localbroadcastmanager | androidx.localbroadcastmanager | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| material-ripple | androidx.compose.material | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| material3 | androidx.compose.material3 | 1.4.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| media3-common | androidx.media3 | 1.9.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| media3-container | androidx.media3 | 1.9.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| media3-muxer | androidx.media3 | 1.9.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| navigation-common | androidx.navigation | 2.9.8 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| navigation-compose | androidx.navigation | 2.9.8 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| navigation-runtime | androidx.navigation | 2.9.8 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| navigationevent | androidx.navigationevent | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| navigationevent-compose | androidx.navigationevent | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| print | androidx.print | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| profileinstaller | androidx.profileinstaller | 1.4.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| resourceinspection-annotation | androidx.resourceinspection | 1.0.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| room-common | androidx.room | 2.8.5 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| room-ktx | androidx.room | 2.8.5 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| room-runtime | androidx.room | 2.8.5 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| runtime | androidx.compose.runtime | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| runtime-annotation | androidx.compose.runtime | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| runtime-retain | androidx.compose.runtime | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| runtime-saveable | androidx.compose.runtime | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| savedstate | androidx.savedstate | 1.4.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| savedstate-compose | androidx.savedstate | 1.4.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| savedstate-ktx | androidx.savedstate | 1.4.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| sqlite | androidx.sqlite | 2.6.2 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| sqlite-framework | androidx.sqlite | 2.6.2 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| startup-runtime | androidx.startup | 1.1.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| tracing | androidx.tracing | 2.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| tracing-ktx | androidx.tracing | 2.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| transition | androidx.transition | 1.6.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| ui | androidx.compose.ui | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| ui-geometry | androidx.compose.ui | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| ui-graphics | androidx.compose.ui | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| ui-text | androidx.compose.ui | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| ui-tooling-preview | androidx.compose.ui | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| ui-unit | androidx.compose.ui | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| ui-util | androidx.compose.ui | 1.11.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| vectordrawable | androidx.vectordrawable | 1.1.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| vectordrawable-animated | androidx.vectordrawable | 1.1.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| versionedparcelable | androidx.versionedparcelable | 1.1.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| viewfinder-core | androidx.camera.viewfinder | 1.5.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| viewpager | androidx.viewpager | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| window | androidx.window | 1.5.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| window-core | androidx.window | 1.5.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| work-runtime | androidx.work | 2.9.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| work-runtime-ktx | androidx.work | 2.9.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |

### Kotlin 语言与官方库

| 组件 | Maven 坐标 | 版本 | 协议（中文 / 英文） | 性质 |
|---|---|---|---|---|
| annotations | org.jetbrains | 23.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| atomicfu | org.jetbrains.kotlinx | 0.28.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| kotlin-android-extensions-runtime | org.jetbrains.kotlin | 1.9.22 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| kotlin-bom | org.jetbrains.kotlin | 1.8.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| kotlin-parcelize-runtime | org.jetbrains.kotlin | 1.9.22 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| kotlin-reflect | org.jetbrains.kotlin | 1.8.21 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| kotlin-stdlib | org.jetbrains.kotlin | 2.2.21 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| kotlin-stdlib-jdk7 | org.jetbrains.kotlin | 1.8.21 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| kotlin-stdlib-jdk8 | org.jetbrains.kotlin | 1.8.21 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| kotlinx-coroutines | org.jetbrains.kotlinx | 1.11.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| kotlinx-coroutines-core | org.jetbrains.kotlinx | 1.11.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| kotlinx-coroutines-play-services | org.jetbrains.kotlinx | 1.11.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| kotlinx-serialization-core | org.jetbrains.kotlinx | 1.7.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| kotlinx-serialization-json | org.jetbrains.kotlinx | 1.7.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |

### Compose 多平台运行时（JetBrains）

| 组件 | Maven 坐标 | 版本 | 协议（中文 / 英文） | 性质 |
|---|---|---|---|---|
| material3 | org.jetbrains.compose.material3 | 1.6.11 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| runtime | org.jetbrains.compose.runtime | 1.9.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| ui | org.jetbrains.compose.ui | 1.6.11 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |

### 网络与序列化（Square）

| 组件 | Maven 坐标 | 版本 | 协议（中文 / 英文） | 性质 |
|---|---|---|---|---|
| converter-moshi | com.squareup.retrofit2 | 2.11.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| logging-interceptor | com.squareup.okhttp3 | 4.12.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| moshi | com.squareup.moshi | 1.15.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| moshi-kotlin | com.squareup.moshi | 1.15.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| okhttp | com.squareup.okhttp3 | 4.12.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| okio | com.squareup.okio | 3.7.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| retrofit | com.squareup.retrofit2 | 2.11.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |

### Google 服务与 ML Kit

| 组件 | Maven 坐标 | 版本 | 协议（中文 / 英文） | 性质 |
|---|---|---|---|---|
| barcode-scanning | com.google.mlkit | 17.3.0 | ML Kit 服务条款（专有，Google） | 专有 |
| barcode-scanning-common | com.google.mlkit | 17.0.0 | ML Kit 服务条款（专有，Google） | 专有 |
| common | com.google.mlkit | 18.11.0 | ML Kit 服务条款（专有，Google） | 专有 |
| firebase-annotations | com.google.firebase | 16.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| firebase-components | com.google.firebase | 16.1.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| firebase-encoders | com.google.firebase | 16.1.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| firebase-encoders-json | com.google.firebase | 17.1.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| image | com.google.android.odml | 1.0.0-beta1 | Android SDK 许可（专有，Google） | 专有 |
| play-services-base | com.google.android.gms | 18.5.0 | Android SDK 许可（专有，Google） | 专有 |
| play-services-basement | com.google.android.gms | 18.4.0 | Android SDK 许可（专有，Google） | 专有 |
| play-services-mlkit-barcode-scanning | com.google.android.gms | 18.3.1 | ML Kit 服务条款（专有，Google） | 专有 |
| play-services-tasks | com.google.android.gms | 18.2.0 | Android SDK 许可（专有，Google） | 专有 |
| transport-api | com.google.android.datatransport | 2.2.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| transport-backend-cct | com.google.android.datatransport | 2.3.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| transport-runtime | com.google.android.datatransport | 2.2.6 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| vision-common | com.google.mlkit | 17.3.0 | ML Kit 服务条款（专有，Google） | 专有 |
| vision-interfaces | com.google.mlkit | 16.3.0 | ML Kit 服务条款（专有，Google） | 专有 |

### 主题与配色

| 组件 | Maven 坐标 | 版本 | 协议（中文 / 英文） | 性质 |
|---|---|---|---|---|
| colormath | com.github.ajalt.colormath | 3.6.0 | MIT 许可证（MIT License） | 开源 |
| material-color-utilities | com.materialkolor | 2.0.0 | MIT 许可证（MIT License） | 开源 |
| material-kolor | com.materialkolor | 2.0.0 | MIT 许可证（MIT License） | 开源 |

### 数据库加密

| 组件 | Maven 坐标 | 版本 | 协议（中文 / 英文） | 性质 |
|---|---|---|---|---|
| sqlcipher | net.zetetic | 4.17.0 | BSD 许可证（Zetetic 版，SQLCipher 社区版） | 开源 |

### 其他开源库

| 组件 | Maven 坐标 | 版本 | 协议（中文 / 英文） | 性质 |
|---|---|---|---|---|
| auto-value-annotations | com.google.auto.value | 1.6.3 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| checker-qual | org.checkerframework | 3.43.0 | MIT 许可证（MIT License） | 开源 |
| dagger | com.google.dagger | 2.59 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| error_prone_annotations | com.google.errorprone | 2.28.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| failureaccess | com.google.guava | 1.0.2 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| guava | com.google.guava | 33.3.1-android | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| j2objc-annotations | com.google.j2objc | 3.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| jakarta.inject-api | jakarta.inject | 2.0.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| javax.inject | javax.inject | 1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| jspecify | org.jspecify | 1.0.0 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| jsr305 | com.google.code.findbugs | 3.0.2 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| listenablefuture | com.google.guava | 9999.0-empty-to-avoid-conflict-with-guava | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |
| poko-annotations | dev.drewhamilton.poko | 0.17.1 | 阿帕奇许可证 2.0（Apache License 2.0） | 开源 |

## 完整协议文本

各协议完整文本随 APK 分发于 `app/src/main/assets/THIRD_PARTY_LICENSES.txt`，
也可在应用内「设置 → 关于 → 开源许可 → 查看完整协议文本」离线查阅。
