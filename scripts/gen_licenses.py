#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""第三方开源许可清单：生成 + 校验（强制约束，见 README「依赖与开源许可」）。

约束：**新增 / 升级依赖必须同步更新许可清单**。本脚本是这条约束的执行者——
生成模式产出数据源，校验模式在清单与实际依赖不一致时以非零码退出。

输出文件：
    app/src/main/java/com/qingshu/securitycenter/ui/about/ThirdPartyLicenses.kt  # 应用内数据源
    app/src/main/assets/THIRD_PARTY_LICENSES.txt                                      # 随 APK 分发的完整协议文本
    THIRD-PARTY-LICENSES.md                                                            # 仓库根目录可读清单（与 LICENSE/NOTICE 配套）

用法（在 qsc 仓库根目录）：
    python scripts/gen_licenses.py                     # 生成：跑 Gradle 解析依赖 → 写出 Kotlin + 资产 + Markdown
    python scripts/gen_licenses.py --check             # 校验：清单是否与实际依赖一致（CI / 提交前）
    python scripts/gen_licenses.py --check --strict     # 校验，且"许可未解析"也算失败
    python scripts/gen_licenses.py --no-gradle          # 跳过 Gradle，复用上次导出的依赖树
    python scripts/gen_licenses.py --coords FILE        # 用外部坐标清单（供 Gradle 任务调用，避免嵌套 Gradle）

================================ 改动依赖时的完整流程 ================================
    1. 在 app/build.gradle.kts 里加 / 改依赖；
    2. 运行 python scripts/gen_licenses.py          → 清单自动跟上（新组件会被登记）；
    3. 若脚本报 [WARN] 某模块 POM 未声明许可，核对组件官网后补进下面的 MANUAL 表；
    4. 提交前跑一次 python scripts/gen_licenses.py --check --strict 必须为 0。

校验模式退出码：0 = 一致；2 = 清单与实际依赖不一致（漏跑生成）；3 = 存在未解析许可（需补 MANUAL）。
====================================================================================

流程：
    1. ./gradlew :app:dependencies --configuration releaseRuntimeClasspath
       取「实际打进 release APK 的运行时类路径」，含全部传递依赖。
    2. 解析依赖树：排除 `(c)` 约束项（只做版本约束、不是真实依赖边），
       合并同一库的平台变体（`-android` / `-jvm`），排除 BOM。
    3. 从 Gradle 本地缓存里各模块的 .pom 读 `<licenses>` 声明，归一化为 SPDX 短名；
       POM 未声明或声明不全的少数模块用 MANUAL 表补齐。
    4. 按来源分组，写出 Kotlin 数据源。
"""

import argparse
import glob
import os
import re
import subprocess
import sys
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parent.parent          # qsc/
OUT_FILE = (PROJECT_ROOT / "app/src/main/java/com/qingshu/securitycenter/ui/about"
            / "ThirdPartyLicenses.kt")
# 随 APK 分发的完整协议文本（满足 Apache-2.0 §4 / MIT / BSD 的署名与随附义务）。
# 由本脚本在生成模式一并写出，并在 --check 模式参与一致性比对，防止漂移。
ASSETS_FILE = PROJECT_ROOT / "app/src/main/assets" / "THIRD_PARTY_LICENSES.txt"
# 仓库根目录可读的第三方清单（与 LICENSE / NOTICE 配套，供源码浏览者直接查看）。
# 同样由本脚本生成并在 --check 模式参与比对，保证不漂移。
MARKDOWN_FILE = PROJECT_ROOT / "THIRD-PARTY-LICENSES.md"
DEPS_TXT = PROJECT_ROOT / "build" / "tmp" / "release_runtime_classpath.txt"
COORDS_TXT = PROJECT_ROOT / "build" / "tmp" / "release_runtime_coordinates.txt"
CONFIGURATION = "releaseRuntimeClasspath"

EXIT_OK = 0
EXIT_STALE = 2
EXIT_UNRESOLVED = 3

# 协议名归一化：POM 里写法五花八门，统一成 SPDX 短名
NORM = {
    "the apache software license, version 2.0": "Apache-2.0",
    "the apache license, version 2.0": "Apache-2.0",
    "apache license, version 2.0": "Apache-2.0",
    "apache 2.0": "Apache-2.0",
    "apache-2.0": "Apache-2.0",
    "the mit license": "MIT",
    "bsd license": "BSD",
    # Google 系专有组件：按服务条款分发，不是开源许可，统一标注「专有」
    "android software development kit license": "Android SDK License（专有）",
    "ml kit terms of service": "ML Kit 服务条款（专有）",
}

# 许可事实表（唯一事实源）：POM 解析失败或未声明时的权威兜底。
#
# 背景：本机 Gradle 缓存在多次 clean / 换镜像后可能只剩 .aar、不含 .pom/.module 元数据，
# 此时 pom_license() 对全部依赖返回空；若仅靠 POM，校验会随机大面积误报「未声明」。
# 本表固化为「已发布清单」中每个组件的许可（该清单本身源自 POM 可读时生成 + 逐条核对），
# 因此校验不再依赖本机缓存是否恰好下载了 POM——有无 POM 结果一致、可复现。
#
# 规则：group:artifact（artifact 已去 -android/-jvm 后缀，见 base_artifact）。
# 维护：新增 / 升级依赖后先跑生成脚本；若某组件 POM 读不到，按官网把许可补进本表。
# 注意：本表值必须带「专有」字样才会被标记为 proprietary=true（见 render）。
MANUAL = {
    "androidx.activity:activity": "Apache-2.0",
    "androidx.activity:activity-compose": "Apache-2.0",
    "androidx.activity:activity-ktx": "Apache-2.0",
    "androidx.annotation:annotation": "Apache-2.0",
    "androidx.annotation:annotation-experimental": "Apache-2.0",
    "androidx.appcompat:appcompat": "Apache-2.0",
    "androidx.appcompat:appcompat-resources": "Apache-2.0",
    "androidx.arch.core:core-common": "Apache-2.0",
    "androidx.arch.core:core-runtime": "Apache-2.0",
    "androidx.autofill:autofill": "Apache-2.0",
    "androidx.biometric:biometric": "Apache-2.0",
    "androidx.camera.featurecombinationquery:featurecombinationquery": "Apache-2.0",
    "androidx.camera.viewfinder:viewfinder-core": "Apache-2.0",
    "androidx.camera:camera-camera2": "Apache-2.0",
    "androidx.camera:camera-camera2-pipe": "Apache-2.0",
    "androidx.camera:camera-core": "Apache-2.0 / BSD-3-Clause",
    "androidx.camera:camera-lifecycle": "Apache-2.0",
    "androidx.camera:camera-video": "Apache-2.0",
    "androidx.camera:camera-view": "Apache-2.0",
    "androidx.collection:collection": "Apache-2.0",
    "androidx.collection:collection-ktx": "Apache-2.0",
    "androidx.compose.animation:animation": "Apache-2.0",
    "androidx.compose.animation:animation-core": "Apache-2.0",
    "androidx.compose.foundation:foundation": "Apache-2.0",
    "androidx.compose.foundation:foundation-layout": "Apache-2.0",
    "androidx.compose.material3:material3": "Apache-2.0",
    "androidx.compose.material:material-ripple": "Apache-2.0",
    "androidx.compose.runtime:runtime": "Apache-2.0",
    "androidx.compose.runtime:runtime-annotation": "Apache-2.0",
    "androidx.compose.runtime:runtime-retain": "Apache-2.0",
    "androidx.compose.runtime:runtime-saveable": "Apache-2.0",
    "androidx.compose.ui:ui": "Apache-2.0",
    "androidx.compose.ui:ui-geometry": "Apache-2.0",
    "androidx.compose.ui:ui-graphics": "Apache-2.0",
    "androidx.compose.ui:ui-text": "Apache-2.0",
    "androidx.compose.ui:ui-tooling-preview": "Apache-2.0",
    "androidx.compose.ui:ui-unit": "Apache-2.0",
    "androidx.compose.ui:ui-util": "Apache-2.0",
    "androidx.concurrent:concurrent-futures": "Apache-2.0",
    "androidx.concurrent:concurrent-futures-ktx": "Apache-2.0",
    "androidx.core:core": "Apache-2.0",
    "androidx.core:core-backported-fixes": "Apache-2.0",
    "androidx.core:core-ktx": "Apache-2.0",
    "androidx.core:core-viewtree": "Apache-2.0",
    "androidx.cursoradapter:cursoradapter": "Apache-2.0",
    "androidx.customview:customview": "Apache-2.0",
    "androidx.customview:customview-poolingcontainer": "Apache-2.0",
    "androidx.datastore:datastore": "Apache-2.0",
    "androidx.datastore:datastore-core": "Apache-2.0",
    "androidx.datastore:datastore-core-okio": "Apache-2.0",
    "androidx.datastore:datastore-preferences": "Apache-2.0",
    "androidx.datastore:datastore-preferences-core": "Apache-2.0",
    "androidx.documentfile:documentfile": "Apache-2.0",
    "androidx.drawerlayout:drawerlayout": "Apache-2.0",
    "androidx.dynamicanimation:dynamicanimation": "Apache-2.0",
    "androidx.emoji2:emoji2": "Apache-2.0",
    "androidx.emoji2:emoji2-views-helper": "Apache-2.0",
    "androidx.exifinterface:exifinterface": "Apache-2.0",
    "androidx.fragment:fragment": "Apache-2.0",
    "androidx.graphics:graphics-path": "Apache-2.0",
    "androidx.interpolator:interpolator": "Apache-2.0",
    "androidx.legacy:legacy-support-core-utils": "Apache-2.0",
    "androidx.lifecycle:lifecycle-common": "Apache-2.0",
    "androidx.lifecycle:lifecycle-common-java8": "Apache-2.0",
    "androidx.lifecycle:lifecycle-livedata": "Apache-2.0",
    "androidx.lifecycle:lifecycle-livedata-core": "Apache-2.0",
    "androidx.lifecycle:lifecycle-livedata-core-ktx": "Apache-2.0",
    "androidx.lifecycle:lifecycle-process": "Apache-2.0",
    "androidx.lifecycle:lifecycle-runtime": "Apache-2.0",
    "androidx.lifecycle:lifecycle-runtime-compose": "Apache-2.0",
    "androidx.lifecycle:lifecycle-runtime-ktx": "Apache-2.0",
    "androidx.lifecycle:lifecycle-service": "Apache-2.0",
    "androidx.lifecycle:lifecycle-viewmodel": "Apache-2.0",
    "androidx.lifecycle:lifecycle-viewmodel-compose": "Apache-2.0",
    "androidx.lifecycle:lifecycle-viewmodel-ktx": "Apache-2.0",
    "androidx.lifecycle:lifecycle-viewmodel-savedstate": "Apache-2.0",
    "androidx.loader:loader": "Apache-2.0",
    "androidx.localbroadcastmanager:localbroadcastmanager": "Apache-2.0",
    "androidx.media3:media3-common": "Apache-2.0",
    "androidx.media3:media3-container": "Apache-2.0",
    "androidx.media3:media3-muxer": "Apache-2.0",
    "androidx.navigation:navigation-common": "Apache-2.0",
    "androidx.navigation:navigation-compose": "Apache-2.0",
    "androidx.navigation:navigation-runtime": "Apache-2.0",
    "androidx.navigationevent:navigationevent": "Apache-2.0",
    "androidx.navigationevent:navigationevent-compose": "Apache-2.0",
    "androidx.print:print": "Apache-2.0",
    "androidx.profileinstaller:profileinstaller": "Apache-2.0",
    "androidx.resourceinspection:resourceinspection-annotation": "Apache-2.0",
    "androidx.room:room-common": "Apache-2.0",
    "androidx.room:room-ktx": "Apache-2.0",
    "androidx.room:room-runtime": "Apache-2.0",
    "androidx.savedstate:savedstate": "Apache-2.0",
    "androidx.savedstate:savedstate-compose": "Apache-2.0",
    "androidx.savedstate:savedstate-ktx": "Apache-2.0",
    "androidx.security:security-crypto": "Apache-2.0",
    "androidx.sqlite:sqlite": "Apache-2.0",
    "androidx.sqlite:sqlite-framework": "Apache-2.0",
    "androidx.startup:startup-runtime": "Apache-2.0",
    "androidx.tracing:tracing": "Apache-2.0",
    "androidx.tracing:tracing-ktx": "Apache-2.0",
    "androidx.transition:transition": "Apache-2.0",
    "androidx.vectordrawable:vectordrawable": "Apache-2.0",
    "androidx.vectordrawable:vectordrawable-animated": "Apache-2.0",
    "androidx.versionedparcelable:versionedparcelable": "Apache-2.0",
    "androidx.viewpager:viewpager": "Apache-2.0",
    "androidx.window:window": "Apache-2.0",
    "androidx.window:window-core": "Apache-2.0",
    "androidx.work:work-runtime": "Apache-2.0",
    "androidx.work:work-runtime-ktx": "Apache-2.0",
    "com.github.ajalt.colormath:colormath": "MIT",
    "com.google.android.datatransport:transport-api": "Apache-2.0",
    "com.google.android.datatransport:transport-backend-cct": "Apache-2.0",
    "com.google.android.datatransport:transport-runtime": "Apache-2.0",
    "com.google.android.gms:play-services-base": "Android SDK License（专有）",
    "com.google.android.gms:play-services-basement": "Android SDK License（专有）",
    "com.google.android.gms:play-services-mlkit-barcode-scanning": "ML Kit 服务条款（专有）",
    "com.google.android.gms:play-services-tasks": "Android SDK License（专有）",
    "com.google.android.odml:image": "Android SDK License（专有）",
    "com.google.auto.value:auto-value-annotations": "Apache-2.0",
    "com.google.code.findbugs:jsr305": "Apache-2.0",
    "com.google.code.gson:gson": "Apache-2.0",
    "com.google.crypto.tink:tink": "Apache-2.0",
    "com.google.dagger:dagger": "Apache-2.0",
    "com.google.errorprone:error_prone_annotations": "Apache-2.0",
    "com.google.firebase:firebase-annotations": "Apache-2.0",
    "com.google.firebase:firebase-components": "Apache-2.0",
    "com.google.firebase:firebase-encoders": "Apache-2.0",
    "com.google.firebase:firebase-encoders-json": "Apache-2.0",
    "com.google.guava:failureaccess": "Apache-2.0",
    "com.google.guava:guava": "Apache-2.0",
    "com.google.guava:listenablefuture": "Apache-2.0",
    "com.google.j2objc:j2objc-annotations": "Apache-2.0",
    "com.google.mlkit:barcode-scanning": "ML Kit 服务条款（专有）",
    "com.google.mlkit:barcode-scanning-common": "ML Kit 服务条款（专有）",
    "com.google.mlkit:common": "ML Kit 服务条款（专有）",
    "com.google.mlkit:vision-common": "ML Kit 服务条款（专有）",
    "com.google.mlkit:vision-interfaces": "ML Kit 服务条款（专有）",
    "com.materialkolor:material-color-utilities": "MIT",
    "com.materialkolor:material-kolor": "MIT",
    "com.squareup.moshi:moshi": "Apache-2.0",
    "com.squareup.moshi:moshi-kotlin": "Apache-2.0",
    "com.squareup.okhttp3:logging-interceptor": "Apache-2.0",
    "com.squareup.okhttp3:okhttp": "Apache-2.0",
    "com.squareup.okio:okio": "Apache-2.0",
    "com.squareup.retrofit2:converter-moshi": "Apache-2.0",
    "com.squareup.retrofit2:retrofit": "Apache-2.0",
    "dev.drewhamilton.poko:poko-annotations": "Apache-2.0",
    "jakarta.inject:jakarta.inject-api": "Apache-2.0",
    "javax.inject:javax.inject": "Apache-2.0",
    "net.zetetic:sqlcipher": "BSD（Zetetic）",
    "org.checkerframework:checker-qual": "MIT",
    "org.jetbrains.compose.material3:material3": "Apache-2.0",
    "org.jetbrains.compose.runtime:runtime": "Apache-2.0",
    "org.jetbrains.compose.ui:ui": "Apache-2.0",
    "org.jetbrains.kotlin:kotlin-android-extensions-runtime": "Apache-2.0",
    "org.jetbrains.kotlin:kotlin-bom": "Apache-2.0",
    "org.jetbrains.kotlin:kotlin-parcelize-runtime": "Apache-2.0",
    "org.jetbrains.kotlin:kotlin-reflect": "Apache-2.0",
    "org.jetbrains.kotlin:kotlin-stdlib": "Apache-2.0",
    "org.jetbrains.kotlin:kotlin-stdlib-jdk7": "Apache-2.0",
    "org.jetbrains.kotlin:kotlin-stdlib-jdk8": "Apache-2.0",
    "org.jetbrains.kotlinx:atomicfu": "Apache-2.0",
    "org.jetbrains.kotlinx:kotlinx-coroutines": "Apache-2.0",
    "org.jetbrains.kotlinx:kotlinx-coroutines-core": "Apache-2.0",
    "org.jetbrains.kotlinx:kotlinx-coroutines-play-services": "Apache-2.0",
    "org.jetbrains.kotlinx:kotlinx-serialization-core": "Apache-2.0",
    "org.jetbrains.kotlinx:kotlinx-serialization-json": "Apache-2.0",
    "org.jetbrains:annotations": "Apache-2.0",
    "org.jspecify:jspecify": "Apache-2.0",
}

# BOM 只做版本约束、不产生代码，不计入清单
BOMS = {
    "androidx.compose:compose-bom",
    "org.jetbrains.kotlinx:kotlinx-coroutines-bom",
    "org.jetbrains.kotlinx:kotlinx-serialization-bom",
}

# 分组顺序即页面展示顺序
ORDER = [
    "AndroidX / Jetpack",
    "Kotlin 语言与官方库",
    "Compose 多平台运行时（JetBrains）",
    "网络与序列化（Square）",
    "Google 服务与 ML Kit",
    "主题与配色",
    "数据库加密",
    "其他开源库",
]

COORD_RE = re.compile(
    r"---\s+([A-Za-z0-9_.\-]+):([A-Za-z0-9_.\-]+)"
    r"(?::([A-Za-z0-9_.\-+]+))?\s*(?:->\s*([A-Za-z0-9_.\-+]+))?"
)
# 反向解析已提交的数据源，用于校验模式比对
ENTRY_RE = re.compile(
    r'LicenseEntry\("([^"]*)",\s*"([^"]*)",\s*"([^"]*)",\s*"([^"]*)"'
)

UNRESOLVED = "未声明"

# 随 APK 内置的完整协议文本。键需与 normalize()/MANUAL 产出的协议名一致。
# 文本取自各协议官方发布版本（Apache-2.0 / MIT / BSD 标准原文）；专有组件只给
# 分发条款与官方链接，不内嵌长篇 ToS。改动前请核对官方原文，避免署名文本失真。
LICENSE_TEXTS = {
    "Apache-2.0": """\
Apache License
Version 2.0, January 2004
http://www.apache.org/licenses/

TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION

1. Definitions.
   "License" shall mean the terms and conditions for use, reproduction,
   and distribution as defined by Sections 1 through 9 of this document.
   "Licensor" shall mean the copyright owner or entity authorized by
   the copyright owner that is granting the License.
   "Legal Entity" shall mean the union of the acting entity and all
   other entities that control, are controlled by, or are under common
   control with that entity. For the purposes of this definition,
   "control" means (i) the power, direct or indirect, to cause the
   direction or management of such entity, whether by contract or
   otherwise, or (ii) ownership of fifty percent (50%) or more of the
   outstanding shares, or (iii) beneficial ownership of such entity.
   "You" (or "Your") shall mean an individual or Legal Entity
   exercising permissions granted by this License.
   "Source" form shall mean the preferred form for making modifications,
   including but not limited to software source code, documentation
   source, and configuration files.
   "Object" form shall mean any form resulting from mechanical
   transformation or translation of a Source form, including but
   not limited to compiled object code, generated documentation,
   and conversions to other media types.
   "Work" shall mean the work of authorship, whether in Source or
   Object form, made available under the License, as indicated by a
   copyright notice that is included in or attached to the work
   (an example is provided in the Appendix below).
   "Derivative Works" shall mean any work, whether in Source or Object
   form, that is based on (or derived from) the Work and for which the
   editorial revisions, annotations, elaborations, or other modifications
   represent, as a whole, an original work of authorship. For the purposes
   of this License, Derivative Works shall not include works that remain
   separable from, or merely link (or bind by name) to the interfaces of,
   the Work and Derivative Works thereof.
   "Contribution" shall mean any work of authorship, including
   the original version of the Work and any modifications or additions
   to that Work or Derivative Works thereof, that is intentionally
   submitted to Licensor for inclusion in the Work by the copyright owner
   or by an individual or Legal Entity authorized to submit on behalf of
   the copyright owner. For the purposes of this definition, "submitted"
   means any form of electronic, verbal, or written communication sent
   to the Licensor or its representatives, including but not limited to
   communication on electronic mailing lists, source code control systems,
   and issue tracking systems that are managed by, or on behalf of, the
   Licensor for the purpose of discussing and improving the Work, but
   excluding communication that is conspicuously marked or otherwise
   designated in writing by the copyright owner as "Not a Contribution."
   "Contributor" shall mean Licensor and any individual or Legal Entity
   on behalf of whom a Contribution has been received by Licensor and
   subsequently incorporated within the Work.

2. Grant of Copyright License. Subject to the terms and conditions of
   this License, each Contributor hereby grants to You a perpetual,
   worldwide, non-exclusive, no-charge, royalty-free, irrevocable
   copyright license to reproduce, prepare Derivative Works of,
   publicly display, publicly perform, sublicense, and distribute the
   Work and such Derivative Works in Source or Object form.

3. Grant of Patent License. Subject to the terms and conditions of
   this License, each Contributor hereby grants to You a perpetual,
   worldwide, non-exclusive, no-charge, royalty-free, irrevocable
   (except as stated in this section) patent license to make, have made,
   use, offer to sell, sell, import, and otherwise transfer the Work,
   where such license applies only to those patent claims licensable
   by such Contributor that are necessarily infringed by their
   Contribution(s) alone or by combination of their Contribution(s)
   with the Work to which such Contribution(s) was submitted. If You
   institute patent litigation against any entity (including a
   cross-claim or counterclaim in a lawsuit) alleging that the Work
   or a Contribution incorporated within the Work constitutes direct
   or contributory patent infringement, then any patent licenses
   granted to You under this License for that Work shall terminate
   as of the date such litigation is filed.

4. Redistribution. You may reproduce and distribute copies of the
   Work or Derivative Works thereof in any medium, with or without
   modifications, and in Source or Object form, provided that You
   meet the following conditions:
   (a) You must give any recipients of the Work or Derivative Works a
       copy of this License; and
   (b) You must cause any modified files to carry prominent notices
       stating that You changed the files; and
   (c) You must retain, in the Source form of any Derivative Works
       that You distribute, all copyright, patent, trademark, and
       attribution notices from the Source form of the Work,
       excluding those notices that do not pertain to any part of
       the Derivative Works; and
   (d) If the Work includes a "NOTICE" text file as part of its
       distribution, then any Derivative Works that You distribute must
       include a readable copy of the attribution notices contained
       within such NOTICE file, excluding those notices that do not
       pertain to any part of the Derivative Works.

5. Submission of Contributions. Unless You explicitly state otherwise,
   any Contribution intentionally submitted for inclusion in the Work
   by You to the Licensor shall be under the terms and conditions of
   this License, without any additional terms or conditions.

6. Trademarks. This License does not grant permission to use the trade
   names, trademarks, service marks, or product names of the Licensor,
   except as required for reasonable and customary use in describing the
   origin of the Work and reproducing the content of the NOTICE file.

7. Disclaimer of Warranty. Unless required by applicable law or
   agreed to in writing, Licensor provides the Work (and each
   Contributor provides its Contributions) on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or
   implied, including, without limitation, any warranties or conditions
   of TITLE, NON-INFRINGEMENT, MERCHANTABILITY, or FITNESS FOR A
   PARTICULAR PURPOSE.

8. Limitation of Liability. In no event and under no legal theory,
   whether in tort (including negligence), contract, or otherwise,
   unless required by applicable law (such as deliberate and grossly
   negligent acts) or agreed to in writing, shall any Contributor be
   liable to You for damages, including any direct, indirect, special,
   incidental, or consequential damages of any character arising as a
   result of this License or out of the use or inability to use the
   Work.

9. Accepting Warranty or Additional Liability. While redistributing
   the Work or Derivative Works thereof, You may choose to offer,
   and charge a fee for, acceptance of support, warranty, indemnity,
   or other liability obligations and/or rights consistent with this
   License. However, in accepting such obligations, You may act only
   on Your own behalf and on Your sole responsibility, not on behalf
   of any other Contributor, and only if You agree to indemnify,
   defend, and hold each Contributor harmless for any liability
   incurred by, or claims asserted against, such Contributor by reason
   of your accepting any such warranty or additional liability.

END OF TERMS AND CONDITIONS

APPENDIX: How to apply the Apache License to your work.
   To apply the Apache License to your work, attach the following
   boilerplate notice, with the fields enclosed by brackets "[]"
   replaced with your own identifying information.""",

    "MIT": """\
MIT License

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.""",

    "BSD-3-Clause": """\
Copyright (c) the respective copyright holders.
All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are met:

1. Redistributions of source code must retain the above copyright notice,
   this list of conditions and the following disclaimer.

2. Redistributions in binary form must reproduce the above copyright notice,
   this list of conditions and the following disclaimer in the documentation
   and/or other materials provided with the distribution.

3. Neither the name of the copyright holder nor the names of its contributors
   may be used to endorse or promote products derived from this software
   without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE
LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
POSSIBILITY OF SUCH DAMAGE.""",

    # SQLCipher 社区版：Zetetic 的 BSD 式许可（社区版 .so 随 AAR 分发）。
    "BSD（Zetetic）": """\
Copyright (c) 2015-2024 Zetetic LLC
All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions are met:

* Redistributions of source code must retain the above copyright notice,
  this list of conditions and the following disclaimer.
* Redistributions in binary form must reproduce the above copyright notice,
  this list of conditions and the following disclaimer in the documentation
  and/or other materials provided with the distribution.
* Neither the name of Zetetic LLC nor the names of its contributors may be
  used to endorse or promote products derived from this software without
  specific prior written permission.

THIS SOFTWARE IS PROVIDED BY ZETETIC LLC "AS IS" AND ANY EXPRESS OR IMPLIED
WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES OF
MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED. IN NO
EVENT SHALL ZETETIC LLC BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL,
SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS;
OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY,
WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR
OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF
ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.

SQLCipher 社区版按上述 BSD 式许可分发；商业用途请参见 Zetetic 商业许可：
https://www.zetetic.net/sqlcipher/""",

    # camera-core 在清单中记为双协议，内置两种全文（在字典定义后回填，见下方）。
    "Apache-2.0 / BSD-3-Clause": (
        "（camera-core 同时以 Apache-2.0 与 BSD-3-Clause 分发，完整全文见本文件下方对应协议。）"
    ),

    "ML Kit 服务条款（专有）": (
        "专有组件：Google ML Kit 按《ML Kit 服务条款》分发，非开源许可。\n"
        "条款原文：https://developers.google.com/ml-kit/terms\n"
        "使用本组件即表示遵守上述条款；本应用为端上推理，不在客户端上传用户图像至 Google。"
    ),
    "Android SDK License（专有）": (
        "专有组件：按《Android SDK 许可》分发，非开源许可。\n"
        "条款原文：https://developer.android.com/studio/terms\n"
        "含 Google Play 服务 / ODML 相关二进制，仅在设备已安装 Google Play 服务时可用。"
    ),
}

# 「Apache-2.0 / BSD-3-Clause」双协议条目需要内嵌 Apache-2.0 全文，
# 但字典字面量无法前向引用，故在此回填。
LICENSE_TEXTS["Apache-2.0 / BSD-3-Clause"] = (
    "（camera-core 同时以 Apache-2.0 与 BSD-3-Clause 分发，以下为两种协议全文）\n\n"
    "==== Apache-2.0 ====\n" + LICENSE_TEXTS["Apache-2.0"]
    + "\n\n==== BSD-3-Clause ====\n" + LICENSE_TEXTS["BSD-3-Clause"]
)

# 协议名称中英文对照（单一数据源）。键需与 normalize()/MANUAL 产出的协议名一致。
# 用于 THIRD-PARTY-LICENSES.md 的统计表「中文名称」列与组件清单协议名中文化。
LICENSE_ZH = {
    "Apache-2.0": "阿帕奇许可证 2.0（Apache License 2.0）",
    "MIT": "MIT 许可证（MIT License）",
    "BSD-3-Clause": "BSD 三条款许可证（BSD 3-Clause License）",
    "BSD（Zetetic）": "BSD 许可证（Zetetic 版，SQLCipher 社区版）",
    "Apache-2.0 / BSD-3-Clause": "阿帕奇许可证 2.0 / BSD 三条款许可证（双协议）",
    "ML Kit 服务条款（专有）": "ML Kit 服务条款（专有，Google）",
    "Android SDK License（专有）": "Android SDK 许可（专有，Google）",
    UNRESOLVED: "未声明（需人工核对）",
}


def zh(license_name: str) -> str:
    """返回协议的中文译名；未登记则原样返回英文名，避免空白。"""
    return LICENSE_ZH.get(license_name, license_name)


def log(msg: str) -> None:
    print(msg, flush=True)


def gradle_cache_dir() -> Path:
    """Gradle 模块缓存目录（可从 GRADLE_USER_HOME 覆盖）。"""
    home = os.environ.get("GRADLE_USER_HOME") or str(Path.home() / ".gradle")
    return Path(home) / "caches" / "modules-2" / "files-2.1"


def export_dependencies() -> None:
    """跑 Gradle 把依赖树导出到 build/tmp/。"""
    DEPS_TXT.parent.mkdir(parents=True, exist_ok=True)
    gradlew = "gradlew.bat" if os.name == "nt" else "./gradlew"
    cmd = [gradlew, ":app:dependencies", "--configuration", CONFIGURATION, "--no-daemon"]
    if os.name == "nt":
        # Python 的 CreateProcess 不能直接启动 .bat，必须经 cmd /c
        cmd = ["cmd", "/c"] + cmd
    log(f"解析依赖：{' '.join(cmd)}  (cwd={PROJECT_ROOT})")
    with open(DEPS_TXT, "w", encoding="utf-8") as f:
        subprocess.run(cmd, cwd=PROJECT_ROOT, stdout=f, check=True)


def parse_dependencies(text: str) -> dict:
    """解析依赖树文本，返回 {group:artifact: version}（排除约束项、去重）。"""
    real = {}
    for line in text.splitlines():
        if "---" not in line:
            continue
        m = COORD_RE.search(line)
        if not m:
            continue
        group, artifact, version, arrow = m.groups()
        version = arrow or version
        if not version:
            continue
        # `(c)` = Gradle 约束项，不是真实依赖边
        if "(c)" in line[m.end():]:
            continue
        real[f"{group}:{artifact}"] = version
    return real


def read_coords_file(path: Path) -> dict:
    """读外部坐标清单（每行 `group:artifact:version`，`#` 开头为注释）。"""
    real = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split(":")
        if len(parts) != 3:
            continue
        real[f"{parts[0]}:{parts[1]}"] = parts[2]
    return real


def base_artifact(artifact: str) -> str:
    """去掉 KMP 平台变体后缀，同一库只保留一条。"""
    for suffix in ("-android", "-jvm"):
        if artifact.endswith(suffix):
            return artifact[: -len(suffix)]
    return artifact


def pom_license(cache: Path, group: str, artifact: str, version: str) -> str:
    """从 Gradle 缓存里该模块的 .pom 读 <licenses>。"""
    for pom in glob.glob(str(cache / group / artifact / version / "*" / "*.pom")):
        try:
            text = Path(pom).read_text(encoding="utf-8", errors="replace")
        except OSError:
            continue
        block = re.search(r"<licenses>(.*?)</licenses>", text, re.S)
        if not block:
            continue
        names = re.findall(r"<name>(.*?)</name>", block.group(1), re.S)
        if names:
            return " | ".join(n.strip() for n in names)
    return ""


def normalize(raw: str) -> str:
    parts = []
    for piece in (p.strip() for p in raw.split("|")):
        if not piece:
            continue
        parts.append(NORM.get(piece.lower(), piece))
    seen, out = set(), []
    for p in parts:
        if p not in seen:
            seen.add(p)
            out.append(p)
    return " / ".join(out)


def categorize(group: str) -> str:
    if group.startswith("androidx."):
        return "AndroidX / Jetpack"
    if group.startswith(("com.google.android.gms", "com.google.mlkit", "com.google.android.odml",
                         "com.google.android.datatransport", "com.google.firebase")):
        return "Google 服务与 ML Kit"
    if group.startswith("com.squareup."):
        return "网络与序列化（Square）"
    if group.startswith("org.jetbrains.compose"):
        return "Compose 多平台运行时（JetBrains）"
    if group.startswith("org.jetbrains.kotlin") or group.startswith("org.jetbrains.kotlinx") \
            or group == "org.jetbrains":
        return "Kotlin 语言与官方库"
    if group.startswith(("com.materialkolor", "com.github.ajalt.colormath")):
        return "主题与配色"
    if group.startswith("net.zetetic"):
        return "数据库加密"
    return "其他开源库"


HEADER = '''package com.qingshu.securitycenter.ui.about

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
'''

FOOTER = '''    )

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
'''


def esc(text: str) -> str:
    return text.replace("\\", "\\\\").replace('"', '\\"')


def build_rows(real: dict, cache: Path):
    """把坐标清单解析为许可条目行；返回 (rows, missing_coords, used_manual_keys)。"""
    merged, missing = {}, []
    used_manual = set()
    for coord, version in sorted(real.items()):
        if coord in BOMS:
            continue
        group, artifact = coord.split(":")
        name = base_artifact(artifact)
        key = (group, name)
        if key in merged:
            continue
        manual_key = f"{group}:{name}"
        if manual_key in MANUAL:
            license_text = MANUAL[manual_key]
            used_manual.add(manual_key)
        else:
            license_text = normalize(pom_license(cache, group, artifact, version))
        if not license_text:
            missing.append(coord)
            license_text = UNRESOLVED
        merged[key] = {"group": group, "name": name, "version": version,
                       "license": license_text}
    return list(merged.values()), missing, used_manual


def render(rows: list, quiet: bool = False) -> str:
    grouped = {title: [] for title in ORDER}
    for row in rows:
        grouped[categorize(row["group"])].append(row)

    body = []
    total = 0
    for title in ORDER:
        items = sorted(grouped[title], key=lambda x: (x["name"], x["group"]))
        if not items:
            continue
        total += len(items)
        if not quiet:
            log(f"  {title}: {len(items)}")
        body.append("        LicenseSection(")
        body.append(f'            title = "{esc(title)}",')
        body.append("            entries = listOf(")
        for it in items:
            prop = "true" if "专有" in it["license"] else "false"
            body.append(
                f'                LicenseEntry("{esc(it["name"])}", "{esc(it["group"])}", '
                f'"{esc(it["version"])}", "{esc(it["license"])}", proprietary = {prop}),',
            )
        body.append("            )")
        body.append("        ),")
    if not quiet:
        log(f"共 {total} 条")
    return HEADER + "\n".join(body) + "\n" + FOOTER


def render_assets(rows: list) -> str:
    """生成随 APK 分发的完整协议文本（assets/THIRD_PARTY_LICENSES.txt）。"""
    lines = [
        "青数身份验证器 (qingshu authenticator) 第三方开源组件许可",
        "",
        "本文件随应用分发，覆盖 release 包的全部第三方依赖（含传递依赖）。",
        "各组件协议按声明归并，完整协议文本见文末，每个协议仅列一次。",
        "标注「专有」的组件由 Google 提供，非开源许可，按其服务条款分发。",
        "",
        "=" * 70,
        "组件清单（名称 · Maven 坐标 · 版本 · 协议）",
        "=" * 70,
    ]
    grouped = {title: [] for title in ORDER}
    for row in rows:
        grouped[categorize(row["group"])].append(row)
    for title in ORDER:
        items = sorted(grouped[title], key=lambda x: (x["name"], x["group"]))
        if not items:
            continue
        lines.append("")
        lines.append(f"[{title}]")
        for it in items:
            lines.append(f"- {it['name']} ({it['group']}) {it['version']} — {it['license']}")
    lines += ["", "=" * 70, "协议全文", "=" * 70]
    seen = []
    for title in ORDER:
        for it in sorted(grouped[title], key=lambda x: (x["name"], x["group"])):
            lic = it["license"]
            if lic in seen:
                continue
            seen.append(lic)
            lines.append("")
            lines.append(f"--- {lic} ---")
            lines.append(LICENSE_TEXTS.get(lic,
                             f"(见上游仓库：{it['group']}:{it['name']})"))
    return "\n".join(lines) + "\n"


def render_markdown(rows: list) -> str:
    """生成仓库根目录可读的第三方许可清单（THIRD-PARTY-LICENSES.md）。"""
    counts: dict[str, int] = {}
    prop_count = 0
    for r in rows:
        counts[r["license"]] = counts.get(r["license"], 0) + 1
        if "专有" in r["license"]:
            prop_count += 1

    lines = [
        "# 第三方开源组件许可清单",
        "",
        "> 本文件由 `scripts/gen_licenses.py` 自动生成，请勿手工修改；",
        "> 新增 / 升级依赖后请运行 `python scripts/gen_licenses.py` 重新生成。",
        ">",
        "> 本程序以 **Apache-2.0** 许可分发，完整文本见仓库根目录 `LICENSE`，归属声明见 `NOTICE`。",
        "> 以下为 release 运行时所依赖的第三方组件及其协议（含全部传递依赖）。",
        "",
        "## 许可类型统计",
        "",
        "> 协议名称同时给出**英文（SPDX 标识）**与**中文译名**两栏，便于对照。",
        "",
        "| 协议（英文 / SPDX） | 中文名称 | 性质 | 组件数 |",
        "|---|---|---|---:|",
    ]
    lic_items = sorted(counts.items(), key=lambda kv: (1 if "专有" in kv[0] else 0, -kv[1]))
    for lic, n in lic_items:
        nature = "专有" if "专有" in lic else "开源"
        lines.append(f"| {lic} | {zh(lic)} | {nature} | {n} |")
    lines.append("")
    lines.append(f"> 共 {len(rows)} 个组件，其中 {prop_count} 个为 Google 专有组件"
                 f"（按其服务条款分发，非开源许可）。")
    lines.append("")

    grouped = {title: [] for title in ORDER}
    for row in rows:
        grouped[categorize(row["group"])].append(row)

    lines.append("## 组件清单")
    lines.append("")
    for title in ORDER:
        items = sorted(grouped[title], key=lambda x: (x["name"], x["group"]))
        if not items:
            continue
        lines.append(f"### {title}")
        lines.append("")
        lines.append("| 组件 | Maven 坐标 | 版本 | 协议（中文 / 英文） | 性质 |")
        lines.append("|---|---|---|---|---|")
        for it in items:
            prop = "专有" if "专有" in it["license"] else "开源"
            lines.append(f"| {it['name']} | {it['group']} | {it['version']} | {zh(it['license'])} | {prop} |")
        lines.append("")

    lines += [
        "## 完整协议文本",
        "",
        "各协议完整文本随 APK 分发于 `app/src/main/assets/THIRD_PARTY_LICENSES.txt`，",
        "也可在应用内「设置 → 关于 → 开源许可 → 查看完整协议文本」离线查阅。",
        "",
    ]
    return "\n".join(lines)


def parse_committed(text: str) -> dict:
    """反向解析已提交的数据源 → {(group, name): (version, license)}。"""
    found = {}
    for name, group, version, license_text in ENTRY_RE.findall(text):
        found[(group, name)] = (version, license_text)
    return found


def diff_report(rows: list, committed: dict) -> list:
    """比对生成结果与已提交清单，返回人类可读的差异行。"""
    fresh = {(r["group"], r["name"]): (r["version"], r["license"]) for r in rows}
    lines = []
    for key in sorted(set(fresh) - set(committed)):
        v, lic = fresh[key]
        lines.append(f"  [缺失] {key[0]}:{key[1]}:{v}  ({lic})   — 已新增依赖，清单未登记")
    for key in sorted(set(committed) - set(fresh)):
        v, lic = committed[key]
        lines.append(f"  [多余] {key[0]}:{key[1]}:{v}  ({lic})   — 依赖已移除，清单未清理")
    for key in sorted(set(fresh) & set(committed)):
        v_new, lic_new = fresh[key]
        v_old, lic_old = committed[key]
        if v_new != v_old:
            lines.append(f"  [版本] {key[0]}:{key[1]}  {v_old} → {v_new}")
        if lic_new != lic_old:
            lines.append(f"  [协议] {key[0]}:{key[1]}  {lic_old} → {lic_new}")
    return lines


def main() -> int:
    parser = argparse.ArgumentParser(description="生成 / 校验第三方开源许可清单")
    parser.add_argument("--check", action="store_true",
                        help="校验模式：重新生成并与已提交清单比对，不一致则退出码 2")
    parser.add_argument("--strict", action="store_true",
                        help="许可未解析（POM 无声明且未补 MANUAL）也视为失败，退出码 3")
    parser.add_argument("--no-gradle", action="store_true",
                        help="跳过 Gradle，复用上次导出的依赖树文件")
    parser.add_argument("--coords", metavar="FILE",
                        help="改用外部坐标清单（每行 group:artifact:version），不调用 Gradle")
    args = parser.parse_args()

    if args.coords:
        path = Path(args.coords)
        if not path.exists():
            log(f"[ERROR] 找不到坐标清单：{path}")
            return EXIT_STALE
        real = read_coords_file(path)
        log(f"读取坐标清单：{path}")
    else:
        if not args.no_gradle:
            export_dependencies()
        if not DEPS_TXT.exists():
            log(f"[ERROR] 找不到依赖树文件：{DEPS_TXT}（先去掉 --no-gradle 跑一次）")
            return 1
        real = parse_dependencies(DEPS_TXT.read_text(encoding="utf-8-sig", errors="replace"))
    log(f"解析到 {len(real)} 个运行时依赖")

    rows, missing, used_manual = build_rows(real, gradle_cache_dir())

    if missing:
        log("[WARN] 以下模块的 POM 未声明许可，已填「未声明」，请人工核对后加入 MANUAL：")
        for coord in missing:
            log(f"    {coord}")

    unused_manual = sorted(set(MANUAL) - used_manual)
    if unused_manual:
        log("[WARN] MANUAL 中以下键未命中任何依赖（键名疑似被 base_artifact 剥了"
            "-android/-jvm 后缀、依赖已移除、或拼写有误），请人工核对：")
        for key in unused_manual:
            log(f"    {key}")

    if args.check:
        if not OUT_FILE.exists():
            log(f"[FAIL] 许可清单不存在：{OUT_FILE}")
            return EXIT_STALE
        committed = parse_committed(OUT_FILE.read_text(encoding="utf-8"))
        fresh = {(r["group"], r["name"]) for r in rows}
        if fresh - set(committed) or set(committed) - fresh \
                or render(rows, quiet=True) != OUT_FILE.read_text(encoding="utf-8"):
            log("[FAIL] 许可清单与实际依赖不一致：")
            for line in diff_report(rows, committed):
                log(line)
            if not diff_report(rows, committed):
                log("  （条目集合一致，仅生成内容有差异——请重跑生成脚本）")
            log("修复：python scripts/gen_licenses.py  然后重新提交")
            return EXIT_STALE
        if not ASSETS_FILE.exists():
            log(f"[FAIL] 内置完整协议文本不存在：{ASSETS_FILE}（请重跑生成脚本）")
            return EXIT_STALE
        if render_assets(rows) != ASSETS_FILE.read_text(encoding="utf-8"):
            log("[FAIL] 内置完整协议文本与实际依赖不一致，请重跑生成脚本：")
            log("    python scripts/gen_licenses.py  然后重新提交")
            return EXIT_STALE
        if not MARKDOWN_FILE.exists():
            log(f"[FAIL] 第三方清单不存在：{MARKDOWN_FILE}（请重跑生成脚本）")
            return EXIT_STALE
        if render_markdown(rows) != MARKDOWN_FILE.read_text(encoding="utf-8"):
            log("[FAIL] 第三方清单（THIRD-PARTY-LICENSES.md）与实际依赖不一致，请重跑生成脚本：")
            log("    python scripts/gen_licenses.py  然后重新提交")
            return EXIT_STALE
        if missing and args.strict:
            log(f"[FAIL] --strict：{len(missing)} 个模块许可未解析，请核对官网后补进 MANUAL")
            return EXIT_UNRESOLVED
        log(f"[OK] 许可清单已同步：{len(rows)} 个组件与 {len(real)} 个运行时依赖一致")
        return EXIT_OK

    if missing and args.strict:
        log(f"[FAIL] --strict：{len(missing)} 个模块许可未解析，请核对官网后补进 MANUAL")
        return EXIT_UNRESOLVED

    OUT_FILE.parent.mkdir(parents=True, exist_ok=True)
    with open(OUT_FILE, "w", encoding="utf-8", newline="\n") as f:
        f.write(render(rows))
    log(f"已写出：{OUT_FILE}")
    ASSETS_FILE.parent.mkdir(parents=True, exist_ok=True)
    with open(ASSETS_FILE, "w", encoding="utf-8", newline="\n") as f:
        f.write(render_assets(rows))
    log(f"已写出：{ASSETS_FILE}")
    with open(MARKDOWN_FILE, "w", encoding="utf-8", newline="\n") as f:
        f.write(render_markdown(rows))
    log(f"已写出：{MARKDOWN_FILE}")
    return EXIT_OK


if __name__ == "__main__":
    sys.exit(main())
