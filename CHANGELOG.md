## [2.0.1] - 2026-12-25
### 🩹 修复 Bug

- [ecdb605](/-/commit/ecdb605b6f344ae27cd90339ae2c192af7da83f8) 修复(build): 适配 udb 双版本构建，libsBuild 改为发布 kv 默认版 (build_aars.py, 开发说明.md)

### 📦 构建系统

- [2d256a8](/-/commit/2d256a82e72aa067b07ff3136cc04baacb6390dd) 构建(app): 更新udb-release.aar及对应的MD5校验和 (app/libs/MD5SUMS.md5, app/libs/udb-release.aar)

## [2.0.0] - 2026-12-24

## [1.7.52] - 2026-12-24
### 🚀 新增功能

- [052c7c2](/-/commit/052c7c253113c458a148d9adac95815370549143) 新增(mock): 新增本地 Gitee API 模拟服务及相关脚本 (mock/.gitignore, mock/gen_certs.sh, mock/server.py, package.json)
- [8bd02d9](/-/commit/8bd02d90069ebca02a74e0a018c01e6578603353) 新增(backup): 任一令牌数据库改动都触发云备份自动同步 (app/src/main/java/com/qingshu/securitycenter/AppContainer.kt, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupDirtySync.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDao.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/settings/LocalOnlyPrefs.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenEditScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/backup/BackupDirtySyncTest.kt, app/src/test/java/com/qingshu/securitycenter/data/TotpRepositoryChangeNotifyTest.kt, app/src/test/java/com/qingshu/securitycenter/data/TotpRepositoryImportMergeTest.kt)

### 🩹 修复 Bug

- [0504564](/-/commit/050456436b3b3c622bbd139dfd915d3fa759c1c3) 修复(update): UI 层进度帧按 100ms 节流，避免 50Hz 全量重组 (app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt)
- [0459199](/-/commit/04591997a077e4404ca0bad8403a4bb1b09f759e) 修复(update): 速度估算改时间常数平滑，同毫秒帧不清零 (app/src/main/java/com/qingshu/securitycenter/ui/update/DownloadProgressBar.kt, app/src/test/java/com/qingshu/securitycenter/ui/update/DownloadProgressDisplayTest.kt)
- [3db7c07](/-/commit/3db7c07c036f4c5720b6b0affe6d166a9362517c) 修复(update): 固定进度区尺寸，消除下载时抽屉抖动 (app/src/main/java/com/qingshu/securitycenter/ui/update/DownloadProgressBar.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateFallbackOverlay.kt)
- [be14c95](/-/commit/be14c956009eb0562dc6e58ed9a46ceabd529b4f) 修复(backup): 多仓库场景下缺密码仓库的待备份信号不再被其它仓库的成功清掉 (app/src/main/java/com/qingshu/securitycenter/backup/BackupDirtySync.kt)

### 📝 文档更新

- [c6d6716](/-/commit/c6d67161a1c8fd72ae2077ea3e8fac2d77c3e0ac) 文档(backup): 删除确认弹窗文案与新自动同步行为保持一致 (app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

### 📦 构建系统

- [29ba270](/-/commit/29ba270b577cfb5d0faef2db8cb7787c4f846b72) 构建(app): 更新扫描库aar文件并修正其MD5校验和 (app/libs/MD5SUMS.md5, app/libs/scan-release.aar)

## [1.7.51] - 2026-12-24
### 📝 其他

- [9a3bbab](/-/commit/9a3bbabf27af32002f3d3755153f02659df3dd28) 头像图标名称改名(app): 头像图标名称改名「身份验证器」并核对语言切换 (app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

### 📝 其他

- [9e5d350](/-/commit/9e5d350a230c5b1077a74475b4a86a66b61175c9) 头像图标选择面板显示名称并支持搜索(app): 头像图标选择面板显示名称并支持搜索 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenEditScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

### 📝 其他

- [c954ff8](/-/commit/c954ff8f3c1f2a09b32698498c47c7d34a7aeda7) 令牌卡片头像补充(app): 令牌卡片头像补充 npm/115网盘/123云盘并按官网更新绿联图标 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenIcons.kt, app/src/main/res/drawable/ic_brand_115.xml, app/src/main/res/drawable/ic_brand_123pan.xml, app/src/main/res/drawable/ic_brand_npm.xml, app/src/main/res/drawable/ic_brand_ugreen.xml, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/ui/codes/TokenIconTest.kt)

### 📝 其他

- [ccb8695](/-/commit/ccb86958cf132d4ec3a236f1458975c9908ac49a) 添加项目(app): 添加项目 logo 到令牌卡片头像图标库 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenIcons.kt, app/src/main/res/drawable/ic_brand_qingshu.xml, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/ui/codes/TokenIconTest.kt)

### 📝 其他

- [f729e2a](/-/commit/f729e2a24b743947f785d882d4a9c80edec6d4ce) 令牌卡片头像补充群晖(app): 令牌卡片头像补充群晖/威联通/绿联/Vaultwarden/1Panel/宝塔/DNShe 图标 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenIcons.kt, app/src/main/res/drawable/ic_brand_1panel.xml, app/src/main/res/drawable/ic_brand_bt_panel.xml, app/src/main/res/drawable/ic_brand_dnshe.xml, app/src/main/res/drawable/ic_brand_qnap.xml, app/src/main/res/drawable/ic_brand_synology.xml, app/src/main/res/drawable/ic_brand_ugreen.xml, app/src/main/res/drawable/ic_brand_vaultwarden.xml, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/ui/codes/TokenIconTest.kt)

### 📝 其他

- [2592184](/-/commit/25921845d3548a686515570231454b3933042369) 令牌卡片头像新增(app): 令牌卡片头像新增 NAS 专用图标 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenIcons.kt, app/src/main/res/drawable/ic_brand_nas.xml, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/ui/codes/TokenIconTest.kt)

### 📝 其他

- [cf3574d](/-/commit/cf3574dd00779d7340aa5b6c28002bd868d6d404) 启动页淡出后再唤起系统身份验证弹窗(app): 启动页淡出后再唤起系统身份验证弹窗 (app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/SplashOverlay.kt)

## [1.7.50] - 2026-12-24
### 🚀 新增功能

- [0abf317](/-/commit/0abf317c412b2804625917be9d73043b8d81b3b2) 新增(splash): 改用 Compose 应用内启动层保证图标与品牌字可见 (app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/SplashOverlay.kt)

## [1.7.49] - 2026-12-24
### 🚀 新增功能

- [ada7518](/-/commit/ada75184c11b2050a44cf7267f3f2c26788ccfa9) 新增(splash): 启动屏最短时长支持 key.yml 配置并硬锁 2000ms 下限 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, gradle.properties, scripts/package_release.py)
- [0d9286d](/-/commit/0d9286d9bc46c7bf08d2b51cdc553d959bbf3f66) 新增(splash): 接入 core-splashscreen，启动屏至少 2s 且初始化就绪后退出 (THIRD-PARTY-LICENSES.md, app/build.gradle.kts, app/src/main/AndroidManifest.xml, app/src/main/assets/THIRD_PARTY_LICENSES.txt, app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/about/ThirdPartyLicenses.kt, app/src/main/res/values-night-v31/themes.xml, app/src/main/res/values-night/themes.xml, app/src/main/res/values-v31/themes.xml, app/src/main/res/values/themes.xml)

## [1.7.48] - 2026-12-23
### 🔧 工具变更

- [3500096](/-/commit/35000963fa2e971150c27a362fe7172b959b2180) 工具(release): 同步 qup-release.aar 修复 chunked 下载进度条 (app/libs/MD5SUMS.md5, app/libs/qup-release.aar)

## [1.7.47] - 2026-12-23

## [1.7.46] - 2026-12-23
### 🚀 新增功能

- [fb18e52](/-/commit/fb18e5255e04d8ba25edb3608f62334c8aac1e4d) 新增(release): 发版脚本支持 key.yml 注入 QSC_ALLOW_SCREENSHOT (docs/参数配置参考.md, scripts/package_release.py)

### 🩹 修复 Bug

- [12a2c26](/-/commit/12a2c26f12bf2b45f5d084ddf5740d98f16f21ea) 修复(update): 速度估算器按帧去重，同步 20ms 节流 AAR 与方案文档 (app/libs/MD5SUMS.md5, app/libs/qup-release.aar, app/src/main/java/com/qingshu/securitycenter/ui/update/DownloadProgressBar.kt, app/src/test/java/com/qingshu/securitycenter/ui/update/DownloadProgressDisplayTest.kt, docs/多线程下载方案.md)

## [1.7.45] - 2026-12-23

## [1.7.44] - 2026-12-23
### 🩹 修复 Bug

- [be9ad63](/-/commit/be9ad631644011f45ad5c53041ce2dafd516df26) 修复(update): 下载进度条改为实时显示并补全速度、大小与剩余时间 (app/libs/qup-release.aar, app/src/main/java/com/qingshu/securitycenter/ui/update/DownloadProgressBar.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateDrawer.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateFallbackOverlay.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/ui/update/DownloadProgressDisplayTest.kt)

### 📦 构建系统

- [7f3ab18](/-/commit/7f3ab18844104b71ad26b7be185960965e07fe32) 构建(app): 更新库文件的MD5校验和 (app/libs/MD5SUMS.md5)

## [1.7.43] - 2026-12-21
### 🔧 工具变更

- [6170216](/-/commit/6170216d0299790eeb1183db0a0c012c32d80d81) 工具(icon): 添加图标文件 logo.png、favicon.ico 和 favicon.svg (icon/favicon.ico, icon/favicon.svg, icon/logo.png)

## [1.7.42] - 2026-12-20
### 🚀 新增功能

- [29e947c](/-/commit/29e947c623aeff450b22617e8c41333b4a61e4c1) 新增(icon): 添加多尺寸图标及相关配置文件 (icon/icon-16x16.png, icon/icon-180x180.png, icon/icon-192x192.png, icon/icon-32x32.png, icon/icon-48x48.png, icon/icon-512x512.miora, icon/icon-512x512.png, icon/icon-64x64.png, icon/icon.miora, icon/icon.png)

### 🩹 修复 Bug

- [12849d4](/-/commit/12849d42df04f96b3b98c5f882e4e6af78d8ef01) 修复(app): 下载进度条修复与更新链路加固，新增截屏开关及 UI 调整 (app/build.gradle.kts, app/libs/qup-release.aar, app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/ui/auth/AuthUi.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/ConfigViewerScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/DownloadProgressBar.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateDrawer.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateFallbackOverlay.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateOverlay.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateViewModel.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, gradle.properties)

### 👷 CI/CD

- [4e2146a](/-/commit/4e2146a4410029f78c4866e5ac5e964273bd7ae6) CI(ci): 更新 release.yml 的注释说明 (.github/workflows/release.yml)

## [1.7.41] - 2026-12-20
### 👷 CI/CD

- [5382706](/-/commit/5382706f2d4b705693ec5f93e2ce231ce688fd3f) CI(.cnb.yml): 更新发版流水线配置，同步支持 public/update 产物目录 (.cnb.yml, netlify.toml)

## [1.7.40] - 2026-12-20
### 👷 CI/CD

- [6bb31dc](/-/commit/6bb31dc40943ae7e6c54b85da86ebd281e07eeab) CI(.cnb.yml): 更新 CI 配置中的仓库地址与令牌变量 (.cnb.yml)

## [1.7.39] - 2026-12-20
### 👷 CI/CD

- [a17933c](/-/commit/a17933c25159e6f424c01553b301727179aef204) CI(.cnb.yml): 添加 mfa 静态站配置及修复 CI 导出逻辑 (.cnb.yml, netlify.toml, public/index.html)

## [1.7.38] - 2026-12-20
### 📝 文档更新

- [73bb373](/-/commit/73bb3734c8e2d0e83a468234648d9adc251f586d) 文档(scripts): docs, build, ci: 更新备用下载源处理逻辑及 CI 同步流程 (.cnb.yml, docs/参数配置参考.md, scripts/package_release.py, scripts/test_package_release.py)

### 👷 CI/CD

- [44f3c80](/-/commit/44f3c805c3361843d6dbfd8b749f6830d65cdfb5) CI(.cnb.yml): 添加 GitHub Actions 工作流用于分发 update/ 到 Releases (.cnb.yml, .github/workflows/release.yml)

## [1.7.38-beta.2] - 2026-12-20
### 🚀 新增功能

- [c45f3e6](/-/commit/c45f3e6299622ca3b343e4cc6a150de806d6f461) 新增(release): 发版时备用下载源 apk 文件名自动跟 Tag 版本 (.cnb.yml, scripts/package_release.py, scripts/test_package_release.py)

### 👷 CI/CD

- [af42d26](/-/commit/af42d26beec01e63d48d4af63e93949721cac172) CI(.cnb.yml): 更新发版流水线的目标仓库为 MznStudio/mfa (.cnb.yml, docs/mfa-release-workflow.yml)

### ⏪ 回退变更

- [7693cd4](/-/commit/7693cd4d1d4106964867f0f8cd0754c473ff55dc) 回退(ci): 移除「指定 key.yml」校验构建按钮与流水线 (.cnb.yml, .cnb/web_trigger.yml)

## [1.7.38-beta.1] - 2026-12-20
### 👷 CI/CD

- [a362d75](/-/commit/a362d75669af2ff0653a4fbe093572012afebc17) CI(.cnb.yml): 添加指定密钥文件的校验构建流水线触发配置 (.cnb.yml, .cnb/web_trigger.yml)

## [1.7.38-beta.0] - 2026-12-20
### 🩹 修复 Bug

- [3ad9607](/-/commit/3ad9607c2628818e459916d3a115a75d8d7dfb70) 修复(i18n): 修复非 Activity context 取字符串导致切语言后仍是旧文案 (app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/LocalBackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/floating/FloatingEntryService.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/UiError.kt)

### 📝 其他

- [6d0ca2a](/-/commit/6d0ca2a367b6e351efb274409c7412560f362d24) 修复(i18n): 升级提示切英文后仍显示中文 (app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateErrorText.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateViewModel.kt)

### 📝 其他

- [698fd96](/-/commit/698fd9603ea650cbb2523b85e4b60a3cf322969b) 设计(app): 锁定页徽标改用藏青盾品牌图标 (app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/res/drawable-nodpi/brand_logo_s.png, app/src/main/res/drawable-nodpi/brand_logo_shield.png)

## [1.7.37] - 2026-12-20
### 🚀 新增功能

- [53e1e0f](/-/commit/53e1e0f8063b730de1e0cbaa86354ef35421366e) 新增(qsc): 令牌卡片改为点按编辑、长按复制 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)
- [b768a3f](/-/commit/b768a3fe5fc2b41dd9c31f5573cf307c1998b796) 新增(qsc): 头像图标库扩充至 65 个品牌 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenIcons.kt, app/src/main/res/drawable/ic_brand_adobe.xml, app/src/main/res/drawable/ic_brand_alibaba_cloud.xml, app/src/main/res/drawable/ic_brand_alipay.xml, app/src/main/res/drawable/ic_brand_anthropic.xml, app/src/main/res/drawable/ic_brand_apple.xml, app/src/main/res/drawable/ic_brand_baidu.xml, app/src/main/res/drawable/ic_brand_bilibili.xml, app/src/main/res/drawable/ic_brand_bitbucket.xml, app/src/main/res/drawable/ic_brand_canva.xml, app/src/main/res/drawable/ic_brand_cloudflare.xml, app/src/main/res/drawable/ic_brand_debian.xml, app/src/main/res/drawable/ic_brand_digitalocean.xml, app/src/main/res/drawable/ic_brand_dingtalk.xml, app/src/main/res/drawable/ic_brand_discord.xml, app/src/main/res/drawable/ic_brand_docker.xml, app/src/main/res/drawable/ic_brand_dropbox.xml, app/src/main/res/drawable/ic_brand_facebook.xml, app/src/main/res/drawable/ic_brand_feishu.xml, app/src/main/res/drawable/ic_brand_figma.xml, app/src/main/res/drawable/ic_brand_firebase.xml, app/src/main/res/drawable/ic_brand_gitlab.xml, app/src/main/res/drawable/ic_brand_heroku.xml, app/src/main/res/drawable/ic_brand_huawei.xml, app/src/main/res/drawable/ic_brand_instagram.xml, app/src/main/res/drawable/ic_brand_jd.xml, app/src/main/res/drawable/ic_brand_jetbrains.xml, app/src/main/res/drawable/ic_brand_kubernetes.xml, app/src/main/res/drawable/ic_brand_linux.xml, app/src/main/res/drawable/ic_brand_meta.xml, app/src/main/res/drawable/ic_brand_microsoft_teams.xml, app/src/main/res/drawable/ic_brand_mongodb.xml, app/src/main/res/drawable/ic_brand_mysql.xml, app/src/main/res/drawable/ic_brand_netease.xml, app/src/main/res/drawable/ic_brand_netlify.xml, app/src/main/res/drawable/ic_brand_nginx.xml, app/src/main/res/drawable/ic_brand_notion.xml, app/src/main/res/drawable/ic_brand_openai.xml, app/src/main/res/drawable/ic_brand_oracle.xml, app/src/main/res/drawable/ic_brand_paypal.xml, app/src/main/res/drawable/ic_brand_postgresql.xml, app/src/main/res/drawable/ic_brand_qq.xml, app/src/main/res/drawable/ic_brand_redis.xml, app/src/main/res/drawable/ic_brand_shopify.xml, app/src/main/res/drawable/ic_brand_slack.xml, app/src/main/res/drawable/ic_brand_spotify.xml, app/src/main/res/drawable/ic_brand_steam.xml, app/src/main/res/drawable/ic_brand_stripe.xml, app/src/main/res/drawable/ic_brand_supabase.xml, app/src/main/res/drawable/ic_brand_tencent_cloud.xml, app/src/main/res/drawable/ic_brand_tiktok.xml, app/src/main/res/drawable/ic_brand_ubuntu.xml, app/src/main/res/drawable/ic_brand_vercel.xml, app/src/main/res/drawable/ic_brand_volcengine.xml, app/src/main/res/drawable/ic_brand_wechat.xml, app/src/main/res/drawable/ic_brand_weibo.xml, app/src/main/res/drawable/ic_brand_wordpress.xml, app/src/main/res/drawable/ic_brand_x.xml, app/src/main/res/drawable/ic_brand_xiaomi.xml, app/src/main/res/drawable/ic_brand_zhihu.xml, app/src/main/res/drawable/ic_brand_zoom.xml, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/ui/codes/TokenIconTest.kt)
- [9321692](/-/commit/932169292f2733de33b35bad11b379892ea66664) 新增(qsc): 头像图标新增 Google/Microsoft/Amazon 品牌图标 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenIcons.kt, app/src/main/res/drawable/ic_brand_amazon.xml, app/src/main/res/drawable/ic_brand_google.xml, app/src/main/res/drawable/ic_brand_microsoft.xml, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/ui/codes/TokenIconTest.kt)
- [711a0fd](/-/commit/711a0fd8d5cde650b60a845bf2599253a82a0108) 新增(qsc): 令牌头像支持图标（自动匹配 GitHub/Gitee + 手动选择） (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenIcons.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/ui/codes/TokenIconTest.kt)
- [93bb59c](/-/commit/93bb59c93053cd8acd7a20111cb8a025b2f49a94) 新增(qsc): 令牌头像图标 icon 字段全链路（DB v6 + 备份 + 读写） (app/src/main/java/com/qingshu/securitycenter/backup/BackupModels.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDao.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDatabase.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/totp/TotpModels.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt, app/src/test/java/com/qingshu/securitycenter/backup/BackupModelsTest.kt, app/src/test/java/com/qingshu/securitycenter/data/RoomMigrationTest.kt)
- [19e758b](/-/commit/19e758b32845d52c6ac0279dd8b9cadfca9256d7) 新增(qsc): 令牌头像首字与配色跟随自定义名 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt)
- [162b9f1](/-/commit/162b9f1b3a8b2210e30a5e7539f06f213cf6ac7c) 新增(qsc): 改名卡片改为三行布局，有值才显示不占位 (app/src/main/java/com/qingshu/securitycenter/totp/TotpModels.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/test/java/com/qingshu/securitycenter/ui/codes/TokenDisplayTest.kt)
- [3cf0437](/-/commit/3cf0437686f609271c183fd9cca7d82de3c90645) 新增(qsc): 改名卡片小字显示原名称与账号，保持两行布局 (app/src/main/java/com/qingshu/securitycenter/totp/TotpModels.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/test/java/com/qingshu/securitycenter/ui/codes/TokenDisplayTest.kt)
- [41016d5](/-/commit/41016d52aa26545fce8942280d14d96316104959) 新增(qsc): 配置查看页每项显示参数键名并补全遗漏项 (app/src/main/java/com/qingshu/securitycenter/ui/settings/ConfigViewerScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)
- [7708323](/-/commit/77083234a6cd27a26a29c05c9bc25aec8c73ba29) 新增(qsc): 配置查看页补齐全部构建参数显示 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/ui/settings/ConfigViewerScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, docs/参数配置参考.md)

### 🩹 修复 Bug

- [c0e842d](/-/commit/c0e842d35e575aa85e56ca8aac16d25a573f1ab6) 修复(qsc): 改名后令牌卡片小字保留账号而非 issuer (app/src/main/java/com/qingshu/securitycenter/totp/TotpModels.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/test/java/com/qingshu/securitycenter/ui/codes/TokenDisplayTest.kt)
- [1d3d15b](/-/commit/1d3d15b8a3f54a8025f283e23b9877caa17e1d66) 修复(qsc): 悬浮面板扫描状态「是/否」改双语资源 (app/src/main/java/com/qingshu/securitycenter/floating/FloatingPanelView.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)
- [dddeeb2](/-/commit/dddeeb26bd6ff6d729c365929d12e74d098acc2c) 修复(qsc): 更新错误提示改为宿主双语映射，修复英文模式下中文混杂 (app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateErrorText.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateViewModel.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

### ♻️ 代码重构

- [b7f1023](/-/commit/b7f10238c2135f92520a851f7bd0218126e9dbd0) 重构(codes): 编辑页重排为信息卡 + 设置卡，支持实时代码显示 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenEditScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)
- [aa09efa](/-/commit/aa09efa7a1a3a56c4f20d633928ef0d703985f48) 重构(codes): 编辑页头像改为小方块预览 + 弹出选择面板 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenEditScreen.kt)
- [c480c31](/-/commit/c480c313174d1e3311bed3eb6827a0488493d69d) 重构(qsc): 令牌编辑从弹窗改为独立全屏页面 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenEditScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/NavRoutes.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

### 📝 文档更新

- [420dad8](/-/commit/420dad80a2e63cdeed3c7dc99e51704c81c78ec8) 文档(app): 改名收尾同步 NOTICE、注释与帮助文案 (NOTICE, app/proguard-rules.pro, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, docs/使用说明书.html)
- [7ea65e8](/-/commit/7ea65e8d6077ab107043640d7ffe4e8e82410584) 文档(docs): 清理长名版启动图临时稿 (docs/启动图_方案B.png, docs/启动图_方案C.png)
- [ce8383d](/-/commit/ce8383d38c27f35c10d80c046f256fbb7c756f3f) 文档(docs): 清理启动图选型临时对比稿 (docs/启动图_短名A.png, docs/启动图_短名B.png, docs/启动图_短名C.png, docs/启动图风格对比.png, docs/启动图风格对比_短名.png)
- [0f5d0eb](/-/commit/0f5d0eb2e995aa36a728fb768d4b06c31c7a17d7) 文档(docs): 更新关于卡片预览图为括号跟随新名效果 (docs/改名效果预览_关于卡片.png)
- [cea3c1d](/-/commit/cea3c1d5b82937189c9de415a7b75e30ba2e7cd7) 文档(app): 同步帮助页与文档的操作说明到当前手势 (app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, docs/UI设计样式规范.md, 使用说明.md)

### 📝 其他

- [81df4d5](/-/commit/81df4d519a01ffa0472af35251871fadbfac8460) 设计(app): 图标内盾改藏青色，盾牌收敛到桌面圆形安全区 (app/src/main/res/drawable-nodpi/splash_icon_brand.png, app/src/main/res/mipmap-hdpi/ic_launcher.png, app/src/main/res/mipmap-hdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-hdpi/ic_launcher_round.png, app/src/main/res/mipmap-mdpi/ic_launcher.png, app/src/main/res/mipmap-mdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-mdpi/ic_launcher_round.png, app/src/main/res/mipmap-xhdpi/ic_launcher.png, app/src/main/res/mipmap-xhdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-xhdpi/ic_launcher_round.png, app/src/main/res/mipmap-xxhdpi/ic_launcher.png, app/src/main/res/mipmap-xxhdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-xxhdpi/ic_launcher_round.png, app/src/main/res/mipmap-xxxhdpi/ic_launcher.png, app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png)
- [f7778d8](/-/commit/f7778d87ef69fa89ee64eac81b9ceb6743f2b770) 设计(app): 应用图标改为 G 修正版（盾牌+现有 S logo） (app/src/main/res/drawable-nodpi/splash_icon_brand.png, app/src/main/res/mipmap-hdpi/ic_launcher.png, app/src/main/res/mipmap-hdpi/ic_launcher_background.png, app/src/main/res/mipmap-hdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-hdpi/ic_launcher_round.png, app/src/main/res/mipmap-mdpi/ic_launcher.png, app/src/main/res/mipmap-mdpi/ic_launcher_background.png, app/src/main/res/mipmap-mdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-mdpi/ic_launcher_round.png, app/src/main/res/mipmap-xhdpi/ic_launcher.png, app/src/main/res/mipmap-xhdpi/ic_launcher_background.png, app/src/main/res/mipmap-xhdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-xhdpi/ic_launcher_round.png, app/src/main/res/mipmap-xxhdpi/ic_launcher.png, app/src/main/res/mipmap-xxhdpi/ic_launcher_background.png, app/src/main/res/mipmap-xxhdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-xxhdpi/ic_launcher_round.png, app/src/main/res/mipmap-xxxhdpi/ic_launcher.png, app/src/main/res/mipmap-xxxhdpi/ic_launcher_background.png, app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png)

### 📝 其他

- [e3ea683](/-/commit/e3ea68335b7bd17800a68fbe839e4b4c7e650575) 启动图定稿(docs): 启动图定稿：短名 + 全大写英文，无分隔线 (app/src/main/res/drawable-nodpi/splash_brand_text.png, docs/启动图_方案B.png, docs/启动图_方案C.png, docs/启动图_短名A.png, docs/启动图_短名B.png, docs/启动图_短名C.png, docs/启动图风格对比.png, docs/启动图风格对比_短名.png)

### 📝 其他

- [a768cc7](/-/commit/a768cc7be8059fa069ce25fc66ef749ff3b7bd4e) 启动页品牌图中文下方加英文副名(app): 启动页品牌图中文下方加英文副名 (app/src/main/res/drawable-nodpi/splash_brand_text.png)

### 📝 其他

- [985bc25](/-/commit/985bc252f5d1d4174a308d3939b459b86bba88d7) 启动页品牌图旧名改为青数身份验证器(app): 启动页品牌图旧名改为青数身份验证器 (app/src/main/res/drawable-nodpi/splash_brand_text.png)

### 📝 其他

- [c63fb1a](/-/commit/c63fb1ad3b4e9e6d70098ef8feef70f90ea1fe5e) 顶部品牌标题省略(app): 顶部品牌标题省略「青数」前缀 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

### 📝 其他

- [74ee921](/-/commit/74ee9217d1f33b8d3e7110b0ce49b648e2396b9b) 关于卡片旧名改为括号跟随新名(app): 关于卡片旧名改为括号跟随新名 (app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, docs/改名效果预览_关于卡片.png)

### 📝 其他

- [d67ec38](/-/commit/d67ec38f7bee8a1db396490009d21c321a40b420) rename(app): 旧名小字仅保留在关于信息卡片，其余位置移除 (app/src/main/java/com/qingshu/securitycenter/floating/FloatingPanelView.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt)
- [f236b1e](/-/commit/f236b1ed58d6cfa9446d3a54e1292410313f371d) rename(docs): 应用更名为青数身份验证器，卡片保留青数安全中心旧名小字 (README.md, app/src/main/assets/THIRD_PARTY_LICENSES.txt, app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/floating/FloatingPanelView.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, docs/UI设计文档.html, docs/UI设计样式规范.md, docs/UI设计稿-v2改版提案.html, docs/UI设计稿.html, docs/img/01-home.svg, docs/上线就绪评估.md, docs/使用说明书.html, docs/朋友圈九图.html, docs/项目结构与架构分析.md, scripts/gen_licenses.py, 使用说明.md, 开发说明.md)

### 🔧 工具变更

- [c050a19](/-/commit/c050a194de8b66eb409269604e74447912fd488f) 工具(qsc): package.json 增加模拟器一键运行脚本命令 (package.json)

### 👷 CI/CD

- [ed87cdc](/-/commit/ed87cdc26b15ed2144e4417321e87aa7f9840c38) CI(qsc): 同步 GitHub 时全清空 update/ 只留最新产物 (.cnb.yml, docs/GitHub更新产物同步.md)

### ✅ 测试用例

- [90805e2](/-/commit/90805e2cb917327561163c7f2fb60c5da4f67bd9) 测试(qsc): 新增一键在模拟器打开应用的脚本 (scripts/run_on_emulator.py)
- [fd77415](/-/commit/fd77415fe18317bb56455a77e07f2c4c0f99a851) 测试(qsc): 新增更新提示 toast 中英切换设备测试 (app/src/androidTest/java/com/qingshu/securitycenter/ui/update/UpdateToastI18nDeviceTest.kt)

## [1.7.36] - 2026-12-19
### ✅ 测试用例

- [e55a10b](/-/commit/e55a10b97abc950088981ea541b1076225eb943d) 测试(qsc): 覆盖网盘中文路径百分号编码的备用直链 (app/src/test/java/com/qingshu/securitycenter/ui/update/AltDownloadSourceTest.kt)

## [1.7.35] - 2026-12-19
### 🚀 新增功能

- [ea98cff](/-/commit/ea98cff9d1771eb1df8da6b770270cffed7f8701) 新增(qsc): 升级抽屉图标长按 3 秒切换备用下载源（隐藏入口） (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/ui/update/AltDownloadSource.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateDrawer.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateViewModel.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/ui/update/AltDownloadSourceTest.kt, docs/参数配置参考.md, gradle.properties, gradle.properties.example, scripts/package_release.py)

### 🩹 修复 Bug

- [f597e6f](/-/commit/f597e6ff51127a82b1de95b4ba03e355bef25cfa) 修复(qsc): 备用下载源支持无后缀网盘直链 (app/src/main/java/com/qingshu/securitycenter/ui/update/AltDownloadSource.kt, app/src/test/java/com/qingshu/securitycenter/ui/update/AltDownloadSourceTest.kt, docs/参数配置参考.md)

### 📝 文档更新

- [6572766](/-/commit/657276600edc81b519e2d1ece947cedef2d90d51) 文档(qsc): 同步备用源判定规则注释 (app/build.gradle.kts)
- [f5a4995](/-/commit/f5a4995e62a8db7f0d9bf0b28bb2a7adb6eb0ee4) 文档(docs): 新增 APK 断点续传评估方案（待用户拍板，代码未改） (docs/断点续传方案.md)

### 📦 构建系统

- [3fe292b](/-/commit/3fe292bba02e0f670b286aacc223548d5c5e9646) 构建(qsc): 注入 QSC_DOWNLOAD_ENABLE_RESUME + 更新 AAR 与文档 (app/build.gradle.kts, app/libs/qup-release.aar, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/ConfigViewerScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, docs/参数配置参考.md, docs/断点续传方案.md, gradle.properties, gradle.properties.example)

## [1.7.34] - 2026-12-19
### 📝 文档更新

- [f7e7e40](/-/commit/f7e7e40004537e7ba8f7df3f95ae614c024a992d) 文档(docs): 参数配置参考补全库侧参数与全量示例 (docs/参数配置参考.md)
- [7ac9d38](/-/commit/7ac9d38c288a5babaeae902028b3a5fefe3ea019) 文档(docs): 参数配置参考补全为全参数清单（36 项速查表 + 脚本/CI 配置） (docs/参数配置参考.md)
- [3df09e0](/-/commit/3df09e0566e7f796f7222f7e00cb58a3b8e714e4) 文档(docs): 新增参数配置参考文档 (docs/参数配置参考.md)

### 📦 构建系统

- [106f086](/-/commit/106f0862ab5b98da664bf2916526edaeec65caf4) 构建(release): isForceUpdate/autoUpdate 支持 key.yml 配置 (docs/参数配置参考.md, scripts/package_release.py)
- [abf1329](/-/commit/abf1329cf5e44684b2e59c7b40e52bf16b7fc198) 构建(ci): QSC_UPDATE_ENABLE_FORCE 支持 key.yml 裸名配置 (docs/参数配置参考.md, gradle.properties.example, scripts/package_release.py)

## [1.7.33] - 2026-12-19
### 📝 文档更新

- [7d1afed](/-/commit/7d1afede4adaf53e473c55139e22c5cb8c7822fc) 文档(docs): 新增 APK 多线程下载改造方案（待实施） (docs/多线程下载方案.md)
- [8c61b13](/-/commit/8c61b13b50bbd63d4a9ed284f2def88489cba637) 文档(docs): 整理 GitHub 更新产物同步完整步骤 (docs/GitHub更新产物同步.md)

### 📦 构建系统

- [fc8633b](/-/commit/fc8633b37205c0e5a466d0cabac8dff35c5eceef) 构建(qsc): 重出 qup AAR 覆盖 libs 并核 md5，方案文档标记已实施 (app/libs/qup-release.aar, docs/多线程下载方案.md)
- [60c7c72](/-/commit/60c7c72770c3678b6b35920e5a0e650b1edcda3d) 构建(qsc): 注入 APK 下载线程数参数并接入 UpdateConfig (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, gradle.properties)
- [ad932cb](/-/commit/ad932cb937ca163d301585afeed612663d5adb93) 构建(ci): 发版后同步 version.json 与 APK 到 GitHub update/ (.cnb.yml)

## [1.7.32] - 2026-12-19
### 🚀 新增功能

- [657fd32](/-/commit/657fd32d5caedae85057a9a42832a46f63281918) 新增(totp): 令牌操作对话框支持复用已有标签 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)
- [b252040](/-/commit/b252040b381bf23b3804bfd075d460f175dfa003) 新增(totp): 令牌支持自定义显示名（卡片大字别名+小字原名） (app/src/main/java/com/qingshu/securitycenter/backup/BackupModels.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDao.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDatabase.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/totp/TotpModels.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TagFilter.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/backup/BackupModelsTest.kt, app/src/test/java/com/qingshu/securitycenter/data/RoomMigrationTest.kt, app/src/test/java/com/qingshu/securitycenter/ui/codes/TagFilterTest.kt)

### 🩹 修复 Bug

- [33275bb](/-/commit/33275bb7a92ff1faa9bd5b815510675ead6078fd) 修复(licenses): MANUAL 表补全为权威许可事实源，根治缓存缺失导致的误报 (scripts/gen_licenses.py)
- [7a6627d](/-/commit/7a6627dbea8843d7896d6013f8b162fa895b0831) 修复(ui): 头像配色统一走应用主题源 + 登录/注册密码显隐补无障碍标签 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/login/LoginScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/register/RegisterScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

### 🔥 性能优化

- [cad9ab2](/-/commit/cad9ab2495e477e57ad69713d934756d57e46d7a) 优化(codes,backup): 收敛启动期Keystore开销与表单重复计算，删除令牌加二次确认 (app/src/main/java/com/qingshu/securitycenter/backup/BackupSecrets.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntrySheet.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

### ♻️ 代码重构

- [d08e0b1](/-/commit/d08e0b1b6c191ecac23d0d172b6dd61d9c4574ca) 重构(backup): BackupSecrets 切自管 Keystore，全面移除 security-crypto (THIRD-PARTY-LICENSES.md, app/build.gradle.kts, app/libs/qup-release.aar, app/libs/udb-release.aar, app/src/androidTest/java/com/qingshu/securitycenter/backup/BackupSecretsDeviceTest.kt, app/src/main/assets/THIRD_PARTY_LICENSES.txt, app/src/main/java/com/qingshu/securitycenter/backup/BackupSecrets.kt, app/src/main/java/com/qingshu/securitycenter/ui/about/ThirdPartyLicenses.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

### 📦 构建系统

- [6da7e22](/-/commit/6da7e22bf04012058a68967e281d7567205bdf53) 构建(app): 启用 i18n 漏翻守门（MissingTranslation 提升为 lintVital fatal） (app/build.gradle.kts)

## [1.7.32-beta.1] - 2026-10-02
### 📝 文档更新

- [89c8b01](/-/commit/89c8b01f0576096d43c9e97257de18f902833056) 文档(docs): 添加青数安全中心朋友圈九图使用手册及相关图片 (docs/朋友圈九图.html, docs/朋友圈九图/01-封面.png, docs/朋友圈九图/02-界面总览.png, docs/朋友圈九图/03-添加验证器.png, docs/朋友圈九图/04-使用与管理.png, docs/朋友圈九图/05-安全与隐私.png, docs/朋友圈九图/06-外观与主题.png, docs/朋友圈九图/07-备份与迁移.png, docs/朋友圈九图/08-更多功能.png, docs/朋友圈九图/09-FAQ与下载.png)

## [1.7.32-beta.0] - 2026-10-02
### 📝 文档更新

- [1851467](/-/commit/1851467955b47108aaffa32f8205eae9b235cd84) 文档(docs): 在使用说明书中添加开发初衷说明并更新下载信息 (docs/使用说明书.html)

## [1.7.31] - 2026-10-02
### 🚀 新增功能

- [06966cc](/-/commit/06966ccd7e1805a597b8cfc2e42b5771462414d8) 新增(app): 配置查看页同步 CDN 兜底基地址 + 空值显式标注 (app/src/main/java/com/qingshu/securitycenter/ui/settings/ConfigViewerScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.7.30] - 2026-10-02
### 🚀 新增功能

- [bb0c78e](/-/commit/bb0c78e79b8d614fe1874154fb58306f0303ce15) 新增(app): CDN 兜底基地址 + 下载全挂引导官网下载（三段式兜底链闭环） (app/build.gradle.kts, app/libs/qup-release.aar, app/src/main/java/com/qingshu/securitycenter/AppGateway.kt, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateViewModel.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, gradle.properties, scripts/package_release.py)

### 📝 其他

- [776a133](/-/commit/776a133739a02db4de28e022c97c4bef6cfd960f) add(docs): html (docs/UI设计文档.html, docs/使用说明书.html)

## [1.7.29] - 2026-10-02
### 🚀 新增功能

- [55451cf](/-/commit/55451cf304e4761a8b1dcde7f8b67e3981c574a0) 新增(settings): 应用配置查看页补列 CDN 基地址 (app/src/main/java/com/qingshu/securitycenter/ui/settings/ConfigViewerScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.7.28] - 2026-10-02
### 🚀 新增功能

- [db94e67](/-/commit/db94e67b8e17bcaf8e549336e4f75d3396d6b550) 新增(app): 支持从 CDN 基地址拼接相对路径的 APK 下载链接 (app/build.gradle.kts, app/libs/qup-release.aar, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, gradle.properties, scripts/package_release.py, scripts/release_config.json)

## [1.7.27] - 2026-10-01
### 🚀 新增功能

- [99b1e42](/-/commit/99b1e42742c1e470066a3fc027f43c27c6e88434) 新增(build): 升级容灾与官网地址 4 项支持 key.yml 注入 + 护栏补严 (app/build.gradle.kts, gradle.properties, gradle.properties.example, scripts/package_release.py)

## [1.7.26] - 2026-10-01
### 🚀 新增功能

- [856f10a](/-/commit/856f10a3019b6bb8c241bca5ab02145f46de1c0d) 新增(settings): 长按入口手势优化——arm 死区 + 时间驱动进度 + 三类取消路径 (app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt)

## [1.7.25] - 2026-10-01
### 📦 构建系统

- [ccb8bcd](/-/commit/ccb8bcd1503510eb9c4edefbb77c1e1ec63140ae) 构建(app): URL 配置护栏——坏地址构建期即失败，杜绝启动闪退进包 (app/build.gradle.kts)

## [1.7.24] - 2026-10-01
### 🩹 修复 Bug

- [806c01c](/-/commit/806c01c5adb8f8eb69dd88583e7177073293561b) 修复(settings): 开关关闭时恢复「关于」卡片点击跳许可页，修复整卡不可点 (app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt)

## [1.7.23] - 2026-10-01
### 🚀 新增功能

- [0d2b1c5](/-/commit/0d2b1c5b80e040d4f41183b1c551a296612f5e9c) 新增(settings): 「关于」长按隐藏配置入口增加总闸开关，默认关闭 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, scripts/package_release.py)
- [afc4520](/-/commit/afc45202d0c26685bd22ec4479b9a2368d74dfd4) 新增(settings): 「关于」长按 10 秒进入应用配置查看页（隐藏入口） (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/NavRoutes.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/ConfigViewerScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.7.22] - 2026-10-01
### 🔧 工具变更

- [103218d](/-/commit/103218d74f9bb0c706d36c279c7d40890a73b426) 工具(release): 版本基线对齐到最后正式版 1.7.20，消除配置漂移 (gradle.properties, scripts/release_config.json)

## [1.7.21-beta.0] - 2026-10-01
### 🩹 修复 Bug

- [7c0fbdc](/-/commit/7c0fbdcbd2d6df7aadbeb4e6e5c1b98aaca1ef1b) 修复(update): 去掉 changelog 条目的「- 」前缀，避免弹窗「• -」双重标记 (app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateDrawer.kt, scripts/package_release.py)

## [1.7.20] - 2026-10-01
### 🚀 新增功能

- [d34e888](/-/commit/d34e888c8516f0e5e807fc71e9c8a229beb4b24e) 新增(release): version.json 的 changelog 自动从 CHANGELOG.md 补齐 (scripts/package_release.py)

### ♻️ 代码重构

- [cc9d542](/-/commit/cc9d542054e585feefa252595599506e0be80e7e) 重构(release): changelog 提取按审查意见加固与优化 (scripts/package_release.py, scripts/release_config.json)

## [1.7.19] - 2026-10-01
### ⏪ 回退变更

- [2a7bb65](/-/commit/2a7bb65e0216d675ac68bb9c21f9d0f1615363fc) 回退(scripts): 彻底移除增量更新功能，回退到 8b9ece5 状态 (.cnb.yml, .cnb/web_trigger.yml, app/libs/MD5SUMS.md5, app/libs/qup-release.aar, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, scripts/delta/delta_generate.py, scripts/delta/delta_lib.py, scripts/ensure_cnb_cli.sh, scripts/package_release.py, scripts/release_config.json)

## [1.7.18] - 2026-10-01
### 🩹 修复 Bug

- [2499bb8](/-/commit/2499bb8e4f29005f70563068765694920e687855) 修复(release): 修复 patches 打印 KeyError，发布前校验增量字段结构 (scripts/package_release.py)

## [1.7.17] - 2026-09-30
### 🚀 新增功能

- [932d515](/-/commit/932d5156a11495f2a1b2ad2d1c0216add1dafa80) 新增(scripts): 增量打包改为单文件范围语义（QUPDELTA2 容器，输出仅一个 .qpd） (.cnb.yml, app/libs/qup-release.aar, scripts/delta/delta_lib.py, scripts/package_release.py)

## [1.7.16] - 2026-09-30
### 📝 其他

- [caffa43](/-/commit/caffa431445d8c5aa56037e70b7d83dee2781c65) ui(app): 「检查更新」存在新版本时标题旁追加红字「有新的版本更新」 (app/src/main/java/com/qingshu/securitycenter/ui/common/SettingsCards.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)
- [95838f9](/-/commit/95838f9e829b96caba4e6cc6be3814fdcc769f84) ui(app): 有新版本时「检查更新」入口描红框提示 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/SettingsCards.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateViewModel.kt)

## [1.7.15] - 2026-09-30
### 🚀 新增功能

- [fd084fc](/-/commit/fd084fc6a0856ba52fa209021c5167e8ba79c741) 新增(release): 支持生成多基准增量更新包，扩展基准获取逻辑 (app/libs/qup-release.aar, scripts/package_release.py, scripts/release_config.json)

## [1.7.14] - 2026-09-30
## [1.7.13] - 2026-09-30
### 🚀 新增功能

- [544de73](/-/commit/544de7366315310636df1d24d6bbe3f03d574dc5) 新增(release): 手动补打增量的基准 APK 改由脚本自取 (.cnb.yml, scripts/package_release.py)

### 🩹 修复 Bug

- [1c3e0e9](/-/commit/1c3e0e9d216cd4fdd85c6ec5c15211ea5d4df154) 修复(release): 环境自检阶段补装 cnb CLI，让 CNB 基准 APK 路径真正生效 (.cnb.yml, scripts/ensure_cnb_cli.sh, scripts/package_release.py)
- [a3ab5f9](/-/commit/a3ab5f907cd869599011cb1f888702728414845f) 修复(release): 基准 APK 改走 CNB Release 附件，修复静默回退 CDN (scripts/package_release.py)

### 📝 其他

- [68bb20e](/-/commit/68bb20eb42350b776adc4e5fdcba59756f5fafbd) 合并来自: 合并来自 feat/cnb-release-base-apk 的合并请求 #7

### 👷 CI/CD

- [005324e](/-/commit/005324ede3fe839f8df420f4addab3e32b1c8633) CI(.cnb.yml): ci, build: 增量打包免构建，直取CNB Release附件生成增量包 (.cnb.yml, scripts/package_release.py)

## [1.7.12] - 2026-09-30
### 🚀 新增功能

- [cfd8b6d](/-/commit/cfd8b6dc978b58fa9450e9fd8109898305c8e577) 新增(release): 新增从 CNB 获取基准 APK 的支持，优化增量包生成逻辑 (scripts/package_release.py, scripts/release_config.json)

## [1.7.11] - 2026-09-30
### 🚀 新增功能

- [e376586](/-/commit/e37658659f5ed1edf512b0b7313f4328a9e37d09) 新增(.cnb.yml): 新增手动增量打包流水线及脚本支持 (.cnb.yml, .cnb/web_trigger.yml, scripts/package_release.py)

## [1.7.10] - 2026-09-30
### 📦 构建系统

- [fe4b64b](/-/commit/fe4b64bbb951b25f1011402a37dbe609820f4dba) 构建(app): 更新第三方库文件及对应的MD5校验和 (app/libs/MD5SUMS.md5, app/libs/qup-release.aar, app/libs/scan-release.aar)

## [1.7.9] - 2026-09-30
### 🚀 新增功能

- [3a87a31](/-/commit/3a87a319b4dacd9404fc8482ce80a91986f14af1) 新增(scripts): 支持生成增量更新包并集成到发布流程 (.cnb.yml, scripts/delta/delta_generate.py, scripts/delta/delta_lib.py, scripts/package_release.py, scripts/release_config.json)

## [1.7.8-beta.1] - 2026-09-30
### ♻️ 代码重构

- [7279d53](/-/commit/7279d53fe6760e5464f0524950a129a39db03002) 重构(app): 替换下载方法为最佳路径下载 (app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt)

## [1.7.8-beta.0] - 2026-09-30
### 📝 其他

- [5ef8c12](/-/commit/5ef8c1226c55bd506dc3f4451c96a8e96b0121c3) 帮助页改写为分组式功能使用指南(app): 帮助页改写为分组式功能使用指南 (app/src/main/java/com/qingshu/securitycenter/ui/help/HelpTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.7.7] - 2026-09-30
### 📝 其他

- [a3c5367](/-/commit/a3c53679e88949ef4cd97aedf83c2ec38193e798) other(app): 「我的」页整合：主/子开关合并为组卡 (app/src/main/java/com/qingshu/securitycenter/ui/common/SettingsCards.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/AppLockSettings.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/FloatingEntrySettings.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.7.6-beta.0] - 2026-09-30
### 🩹 修复 Bug

- [33d03d8](/-/commit/33d03d87056f06537ffb98a05c499ea4078807cc) 修复(backup): 修复开启「自动同步」后仓库列表状态不刷新 (app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt)
- [7b45cc8](/-/commit/7b45cc880d723f13cf0b8dbfcb1695137c2c6644) 修复(backup): 调整为仅添加 TOTP 时触发自动备份 (app/src/main/java/com/qingshu/securitycenter/AppContainer.kt, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupDirtySync.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/settings/LocalOnlyPrefs.kt)
- [0b47dc4](/-/commit/0b47dc439905ae639e666fcdd3bca9376a112de4) 修复(backup): 修复开启自动备份后退出页面被自动关闭 (app/src/main/java/com/qingshu/securitycenter/backup/BackupConfig.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt)

### 📝 其他

- [042a989](/-/commit/042a989d5728375d47fd562d892a134ec47fc853) 纯本地模式下隐藏(app): 纯本地模式下隐藏「我的」页账号分组 (app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt)

### 📝 其他

- [dc2ebb4](/-/commit/dc2ebb4982959e8afef210ac9f6b2574d48b8f70) 时间同步弹窗(app): 时间同步弹窗：标准时间随秒针走字 (app/src/main/java/com/qingshu/securitycenter/ui/settings/TimeSyncSettings.kt)

### 📝 其他

- [13b6bd4](/-/commit/13b6bd41d0e7b8c77badafca8909e0737b6a074f) other(app): 「我的」页新增时间同步功能 (app/src/main/java/com/qingshu/securitycenter/network/NetworkGate.kt, app/src/main/java/com/qingshu/securitycenter/ui/icons/AppIcons.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/TimeSyncSettings.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

### 📝 其他

- [925cf0f](/-/commit/925cf0f802d66f19541ba846e2e18e4c9e7aecb9) 修复备份页面返回时不重读配置导致显示不同步(app): 修复备份页面返回时不重读配置导致显示不同步 (app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderBackupScreen.kt)

### 📝 其他

- [94f1dff](/-/commit/94f1dffe214ec4fab25a20c574c78f82d08983bb) 修复(app): 修复：开启自动云备份后各备份屏返回时状态不实时同步 (app/src/main/java/com/qingshu/securitycenter/backup/BackupConfig.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt)

## [1.7.5] - 2026-09-29
### 🩹 修复 Bug

- [0c399c6](/-/commit/0c399c6f491e3a0de7eb952198a290948cfe7dd0) 修复(backup): 门禁从「拦截→放行」时主动触发首备（修已知缺口） (app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/settings/LocalOnlyPrefs.kt)
- [9dc6ecf](/-/commit/9dc6ecfa5bde646902dfdd4786d0f4661ba65961) 修复(backup): 开启仓库/保存密码触发首备；修正开关"自动关闭"回归 (app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt)
- [0a38314](/-/commit/0a383148aeded91921c33f124d6b7c6fa8848477) 修复(backup): 恢复令牌后触发自动备份（修启用/恢复回归） (app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt)
- [67d1c07](/-/commit/67d1c07e1613293973f184367a90cd69670024dd) 修复(backup): 自动备份脏标记保留与失败分流，修复"开了却没备份" (app/src/main/java/com/qingshu/securitycenter/backup/BackupDirtySync.kt)

## [1.7.4] - 2026-09-28
### 🚀 新增功能

- [7921622](/-/commit/7921622664581ee3498d30245d67a9ef1000c0af) 新增(app): 新增悬浮徽标开关功能 (app/src/main/java/com/qingshu/securitycenter/floating/FloatingEntryController.kt, app/src/main/java/com/qingshu/securitycenter/floating/FloatingEntryService.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/FloatingEntrySettings.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.7.3] - 2026-09-28
### 🚀 新增功能

- [a7c8489](/-/commit/a7c8489039ae54650a02e638d26fd357da35599c) 新增(app): 支持 release 构建可选开启 HTTPS 严格模式 (app/build.gradle.kts, app/src/main/AndroidManifest.xml, app/src/main/res/xml/network_security_config.xml, app/src/main/res/xml/network_security_config_cleartext.xml, gradle.properties, gradle.properties.example, scripts/package_release.py, 开发说明.md)

## [1.7.2] - 2026-09-28
### 🚀 新增功能

- [574b2e2](/-/commit/574b2e241f3cb38116dfa01355d826dc1b7056d0) 新增(app): 新增悬浮入口安全状态聚合与面板交互功能 (app/src/main/java/com/qingshu/securitycenter/AppContainer.kt, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/floating/ComposeWindowLifecycleOwner.kt, app/src/main/java/com/qingshu/securitycenter/floating/FloatingBadgeView.kt, app/src/main/java/com/qingshu/securitycenter/floating/FloatingEntryController.kt, app/src/main/java/com/qingshu/securitycenter/floating/FloatingEntryService.kt, app/src/main/java/com/qingshu/securitycenter/floating/FloatingHintView.kt, app/src/main/java/com/qingshu/securitycenter/floating/FloatingPanelView.kt, app/src/main/java/com/qingshu/securitycenter/floating/SecurityStatusAggregator.kt, app/src/main/java/com/qingshu/securitycenter/floating/SecurityStatusProvider.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/FloatingEntrySettings.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.7.1-beta.0] - 2026-09-27
### 🚀 新增功能

- [e400ab3](/-/commit/e400ab339eba2bc42ce0b1effc442f018d6e097f) 新增(app): 新增安全中心悬浮入口常驻通知功能 (app/src/main/AndroidManifest.xml, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/floating/FloatingEntryController.kt, app/src/main/java/com/qingshu/securitycenter/floating/FloatingEntryService.kt, app/src/main/java/com/qingshu/securitycenter/floating/SecurityStatusProvider.kt, app/src/main/res/drawable/ic_security_status.xml, app/src/main/res/values/strings.xml)

## [1.7.0] - 2026-09-27
### 🩹 修复 Bug

- [f9b091e](/-/commit/f9b091e14ccbcd65090e9472b80ef5e9422ba4c4) 修复(theme): 深色模式下不再用硬编码颜色 (app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntrySheet.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/BottomSheetOverlay.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/ThemeSettingsDialog.kt)
- [789faae](/-/commit/789faae09e3d2dd3192208bc5aaabacd7964698a) 修复(i18n): 用户可见文案接入双语资源 (app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupCommon.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)
- [02b9a73](/-/commit/02b9a734353751c7820d49eb88387cc7ad10e8cf) 修复(totp): 非法密钥不再导致列表渲染崩溃 (app/src/main/java/com/qingshu/securitycenter/totp/Base32.kt, app/src/main/java/com/qingshu/securitycenter/totp/TotpGenerator.kt)

### ♻️ 代码重构

- [9e5233e](/-/commit/9e5233ee06ebd371ac287c91775dbc6ca2ffa8fd) 重构(ui): UI 常量收敛为单一事实源 (app/src/main/java/com/qingshu/securitycenter/ui/auth/AuthUi.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/login/LoginScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/register/RegisterScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt)
- [c1fb600](/-/commit/c1fb60077f4a973e97d4526cdb4f026a247808bf) 重构(backup): 备份域常量收敛为单一事实源 (app/src/main/java/com/qingshu/securitycenter/backup/BackupConfig.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupCrypto.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupModels.kt, app/src/main/java/com/qingshu/securitycenter/backup/RepoConfigExchange.kt, app/src/main/java/com/qingshu/securitycenter/backup/RepoImport.kt)

### 📝 其他

- [7b49fc5](/-/commit/7b49fc5dfb1bdb9a227768ab9034b8dedc3877be) qsc(app): 修语言判定错标、中文标点、头像与扫描遮罩的明暗割裂 (app/libs/MD5SUMS.md5, app/libs/qup-release.aar, app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/LanguageSettingsDialog.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt)
- [7b1afcb](/-/commit/7b1afcbcf03b92a9fd787f17a2afd5cc9935f739) qsc(app): 升级模块 7 个写死开关改由 BuildConfig 注入，安全项在 release 硬锁 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, gradle.properties)

### 🔧 工具变更

- [432848d](/-/commit/432848db89a2af48ebef199d6468a9cae08325f5) 工具(app): 更新三个 AAR 到 qup/scan/udb 硬编码整改后的产物 (app/libs/MD5SUMS.md5, app/libs/qup-release.aar, app/libs/scan-release.aar, app/libs/udb-release.aar)

### 📦 构建系统

- [0923da7](/-/commit/0923da7173b9c56cdf79504f13e5c8cd03fbbaa4) 构建(app): release 构建拦截非 HTTPS 的 BASE_URL (app/build.gradle.kts, gradle.properties, scripts/package_release.py)

## [1.6.27] - 2026-09-25
### 📦 构建系统

- [a5d1571](/-/commit/a5d1571c18729aaf7ba32b4bb07dfaa21483379c) 构建(app): 更新 scan-release.aar 的 MD5 校验和 (app/libs/MD5SUMS.md5)

## [1.6.26-beta.0] - 2026-09-25
### 🚀 新增功能

- [0e5c1cc](/-/commit/0e5c1cceb26a57dd1287a4bd5992e0cf19875de3) 新增(scan): 候选缩略卡强调色跟随主题主色并固定取景框尺寸 (app/libs/scan-release.aar, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt)

## [1.6.25] - 2026-09-25
### 🚀 新增功能

- [25cbb15](/-/commit/25cbb15b5c7b7d87e65e0c71cbb3951ed5dc00b4) 新增(scan): 新增扫一扫 v2 取景框样式及图片导入入口 (app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/res/drawable/ic_image.xml)

## [1.6.24-beta.0] - 2026-09-24
### 🚀 新增功能

- [f1a5a42](/-/commit/f1a5a428f3324462aa21600c17bc599ebf7ad45e) 新增(app): 更新空态UI，新增双添加入口与钥匙图标 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/res/drawable/ic_key.xml, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.6.23] - 2026-09-24
### 🚀 新增功能

- [e124fc2](/-/commit/e124fc220146e36523a415b9262d251517d45b4f) 新增(ui): 调整扫描页底部结果卡及导航栏适配设计稿 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt)

## [1.6.22-beta.2] - 2026-09-24
### 🚀 新增功能

- [8dfb937](/-/commit/8dfb937567f6e37a0e375c2c2d2649cd1f2169e6) 新增(app): 按设计稿重构界面组件并新增交互元素 (app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntrySheet.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntryWidgets.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/Chip.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/SettingsCards.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/AppLockSettings.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/res/drawable/ic_close.xml, app/src/main/res/drawable/ic_fingerprint.xml, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.6.22-beta.1] - 2026-09-24
### 📝 文档更新

- [be88a43](/-/commit/be88a43c102f0c67d87abd5c7d6a790f43c9554a) 文档(docs): 添加青数安全中心 UI 设计样式规范文档 (docs/UI设计样式规范.md, docs/UI设计稿-v2改版提案.html)

## [1.6.22-beta.0] - 2026-09-24
### 🚀 新增功能

- [21b8716](/-/commit/21b8716538524acf97cdd1944d7ba391c240838d) 新增(app): 添加十二季节色主题并统一调整组件圆角大小 (app/src/main/java/com/qingshu/securitycenter/ui/about/LicensesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/auth/AuthUi.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupCommon.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderBackupScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntrySheet.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntryWidgets.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/BottomSheetOverlay.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/SettingsCards.kt, app/src/main/java/com/qingshu/securitycenter/ui/help/HelpTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/login/LoginScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/register/RegisterScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/ThemePrefs.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/ThemeSettingsDialog.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateDrawer.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateFallbackOverlay.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.6.21] - 2026-09-24
### 🚀 新增功能

- [3c46eed](/-/commit/3c46eed2a594b488394014ed907a12e74b285a27) 新增(app): 重构底部导航栏为悬浮覆盖层，优化内容滚动体验 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, docs/UI设计稿.html)

## [1.6.20-beta.6] - 2026-09-23
### 🩹 修复 Bug

- [8240932](/-/commit/824093245eec3903adf7c53322560336def66fde) 修复(app): 修复品牌标题栏图标与标题未居中的问题 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt)

## [1.6.20-beta.5] - 2026-09-23
### ♻️ 代码重构

- [9e59820](/-/commit/9e59820101e3766ebee77d8d28a17483bada0ebd) 重构(app): 将帮助入口移至代码页顶部标题栏 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.6.20-beta.4] - 2026-09-23
### 🚀 新增功能

- [49f3fbb](/-/commit/49f3fbb51f72e43f91458bdad1ce2b620d8b0550) 新增(app): 将帮助入口移至设置关于页并重构底部导航 (app/src/main/java/com/qingshu/securitycenter/ui/auth/AuthUi.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/help/HelpTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/NavRoutes.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.6.20-beta.3] - 2026-09-23
### 🚀 新增功能

- [9216647](/-/commit/92166473b610e89dfccd760cb483b3ac30b2d564) 新增(app): 新增仅含应用名的品牌标题条用于帮助和我的页 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt)

## [1.6.20-beta.2] - 2026-09-23
### 🚀 新增功能

- [fd6ab3c](/-/commit/fd6ab3c6a6e3a1caf2ac6998eb65b1ddd580aad1) 新增(backup): 添加独立的云备份帮助页 (app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupHelpScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/NavRoutes.kt)

## [1.6.20-beta.1] - 2026-09-23
### 🚀 新增功能

- [ca3af65](/-/commit/ca3af65748e2ddd20939e2540f28880ef00d3152) 新增(app): 为备份导入/导出添加模态进度提示 (app/src/main/java/com/qingshu/securitycenter/backup/BackupProgress.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/LocalBackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupCommon.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/LocalBackupCard.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderBackupScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.6.20-beta.0] - 2026-09-23
### 🩹 修复 Bug

- [7d3a420](/-/commit/7d3a420cad48496401ad6f30643a2478fab6c54c) 修复(backup): 修复备份配置并发写覆盖丢失的问题 (app/src/main/java/com/qingshu/securitycenter/backup/BackupConfig.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt, package.json)

## [1.6.19] - 2026-09-22
### 🚀 新增功能

- [59b5bd1](/-/commit/59b5bd14ecb379f12ce17d1bb17f6feb2b6ab40a) 新增(app): 添加 AAR 闭环构建脚本及相关文档 (app/libs/MD5SUMS.md5, build_aars.py, 开发说明.md)

## [1.6.18] - 2026-09-22
### 🚀 新增功能

- [6761859](/-/commit/6761859cb42462b237469708b03a77d95d697ae7) 新增(app): 添加升级和备份接口的兜底配置 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/backup/BackupTokenCheck.kt, gradle.properties, gradle.properties.example)

## [1.6.17-beta.3] - 2026-09-22
### 🚀 新增功能

- [d82fbe8](/-/commit/d82fbe8c5aa9069a8df6e51b3fbce163b6115108) 新增(backup): 支持 GitHub/Gitee API 配置并添加故障转移机制 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/backup/BackupTokenCheck.kt, gradle.properties, gradle.properties.example)

## [1.6.17-beta.2] - 2026-09-22
### 🚀 新增功能

- [6eac5be](/-/commit/6eac5be836df9990c4ef7b20d82f73da5a95613e) 新增(app): 添加备份导入导出的加解密相关文本 (app/src/main/res/values-en/strings.xml)

## [1.6.17-beta.1] - 2026-09-22
### 🔥 性能优化

- [f367e47](/-/commit/f367e473ca872b800c99985d4a88fe4ff40dda67) 优化(app): 将导入逻辑拆分并移至 IO 线程避免主线程卡顿 (app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt)

## [1.6.17-beta.0] - 2026-09-22
### 🚀 新增功能

- [739dfa9](/-/commit/739dfa98af22c58e2fb0009ff947e2c255d96e72) 新增(app): 新增备份配置导出加密功能及导入解密支持 (app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/RepoConfigExchange.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/backup/RepoConfigExchangeTest.kt)

## [1.6.16] - 2026-09-21
### 🔧 工具变更

- [0f8aa59](/-/commit/0f8aa59a197ebc6c3df9ba7396da8c414a679fd2) 工具(app): 清理无用的github同步流水线并更新备份管理器 (.cnb.yml, .cnb/web_trigger.yml, app/libs/udb-release.aar, app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt)

## [1.6.15-beta.7] - 2026-09-21
### 🚀 新增功能

- [fd4a41b](/-/commit/fd4a41b1da92feff8416fe90977b2ba550f60592) 新增(androidTest): 补设备侧加密存储测试（Keystore + SQLCipher 落盘） (app/build.gradle.kts, app/src/androidTest/java/com/qingshu/securitycenter/data/local/KeystoreManagerDeviceTest.kt, app/src/androidTest/java/com/qingshu/securitycenter/data/local/db/TotpDatabaseDeviceTest.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDatabase.kt)

### 🔧 工具变更

- [e83154a](/-/commit/e83154ad1534da9ebea6804f2197a9f57e5e72c1) 工具(deps): 更新 scan AAR 至 minSdk 23 (app/libs/scan-release.aar)

## [1.6.15-beta.6] - 2026-09-21
### 🚀 新增功能

- [b82923b](/-/commit/b82923bd571960a3869ebea6ab91418c5a419170) 新增(codes): add tag filter function for token list (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TagFilter.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/ui/codes/TagFilterTest.kt)

### ✅ 测试用例

- [569adca](/-/commit/569adca34fe457938a8859a69327899cbdc5bf94) 测试(auth): 迁移应用锁覆盖层测试到 compose test v2 (app/src/test/java/com/qingshu/securitycenter/auth/AppLockOverlayTest.kt)

## [1.6.15-beta.5] - 2026-09-21
### ♻️ 代码重构

- [3cea623](/-/commit/3cea62345933eefd7ff08fdf9decf6391727227f) 重构(app): 统一修复注解作用域并更新剪贴板API (app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/ApiModels.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/dto/AuthDto.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/dto/QrDto.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupCommon.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntrySheet.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/ClipboardText.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/UiError.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/ThemePrefs.kt)

## [1.6.15-beta.4] - 2026-09-21
### ♻️ 代码重构

- [468ec07](/-/commit/468ec071d0b19858a80f61563551efeaa92f4389) 重构(backup,licenses,scan): 优化正则与异步IO处理 (app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, app/src/main/java/com/qingshu/securitycenter/ui/about/LicensesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderBackupScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt)

## [1.6.15-beta.3] - 2026-09-20
### 🚀 新增功能

- [8519b4f](/-/commit/8519b4f5faccdb8c47e271b1f55b433d37e0d02a) 新增(app): 新增令牌置顶功能，支持排序与备份同步 (app/src/main/java/com/qingshu/securitycenter/backup/BackupModels.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDao.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDatabase.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/totp/TotpModels.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/backup/BackupModelsTest.kt, app/src/test/java/com/qingshu/securitycenter/data/RoomMigrationTest.kt)

## [1.6.15-beta.2] - 2026-09-20
### 📦 构建系统

- [eb822d4](/-/commit/eb822d4efe81ff35f635e07fc0e7f6efb2629e06) 构建(app): 更新app依赖的qup和udb release库 (app/libs/qup-release.aar, app/libs/udb-release.aar)

## [1.6.15-beta.1] - 2026-09-20
### 🩹 修复 Bug

- [5a5ebbf](/-/commit/5a5ebbfd98e87847242819bc639859cca16b3799) 修复(db): 显式启用WAL模式提升读写性能 (app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDatabase.kt)

## [1.6.15-beta.0] - 2026-09-20
### ♻️ 代码重构

- [10db5e6](/-/commit/10db5e6cddff0fddd435c716e8383ebc2e477d9d) 重构(codes): 优化令牌列表重绘性能，拆分组件订阅tick (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/Theme.kt)

## [1.6.14] - 2026-09-19
### ♻️ 代码重构

- [e480b3b](/-/commit/e480b3bc0b9d37f2ed2d0224b34a5ee91445014a) 重构(settings): fix language dialog freeze issue on locale change (app/src/main/java/com/qingshu/securitycenter/ui/settings/LanguageSettingsDialog.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt)

## [1.6.13] - 2026-09-19
### 📦 构建系统

- [43b1114](/-/commit/43b11141a1f932dc82035e75a15971a6a49db1d1) 构建(app): 调整ABI过滤仅保留arm64-v8a，优化包体积 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateViewModel.kt)

## [1.6.12] - 2026-09-19
### ♻️ 代码重构

- [8c59969](/-/commit/8c59969173c85cf7dbd539b0c325d7dcf2140830) 重构(settings): 重构设置页布局，新增分组标题与协议页UI优化 (app/src/main/java/com/qingshu/securitycenter/ui/about/LicensesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/SettingsCards.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.6.11] - 2026-09-19
### 🔧 工具变更

- [13adfab](/-/commit/13adfab580f43257cce8d198508edb2bef358ddb) 工具(license): 回退为 Apache-2.0 (LICENSE, NOTICE, THIRD-PARTY-LICENSES.md, scripts/gen_licenses.py, 开发说明.md)
- [f9d47a2](/-/commit/f9d47a240616b006f6ebf167f9860b4757871428) 工具(license): 项目许可证由 Apache-2.0 切换为 GPL-3.0（含 NOTICE/第三方清单/生成脚本/开发说明） (LICENSE, NOTICE, THIRD-PARTY-LICENSES.md, scripts/gen_licenses.py, 开发说明.md)

## [1.6.10-beta.3] - 2026-09-19
### 🚀 新增功能

- [ba55f57](/-/commit/ba55f5728a1525f3faa662e42a62732226493eae) 新增(about): 新增内置完整开源协议文本查看功能 (LICENSE, NOTICE, THIRD-PARTY-LICENSES.md, app/src/main/assets/THIRD_PARTY_LICENSES.txt, app/src/main/java/com/qingshu/securitycenter/ui/about/LicensesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/about/ThirdPartyLicenses.kt, app/src/main/res/values/strings.xml, docs/上线就绪评估.md, scripts/gen_licenses.py, 开发说明.md)

## [1.6.10-beta.2] - 2026-09-19
### 📝 文档更新

- [c3a2e32](/-/commit/c3a2e32b9331d00350aa8a902607eb030ab9fc2e) 文档(docs): add user manual and feature illustration images (README.md, docs/img/01-home.svg, docs/img/02-add-token.svg, docs/img/03-token-refresh.svg, docs/img/04-scan-login.svg, docs/img/05-app-lock.svg, docs/img/06-backup.svg, docs/img/07-update.svg, docs/img/08-pure-local.svg, 开发说明.md)

## [1.6.10-beta.1] - 2026-09-19
### 📝 文档更新

- [2dc87f2](/-/commit/2dc87f20d7e7d5942792b4a11547603f8f8b3a11) 文档(docs): 更新代码审查清单并新增绑定设备安全校验评估文档 (docs/代码审查与质量优化清单.md, docs/绑定设备安全校验评估.md)

## [1.6.10-beta.0] - 2026-09-19
### 📝 文档更新

- [b24db20](/-/commit/b24db206ffef11d71f39747d879ade9870e522c6) 文档(docs): add 扫码绑定安全中心设计方案及索引 (docs/代码审查与质量优化清单.md, docs/扫码绑定安全中心设计方案.md)

## [1.6.9] - 2026-09-19
### 📝 文档更新

- [5cc352c](/-/commit/5cc352cb5b9591702b33f08739100ed2aa661c78) 文档(docs): add release threshold review record for 2026-09-19 (docs/代码审查与质量优化清单.md)

## [1.6.8-beta.9] - 2026-09-19
### 🩹 修复 Bug

- [7b0cb4b](/-/commit/7b0cb4bf7310ac1bac6d721b56e5864186cbbede) 修复(app): 批量修复多类质量缺陷，完成第三批代码优化 (app/libs/scan-release.aar, app/libs/udb-release.aar, app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, app/src/main/java/com/qingshu/securitycenter/data/local/TokenStore.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/test/java/com/qingshu/securitycenter/data/local/TokenStoreTest.kt, docs/代码审查与质量优化清单.md)

## [1.6.8-beta.8] - 2026-09-19
### 🩹 修复 Bug

- [f495f1a](/-/commit/f495f1a3fda99374d4d4df8d43442bd297f32140) 修复(backup&udb): 完成第二批代码质量缺陷修复 (app/libs/qup-release.aar, app/libs/udb-release.aar, app/src/main/java/com/qingshu/securitycenter/backup/BackupDirtySync.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, docs/代码审查与质量优化清单.md)

## [1.6.8-beta.7] - 2026-09-19
### 🩹 修复 Bug

- [e5f31ca](/-/commit/e5f31caa41f9c1116e5d459f90432b9cc5e6b109) 修复(app): 修复多类崩溃与主线程阻塞问题，完善代码健壮性 (app/libs/scan-release.aar, app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/auth/AppLockPassword.kt, app/src/main/java/com/qingshu/securitycenter/auth/AppLockPrefs.kt, app/src/main/java/com/qingshu/securitycenter/totp/Totp.kt, app/src/main/java/com/qingshu/securitycenter/totp/TotpGenerator.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/AppLockSettings.kt, app/src/test/java/com/qingshu/securitycenter/auth/AppLockTest.kt, app/src/test/java/com/qingshu/securitycenter/totp/TotpAlgorithmsTest.kt, docs/代码审查与质量优化清单.md)

## [1.6.8-beta.6] - 2026-09-19
### 📝 文档更新

- [b2091fe](/-/commit/b2091fe5f3c507d696ce53be3cc96d038d53b91a) 文档(app): update code review checklist with completed UdbSync bidirectional sync (app/libs/udb-release.aar, docs/代码审查与质量优化清单.md)

## [1.6.8-beta.5] - 2026-09-19
### 📝 文档更新

- [7100d83](/-/commit/7100d835232c92096f68013bba4351df973d56f3) 文档(app): update code review checklist to mark all items processed (app/libs/qup-release.aar, app/libs/udb-release.aar, docs/代码审查与质量优化清单.md)

## [1.6.8-beta.4] - 2026-09-19
### 🔥 性能优化

- [9b81934](/-/commit/9b8193428f71ae14ff6290d3850d6198bdef3ce5) 优化(app): perf&fix: 完成P2级代码质量优化，修复多项缺陷与性能问题 (app/libs/qup-release.aar, app/src/main/java/com/qingshu/securitycenter/data/local/TokenStore.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/ApiClient.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/totp/Hotp.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt, docs/代码审查与质量优化清单.md)

## [1.6.8-beta.3] - 2026-09-19
### 📝 文档更新

- [0159d41](/-/commit/0159d41e4e849e559190f0aa1ff1b01ba6eb3cf7) 文档(app): 更新代码审查清单，完成第三批P1缺陷修复 (app/libs/scan-release.aar, app/libs/udb-release.aar, docs/代码审查与质量优化清单.md)

## [1.6.8-beta.2] - 2026-09-19
### 📝 文档更新

- [b215806](/-/commit/b21580614766479b7b7f35e5145da303998f503f) 文档(app): 更新代码审查清单，标记P1-3/P1-4/P1-7修复完成 (app/libs/qup-release.aar, app/libs/udb-release.aar, docs/代码审查与质量优化清单.md)

## [1.6.8-beta.1] - 2026-09-19
### ♻️ 代码重构

- [bec6c17](/-/commit/bec6c170a84d3f932fab9c5daf3de2f26569f78b) 重构(totp/backup): 完成第一批性能与正确性优化 (app/src/main/java/com/qingshu/securitycenter/backup/BackupCrypto.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/totp/Base32.kt, app/src/main/java/com/qingshu/securitycenter/totp/SteamTotp.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntrySheet.kt, app/src/test/java/com/qingshu/securitycenter/backup/BackupCryptoTest.kt, docs/代码审查与质量优化清单.md)

## [1.6.8-beta.0] - 2026-09-19
### 📝 文档更新

- [d3c38d0](/-/commit/d3c38d09dda3d49b5f428b30915c7e621582594a) 文档(docs): 新增Android工作区代码审查与质量优化清单 (docs/代码审查与质量优化清单.md)

## [1.6.7] - 2026-09-18
### 📦 构建系统

- [d40309d](/-/commit/d40309d0b182b5db221b14d91c4ce96a9bf9cbdc) 构建(app): 更新依赖aar并升级targetSdk到36 (app/build.gradle.kts, app/libs/qup-release.aar, app/libs/udb-release.aar)

## [1.6.6] - 2026-09-18
### 🚀 新增功能

- [ac3f6f8](/-/commit/ac3f6f85ec52d63aad7afbee04a001a26e688dc8) 新增(app): 完成APK体积优化与文字扫描模式移除 (app/build.gradle.kts, app/libs/scan-release.aar, app/src/main/java/com/qingshu/securitycenter/ui/about/ThirdPartyLicenses.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/res/raw/keep.xml, docs/APK体积优化分析.md)

## [1.6.5] - 2026-09-18
### 🩹 修复 Bug

- [f9149a1](/-/commit/f9149a18d10b1034a1f8ee30300cb4e9b6c58e12) 修复(build): 依赖仓库镜像前置，规避 Maven Central 429 限流 (settings.gradle.kts)

### 📝 其他

- [3da0c28](/-/commit/3da0c2835656874b27b3406a4e93a41336d3ef2e) 合并来自: 合并来自 auto/fix-gradle-429-repos-679f 的合并请求 #5

## [1.6.4] - 2026-09-17
### ♻️ 代码重构

- [9ce5643](/-/commit/9ce56430f529fd2cf3e2599f18fef0bdad408c33) 重构(scan): update scan overlay display logic and comments (app/libs/scan-release.aar, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt)

## [1.6.3-beta.2] - 2026-09-17
### ♻️ 代码重构

- [7be3c54](/-/commit/7be3c54ea19ddd0ef70317090f835c0e1b0d3574) 重构(auth): 重构应用锁逻辑，适配多验证通道优化 (app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/auth/BiometricAuthenticator.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/AppLockSettings.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/auth/AppLockOverlayTest.kt, app/src/test/java/com/qingshu/securitycenter/auth/AppLockTest.kt, docs/AppLock优化文档.md, docs/项目结构与架构分析.md, 使用说明.md)

## [1.6.3-beta.1] - 2026-09-17
### ♻️ 代码重构

- [3319ff9](/-/commit/3319ff98f20a8a3678407053044b257d6afc6657) 重构(auth): 重构应用锁为密码+指纹双通道，移除设备凭据回退 (app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/auth/AppLockPassword.kt, app/src/main/java/com/qingshu/securitycenter/auth/AppLockPrefs.kt, app/src/main/java/com/qingshu/securitycenter/auth/BiometricAuthenticator.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/AppLockSettings.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/auth/AppLockTest.kt, docs/AppLock优化文档.md, docs/项目结构与架构分析.md, 使用说明.md)

## [1.6.3-beta.0] - 2026-09-17
### 🩹 修复 Bug

- [b56b95e](/-/commit/b56b95ee278ac29bb3778fbb30092dc393349b34) 修复(auth): 修复应用锁旋转、外跳场景误锁问题 (app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/test/java/com/qingshu/securitycenter/auth/AppLockTest.kt, docs/AppLock优化文档.md)

## [1.6.2] - 2026-09-17
### 🚀 新增功能

- [da05ae9](/-/commit/da05ae9fa8e7c6586390df14f075384dd175b40a) 新增(scan): add extracted links display and clickable opening in scan results (app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.6.1-beta.7] - 2026-09-17
### ♻️ 代码重构

- [20bdb50](/-/commit/20bdb509706637c9b7b57104086516d1112cf2ee) 重构(scan): 优化二维码扫描处理逻辑，区分登录二维码和普通二维码 (app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt)

## [1.6.1-beta.6] - 2026-09-17
### ♻️ 代码重构

- [97c53be](/-/commit/97c53be810a7a7da19585361da8e598511b2105c) 重构(scan): 移除多码选择弹窗，改用扫码库原生选择逻辑 (app/libs/scan-release.aar, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.6.1-beta.5] - 2026-09-17
### 🚀 新增功能

- [7fa37ca](/-/commit/7fa37ca0d469f9d376d460c2e103552f911ff6db) 新增(scan): add multi-code detection selection prompt for camera scan (app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.6.1-beta.4] - 2026-09-17
### 🚀 新增功能

- [7983bd7](/-/commit/7983bd774f74ff42548d85c5c69b3df3a9156600) 新增(scan): add support for auto adding imported TOTP codes (app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt)

## [1.6.1-beta.3] - 2026-09-17
### 🚀 新增功能

- [ce73f40](/-/commit/ce73f4033d4d0bed1578db6a0eca068df0c2608f) 新增(scan): 新增通用扫描能力与结果面板 (app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml)

## [1.6.1-beta.2] - 2026-09-17
### 📝 文档更新

- [80f6e00](/-/commit/80f6e00169d84392838d05e1c534de55a6000c42) 文档(docs): 新增综合扫描报告，覆盖登录流程与TOTP录入环节 (docs/综合扫描报告_登录流程与TOTP录入.md)

## [1.6.1-beta.1] - 2026-09-17
### 📦 构建系统

- [308bd12](/-/commit/308bd120c6c345a1c14485de9e0761379804ad1b) 构建(gradle.properties): update app version name to 1.6.0 (gradle.properties)

## [1.6.1-beta.0] - 2026-09-17
### 🚀 新增功能

- [f446da9](/-/commit/f446da968089e0e0dd568389770ffa4a83738596) 新增(app): 接入自建扫码库替换原生ML Kit扫码实现 (app/build.gradle.kts, app/libs/scan-release.aar, app/proguard-rules.pro, app/src/main/java/com/qingshu/securitycenter/ui/about/ThirdPartyLicenses.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, settings.gradle.kts)
- [490f832](/-/commit/490f83251e6987f4ebea91b413396c3a77bf9248) 新增(settings): add local scan library submodule dependency (settings.gradle.kts)

### 📦 构建系统

- [d1ce32d](/-/commit/d1ce32da441ef6922ee385bfd21e764b65ceff78) 构建(app): 升级targetSdk到35并补充说明原因 (app/build.gradle.kts)
- [34e0a1a](/-/commit/34e0a1add7a785ba8a459e835438334732bb7827) 构建(gradle.properties): 移除gradle wrapper镜像源配置 (gradle.properties)

## [1.6.0] - 2026-09-17
### 📝 文档更新

- [79f49f6](/-/commit/79f49f61a3f611d7c816076c5e0fe5d79550658a) 文档(docs): add qsc 使用说明和扫码链路分析文档 (docs/扫码链路分析文档.md, 使用说明.md)

## [1.5.16] - 2026-09-17
## [1.5.15-beta.1] - 2026-09-17
### 🔧 工具变更

- [834498f](/-/commit/834498f17c44a955ba689a6e7d2b551ce2031fa0) 工具(.cnb.yml): update import url and fix empty line (.cnb.yml, .cnb/web_trigger.yml)

## [1.5.15-beta.0] - 2026-09-17
### 🚀 新增功能

- [a495131](/-/commit/a4951317970f210c06e5bb6ac8e8ac3ccb25a75a) 新增(ci): add github sync web trigger task (.cnb.yml, .cnb/web_trigger.yml)

## [1.5.14] - 2026-09-17
### 🩹 修复 Bug

- [d077182](/-/commit/d0771826c4eb538386405dbd26df5261bbe8325d) 修复(BackupViewModel): 擦除未使用的明文密码参数 (app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt)

## [1.5.13] - 2026-09-17
### ♻️ 代码重构

- [bd6820d](/-/commit/bd6820d0c8752397f5b2f175003f68da0b09c033) 重构(app): 完成第二轮项目综合优化 (app/src/main/java/com/qingshu/securitycenter/backup/BackupSecrets.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/LocalBackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDao.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/ApiClient.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntrySheet.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntryWidgets.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateDrawer.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateFallbackOverlay.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateOverlay.kt, docs/项目综合优化文档.md)

## [1.5.12] - 2026-09-17
### 🚀 新增功能

- [807876b](/-/commit/807876b375101979f8dbf8c4320d42204b399050) 新增(app): 实现应用锁功能并完善相关测试与配置 (app/build.gradle.kts, app/src/debug/AndroidManifest.xml, app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/auth/AppLockPrefs.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/TestApp.kt, app/src/test/java/com/qingshu/securitycenter/auth/AppLockOverlayTest.kt, app/src/test/java/com/qingshu/securitycenter/auth/AppLockTest.kt, app/src/test/resources/robolectric.properties)

## [1.5.11-beta.0] - 2026-09-17
### 📝 文档更新

- [1a3ba47](/-/commit/1a3ba479c5d536d816d077b42b215ab0e9910ac5) 文档(docs): 新增AppLock专项优化文档 (docs/AppLock优化文档.md)

## [1.5.10] - 2026-09-17
### 🩹 修复 Bug

- [7efad04](/-/commit/7efad04d6b7bf461bc77b2768e5cdc4a49dd76e7) 修复(auth): 修复应用锁弹窗死窗无响应问题 (app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/test/java/com/qingshu/securitycenter/auth/AppLockTest.kt)

## [1.5.9-beta.0] - 2026-09-16
### 🚀 新增功能

- [6c3ff2f](/-/commit/6c3ff2fb42d7446c6438e70f99e35fa649e4cb66) 新增(app): 实现应用级国际化与错误信息本地化 (app/build.gradle.kts, app/src/main/AndroidManifest.xml, app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/auth/BiometricAuthenticator.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupMessageException.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupTokenCheck.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/LocalBackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/RepoImport.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/ApiModels.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/ErrorCode.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/AuthRepository.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/network/NetworkGate.kt, app/src/main/java/com/qingshu/securitycenter/totp/TotpModels.kt, app/src/main/java/com/qingshu/securitycenter/ui/about/LicensesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/about/ThirdPartyLicenses.kt, app/src/main/java/com/qingshu/securitycenter/ui/auth/AuthUi.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupCommon.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/LocalBackupCard.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderBackupScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderConfigScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntrySheet.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/UiError.kt, app/src/main/java/com/qingshu/securitycenter/ui/icons/AppIcons.kt, app/src/main/java/com/qingshu/securitycenter/ui/login/LoginScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/login/LoginViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/register/RegisterScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/register/RegisterViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/LanguageSettingsDialog.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/BrandHeader.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/ThemePrefs.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/ThemeSettingsDialog.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateOverlay.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateViewModel.kt, app/src/main/res/values-en/strings.xml, app/src/main/res/values-night-v31/themes.xml, app/src/main/res/values-night/themes.xml, app/src/main/res/values-v31/themes.xml, app/src/main/res/values/strings.xml, app/src/main/res/values/themes.xml, app/src/main/res/xml/locales_config.xml, app/src/test/java/com/qingshu/securitycenter/auth/AppLockTest.kt, app/src/test/java/com/qingshu/securitycenter/backup/RepoImportTest.kt)

## [1.5.8] - 2026-09-16
## [1.5.7-beta.23] - 2026-09-16
### ✅ 测试用例

- [88b0fb0](/-/commit/88b0fb0efaf44219c9b4e0ca07adf25dcc600f76) 测试(app): 补齐 D1 单测盲区，38→57 个 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDatabase.kt, app/src/test/java/com/qingshu/securitycenter/auth/AppLockTest.kt, app/src/test/java/com/qingshu/securitycenter/backup/BackupDirtySyncTest.kt, app/src/test/java/com/qingshu/securitycenter/data/RoomMigrationTest.kt)

## [1.5.7-beta.22] - 2026-09-16
### 🚀 新增功能

- [473c41f](/-/commit/473c41f7cd1d6e780d5b0586c9647bf8bb968b7f) 新增(scripts/gen_licenses): add unused manual license key detection (.gitignore, scripts/gen_licenses.py)

### 🔧 工具变更

- [1d85ea4](/-/commit/1d85ea41b73896d7025130c3560f4da4d3e32583) 工具(docs): remove unused static assets and demo config (docs/20260912-175940.jpg, docs/20260912-180020.jpg, docs/20260912-180115.jpg, docs/_icons_preview.png, docs/back-demo.json)

## [1.5.7-beta.21] - 2026-09-16
### 📦 构建系统

- [1e78683](/-/commit/1e786836b6f46f1703145115f5f37ba12a709588) 构建(app): 批量升级依赖并迁移 SQLCipher 到新包 (README.md, app/build.gradle.kts, app/proguard-rules.pro, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDatabase.kt, app/src/main/java/com/qingshu/securitycenter/ui/about/ThirdPartyLicenses.kt, app/src/main/java/com/qingshu/securitycenter/ui/icons/AppIcons.kt, gradle.properties, scripts/gen_licenses.py)

## [1.5.7-beta.20] - 2026-09-16
### 🚀 新增功能

- [b614fcb](/-/commit/b614fcb1d58f33b45ed91ec5bceaf2a0641bf26b) 新增(help): 帮助页 FAQ 补齐至 9 条并全部资源化 (app/src/main/java/com/qingshu/securitycenter/ui/help/HelpTab.kt, app/src/main/res/values/strings.xml)

## [1.5.7-beta.19] - 2026-09-16
### 🔧 工具变更

- [856cae7](/-/commit/856cae7ead1199054408f1caf54385013e150732) 工具(gitignore): add more ignore files to prevent accidental commit (.gitignore)
- [79287ef](/-/commit/79287efb0d8997aa36daf30a3637d18908abd51a) 工具(cleanup): 删除根目录调试遗留物并补 .gitignore 防复发 (bio_reboot_enroll.py, build_code.txt, build_out.txt, docs/ValidatorApp.zip, git-status.txt, patch_applock.py, preview_repo_config.png, preview_repo_list.png, run_gradle_check.py, s6.png, ui_nav_home_loggedout.png, ui_nav_login_back_home.png, ui_nav_me_page.png, ui_nav_me_to_login.png)

## [1.5.7-beta.18] - 2026-09-16
### ♻️ 代码重构

- [86c62dd](/-/commit/86c62dd842e2bd4560143ca07cf1878e721e8d78) 重构(app): 替换原生Log为统一日志门面QLog，并完善CI打包流程 (.cnb.yml, app/src/main/java/com/qingshu/securitycenter/QLog.kt, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupConfig.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupDirtySync.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupSecrets.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupTokenCheck.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/LocalBackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/RepoImport.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanViewModel.kt)

## [1.5.7-beta.17] - 2026-09-16
### 🚀 新增功能

- [f444eb4](/-/commit/f444eb46805cca74d1d4672e5ff7443da374618c) 新增(backup): 完善备份恢复的容错与提示逻辑 (app/src/main/java/com/qingshu/securitycenter/backup/BackupCrypto.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupModels.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/LocalBackupViewModel.kt, app/src/main/res/values/strings.xml, app/src/test/java/com/qingshu/securitycenter/backup/BackupCryptoTest.kt, app/src/test/java/com/qingshu/securitycenter/backup/BackupModelsTest.kt, docs/备份格式规范.md)

## [1.5.7-beta.16] - 2026-09-16
### ♻️ 代码重构

- [8a336f3](/-/commit/8a336f3c1bbd8db62dd9c925caecd9bc6637d4d3) 重构(app): 移除内置 Material Icons 依赖并改用自定义图标库 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/ui/about/ThirdPartyLicenses.kt, app/src/main/java/com/qingshu/securitycenter/ui/auth/AuthUi.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupCommon.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/LocalBackupCard.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderBackupScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderConfigScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntrySheet.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/icons/AppIcons.kt, app/src/main/java/com/qingshu/securitycenter/ui/login/LoginScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/register/RegisterScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/BrandHeader.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/ThemeSettingsDialog.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateOverlay.kt)

## [1.5.7-beta.15] - 2026-09-16
### 🔧 工具变更

- [86adf63](/-/commit/86adf631548a6e9402c4e94058822260a23ad29f) 工具(release & proguard): 优化混淆规则并新增产物体积打印 (.cnb.yml, app/proguard-rules.pro)

## [1.5.7-beta.14] - 2026-09-16
### 📦 构建系统

- [776a08b](/-/commit/776a08b4a34f69c0eedb9bb54e06b48176d643e2) 构建(.cnb.yml): 配置 Gradle toolchain 自动管理 JDK 21 (.cnb.yml, README.md, app/build.gradle.kts, settings.gradle.kts)

## [1.5.7-beta.13] - 2026-09-16
### 🚀 新增功能

- [dbe5d5f](/-/commit/dbe5d5f3c94ea5f99179b48ec5643b09173524b8) 新增(i18n): 建立 strings.xml 词表约定并迁移新增文案 (app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderBackupScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/res/values/strings.xml)

## [1.5.7-beta.12] - 2026-09-16
### 🚀 新增功能

- [6fb9831](/-/commit/6fb98317f29a467687ebd9809988645e236ec1ae) 新增(backup): 令牌增删改触发 30s 防抖自动备份 (app/src/main/java/com/qingshu/securitycenter/AppContainer.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupDirtySync.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt)

## [1.5.7-beta.11] - 2026-09-16
### 🚀 新增功能

- [efe7c45](/-/commit/efe7c453a3b6f80e5b0877127b285d9786a4f085) 新增(backup): 云备份保留策略（最近 10 份）与删除令牌备份边界提示 (app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderBackupScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt)

## [1.5.7-beta.10] - 2026-09-16
### 🚀 新增功能

- [620d811](/-/commit/620d81144ad4bb79a05ed2abd653090e0aca1a12) 新增(auth): 应用锁支持设备凭据兜底，看门狗放宽到 15s (app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/auth/BiometricAuthenticator.kt)

## [1.5.7-beta.9] - 2026-09-16
### 🚀 新增功能

- [99cf76b](/-/commit/99cf76bd8626dd2d0cb730261b06a2b99ee83195) 新增(security): 令牌页启用 FLAG_SECURE 防截图与最近任务泄露 (app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt)

## [1.5.7-beta.8] - 2026-09-16
### 🚀 新增功能

- [6215118](/-/commit/6215118bfa5232806ab4f4449cb686cc424d78e3) 新增(security): 复制验证码标记 sensitive 并 30 秒自动清空剪贴板 (app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupCommon.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/SecureClipboard.kt)

## [1.5.7-beta.7] - 2026-09-16
### ♻️ 代码重构

- [7c96b8a](/-/commit/7c96b8aedb91ce22256702d29b3e91b174583d52) 重构(app): 重构依赖注入与强转逻辑，解耦UI层与Application (app/src/main/java/com/qingshu/securitycenter/AppContainer.kt, app/src/main/java/com/qingshu/securitycenter/AppGateway.kt, app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateViewModel.kt)

## [1.5.7-beta.6] - 2026-09-16
### ♻️ 代码重构

- [2cee1e9](/-/commit/2cee1e914c9a100acab87743df75fa448ea72659) 重构(ui): 抽离通用UI组件并重构页面代码 (app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/BottomSheetOverlay.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/Chip.kt, app/src/main/java/com/qingshu/securitycenter/ui/common/SettingsCards.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateOverlay.kt)

## [1.5.7-beta.5] - 2026-09-16
### ♻️ 代码重构

- [6e5a7e5](/-/commit/6e5a7e5ce9b34d951ed58245c3a6ebfdc9237905) 重构(codes screen): 抽离公共页面组件到独立文件 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/TokenListTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/help/HelpTab.kt, app/src/main/java/com/qingshu/securitycenter/ui/settings/SettingsTab.kt)

## [1.5.7-beta.4] - 2026-09-16
### ♻️ 代码重构

- [fe0f84b](/-/commit/fe0f84b46ffc471dd9b21d5de90705b9b438c395) 重构(ui): 抽离升级模块到独立UpdateViewModel与UI组件 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateOverlay.kt, app/src/main/java/com/qingshu/securitycenter/ui/update/UpdateViewModel.kt)

## [1.5.7-beta.3] - 2026-09-16
### ✅ 测试用例

- [9b1b59b](/-/commit/9b1b59b0cc8f9457c54b4c737a6ec27c5c7538b7) 测试(backup): 补齐备份加解密/载荷/文件名/仓库导入单测 (app/src/test/java/com/qingshu/securitycenter/backup/BackupCryptoTest.kt, app/src/test/java/com/qingshu/securitycenter/backup/BackupModelsTest.kt, app/src/test/java/com/qingshu/securitycenter/backup/BackupNamesTest.kt, app/src/test/java/com/qingshu/securitycenter/backup/RepoImportTest.kt)

## [1.5.7-beta.2] - 2026-09-16
### 🚀 新增功能

- [ee461cb](/-/commit/ee461cb1b22fb4492d85d976fec64118ddc17f11) 新增(data): 移除静默清库兜底，数据库打开失败改为显式提示 (app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDatabase.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt)

## [1.5.7-beta.1] - 2026-09-16
### 🚀 新增功能

- [0996cf8](/-/commit/0996cf8885717f439fb25fd5968da93e2f69ae2e) 新增(app): 新增数据库唯一索引与重复校验机制，完善测试用例 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDao.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDatabase.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/totp/TotpModels.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt, app/src/test/java/com/qingshu/securitycenter/data/TotpRepositoryDbTest.kt)

## [1.5.7-beta.0] - 2026-09-16
### 🩹 修复 Bug

- [3cf153b](/-/commit/3cf153bd375274f3116de1a5f05157cd3ffc7ed2) 修复(AndroidManifest): 关闭应用的allowBackup属性 (app/src/main/AndroidManifest.xml)

## [1.5.6] - 2026-09-16
### ♻️ 代码重构

- [e5ff117](/-/commit/e5ff117e081a500eb345067f07c9432a698bcc45) 重构(.cnb): 调整发版流程为基于Tag触发的部署模式 (.cnb.yml, .cnb/tag_deploy.yml, .cnb/web_trigger.yml)

### 📝 其他

- [359fe1c](/-/commit/359fe1c19f988ef79c809651bb2a827b8a91e58e) Merge: Merge branch 'main' of https://cnb.cool/qingshu.work/Android/qsc

### 🔧 工具变更

- [2a46778](/-/commit/2a467786477b7b3c653c8c1cd21d77cee1cd4d46) 工具(release): 升版至 v1.0.15 (gradle.properties, scripts/release_config.json)

## [1.5.5] - 2026-09-16
### 👷 CI/CD

- [6afdb24](/-/commit/6afdb24d8937c5307c73a3be18d715a5cf93bd0c) CI(.cnb): 重构发版流水线，改用网页按钮触发替代手动Tag部署 (.cnb.yml, .cnb/tag_deploy.yml, .cnb/web_trigger.yml)

## [1.5.4] - 2026-09-16
### 📦 构建系统

- [3e340c0](/-/commit/3e340c0023c5d30bd52399ef58e24301d00e83b9) 构建(gradle.properties): update gradle.properties signing config and add example file (gradle.properties, gradle.properties.example)

## [1.5.3] - 2026-09-16
### 👷 CI/CD

- [1427483](/-/commit/14274831a5fa2a1ba3686c4be5cd595988ce3699) CI(.cnb.yml): add web trigger config and adjust pipeline trigger (.cnb.yml, .cnb/web_trigger.yml)

## [1.5.2] - 2026-09-16
### 🔧 工具变更

- [a32cb1d](/-/commit/a32cb1d6bf971486d11af9007eb48ec98c70503c) 工具(.cnb.yml): update secrets import url (.cnb.yml)

## [1.5.1] - 2026-09-16
### 📦 构建系统

- [62ca0ac](/-/commit/62ca0ac6232579456b65ec5b5b8305ccba58f93f) 构建(gradlew): 给gradlew添加可执行权限 (gradlew)

## [1.5.0] - 2026-09-16
### 👷 CI/CD

- [69209dd](/-/commit/69209dd33aff8a6fcf9ac38ec2cecf0ad721badd) CI(.cnb.yml): add CNB 云原生构建流水线配置 (.cnb.yml, .cnb/tag_deploy.yml, gradle.properties)

## [1.4.6-beta.1] - 2026-09-16
### 📝 文档更新

- [20140a7](/-/commit/20140a79f97a4815c7ce24f412964505e6550631) 文档(优化文档): 完成2026-09-16版本的复核修订 (docs/优化文档.md)

## [1.4.6-beta.0] - 2026-09-16
### 📝 其他

- [df9deab](/-/commit/df9deab230e6d10c1a5e28589df8d4ee7ca525ae) Merge: Merge branch 'main' of https://cnb.cool/qingshu.work/Android/qsc

### 📝 其他

- [d9956c2](/-/commit/d9956c26f9688ca3277931b75695e9237a9cf2b4) 合并来自: 合并来自 auto/rename-doc-e6b1 的合并请求 #3
- [07f51ea](/-/commit/07f51ea83b7c7eb245a2917b70487f0c40450c37) 合并来自: 合并来自 auto/project-analysis-36c2 的合并请求 #2

### 📝 文档更新

- [b31b5fa](/-/commit/b31b5fab763edb429cd0e4aa525cc645e85cda1c) 文档(docs): 优化建议文档重命名为优化文档.md (docs/优化文档.md)
- [0c54a8f](/-/commit/0c54a8f9044c02c4ebf30368037ced02abdab039) 文档(docs): 新增项目走查与优化建议文档 (docs/项目优化建议_2026-09-15.md)

### 📦 构建系统

- [7addb6a](/-/commit/7addb6a47fbcf0d579288a05b0267a9424781789) 构建(gradle): 启用Gradle 9.4+的并行同步功能 (gradle.properties)

## [1.4.5] - 2026-09-15
### 📝 其他

- [ea5fb32](/-/commit/ea5fb32a546906c6137726cee26937326dec0111) add(gradle.properties): 1.0.14 (gradle.properties, scripts/release_config.json)

## [1.4.4] - 2026-09-15
### 📝 其他

- [88622a5](/-/commit/88622a55c26fb2ec48979760c0d828a52a06d133) release(app): bump version to 1.0.13, add license check docs and scripts (README.md, app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/ui/about/ThirdPartyLicenses.kt, gradle.properties, scripts/gen_licenses.py, scripts/release_config.json)

### 🔧 工具变更

- [eab1fe6](/-/commit/eab1fe6b9c4890ec1003da279fc548cb9b7cd53c) 工具(githooks): add pre-commit hook to check license清单更新 (.githooks/pre-commit)

## [1.4.3] - 2026-09-15
### 🚀 新增功能

- [ba79089](/-/commit/ba79089236eba0cf0b2fe258896a3ec9d3cb3fa6) 新增(app): 添加开源许可页面与入口 (app/src/main/java/com/qingshu/securitycenter/ui/about/LicensesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/about/ThirdPartyLicenses.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/NavRoutes.kt, scripts/gen_licenses.py)

## [1.4.2] - 2026-09-15
### 📦 构建系统

- [1ee3725](/-/commit/1ee37255a21082889083bb4ad91c6e5edaf7b070) 构建(release): bump version to 1.0.12 and update release config (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, gradle.properties, scripts/__pycache__/package_release.cpython-313.pyc, scripts/_test_ascii.txt, scripts/_test_out.txt, scripts/_test_packager.py, scripts/release_config.json)

## [1.4.1-beta.0] - 2026-09-15
### 🚀 新增功能

- [88bed56](/-/commit/88bed56f3f4556e6767df823cd00cc86d6d47a84) 新增(app): 实现纯本地模式功能，支持应用层断网与云端备份单独放行 (app/libs/qup-release.aar, app/libs/udb-release.aar, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupTokenCheck.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/ApiClient.kt, app/src/main/java/com/qingshu/securitycenter/network/NetworkGate.kt, app/src/main/java/com/qingshu/securitycenter/settings/LocalOnlyPrefs.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, docs/纯本地模式_设计建议.md, gradle.properties, scripts/release_config.json)

## [1.4.0] - 2026-09-15
### 🚀 新增功能

- [2fd940a](/-/commit/2fd940abea55a708a9456132baf2e4cd9fcf25ac) 新增(app): add offline fallback prompt and official download page support (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, docs/纯本地模式_设计建议.md, gradle.properties)

## [1.3.4] - 2026-09-15
### 📦 构建系统

- [11c9d86](/-/commit/11c9d868669d8c4609a5401c857ffe500eee13ad) 构建(gradle.properties): bump version to 1.0.10 and fix gradle.properties indent (gradle.properties, scripts/release_config.json)

## [1.3.3-beta.5] - 2026-09-15
### 🩹 修复 Bug

- [4894c6f](/-/commit/4894c6fecde5d35ceb4375fbfb8140282cd23a19) 修复(scripts): 修复版本号同步时机与APK重命名问题 (gradle.properties, scripts/__pycache__/package_release.cpython-313.pyc, scripts/package_release.py, scripts/release_config.json)

## [1.3.3-beta.4] - 2026-09-15
### 📦 构建系统

- [8370c38](/-/commit/8370c386112f7d78121d1d2962c5b008cc262974) 构建(release): 升级版本到1.0.8并重构发布打包流程 (app/build.gradle.kts, gradle.properties, scripts/__pycache__/package_release.cpython-313.pyc, scripts/_test_ascii.txt, scripts/_test_out.txt, scripts/_test_packager.py, scripts/build.py, scripts/package_release.ps1, scripts/package_release.py, scripts/release_config.json)

## [1.3.3-beta.3] - 2026-09-15
### 📦 构建系统

- [d730ab4](/-/commit/d730ab4865ad2bfc81a4f7f1a96dd5e204fc9f35) 构建(scripts): add release signing support and automate release packaging (app/build.gradle.kts, app/debug/output-metadata.json, gradle.properties, scripts/package_release.ps1, scripts/package_release.py, scripts/release_config.json)

## [1.3.3-beta.2] - 2026-09-15
### 📦 构建系统

- [c497ab8](/-/commit/c497ab8e8d25e3fcbc81dd213810f629a42c9df4) 构建(gradle): 更新版本检查服务器地址列表 (gradle.properties)

## [1.3.3-beta.1] - 2026-09-15
### 📦 构建系统

- [ef05383](/-/commit/ef05383db46d61cfad40bc7118316dfdfbfa7b59) 构建(app): update qup updater config to support multi-server failover (README.md, app/build.gradle.kts, app/libs/qup-release.aar, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, docs/项目结构与架构分析.md, gradle.properties)

## [1.3.3-beta.0] - 2026-09-15
### 🚀 新增功能

- [11c0585](/-/commit/11c058516f2971393049e9c9fb02ba3c471457fe) 新增(update): 实现升级抽屉内实时下载状态展示与三态交互 (app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, gradle.properties)

## [1.3.2] - 2026-09-15
### 📦 构建系统

- [6c08a25](/-/commit/6c08a2514e45960c0f867308d777f89c529a3d1f) 构建(app): 调整kotlin编译配置和jdk路径，注释更新服务器地址 (app/build.gradle.kts, gradle.properties)

## [1.3.1-beta.3] - 2026-09-15
### 🩹 修复 Bug

- [99897c4](/-/commit/99897c4a3f1b45bfe82e7646f3ed4b399a3387e5) 修复(app): 临时注释掉强制HTTPS配置，放开明文流量限制 (app/src/main/AndroidManifest.xml, app/src/main/res/xml/network_security_config.xml)
- [e2be2a8](/-/commit/e2be2a8458840763b9646266ece569a78a7b642c) 修复(app): 修复版本提示错误并调整网络安全配置 (app/libs/qup-release.aar, app/src/debug/res/xml/network_security_config.xml, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/res/xml/network_security_config.xml)

## [1.3.1-beta.2] - 2026-09-15
### 🚀 新增功能

- [bcfbc64](/-/commit/bcfbc6406737a9c746312743c58c13fb71c81a3b) 新增(updater): 重构在线升级模块，优化下载与校验逻辑 (app/libs/qup-release.aar, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, gradle.properties)

## [1.3.1-beta.1] - 2026-09-15
### ♻️ 代码重构

- [d5b4e00](/-/commit/d5b4e002cea08c8d331d9a35e555897d7ece8900) 重构(app): 迁移更新服务地址配置到gradle.properties (README.md, app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/res/values/config.xml, docs/项目结构与架构分析.md, gradle.properties)

## [1.3.1-beta.0] - 2026-09-15
### 🚀 新增功能

- [ddeb74a](/-/commit/ddeb74a081ebd01b22ac8eb1593b14f7d33ca5b6) 新增(build): enable R8 code obfuscation for release builds (README.md, app/build.gradle.kts, app/proguard-rules.pro, docs/项目结构与架构分析.md)

### 🔧 工具变更

- [fa9e625](/-/commit/fa9e6253b060e39fdb4f2b4378d499b8f740fa5b) 工具(app): 修复版本号不一致问题，统一版本维护规则 (README.md, app/build.gradle.kts, app/libs/qup-release.aar, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt)

## [1.3.0] - 2026-09-14
### 🚀 新增功能

- [3480d1d](/-/commit/3480d1d28ad80d8969b77634ef35d9786045936a) 新增(app): 完成安全中心基础版的安全加固与配置化改造 (README.md, app/build.gradle.kts, app/src/main/AndroidManifest.xml, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/QrLoginSecurity.kt, app/src/main/res/values/config.xml, app/src/main/res/xml/network_security_config.xml, docs/项目结构与架构分析.md, gradle.properties)

## [1.2.4] - 2026-09-14
### 📦 构建系统

- [06a5d7c](/-/commit/06a5d7c10afa0142e508be9ac25b75b0be190b6e) 构建(android): 升级Room依赖并调整compileSdk版本 (app/build.gradle.kts, app/src/main/res/values/config.xml)

## [1.2.3-beta.0] - 2026-09-14
### 📦 构建系统

- [378a585](/-/commit/378a5857a10afc12f05a4618392c8fcb1d9b802d) 构建(app): 升级构建依赖并配置国内镜像源 (app/build.gradle.kts, app/libs/qup-release.aar, app/libs/udb-release.aar, build.gradle.kts, gradle.properties, gradle/wrapper/gradle-wrapper.properties, settings.gradle.kts)

## [1.2.2] - 2026-09-14
### 🩹 修复 Bug

- [213346e](/-/commit/213346e207f4418d4cc1617a0b53e3ceeb740148) 修复(validatorapp): adjust auto update trigger condition (app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt)

## [1.2.1-beta.1] - 2026-09-14
### 🩹 修复 Bug

- [622a6ea](/-/commit/622a6ea8cc25231ba5ec1801b3186e06dc160601) 修复(codescreen,update): 调整强制更新和自动更新的弹窗可关闭逻辑与下载触发条件 (app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt)

## [1.2.1-beta.0] - 2026-09-14
### ♻️ 代码重构

- [ba20bdd](/-/commit/ba20bdde2849f31500a0f844c8af5bcbbf4ad807) 重构(updater): 重构更新通知逻辑，改用流式响应 (app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt)

## [1.2.0] - 2026-09-14
### 🩹 修复 Bug

- [b41034f](/-/commit/b41034f9690d8b20fae0e6e7d01ea38f4086fa3a) 修复(config): 更新在线升级服务端地址 (app/src/main/res/values/config.xml)

## [1.1.3-beta.4] - 2026-09-14
### ♻️ 代码重构

- [5830354](/-/commit/5830354c6cdab645f277856201093bc5849fce4f) 重构(updater): 重构更新弹窗逻辑，拆分自动和手动更新流程 (app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt)

## [1.1.3-beta.3] - 2026-09-14
### 🩹 修复 Bug

- [0e93526](/-/commit/0e935266d093444f3a169d0e8a6667a38c936266) 修复(updater): add auto update switch and update server url (app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/res/values/config.xml)

### 📦 构建系统

- [f478685](/-/commit/f478685e9e6356ba01cb6ee313b251cdca2a4364) 构建(app): 更新qup-release.aar依赖库 (app/libs/qup-release.aar)

## [1.1.3-beta.2] - 2026-09-13
### ♻️ 代码重构

- [4557579](/-/commit/4557579e00380f623d9d9b5cc07bc2fa44e0ba4e) 重构(codes): 重写更新弹窗和下载进度弹窗样式 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt)

## [1.1.3-beta.1] - 2026-09-13
### 🚀 新增功能

- [91b66b5](/-/commit/91b66b5b739bc31554452da47eae9e858fdf9a48) 新增(update): add in-app update prompt and download progress display (app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt)

## [1.1.3-beta.0] - 2026-09-13
### 🚀 新增功能

- [4b7533f](/-/commit/4b7533f2b78ce4d508de922574f51275640f2a2d) 新增(updater): add in-app OTA update functionality (.gitignore, app/build.gradle.kts, app/debug/output-metadata.json, app/libs/qup-release.aar, app/libs/udb-release.aar, app/src/main/AndroidManifest.xml, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/res/values/config.xml)

## [1.1.2] - 2026-09-13
### 🚀 新增功能

- [9d643c7](/-/commit/9d643c7119c0fa296b5b8289cf6a15da5f9c8f28) 新增(backup): add JSON batch import function for backup repositories (app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/RepoImport.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt)

### 📦 构建系统

- [75ace19](/-/commit/75ace19b0046fad7ddecf179a1b07c928c5ce5a4) 构建(app): 更新版本号到1.0.2 (app/build.gradle.kts)

## [1.1.1-beta.0] - 2026-09-13
### 📝 文档更新

- [3ccc431](/-/commit/3ccc431cadf1473728f5b6f84a2a767724ceae82) 文档(back-demo): add missing branch config to demo json (docs/back-demo.json)

### 🔧 工具变更

- [8236117](/-/commit/823611754dcc051b563469ac19b0edbfbf168fde) 工具(docs): 移除演示配置里多余的注释 (docs/back-demo.json)

### 📦 构建系统

- [012bcbc](/-/commit/012bcbce9a8803d8f244514c1212afb8aad61ca4) 构建(app): 版本号更新至1.0.1并补充演示数据 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, docs/back-demo.json)

## [1.1.0] - 2026-09-13
### 🚀 新增功能

- [80eb1ed](/-/commit/80eb1ed0da3ca6bab6905a06dd69b4f8d53cbc61) 新增(app): add token custom tag feature and related functions (app/src/main/java/com/qingshu/securitycenter/backup/BackupModels.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDao.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDatabase.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/totp/TotpModels.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt)

## [1.0.15] - 2026-09-13
### ♻️ 代码重构

- [e689b60](/-/commit/e689b60d19472b54eaf5d8ff6de8132a2cf71e04) 重构(ui): 统一应用UI主题风格，重构顶部导航栏 (_probe_a.txt, _probe_b.txt, app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/ui/auth/AuthUi.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupCommon.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderBackupScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderConfigScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/BrandHeader.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/Theme.kt, app/src/main/res/values/strings.xml)

## [1.0.14] - 2026-09-13
### 🔧 工具变更

- [0a8a9e7](/-/commit/0a8a9e74119e1bb75a8a5e96eb25de4abaa414c4) 工具(login): 注释掉注册入口，暂时不开放注册功能 (_probe_a.txt, app/src/main/java/com/qingshu/securitycenter/ui/login/LoginScreen.kt)

## [1.0.13] - 2026-09-13
### 🚀 新增功能

- [1b91e1b](/-/commit/1b91e1b93ffe43492bd950b553acaad835675fb6) 新增(app): 实现完整云备份与本机文件备份功能 (app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/LocalBackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupCommon.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/LocalBackupCard.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderBackupScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderConfigScreen.kt, app/src/main/res/drawable/ic_brand_gitee.xml, app/src/main/res/drawable/ic_brand_github.xml)

## [1.0.12-beta.0] - 2026-09-13
### 🚀 新增功能

- [f5608f1](/-/commit/f5608f1fdbec51e2c87ffac849d72b11bf3c9430) 新增(backup): 重构备份模块为多仓库支持，新增密码本地加密存储 (app/src/main/java/com/qingshu/securitycenter/AppContainer.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupConfig.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupSecrets.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupTokenCheck.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupCommon.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderBackupScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderConfigScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/NavRoutes.kt, app/src/main/res/values/strings.xml, backup-log.txt, build-tail.txt, cleanup-check.txt, cleanup-err.txt, final-check.txt, logcat.txt, logcat2.txt, preview_repo_config.png, preview_repo_list.png, shot-final-list.png, shot1.png, shot10.png, shot11.png, shot12.png, shot13.png, shot14.png, shot15.png, shot16.png, shot17.png, shot18.png, shot19.png, shot2.png, shot20.png, shot21.png, shot22.png, shot3.png, shot4.png, shot5.png, shot6.png, shot7.png, shot8.png, shot9.png, ui-nodes.txt)
- [1cd3d4c](/-/commit/1cd3d4cbe50321fcc09323bdbe515fe1306b6e80) 新增(app): 实现完整云备份功能，支持GitHub/Gitee备份恢复 (app/src/main/java/com/qingshu/securitycenter/backup/BackupConfig.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupCrypto.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupProvidersViewModel.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupViewModel.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupCommon.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/BackupSettingsScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderBackupScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/backup/ProviderConfigScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/NavRoutes.kt, app/src/main/res/values/strings.xml, backup-log.txt, build-tail.txt, cleanup-check.txt, cleanup-err.txt, final-check.txt, git-status.txt, logcat.txt, logcat2.txt, s6.png, shot-final-list.png, shot1.png, shot10.png, shot11.png, shot12.png, shot13.png, shot14.png, shot15.png, shot16.png, shot17.png, shot18.png, shot19.png, shot2.png, shot20.png, shot21.png, shot22.png, shot3.png, shot4.png, shot5.png, shot6.png, shot7.png, shot8.png, shot9.png, ui-nodes.txt)

## [1.0.11] - 2026-09-13
### 🚀 新增功能

- [fbc3d94](/-/commit/fbc3d94d8fdb88946086a436695a542660b55bb6) 新增(backup): add udb-based cloud backup feature (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/AppContainer.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupConfig.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupCrypto.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupManager.kt, app/src/main/java/com/qingshu/securitycenter/backup/BackupModels.kt)

## [1.0.10-beta.7] - 2026-09-13
### 💄 代码格式

- [5acd54a](/-/commit/5acd54aad20b21ca09b00f522db3274b6673b8f0) 格式(codes screen): update brand header text to show app name (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt)

## [1.0.10-beta.6] - 2026-09-13
### 💄 代码格式

- [1dfcd3e](/-/commit/1dfcd3e08fdbf150fb2fd1dc06b30853abcc654e) 格式( CodesScreen ): 给所有Card组件添加fillMaxWidth修饰符 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt)

## [1.0.10-beta.5] - 2026-09-13
### 🚀 新增功能

- [d3b6edc](/-/commit/d3b6edc7126997f014af729c35ffa6db3a5b2b04) 新增(app): 优化扫码登录安全提示与应用稳定性 (app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/auth/BiometricAuthenticator.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/QrLoginSecurity.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanViewModel.kt, app/src/main/res/values/strings.xml, build_code.txt, build_out.txt, run_gradle_check.py)

## [1.0.10-beta.4] - 2026-09-12
### 🚀 新增功能

- [8e9fdf6](/-/commit/8e9fdf6173c326c870c108c411ba3194c3e2818f) 新增(auth): add global app lock with lifecycle-based protection (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/auth/AppLock.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, patch_applock.py, run_gradle_check.py)

## [1.0.10-beta.3] - 2026-09-12
### 🩹 修复 Bug

- [3d83740](/-/commit/3d83740b8a674f85466e6692b1fdff09d1533fe7) 修复(app): 修复接口错误信息丢失，优化登录注册扫码流程 (app/src/main/java/com/qingshu/securitycenter/data/remote/ApiClient.kt, app/src/main/java/com/qingshu/securitycenter/ui/login/LoginViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/register/RegisterViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanViewModel.kt, build_out.txt, run_gradle_check.py)

## [1.0.10-beta.2] - 2026-09-12
### 🩹 修复 Bug

- [abdc230](/-/commit/abdc23092adb9734387816c904b89c056f2ae483) 修复(biometric): 修复生物识别弹窗取消后无法再次唤起的问题 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/auth/BiometricAuthenticator.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, bio_reboot_enroll.py, build_out.txt)

## [1.0.10-beta.1] - 2026-09-12
### ♻️ 代码重构

- [7ed51fe](/-/commit/7ed51fee2711641c9ecf0b27e7e8655da979b8af) 重构(ui): 优化应用全屏沉浸布局与状态栏适配 (app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/ui/auth/AuthUi.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/Theme.kt, build_out.txt, check_result.txt)

## [1.0.10-beta.0] - 2026-09-12
### ♻️ 代码重构

- [402aa8a](/-/commit/402aa8aa29f509aeff58b5932b00a0fe8026d878) 重构(auth&nav): 重构登录导航逻辑，调整应用首页为令牌页 (app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/login/LoginScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/register/RegisterScreen.kt, build_out.txt, check_result.txt, ui_auth_login.png, ui_auth_login_error.png, ui_auth_register.png, ui_auth_register_strength.png, ui_nav_home_loggedout.png, ui_nav_login_back_home.png, ui_nav_me_page.png, ui_nav_me_to_login.png)

## [1.0.9] - 2026-09-12
## [1.0.8-beta.2] - 2026-09-12
### 🚀 新增功能

- [4bfa5eb](/-/commit/4bfa5eb502f0569c6467f6497d089c40394fe76b) 新增(app): 实现登录注册认证模块与TOTP验证功能 (app/src/main/java/com/qingshu/securitycenter/ui/auth/AuthUi.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/AddEntrySheet.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/login/LoginScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/register/RegisterScreen.kt, build_out.txt, check_result.txt, splash_branding.png, splash_branding_v2.png, splash_final.png, ui_auth_login.png, ui_auth_login_error.png, ui_auth_register.png, ui_auth_register_strength.png, verify_0.png)

## [1.0.8-beta.1] - 2026-09-12
### 🚀 新增功能

- [ee91416](/-/commit/ee9141658d3803ebce5602bffebf5557d5a81170) 新增(splash): add splash screen branding image (app/src/main/res/drawable-nodpi/splash_brand_text.png, app/src/main/res/drawable-nodpi/splash_icon_brand.png, app/src/main/res/values-night-v31/themes.xml, app/src/main/res/values-v31/themes.xml, splash_branding.png, splash_branding_v2.png)

## [1.0.8-beta.0] - 2026-09-12
### 🚀 新增功能

- [4df9936](/-/commit/4df99361f4a128ca75b1e656520e75a68798c4de) 新增(android): 适配 Android 12+ 系统启动屏，移除应用内第二屏 (app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/res/drawable-nodpi/brand_logo_s.png, app/src/main/res/drawable-nodpi/splash_icon_brand.png, app/src/main/res/values-night-v31/themes.xml, app/src/main/res/values-v31/themes.xml, splash_final.png, verify_0.png)

## [1.0.7] - 2026-09-12
### 🚀 新增功能

- [ceec3de](/-/commit/ceec3de279def8f19737f9e04e8745c64c1f7711) 新增(app): 新增二维码拒绝上报、主题自定义和TOTP扫码绑定功能 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/QrService.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/QrRepository.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/Theme.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/ThemePrefs.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/ThemeSettingsDialog.kt)

### 📝 文档更新

- [7f05234](/-/commit/7f0523499be6ae8bdd4ce266981efd00038eddc0) 文档(docs): add project logo and demo screenshots to docs directory (docs/20260912-175940.jpg, docs/20260912-180020.jpg, docs/20260912-180115.jpg, docs/logo.png)

### 📦 构建系统

- [cfdd3c9](/-/commit/cfdd3c9f859dc6b413ca132f36ba521d8fee7ade) 构建(android): 添加应用启动图标资源并配置 (app/src/main/AndroidManifest.xml, app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml, app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml, app/src/main/res/mipmap-hdpi/ic_launcher.png, app/src/main/res/mipmap-hdpi/ic_launcher_background.png, app/src/main/res/mipmap-hdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-hdpi/ic_launcher_round.png, app/src/main/res/mipmap-mdpi/ic_launcher.png, app/src/main/res/mipmap-mdpi/ic_launcher_background.png, app/src/main/res/mipmap-mdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-mdpi/ic_launcher_round.png, app/src/main/res/mipmap-xhdpi/ic_launcher.png, app/src/main/res/mipmap-xhdpi/ic_launcher_background.png, app/src/main/res/mipmap-xhdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-xhdpi/ic_launcher_round.png, app/src/main/res/mipmap-xxhdpi/ic_launcher.png, app/src/main/res/mipmap-xxhdpi/ic_launcher_background.png, app/src/main/res/mipmap-xxhdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-xxhdpi/ic_launcher_round.png, app/src/main/res/mipmap-xxxhdpi/ic_launcher.png, app/src/main/res/mipmap-xxxhdpi/ic_launcher_background.png, app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png, app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png, docs/_icons_preview.png)

## [1.0.6] - 2026-09-12
### 🚀 新增功能

- [2c38882](/-/commit/2c3888237766842e8d21769756854170c7983fc2) 新增(scan/qr): add dev mode trusted origin check and improve qr parse (app/src/main/java/com/qingshu/securitycenter/ui/scan/QrLoginSecurity.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanViewModel.kt)

## [1.0.5] - 2026-09-12
### ♻️ 代码重构

- [626c95e](/-/commit/626c95e70fb20a1f5c28928e339a8dad2e4c1697) 重构(app): refactor & feat & fix: 完善登录态异常处理与后端适配 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/AppContainer.kt, app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/data/local/TokenStore.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/ApiClient.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/dto/AuthDto.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/AuthRepository.kt)

## [1.0.4] - 2026-09-12
### ♻️ 代码重构

- [e164de8](/-/commit/e164de803e89d6085b20bcef80ffb135006d9e98) 重构(app): 完成项目多波次重构与依赖调整 (app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/data/local/TokenStore.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/ApiClient.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/AuthRepository.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/QrRepository.kt, app/src/main/java/com/qingshu/securitycenter/totp/SteamTotp.kt, app/src/main/java/com/qingshu/securitycenter/totp/TotpGenerator.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/res/values-night/themes.xml, app/src/main/res/values/themes.xml, app/src/test/java/com/qingshu/securitycenter/totp/TotpAlgorithmsTest.kt, gradle.properties, gradle/wrapper/gradle-wrapper.jar, gradle/wrapper/gradle-wrapper.properties, gradlew, gradlew.bat)

## [1.0.3] - 2026-09-12
### ♻️ 代码重构

- [a4676d4](/-/commit/a4676d43e8b87ef4817281a423253f4ea5dc38ec) 重构(app): 迁移本地存储到 Room + SQLCipher，新增扫码登录防钓鱼机制 (README.md, app/build.gradle.kts, app/src/main/java/com/qingshu/securitycenter/AppContainer.kt, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/DbConverters.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDao.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDatabase.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDbHelper.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/ErrorCode.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/totp/TotpModels.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/QrLoginSecurity.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanViewModel.kt, app/src/test/java/com/qingshu/securitycenter/totp/TotpAlgorithmsTest.kt)

## [1.0.2] - 2026-09-12
### ♻️ 代码重构

- [b2590d5](/-/commit/b2590d5e1941e5a34f89e36d14f0ada092861024) 重构(app): 重构项目包名与基础结构 (.gitignore, README.md, app/build.gradle.kts, app/proguard-rules.pro, app/src/main/java/com/qingshu/securitycenter/AppContainer.kt, app/src/main/java/com/qingshu/securitycenter/MainActivity.kt, app/src/main/java/com/qingshu/securitycenter/ValidatorApp.kt, app/src/main/java/com/qingshu/securitycenter/auth/BiometricAuthenticator.kt, app/src/main/java/com/qingshu/securitycenter/data/local/DbPassphraseProvider.kt, app/src/main/java/com/qingshu/securitycenter/data/local/KeystoreManager.kt, app/src/main/java/com/qingshu/securitycenter/data/local/TokenStore.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDao.kt, app/src/main/java/com/qingshu/securitycenter/data/local/db/TotpDbHelper.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/ApiClient.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/ApiModels.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/AuthService.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/ErrorCode.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/QrService.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/dto/AuthDto.kt, app/src/main/java/com/qingshu/securitycenter/data/remote/dto/QrDto.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/AuthRepository.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/QrRepository.kt, app/src/main/java/com/qingshu/securitycenter/data/repository/TotpRepository.kt, app/src/main/java/com/qingshu/securitycenter/totp/Base32.kt, app/src/main/java/com/qingshu/securitycenter/totp/Hotp.kt, app/src/main/java/com/qingshu/securitycenter/totp/OtpAuthUri.kt, app/src/main/java/com/qingshu/securitycenter/totp/SteamTotp.kt, app/src/main/java/com/qingshu/securitycenter/totp/Totp.kt, app/src/main/java/com/qingshu/securitycenter/totp/TotpGenerator.kt, app/src/main/java/com/qingshu/securitycenter/totp/TotpModels.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/codes/CodesViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/login/LoginScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/login/LoginViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/AppNav.kt, app/src/main/java/com/qingshu/securitycenter/ui/navigation/NavRoutes.kt, app/src/main/java/com/qingshu/securitycenter/ui/register/RegisterScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/register/RegisterViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanScreen.kt, app/src/main/java/com/qingshu/securitycenter/ui/scan/ScanViewModel.kt, app/src/main/java/com/qingshu/securitycenter/ui/theme/Theme.kt, docs/验证器App开发文档.md)

# Changelog

## [1.0.1] - 2026-09-12
### 🚀 新增功能

- [06365c1](/-/commit/06365c12b11c29e6f7e842724102d00c31216c9d) 新增(app): 初始化验证器App完整骨架项目基础版 (README.md, app/build.gradle.kts, app/proguard-rules.pro, app/src/main/AndroidManifest.xml, app/src/main/java/com/example/validatorapp/AppContainer.kt, app/src/main/java/com/example/validatorapp/MainActivity.kt, app/src/main/java/com/example/validatorapp/ValidatorApp.kt, app/src/main/java/com/example/validatorapp/auth/BiometricAuthenticator.kt, app/src/main/java/com/example/validatorapp/data/local/DbPassphraseProvider.kt, app/src/main/java/com/example/validatorapp/data/local/KeystoreManager.kt, app/src/main/java/com/example/validatorapp/data/local/TokenStore.kt, app/src/main/java/com/example/validatorapp/data/local/db/TotpDao.kt, app/src/main/java/com/example/validatorapp/data/local/db/TotpDbHelper.kt, app/src/main/java/com/example/validatorapp/data/remote/ApiClient.kt, app/src/main/java/com/example/validatorapp/data/remote/ApiModels.kt, app/src/main/java/com/example/validatorapp/data/remote/AuthService.kt, app/src/main/java/com/example/validatorapp/data/remote/ErrorCode.kt, app/src/main/java/com/example/validatorapp/data/remote/QrService.kt, app/src/main/java/com/example/validatorapp/data/remote/dto/AuthDto.kt, app/src/main/java/com/example/validatorapp/data/remote/dto/QrDto.kt, app/src/main/java/com/example/validatorapp/data/repository/AuthRepository.kt, app/src/main/java/com/example/validatorapp/data/repository/QrRepository.kt, app/src/main/java/com/example/validatorapp/data/repository/TotpRepository.kt, app/src/main/java/com/example/validatorapp/totp/Base32.kt, app/src/main/java/com/example/validatorapp/totp/Hotp.kt, app/src/main/java/com/example/validatorapp/totp/OtpAuthUri.kt, app/src/main/java/com/example/validatorapp/totp/SteamTotp.kt, app/src/main/java/com/example/validatorapp/totp/Totp.kt, app/src/main/java/com/example/validatorapp/totp/TotpGenerator.kt, app/src/main/java/com/example/validatorapp/totp/TotpModels.kt, app/src/main/java/com/example/validatorapp/ui/codes/CodesScreen.kt, app/src/main/java/com/example/validatorapp/ui/codes/CodesViewModel.kt, app/src/main/java/com/example/validatorapp/ui/login/LoginScreen.kt, app/src/main/java/com/example/validatorapp/ui/login/LoginViewModel.kt, app/src/main/java/com/example/validatorapp/ui/navigation/AppNav.kt, app/src/main/java/com/example/validatorapp/ui/navigation/NavRoutes.kt, app/src/main/java/com/example/validatorapp/ui/register/RegisterScreen.kt, app/src/main/java/com/example/validatorapp/ui/register/RegisterViewModel.kt, app/src/main/java/com/example/validatorapp/ui/scan/ScanScreen.kt, app/src/main/java/com/example/validatorapp/ui/scan/ScanViewModel.kt, app/src/main/java/com/example/validatorapp/ui/theme/Theme.kt, app/src/main/res/values/strings.xml, app/src/main/res/values/themes.xml, build.gradle.kts, docs/ValidatorApp.zip, docs/验证器App开发文档_后续开发.md, docs/验证器App开发文档_基础版.md, gradle.properties, gradle/wrapper/gradle-wrapper.properties, settings.gradle.kts)

### 📝 文档更新

- [ce68586](/-/commit/ce68586bf828e1f5806106e3dcd19d2bdcedd562) 文档(docs): add (docs/验证器App开发文档.md)

### 🔧 工具变更

- [bc8cdea](/-/commit/bc8cdea58d91e32e4eed48a755d0755329e27ec4) 工具(package.json): 初始化项目，创建package.json配置文件 (package.json)

