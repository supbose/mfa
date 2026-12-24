import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.concurrent.TimeUnit

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp") version "2.2.21-2.0.5"
}

// ---- 编译 JDK 约束（P2-5：toolchain 替代机器相关的 org.gradle.java.home）----
// 显式声明「本项目用 JDK 21 编译与跑测试」：Gradle 自动探测本机已装 JDK，找不到时经
// foojay resolver（见 settings.gradle.kts）自动下载，不再依赖任何机器路径。
// 为什么是 21 而非 17：Robolectric 的 Android SDK 36 沙盒强制要求 Java 21（4.16.1 约束），
// unit test JVM 必须 ≥21；字节码目标仍为 17（见下方 compileOptions / jvmTarget），二者互补。
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

kotlin {
    jvmToolchain(21)
}

// ---- 可配置参数 ----
// 全部集中在此读取：默认值写在代码里，实际值写在工作区根目录的 gradle.properties，
// 命令行可用 -P<KEY>="..." 临时覆盖。发布前只需改配置文件，不必动构建脚本。

/** 读取 gradle.properties / -P 传入的字符串属性；空串与空白一律视为未配置。 */
fun strProp(name: String): String? =
    (project.findProperty(name) as? String)?.trim()?.takeIf { it.isNotEmpty() }

/**
 * 由版本名派生版本号，规则：`major * 10000 + minor * 100 + patch`
 * （1.0.4 -> 10004，1.2.3 -> 10203）。旧的 `major*100+patch` 会丢掉 minor
 * （1.1.0 与 1.0.0 都算出 100），禁止再用。
 *
 * 服务端 version.json 的 versionCode 必须遵守同一规则，否则升级链路失效。
 */
fun derivedVersionCode(versionName: String): Int {
    val parts = versionName.split('.')
    require(parts.size == 3) { "QSC_VERSION_NAME 必须是 major.minor.patch 三段式，当前：$versionName" }
    val nums = parts.map {
        requireNotNull(it.toIntOrNull()) { "QSC_VERSION_NAME 每段必须是整数，当前：$versionName" }
    }
    val (major, minor, patch) = nums
    require(minor < 100 && patch < 100) { "minor / patch 必须小于 100，当前：$versionName" }
    return major * 10000 + minor * 100 + patch
}

// 后端 API 地址。发布前务必改为生产地址（见 README「发布前检查清单」）。
// 真机联调可用 adb reverse（tcp:61100→宿主机 61100）转发；模拟器中 10.0.2.2 即宿主机。
//
// 协议不再强制 HTTPS：默认 http 与 https 都能打包，由 QSC_REQUIRE_HTTPS 决定
// （详见下方 requireHttps 的说明）。
val baseUrl: String = strProp("QSC_BASE_URL")
    ?: "http://your-server.example.com:61101/api/v1/"

// 隐藏功能开关：「关于」长按 10 秒进入应用配置查看页。
// 默认关闭（false），正式发版由密钥仓库 key.yml 注入环境变量 QSC_ENABLE_CONFIG_VIEWER=true，
// 经 package_release.py 转为 -P 传入；本地调试可用 ./gradlew assembleDebug -PQSC_ENABLE_CONFIG_VIEWER=true。
// 关闭时 About 卡片完全恢复普通点击行为，无任何隐藏入口痕迹。
val enableConfigViewer: Boolean = strProp("QSC_ENABLE_CONFIG_VIEWER") == "true"

// 截屏/录屏防护开关：默认 false，保持令牌页 FLAG_SECURE 防护（截图黑屏、最近任务缩略图空白）。
// 置 true 时全应用解除 FLAG_SECURE，令牌页可正常截图/录屏，便于联调、演示与无障碍场景。
// 所有变体均可配（release 也可注入），因为放行仅影响屏幕捕获、不改变升级包校验链路；
// 但令牌码会因此可被系统截屏/录屏捕获，除非确实需要，否则不要在生产包打开。
// 本地调试：./gradlew assembleDebug -PQSC_ALLOW_SCREENSHOT=true
val allowScreenshot: Boolean = boolProp("QSC_ALLOW_SCREENSHOT", false)

// qup 在线升级：版本检查接口地址（支持故障转移）。
// 采用单一列表属性 QSC_UPDATE_SERVER_URLS：逗号分隔的地址列表（可选包裹 []），
// 第一个为主地址，其余为故障转移备用地址。某地址连接失败/超时/返回错误时自动按顺序切换下一个，
// 全部不可用时升级模块返回「所有版本检查地址均不可用」。
// 兼容旧配置：若未设置 QSC_UPDATE_SERVER_URLS，则回退到单个 QSC_UPDATE_SERVER_URL。
// 最终兜底地址：上述配置均未设置时使用的默认 version.json 地址，由 QSC_UPDATE_SERVER_URL_FALLBACK 指定。
val updateServerUrlsAll: List<String> = run {
    val raw = strProp("QSC_UPDATE_SERVER_URLS")
    val parsed = raw?.trim()?.removeSurrounding("[", "]")
        ?.split(",")
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
    parsed?.takeIf { it.isNotEmpty() }
        ?: listOfNotNull(strProp("QSC_UPDATE_SERVER_URL"))
            .filter { it.isNotBlank() }
            .ifEmpty { listOf(strProp("QSC_UPDATE_SERVER_URL_FALLBACK") ?: "https://supbose.github.io/qsc/update/version.json") }
}

// 应用版本名（单一事实源）：发版只改 gradle.properties 里的 QSC_VERSION_NAME。
// 官方下载页地址（QSC_OFFICIAL_SITE_URL）：所有版本检查地址均不可用时，
// 前台升级提示引导用户用系统浏览器打开该地址下载，作为可点击入口。
// 最终兜底地址：未设置 QSC_OFFICIAL_SITE_URL 时使用的默认入口地址，由 QSC_OFFICIAL_SITE_URL_FALLBACK 指定。
val officialSiteUrl: String = strProp("QSC_OFFICIAL_SITE_URL")
    ?: strProp("QSC_OFFICIAL_SITE_URL_FALLBACK")
    ?: "https://supbose.github.io/qsc/"

// 云备份令牌预检所用的第三方 Git 平台 API 基地址（GitHub / Gitee）。
// 默认即官方公开地址，一般无需改动；私有化部署或走代理时可用下列属性覆盖。
// 注意：release 构建强制 HTTPS（见 res/xml/network_security_config.xml），配置须为 https。
val githubApiUrl: String = strProp("QSC_GITHUB_API_URL") ?: "https://api.github.com"
val giteeApiUrl: String = strProp("QSC_GITEE_API_URL") ?: "https://gitee.com/api/v5"

// CDN 基地址：version.json 的 downloadUrl 改为相对文件名（如 app-1.7.27.apk）后，
// 由 qup 在下载前用它拼接出最终地址（斜杠收敛恰好一个）。缺失时代码内兜底同一地址，
// 保证拼出的完整 URL 与历史全 URL 形态逐字符一致；key.yml 可注入 QSC_CDN_BASE_URL 覆盖。
// 支持**逗号分隔多地址**（可选方括号包裹，与 QSC_UPDATE_SERVER_URLS 书写约定一致），
// qup 下载时按列表顺序逐个尝试（网络失败 / 5xx / 内容损坏切换下一个）。
val cdnBaseUrl: String = strProp("QSC_CDN_BASE_URL") ?: "https://qsc.cdn.qcsm.ltd/down/"

// CDN 兜底基地址（可选，默认空 = 不启用）：cdnBaseUrl 列表**全部失败**后的最后一跳，
// 建议配与主 CDN 不同供应商的域名；连它也失败时前台弹「前往官方下载页」兜底面板。
// key.yml 可注入 QSC_CDN_BASE_URL_FALLBACK。
val cdnBaseUrlFallback: String = (strProp("QSC_CDN_BASE_URL_FALLBACK") ?: "").trim()

// 隐藏入口：升级抽屉顶部图标长按 3 秒切换的备用 APK 下载地址（逗号分隔，可选 []）。
// 默认空 = 该隐藏入口完全不存在（不挂手势、无进度环）；由密钥仓库 key.yml 注入
// QSC_ALT_DOWNLOAD_URLS 启用，package_release.py 自动转 -P。每项两种形态：
// 含 :// 且不以 / 结尾 = 完整文件 URL 原样用（支持网盘无后缀直链）；裸域名或以 / 结尾
// = CDN 基地址，与 version.json 的文件名拼接（详见 ui/update/AltDownloadSource.kt）。
// 切换后直接用新地址下载，校验链路不变。
val altDownloadUrls: List<String> = run {
    val raw = strProp("QSC_ALT_DOWNLOAD_URLS")
    val parsed = raw?.trim()?.removeSurrounding("[", "]")
        ?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }
    parsed ?: emptyList()
}

// 逗号分隔地址列表解析（可选方括号包裹），仅用于构建期护栏逐项校验；
// 运行期解析在 qup UpdateConfig.parseUrlList，两处规则保持一致。
fun urlList(raw: String): List<String> = raw.trim().removePrefix("[").removeSuffix("]")
    .split(',').map { it.trim() }.filter { it.isNotEmpty() }

// ---- URL 配置护栏：坏地址在构建期直接失败，绝不进包 ----
//
// 背景（2026-10-01 真机闪退事故）：key.yml 注入的官网地址写成 https//www.qingshu.ltd/
// （缺冒号），qup 在 Application 启动期用 OkHttp 解析该值，抛 IllegalArgumentException
// 导致应用一启动即崩（v1.7.22–1.7.24 中招）。此类坏值只可能来自配置注入
// （gradle.properties / -P / key.yml 环境变量），故在构建期统一校验。
val urlShape = Regex("^https?://\\S+\$")
fun requireUrlShape(propName: String, value: String) {
    require(urlShape.matches(value)) {
        "构建失败：$propName 注入的值不是合法 URL ——「$value」。http(s) 后必须跟 \"://\"" +
            "（常见笔误：https// 缺冒号）。来源：gradle.properties / 命令行 -P / 密钥仓库 key.yml。"
    }
}
requireUrlShape("QSC_BASE_URL", baseUrl)
updateServerUrlsAll.forEachIndexed { i, u -> requireUrlShape("QSC_UPDATE_SERVER_URLS[$i]", u) }
requireUrlShape("QSC_OFFICIAL_SITE_URL", officialSiteUrl)
requireUrlShape("QSC_GITHUB_API_URL", githubApiUrl)
requireUrlShape("QSC_GITEE_API_URL", giteeApiUrl)
// 兜底地址与旧单地址属性即使已配置也一并校验：坏值埋进去后平时被主地址遮蔽，
// 将来主地址未注入/被移除时会「复活」进包（1.7.22–1.7.24 启动闪退同类路径）。
strProp("QSC_UPDATE_SERVER_URL")?.let { requireUrlShape("QSC_UPDATE_SERVER_URL", it) }
strProp("QSC_UPDATE_SERVER_URL_FALLBACK")?.let { requireUrlShape("QSC_UPDATE_SERVER_URL_FALLBACK", it) }
strProp("QSC_OFFICIAL_SITE_URL_FALLBACK")?.let { requireUrlShape("QSC_OFFICIAL_SITE_URL_FALLBACK", it) }
urlList(cdnBaseUrl).forEachIndexed { i, u -> requireUrlShape("QSC_CDN_BASE_URL[$i]", u) }
if (cdnBaseUrlFallback.isNotEmpty()) requireUrlShape("QSC_CDN_BASE_URL_FALLBACK", cdnBaseUrlFallback)
// 备用下载源：形态②是「CDN 基地址」（不含 ://，运行期拼 https:// 前缀），形态①是完整 URL。
// 逐项校验时兼容两种：含 :// 的按完整 URL 校验；不含的只做域名形状检查（运行期补 https）。
altDownloadUrls.forEachIndexed { i, u ->
    if (u.contains("://")) {
        requireUrlShape("QSC_ALT_DOWNLOAD_URLS[$i]", u)
    } else {
        require(!u.contains(" ")) {
            "构建失败：QSC_ALT_DOWNLOAD_URLS[$i] 不是合法地址 ——「$u」。含空格，请检查 key.yml 配置。"
        }
    }
}

val appVersionName: String = strProp("QSC_VERSION_NAME")
    ?: "1.0.4"

// 版本号：优先取显式配置的 QSC_VERSION_CODE（跳号 / 对齐历史基线时用），
// 未配置时由版本名派生，杜绝两处人工维护产生偏差。
//
// 背景：此前 versionCode 恒为 1、versionName 却是 1.0.2，而服务端下发 104，
// 导致 `server > local` 恒成立 —— 升级提示永不收敛，用户即使装了最新版也照样被提示。
val appVersionCode: Int = strProp("QSC_VERSION_CODE")?.let { raw ->
    requireNotNull(raw.toIntOrNull()) { "QSC_VERSION_CODE 必须是整数，当前：$raw" }
} ?: derivedVersionCode(appVersionName)

// ---- 升级模块（qup）开关 ----
//
// 此前这 7 个值全部写死在 ValidatorApp.initQupUpdater() 里，改配置要改源码 ——
// 注释里还写着「内网联调可临时置 false」，等于鼓励改完忘了改回来就提交。
// 现全部由 BuildConfig 注入，取值来源 gradle.properties（可用 -P 覆盖）。
//
// 分两类，安全级别不同：
//
// A. 行为开关（全变体同值，可自由配置）：检查间隔 / 强制升级 / 后台检查 / 仅 WiFi 下载。
//
// B. 安全校验开关（requireChecksum / verifyApkIdentity / verifyApkSignature）：
//    **release 与 minifiedDebug 编译期硬锁 true，任何属性都关不掉**。
//    关掉任意一项意味着可以安装一个未经摘要比对 / 包名校验 / 签名校验的 APK，
//    中间人换包的门槛直接归零。debug 下允许关（内网联调服务端还没填真实摘要），
//    因此属性名带 DEBUG_ 前缀，明示「只在 debug 生效」。

/** 读取布尔属性；未配置或值非法时返回 [default]。 */
fun boolProp(name: String, default: Boolean): Boolean =
    strProp(name)?.let { raw ->
        when (raw.lowercase()) {
            "true", "1", "yes" -> true
            "false", "0", "no" -> false
            else -> error("$name 必须是 true/false，当前：$raw")
        }
    } ?: default

/** 读取整数属性；未配置或值非法时返回 [default]。 */
fun intProp(name: String, default: Int): Int =
    strProp(name)?.let { raw ->
        requireNotNull(raw.toIntOrNull()) { "$name 必须是整数，当前：$raw" }
    } ?: default

// A 类：行为开关
val updateCheckIntervalHours: Int = intProp("QSC_UPDATE_CHECK_INTERVAL_HOURS", 24)
val updateEnableForce: Boolean = boolProp("QSC_UPDATE_ENABLE_FORCE", true)
val updateEnableBackgroundCheck: Boolean = boolProp("QSC_UPDATE_ENABLE_BACKGROUND_CHECK", true)
val updateWifiOnlyDownload: Boolean = boolProp("QSC_UPDATE_WIFI_ONLY_DOWNLOAD", true)
// APK 下载线程数：默认 3，服务端不支持 Range 时 qup 自动降级单线程。
val downloadThreads: Int = intProp("QSC_DOWNLOAD_THREADS", 3)
// 断点续传：默认 true，但仅 downloadThreads=1 时生效（分段路径不读写断点）。
val downloadEnableResume: Boolean = boolProp("QSC_DOWNLOAD_ENABLE_RESUME", true)
// 启动屏最短展示时长（毫秒）：默认 2000，key.yml 可裸名注入覆盖；
// 构建期硬锁下限，防止误配 0/负数让 release 启动屏一闪而过。
val minSplashDurationMs: Int = intProp("QSC_MIN_SPLASH_DURATION_MS", 2000)
require(minSplashDurationMs >= 2000) {
    "QSC_MIN_SPLASH_DURATION_MS 不得低于 2000ms，当前：$minSplashDurationMs"
}

// B 类：安全校验开关 —— **只在 debug 生效**，release / minifiedDebug 恒为 true
val debugRequireChecksum: Boolean = boolProp("QSC_DEBUG_UPDATE_REQUIRE_CHECKSUM", true)
val debugVerifyApkIdentity: Boolean = boolProp("QSC_DEBUG_UPDATE_VERIFY_IDENTITY", true)
val debugVerifyApkSignature: Boolean = boolProp("QSC_DEBUG_UPDATE_VERIFY_SIGNATURE", true)

// 发布签名（可选，opt-in）：仅当 gradle.properties 提供完整 QSC_KEYSTORE_* 时启用，
// release 构建会自动签名产出可安装的 app-release.apk；否则维持未签名（CI / 手动签名场景）。
// 敏感信息（密码）勿提交版本库；建议本地 gradle.properties 或 CI 变量注入。
val ksFile: String? = strProp("QSC_KEYSTORE_FILE")
val ksPass: String? = strProp("QSC_KEYSTORE_PASSWORD")
val ksAlias: String? = strProp("QSC_KEYSTORE_KEY_ALIAS")
val ksKeyPass: String? = strProp("QSC_KEYSTORE_KEY_PASSWORD")
val hasReleaseSigning = listOf(ksFile, ksPass, ksAlias, ksKeyPass).all { it != null }

// ── 传输协议策略：默认允许 http（opt-in 严格模式）─────────────────────────
//
// 历史行为：release 构建由 checkReleaseBaseUrl 硬性要求 QSC_BASE_URL 必须是 https，
// 否则直接 fail。这对内网 / 私有化部署 / 自签证书场景是死路 —— 生产后端本身就是
// http 时压根发不了版。现改为默认放开、需要时再收紧：
//
//   QSC_REQUIRE_HTTPS 未配置 / false（默认）：http 与 https 均可打包，
//     且同步放开明文流量（否则 http 地址即使打进包也会被系统网络策略拦掉，
//     表现是「装上了但什么都连不上」，比构建期报错更难排查）。
//   QSC_REQUIRE_HTTPS=true：恢复严格模式 —— 构建期校验 https，且禁止明文。
//
// 注入方式同其他属性：-PQSC_REQUIRE_HTTPS=true 或环境变量 / 用户级 gradle.properties。
val requireHttps: Boolean = boolProp("QSC_REQUIRE_HTTPS", false)

android {
    namespace = "com.qingshu.securitycenter"
    // Room 2.8.x 需要 compileSdk >= 36（且 Room 2.7+ 才兼容 KSP2 引擎）
    compileSdk = 36
    ndkVersion = "28.2.13676358"

    // i18n 守门：新增文案必须中英同步（values/ 与 values-en/）。
    // 把 MissingTranslation 提升为 fatal，使其进入 lintVitalRelease 的致命集合——
    // 该任务随发版 assembleRelease 自动执行，漏翻一条即构建失败，零新增依赖、不动 CI。
    // 豁免键 github_oauth_client_id 已标 translatable="false"，不参与检查。
    // 注意：lintDebug 的完整检查另有存量 error（ContextCastToActivity），本配置只守翻译，不触及它。
    lint {
        fatal += "MissingTranslation"
    }

    defaultConfig {
        applicationId = "com.qingshu.securitycenter"
        minSdk = 26
        // 升级到 36（Android 16）：满足 Play 自 2026-08-31 起 targetSdk≥36 的上架门槛。
        // 16KB 页面对齐已通过 ndkVersion=r28c 在 AGP package 阶段解决（与 targetSdk 无关）；
        // edge-to-edge / predictive back 在 targetSdk 35 已强制，本工程 MainActivity 已调用
        // enableEdgeToEdge 且 Theme.kt 管理状态栏/导航栏对比度，升 36 无需额外改造。
        // minSdk 保持 26 不变，护旧机。
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName

        // 设备测试（androidTest）运行器：JVM 单测覆盖不到的层（AndroidKeyStore / SQLCipher native）
        // 只能靠 instrumented test，见 app/src/androidTest。
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // 明文流量策略跟随 QSC_REQUIRE_HTTPS：Manifest 的 networkSecurityConfig 指向两套
        // 预置配置之一（见 res/xml/network_security_config*.xml）。默认指向放行明文那份，
        // http 地址在 release 包里才能真正连通。
        manifestPlaceholders["networkSecurityConfig"] =
            if (requireHttps) "network_security_config" else "network_security_config_cleartext"

        // P0 包体积优化：仅打包 64 位真机 ABI，剔除 32 位 armeabi-v7a（约 4.1 MB）
        // 与模拟器专用 x86 / x86_64。代价：放弃仅 32 位的旧机（Android 8–10 / API 26–29
        // 的 32 位设备，已极小众）。Google Play 的 16KB 页面对齐只约束 64 位 ABI，
        // 去除 32 位不影响上架门槛（之前 R 项「为 16KB 对齐保留 32 位」的顾虑不成立）。
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
        vectorDrawables {
            // minSdk=26 原生支持矢量图，无需 Support Library 兼容（关闭省去构建期 PNG 生成）。
            useSupportLibrary = false
        }
        // 下列常量由 BuildConfig 注入，取值见脚本顶部（来源 gradle.properties，可用 -P 覆盖）：
        //  - BASE_URL          后端 API 地址。协议默认不限（http / https 均可），
        //                      置 QSC_REQUIRE_HTTPS=true 则强制 https 并禁止明文。
        //  - UPDATE_SERVER_URLS qup 版本检查接口有序地址数组（第一个为主地址），需返回 VersionInfo JSON。
        //  - OFFICIAL_SITE_URL 官方下载页地址，所有更新地址不可达时前台提示的可点击入口。
        //  - GITHUB_API_URL / GITEE_API_URL 云备份令牌预检所用的 GitHub / Gitee API 基地址。
        buildConfigField("String", "BASE_URL", "\"$baseUrl\"")
        // 版本检查地址全集（有序数组，主地址在前，其后为故障转移备用地址），供 qup 按顺序尝试。
        buildConfigField(
            "String[]",
            "UPDATE_SERVER_URLS",
            "{ ${updateServerUrlsAll.joinToString(", ") { "\"$it\"" }} }"
        )
        buildConfigField("String", "OFFICIAL_SITE_URL", "\"$officialSiteUrl\"")
        // CDN 基地址：qup 把 version.json 的相对 downloadUrl 拼成最终下载地址（qup 侧斜杠收敛），
        // 支持逗号分隔多地址按序 failover；CDN_BASE_URL_FALLBACK 为全部失败后的最后一跳。
        buildConfigField("String", "CDN_BASE_URL", "\"$cdnBaseUrl\"")
        buildConfigField("String", "CDN_BASE_URL_FALLBACK", "\"$cdnBaseUrlFallback\"")
        // 备用下载源（隐藏入口）：升级抽屉顶部图标长按 3 秒在这些地址间循环切换并立即下载。
        // 空数组 = 入口关闭；非空时第一项即首次长切换到的地址。
        buildConfigField(
            "String[]",
            "ALT_DOWNLOAD_URLS",
            "{ ${altDownloadUrls.joinToString(", ") { "\"$it\"" }} }"
        )
        // 云备份令牌预检基地址：GitHub / Gitee 官方 API，默认即可，私有化部署可覆盖。
        buildConfigField("String", "GITHUB_API_URL", "\"$githubApiUrl\"")
        buildConfigField("String", "GITEE_API_URL", "\"$giteeApiUrl\"")
        // 升级模块 A 类（行为）开关：全变体同值，见脚本顶部同名 val 的说明。
        buildConfigField("int", "UPDATE_CHECK_INTERVAL_HOURS", "$updateCheckIntervalHours")
        buildConfigField("boolean", "UPDATE_ENABLE_FORCE", "$updateEnableForce")
        buildConfigField("boolean", "UPDATE_ENABLE_BACKGROUND_CHECK", "$updateEnableBackgroundCheck")
        buildConfigField("boolean", "UPDATE_WIFI_ONLY_DOWNLOAD", "$updateWifiOnlyDownload")
        buildConfigField("int", "DOWNLOAD_THREADS", "$downloadThreads")
        buildConfigField("boolean", "DOWNLOAD_ENABLE_RESUME", "$downloadEnableResume")
        // 启动屏最短展示时长（毫秒，long）：下限 2000 已在脚本顶部硬锁。
        buildConfigField("long", "MIN_SPLASH_DURATION_MS", "${minSplashDurationMs}L")
        // 隐藏功能开关：「关于」长按 10 秒进配置查看页，默认 false，见脚本顶部 enableConfigViewer 说明。
        buildConfigField("boolean", "QSC_ENABLE_CONFIG_VIEWER", "$enableConfigViewer")
        // 截屏/录屏防护放行开关，默认 false（保持 FLAG_SECURE）；见脚本顶部 allowScreenshot 说明。
        buildConfigField("boolean", "ALLOW_SCREENSHOT", "$allowScreenshot")
        // HTTPS 强制开关原本只作 Manifest 占位符，这里额外暴露给配置查看页排障用（网络策略本身仍由占位符决定）。
        buildConfigField("boolean", "REQUIRE_HTTPS", "$requireHttps")
        // B 类（安全校验）开关不在此声明 —— 它们的取值随变体不同，
        // 由下方的 buildTypes 分别给出，此处声明会与变体级字段重名冲突。
    }

    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = rootProject.file(ksFile!!)
                storePassword = ksPass!!
                keyAlias = ksAlias!!
                keyPassword = ksKeyPass!!
            }
        }
    }

    buildTypes {
        // debug：安全校验可在 gradle.properties 里临时关闭（内网联调时服务端
        // version.json 往往还没填真实摘要）。默认值仍为 true，即默认行为不变。
        getByName("debug") {
            buildConfigField("boolean", "UPDATE_REQUIRE_CHECKSUM", "$debugRequireChecksum")
            buildConfigField("boolean", "UPDATE_VERIFY_APK_IDENTITY", "$debugVerifyApkIdentity")
            buildConfigField("boolean", "UPDATE_VERIFY_APK_SIGNATURE", "$debugVerifyApkSignature")
        }

        release {
            // 已开启 R8。规则见 app/proguard-rules.pro：
            // 应用自身代码与 udb/qup 两个 AAR 首版全量保留，第三方库（Compose / CameraX /
            // ML Kit / Room / OkHttp）交给 R8 裁剪优化，收益与风险兼顾。
            // mapping 输出在 build/outputs/mapping/release/mapping.txt，发版务必留档。
            isMinifyEnabled = true
            // 资源收缩开启：已补 res/raw/keep.xml 白名单（保留 @xml/* 与 @mipmap/*，
            // 覆盖 qup_file_paths / network_security_config / locales_config / 启动图标等
            // 由 Manifest 或库间接引用的资源）。发布前需在真机回归升级弹窗、通知、扫码登录。
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }

            // ── 安全校验开关：release 编译期硬锁 true ──
            //
            // 这里**故意不读取任何属性**：关掉 requireChecksum / verifyApkIdentity /
            // verifyApkSignature 中任意一项，等于允许安装一个没经过摘要比对、包名校验、
            // 签名校验的 APK —— 中间人换包的门槛直接归零。这类开关绝不能「留个配置口子
            // 方便临时关一下」，因为临时往往就是永久。
            // 需要在内网联调时跳过摘要校验，请用 debug 变体（见 QSC_DEBUG_UPDATE_* 属性）。
            buildConfigField("boolean", "UPDATE_REQUIRE_CHECKSUM", "true")
            buildConfigField("boolean", "UPDATE_VERIFY_APK_IDENTITY", "true")
            buildConfigField("boolean", "UPDATE_VERIFY_APK_SIGNATURE", "true")
        }

        // 真机验证用：走同一套 R8 规则，但用 debug 签名（可直接 adb install）。
        // 存在的理由：release 包未签名、装不上；普通 debug 包不混淆、测不出问题。
        // 注意：必须 isDebuggable = false —— AGP 8 对「debuggable + minify」的构建
        // 会强制禁用优化与混淆（构建时会打 WARNING 提示），那样的包验证不出任何东西。
        // 代价是无法 attach 调试器，但 logcat 正常可见，足够定位混淆问题。
        // 命令：./gradlew installMinifiedDebug
        create("minifiedDebug") {
            initWith(getByName("debug"))
            isMinifyEnabled = true
            isDebuggable = false
            isShrinkResources = true
            // initWith(debug) 会连 debug 的 BuildConfig 字段一起继承，而 debug 的安全
            // 开关是可关的。minifiedDebug 是**真机验证包**，要验证的就是 release 行为，
            // 安全级别必须对齐 release，因此在此覆盖为硬锁 true。
            buildConfigField("boolean", "UPDATE_REQUIRE_CHECKSUM", "true")
            buildConfigField("boolean", "UPDATE_VERIFY_APK_IDENTITY", "true")
            buildConfigField("boolean", "UPDATE_VERIFY_APK_SIGNATURE", "true")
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

    kotlin {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Robolectric 需要合并后的资源与 manifest（含 src/debug 注册的 Compose UI 测试宿主
    // Activity）；缺省关闭时 createComposeRule 启动 Activity 报 "Unable to resolve activity"
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// ── release 构建护栏：QSC_BASE_URL 协议检查（默认关闭，opt-in）─────────────
//
// 背景：gradle.properties 里的默认值是内网 http 地址（本地联调用），而早期 release 包
// 禁用明文。发版若忘记注入生产地址，构建照常成功、APK 照常产出，但安装后账号登录 /
// 云备份 / 扫码白名单**全部静默失效** —— 用户侧表现为「能打开但什么都用不了」。
//
// 但一刀切要求 https 对内网 / 私有化部署场景并不成立：生产后端就是 http 时发不了版。
// 因此改为默认放开（http 亦可打包，且同步放开明文流量，见 requireHttps），
// 需要严格保障时显式置 QSC_REQUIRE_HTTPS=true 恢复校验。
//
// 注入方式（三选一，优先级从高到低）：
//   1. 命令行：./gradlew assembleRelease -PQSC_REQUIRE_HTTPS=true
//   2. CI 环境变量：QSC_REQUIRE_HTTPS=true（scripts/package_release.py 会转成 -P 传入）
//   3. 本地：~/.gradle/gradle.properties 里写 QSC_REQUIRE_HTTPS=true（不进仓库）
val checkReleaseBaseUrl by tasks.registering {
    doLast {
        if (!requireHttps) {
            // 默认路径：不拦。仅在地址确实是明文时留一行可检索的提示，便于回溯发版配置。
            if (!baseUrl.startsWith("https://", ignoreCase = true)) {
                logger.lifecycle(
                    "[checkReleaseBaseUrl] QSC_REQUIRE_HTTPS 未开启，允许明文地址：$baseUrl" +
                        "（release 包已同步放开明文流量）"
                )
            }
            return@doLast
        }
        check(baseUrl.startsWith("https://", ignoreCase = true)) {
            """
            |QSC_REQUIRE_HTTPS=true，要求 QSC_BASE_URL 为 HTTPS，当前生效值为：$baseUrl
            |
            |该模式下 release 包禁止明文 HTTP，沿用该地址会让账号登录 / 云备份 / 扫码白名单
            |在正式包中全部失效，且安装后难以定位。
            |
            |请注入生产地址后重试，例如：
            |    ./gradlew assembleRelease -PQSC_BASE_URL=https://<生产地址>/api/v1/
            |
            |若生产后端确为 http（内网 / 私有化部署），请去掉 QSC_REQUIRE_HTTPS 或置为 false。
            |
            |CI 发版可在密钥仓库配置环境变量 QSC_BASE_URL，package_release.py 会自动传入。
            """.trimMargin()
        }
    }
}

// 挂载点：release 变体的组装任务。
// 用 afterEvaluate 是因为这些 task 由 AGP 在 android {} 求值之后才注册；
// 用 findByName 而非 named，避免 AGP 版本差异（task 名变更 / 变体未启用）时
// 整个脚本配置失败。三者是发版实际会走的路径，至少 assembleRelease 必然存在。
afterEvaluate {
    val hooked = listOf("assembleRelease", "bundleRelease", "installRelease")
        .mapNotNull { tasks.findByName(it) }
    check(hooked.isNotEmpty()) {
        "未找到任何 release 组装任务（assembleRelease / bundleRelease / installRelease），" +
            "checkReleaseBaseUrl 护栏无法挂载，请检查 AGP 版本与变体配置"
    }
    hooked.forEach { it.dependsOn(checkReleaseBaseUrl) }
}

// Robolectric 4.17 起 FileDescriptor 拦截器需访问 jdk.internal.access.SharedSecrets，
// JDK 21 模块系统默认不导出该包，单测 JVM 必须显式放行，否则全部 Robolectric 测试
// 抛「Failed to interact with raw FileDescriptor internals」。
tasks.withType<Test>().configureEach {
    jvmArgs("--add-exports=java.base/jdk.internal.access=ALL-UNNAMED")
}

dependencies {
    // ---- AndroidX 核心（2026-09 依赖审计统一升至稳定版）----
    // 版本上界受工具链约束：AGP 8.11 最高推荐 compileSdk 36，凡要求 compileSdk 37 /
    // AGP 9.1 的版本（core 1.19+、lifecycle 2.11+、navigation 2.10+、Compose 1.12+）一律不升，
    // 留待 AGP 9 升级时统一跟进。
    implementation("androidx.core:core-ktx:1.18.0")
    // 启动屏兼容层（API 26–36 统一可控时长）：installSplashScreen() +
    // setKeepOnScreenCondition 保证启动屏至少展示 2s 且初始化就绪后才退出，
    // 解决 release 包首帧过快导致 splash 一闪而过、API<31 根本没有启动屏的问题。
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    // 进程级前后台监听（ProcessLifecycleOwner）：驱动全局应用锁，自带去抖（旋转屏等短暂 stop/start 不触发）
    implementation("androidx.lifecycle:lifecycle-process:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")

    // ---- Compose ----
    // BOM 2026.06.00 为「AGP 8.x + compileSdk 36」下的最新可用线（Compose 1.11.3）；
    // 2026.08 起 ui 1.12 强制 compileSdk 37 + AGP 9.1。
    implementation(platform("androidx.compose:compose-bom:2026.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    // MaterialKolor：从种子色生成整套 Material 3 配色（明暗模式）。
    // 审计维持 2.0.0：5.x 为 KMP 重构大版本，收益低不跟。
    implementation("com.materialkolor:material-kolor:2.0.0")
    implementation("androidx.fragment:fragment:1.9.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    // AppCompat：仅服务于应用级国际化（P0 语言切换）——AppCompatActivity 是
    // AppCompatDelegate.setApplicationLocales 在 API 26-32 上的载体（autoStoreLocales
    // 自动持久化），同时它也是 FragmentActivity 子类，BiometricPrompt 的宿主要求不变。
    // 1.7.0 为该 API 线最新稳定版；1.8+ 要求更高 compileSdk，留待 AGP 9 升级统一跟进。
    implementation("androidx.appcompat:appcompat:1.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // ---- Navigation ----
    implementation("androidx.navigation:navigation-compose:2.9.8")

    // ---- 协程 ----
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0")

    // ---- 网络层 ----
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-moshi:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.squareup.moshi:moshi:1.15.1")
    implementation("com.squareup.moshi:moshi-kotlin:1.15.1")

    // ---- 本地安全存储（Room + SQLCipher）----
    // 2.6.1 与 KSP2（KSP 2.0.5 起默认）不兼容，生成 DAO 实现时 Continuation 泛型缺失 ? super，
    // 导致 TotpDao_Impl 与 TotpDao 出现 15 个"相同疑符但均不覆盖对方"编译错误；
    // 2.7.0 起官方支持 KSP2。2.8.4 → 2.8.5 为补丁升级（2026-09 依赖审计）。
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    // SQLCipher（2026-09 依赖审计迁移）：原 net.zetetic:android-database-sqlcipher 已官方弃用归档，
    // 且不支持 Android 16KB 页设备；继任者 sqlcipher-android（社区版改用 LibTomCrypt，包更小，
    // 自带 consumer ProGuard 规则）。API 变化：SQLiteDatabase.loadLibs() → System.loadLibrary("sqlcipher")、
    // SupportFactory → SupportOpenHelperFactory。4.x 数据库格式不变，存量 totp.db 直接打开。
    // 4.18+ 要求 compileSdk 37，当前工具链（AGP 8.11 / compileSdk 36）取 4.17.0。
    implementation("net.zetetic:sqlcipher-android:4.17.0")

    // ---- 生物识别应用锁 ----
    // 1.2.0-alpha05：修复 1.1.0 中弹窗被关闭/取消后再次 authenticate() 被静默忽略的问题。
    // 2026-09 依赖审计复核：官方 1.2/1.4 线至今无稳定版（最新 1.4.0-alpha07），维持 alpha05，
    // 待 stable 发布再评估升级（1.4 线有 authenticator 组合行为变化，需真机回归应用锁）。
    implementation("androidx.biometric:biometric:1.2.0-alpha05")

    // ---- 扫码（ML Kit + CameraX）----
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("androidx.camera:camera-core:1.6.2")
    implementation("androidx.camera:camera-lifecycle:1.6.2")
    implementation("androidx.camera:camera-view:1.6.2")
    implementation("androidx.camera:camera-camera2:1.6.2")

    // ---- 自建扫码库（com.qingshu.scan）：以本地 AAR 引入（与 udb / qup 一致）----
    // AAR 不携带 pom 传递依赖，库所需外部依赖须在此手动补齐（版本对齐 scan 编译版）：
    //  - core-ktx / appcompat / lifecycle-runtime-ktx 已在「AndroidX 核心」段声明
    //  - CameraX 1.6.2 已在「扫码（ML Kit + CameraX）」段声明
    //  - barcode-scanning 已在「扫码（ML Kit + CameraX）」段声明
    // 注意：scan 的 minSdk(23) < 本 app(26)，由 app 的较高 minSdk 约束生效，无冲突。
    // AAR 更新流程：在 ../scan 执行 .\gradlew assembleRelease，
    // 将 build/outputs/aar/qingshu-scan-release.aar 复制到 app/libs/scan-release.aar。
    implementation(files("libs/scan-release.aar"))

    // ---- udb 云备份存储库（AAR 引入，需手动补齐传递依赖）----
    // AAR 不携带 pom 传递依赖，以下依赖版本对齐 udb 编译版，避免运行时不兼容。
    // work / datastore / serialization 维持对齐不动。
    // 注：security-crypto 已于 2026-12 全面移除（udb TokenStore / qup SecureConfigStorage /
    // 宿主 BackupSecrets 均改为自管 AndroidKeyStore + AES/GCM），不再需要补齐。
    implementation(files("libs/udb-release.aar"))
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // ---- qup 在线升级库（AAR 引入）----
    // 传递依赖与上述声明完全重叠（okhttp / coroutines / serialization /
    // datastore / work / core-ktx 均已在依赖清单中出现），无需重复补齐。
    implementation(files("libs/qup-release.aar"))

    // ---- 测试 ----
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    // Robolectric：JVM 上跑真 Room（in-memory），验证数据库唯一索引 / DAO 行为；
    // android-all jar 首跑自动从 maven 镜像下载
    testImplementation("org.robolectric:robolectric:4.17")
    testImplementation("androidx.test:core-ktx:1.7.0")
    // WorkManager 测试支持：驱动 BackupDirtySync 防抖调度的真实入队/替换/延迟语义
    testImplementation("androidx.work:work-testing:2.9.1")
    // Compose UI 测试（Robolectric）：验证锁定覆盖层触摸独占（防穿透）等 hit-test 行为；
    // test 依赖不进 release 运行时，无需同步开源许可清单
    testImplementation(platform("androidx.compose:compose-bom:2026.06.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.compose.ui:ui-test-manifest")

    // 设备测试（androidTest）：只覆盖「JVM/Robolectric 结构上测不了」的那一层——
    // ① AndroidKeyStore（Robolectric 无此 JCA Provider）；
    // ② SQLCipher native 页级加密（Robolectric 加载不了 libsqlcipher.so，单测只能接明文 SQLite）。
    // 纯逻辑仍留在 src/test，不为凑数把可跑在 JVM 的用例搬到设备上（设备测试成本高一个量级）。
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core-ktx:1.7.0")
    // 协程：设备测试里直接用 runBlocking 驱动 Room 的 suspend DAO
    //（runBlocking 来自 coroutines-core，已随 implementation 传递进来，无需额外依赖）
}

// ============================ 开源许可清单校验（强制约束） ============================
// 约束：**新增 / 升级依赖必须同步更新「开源许可」页的清单**。
// 执行者：scripts/gen_licenses.py --check（校验）+ ThirdPartyLicenses.kt（数据源）。
//
// 为什么不直接在任务里跑 `./gradlew :app:dependencies`：那是在 Gradle 里再嵌一层
// Gradle 调用同一工程，会互相抢 `.gradle` 锁。所以改为由本工程自己把 release 运行时
// 依赖坐标导出成中间文件，交给 Python 只做比对——生成与校验共用同一份许可解析逻辑。
//
// 用法：
//   ./gradlew checkLicenses        # 校验（不通过即构建失败，错误信息给出修复命令）
//   ./gradlew exportRuntimeCoordinates  # 仅导出坐标中间文件（排查用）
// Python 解释器：默认自动探测 python3 / python / py -3，可用 -PQSC_PYTHON=<路径> 指定。
// =====================================================================================

/** 依赖坐标中间文件：每行 `group:artifact:version`，由 Gradle 产出、供 Python 脚本比对。 */
val runtimeCoordinatesFile = layout.buildDirectory.file("tmp/release_runtime_coordinates.txt")

/** 找到可用的 Python 解释器（QSC_PYTHON > python3 > python > py -3）。 */
fun resolvePython(): List<String> {
    val explicit = (project.findProperty("QSC_PYTHON") as? String)?.trim()
    if (!explicit.isNullOrEmpty()) return explicit.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val isWindows = System.getProperty("os.name").lowercase().contains("win")
    val candidates = buildList {
        add(listOf("python3") to "--version")
        add(listOf("python") to "--version")
        if (isWindows) add(listOf("py", "-3") to "-V")
    }
    for ((cmd, probe) in candidates) {
        try {
            val process = ProcessBuilder(cmd + probe).redirectErrorStream(true).start()
            val ok = process.waitFor(15, TimeUnit.SECONDS) && process.exitValue() == 0
            if (ok) return cmd
        } catch (_: Exception) {
            // 该候选不存在，继续探测下一个
        }
    }
    throw GradleException(
        "未找到 Python 解释器，无法校验开源许可清单。请安装 Python 3 后重试，" +
            "或显式指定：./gradlew checkLicenses -PQSC_PYTHON=C:/path/to/python.exe"
    )
}

val exportRuntimeCoordinates by tasks.registering {
    group = "verification"
    description = "导出 release 运行时依赖坐标清单（供开源许可清单校验比对）"
    outputs.file(runtimeCoordinatesFile)
    // 依赖集合没法作为「声明的输入」参与增量判定；一旦被判为 UP-TO-DATE，
    // 校验就会读到上一次的陈旧坐标而**假通过**——那正是本任务要防的事故，故强制每次执行。
    outputs.upToDateWhen { false }
    doLast {
        val configuration = project.configurations.getByName("releaseRuntimeClasspath")
        val lines = configuration.incoming.resolutionResult.allComponents
            // 只要真实的 Maven 模块：ProjectComponentIdentifier（本工程自身）不计入许可清单
            .filter { it.id is ModuleComponentIdentifier }
            .mapNotNull { it.moduleVersion }
            .map { "${it.group}:${it.name}:${it.version}" }
            .distinct()
            .sorted()
        val file = runtimeCoordinatesFile.get().asFile
        file.parentFile.mkdirs()
        file.writeText(lines.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
        logger.lifecycle("导出运行时依赖坐标 ${lines.size} 个 → ${file.relativeTo(rootProject.projectDir)}")
    }
}

val checkLicenses by tasks.registering {
    group = "verification"
    description = "校验第三方开源许可清单与实际依赖一致（新增 / 升级依赖必须同步更新）"
    dependsOn(exportRuntimeCoordinates)
    doLast {
        val script = rootProject.file("scripts/gen_licenses.py")
        if (!script.exists()) {
            throw GradleException("找不到许可清单生成脚本：${script.absolutePath}")
        }
        val command = resolvePython() + listOf(
            script.absolutePath,
            "--check",
            "--strict",
            "--coords",
            runtimeCoordinatesFile.get().asFile.absolutePath
        )
        val process = ProcessBuilder(command)
            .directory(rootProject.projectDir)
            .redirectErrorStream(true)
            .apply {
                // 固定 UTF-8，避免 Windows 下 Python 输出按 GBK 落地导致中文乱码
                environment()["PYTHONUTF8"] = "1"
                environment()["PYTHONIOENCODING"] = "utf-8"
            }
            .start()
        val report = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val exit = process.waitFor()
        report.trim().lines().forEach { logger.lifecycle(it) }
        if (exit != 0) {
            throw GradleException(
                "开源许可清单校验失败（退出码 $exit）。新增 / 升级依赖后请执行：" +
                    "python scripts/gen_licenses.py  （并提交 ThirdPartyLicenses.kt）"
            )
        }
    }
}

// `check` 是 Android 插件的聚合校验任务：把本约束挂在上面，避免只在被人想起来时才跑。
tasks.named("check") { dependsOn(checkLicenses) }
