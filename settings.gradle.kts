pluginManagement {
    repositories {
        // 国内镜像前置：repo.maven.apache.org 对构建节点出口限流（429 Too Many Requests），
        // 依赖首次拉取会随机失败；Gradle 按声明顺序探测，镜像命中即止、不再回源。
        // gradlePlugin/gradle-plugin 聚合源覆盖 plugin marker（含 foojay-resolver）与常规构件。
        maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
        maven { url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/") }
        google {
            content {
                includeGroupByRegex(".*android.*")
                includeGroupByRegex(".*google.*")
                includeGroupByRegex(".*mlkit.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // 国内镜像（阿里云 / 腾讯云）前置：解决网络/SSL证书问题，并规避
        // repo.maven.apache.org 的 429 限流。
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        maven { url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/") }
        mavenCentral()
    }
}

rootProject.name = "ValidatorApp"
include(":app")

// Toolchain 自动下载解析器（P2-5）：项目声明 JDK 21 toolchain 后，
// 本机无匹配 JDK 时 Gradle 经 foojay 自动下载（首次一次，缓存于 ~/.gradle/jdks）；
// 探测命中（本地 .jdks/jdk21、CI apt 安装的 openjdk-21）则不下载。
// settings 文件中 plugins 必须位于 pluginManagement 之后。
// 该插件的解析仓库来自上面的 pluginManagement.repositories（镜像已前置）。
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"
}
