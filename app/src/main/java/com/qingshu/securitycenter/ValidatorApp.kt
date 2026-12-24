package com.qingshu.securitycenter

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.core.content.FileProvider
import com.qingshu.qup.DownloadProgress
import com.qingshu.qup.UpdateAction
import com.qingshu.qup.UpdateConfig
import com.qingshu.qup.UpdateError
import com.qingshu.qup.UpdateListener
import com.qingshu.qup.UpdateGate
import com.qingshu.qup.UpdateManager
import com.qingshu.qup.VersionCheckWorker
import com.qingshu.qup.VersionInfo
import com.qingshu.qup.resolveUpdateAction
import com.qingshu.securitycenter.ui.update.localizedUpdateMessage
import com.qingshu.securitycenter.ui.update.withAppLocale
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.network.NetFeature
import com.qingshu.securitycenter.network.NetworkGate
import com.qingshu.securitycenter.floating.FloatingEntryController
import com.qingshu.securitycenter.backup.BackupDirtySync
import com.qingshu.securitycenter.settings.LocalOnlyPrefs
import com.qingshu.securitycenter.ui.scan.QrLoginConfig
import com.qingshu.udb.UdbGate
import com.qingshu.udb.sync.UdbSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * 下载总状态，供前台升级抽屉区分「下载中 / 完成 / 失败」三态。
 * IDLE：未开始；DOWNLOADING：下载中；COMPLETED：下载完成（即将唤起安装器）；FAILED：失败可重试。
 */
enum class DownloadUiStatus { IDLE, DOWNLOADING, COMPLETED, FAILED }

class ValidatorApp : Application(), UpdateGateway, LocalOnlyController {

    lateinit var container: AppContainer
        private set

    /** 进程冷启动时刻（构造时记录，早于 onCreate），用于启动屏最短显示时长判定。
     *  进程级值：配置变更重建时已远超 2s，不会重复展示启动屏。 */
    val coldStartUptimeMillis: Long = SystemClock.uptimeMillis()

    /** 同步初始化就绪信号：Application.onCreate 全部执行完，且 MainActivity 的
     *  ThemePrefs / AppLock 初始化完成后置 true。
     *  core-splashscreen 的 setKeepOnScreenCondition 在首帧绘制前每帧回调，
     *  因此这里只能依赖非 Compose 的同步初始化，不能等首帧组合完成。 */
    val startupReady = MutableStateFlow(false)

    /** 由 MainActivity 在所有同步初始化完成后调用，与最短时长共同决定启动屏退出时机。 */
    fun markStartupReady() {
        startupReady.value = true
    }

    /** 升级链路文案统一走这里：Application context 切语言后 resources 可能仍是旧 locale。 */
    private val localizedContext: Context
        get() = withAppLocale()

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 实时通知前台页面有新的待处理更新（后台 Worker / 启动主动检查均走此通知）
     */
    private val _pendingUpdateFlow = MutableStateFlow<VersionInfo?>(null)
    override val pendingUpdateFlow: StateFlow<VersionInfo?> = _pendingUpdateFlow

    /**
     * 下载进度（自动下载与手动下载共用）。
     *
     * 强制升级（isForceUpdate=true）时由本类自动发起下载，此前没有任何 UI 反馈：
     * 用户看到的只是「什么都没发生」，几十秒后突然弹出系统安装器；下载失败也只有一个 toast。
     * 进度必须放在 Application 层而非 Composable 里，否则自动下载的那一次无法被观察到。
     */
    private val _downloadProgressFlow = MutableStateFlow<DownloadProgress?>(null)
    override val downloadProgressFlow: StateFlow<DownloadProgress?> = _downloadProgressFlow

    /**
     * 下载总状态（IDLE / DOWNLOADING / COMPLETED / FAILED）。
     * 比 [downloadProgressFlow] 多携带「完成 / 失败」终态，
     * 用于前台抽屉在「立即升级」按钮原位展示进度、完成、失败重试三态。
     */
    private val _downloadStatusFlow = MutableStateFlow(DownloadUiStatus.IDLE)
    override val downloadStatusFlow: StateFlow<DownloadUiStatus> = _downloadStatusFlow

    /**
     * 所有版本检查地址均不可达（连接失败 / 超时 / 网络异常），需引导用户前往官方下载页。
     * 后台周期检查与手动检查都会经 [UpdateListener.onError] 触发，前台页面观察此 Flow
     * 展示带「前往官方下载页」入口的引导提示（点击后用系统浏览器打开官方下载页）。
     */
    private val _allEndpointsDownFlow = MutableStateFlow(false)
    override val allEndpointsDownFlow: StateFlow<Boolean> = _allEndpointsDownFlow

    /**
     * 下载地址全部不可用（CDN 候选列表 + 兜底基地址均网络失败）：qup 下载故障转移
     * 耗尽全部候选后抛出的网络类错误在此转为引导信号，前台页面观察此 Flow 展示
     * 「前往官方下载页」兜底面板。配置类 / 身份校验类失败不触发（换渠道结果一样，
     * 引导官网反而掩盖真实问题），仍走 toast。
     */
    private val _downloadUnavailableFlow = MutableStateFlow(false)
    override val downloadUnavailableFlow: StateFlow<Boolean> = _downloadUnavailableFlow

    override fun onCreate() {
        super.onCreate()
        // SQLCipher 原生库必须在使用前加载（sqlcipher-android 4.x 起改为标准 JNI 加载方式，
        // 替代旧库的 SQLiteDatabase.loadLibs()；Room 经 SupportOpenHelperFactory 使用 SQLCipher 仍需此步）
        System.loadLibrary("sqlcipher")
        // 加载扫码登录可信来源白名单（config.xml: qr_trusted_origins）
        QrLoginConfig.init(this)
        // 「纯本地模式」偏好必须先于任何联网判定初始化：NetworkGate 会同步读取它
        LocalOnlyPrefs.init(this)
        // 把宿主策略注入两个独立 AAR。库自身不感知业务，只在每次发请求前回调询问；
        // 未注入时库一律放行，因此这两行是「纯本地模式」能覆盖 qup / udb 的关键。
        UpdateGate.isNetworkAllowed = { NetworkGate.allow(NetFeature.UPDATE_CHECK) }
        UdbGate.isNetworkAllowed = { NetworkGate.allow(NetFeature.CLOUD_BACKUP) }
        container = AppContainer(this)
        // 云端备份「拦截 → 放行」翻转钩子：纯本地模式下已开启自动备份、但因闸门挡下从未备份的
        // 仓库，在用户关闭本地模式 / 单独放行云备份时，主动补一次自动备份触发（带启用仓库守卫，
        // 避免无云备份配置时空调度）。修复「开了自动备份却从不在放行后备份」的已知缺口。
        LocalOnlyPrefs.setOnCloudBackupAllowedListener {
            val hasEnabled = container.backupPrefs.all().any { it.enabled && it.isConfigured }
            if (hasEnabled) BackupDirtySync.markDirty(this)
        }
        // 悬浮入口：按持久化偏好对齐前台服务状态（默认关闭=不启动，无行为变化）。
        // 用户在前台主动开启开关时由 FloatingEntryController.setEnabled 启动，规避后台启动限制。
        FloatingEntryController.sync(this)
        // 安全状态聚合（阶段 5）：在 Application 生命周期内常驻驱动各子系统的真实状态，
        // 推给 SecurityStatusProvider 供悬浮徽标 / 面板 / 降级通知消费（响应式、绝不轮询）。
        container.securityAggregator.start(appScope)
        container.securityAggregator.refresh()
        initQupUpdater()
    }

    override fun onTerminate() {
        appScope.cancel()
        super.onTerminate()
    }

    /**
     * 初始化 qup 在线升级模块：注册全局升级监听、调度后台周期检查，并主动检查一次。
     *
     * serverUrl 指向 qingshu 服务端版本检查接口，需返回 qup 约定的 VersionInfo JSON
     * （字段：versionCode / versionName / downloadUrl / changelog / isForceUpdate /
     * fileSha256 / fileMd5 / fileSize）。其中 **fileSha256 为必填**：缺少或非法时
     * 在下载前即拒绝升级，下载完成后还要过包名 / versionCode / 签名三道身份校验。
     * 仅强制升级会自动下载，其余情况由前台页面弹窗，用户点「立即升级」后才下载
     * （默认仅 WiFi 下执行），全部校验通过才唤起系统安装器。
     */
    private fun initQupUpdater() {
        val config = UpdateConfig(
            // 版本检查接口地址由 BuildConfig 注入（gradle.properties: QSC_UPDATE_SERVER_URLS
            // 为有序地址列表，第一个为主地址，其后为故障转移备用地址，按顺序尝试）。
            serverUrls = BuildConfig.UPDATE_SERVER_URLS.toList(),
            // 以下 7 项此前全部写死在此，改配置要改源码（注释里甚至写着「内网联调可
            // 临时置 false」，等于鼓励改完忘改回来就提交）。现由 BuildConfig 注入，
            // 取值见 app/build.gradle.kts 顶部：
            //  - 行为开关（检查间隔 / 强制升级 / 后台检查 / 仅 WiFi）全变体同值，
            //    对应 gradle.properties 的 QSC_UPDATE_* 属性；
            //  - 安全校验开关（下三项）在 **release 与 minifiedDebug 编译期硬锁 true**，
            //    只有 debug 变体能通过 QSC_DEBUG_UPDATE_* 属性关闭。
            // APK 下载线程数（默认 3，qup 内探测 Range 不支持时自动降级单线程）。
            downloadThreads = BuildConfig.DOWNLOAD_THREADS,
            // 断点续传（默认开）：仅单线程生效，多线程分段路径不读写断点状态。
            enableResume = BuildConfig.DOWNLOAD_ENABLE_RESUME,
            checkIntervalHours = BuildConfig.UPDATE_CHECK_INTERVAL_HOURS,
            enableForceUpdate = BuildConfig.UPDATE_ENABLE_FORCE,
            enableBackgroundCheck = BuildConfig.UPDATE_ENABLE_BACKGROUND_CHECK,
            wifiOnlyDownload = BuildConfig.UPDATE_WIFI_ONLY_DOWNLOAD,
            // 强制校验：服务端必须提供合法 fileSha256，缺失 / 占位值一律在下载前拒绝升级。
            // 上线前务必确认服务端 version.json 已填真实摘要，否则全体用户装不上；
            // 内网联调缺摘要时用 **debug 变体**（配 QSC_DEBUG_UPDATE_REQUIRE_CHECKSUM=false），
            // 不要动 release —— 它在构建脚本里就是关不掉的。
            requireChecksum = BuildConfig.UPDATE_REQUIRE_CHECKSUM,
            verifyApkIdentity = BuildConfig.UPDATE_VERIFY_APK_IDENTITY,
            verifyApkSignature = BuildConfig.UPDATE_VERIFY_APK_SIGNATURE,
            // CDN 基地址：version.json 的 downloadUrl 为相对文件名时，下载前由 qup 拼接
            // （BuildConfig.CDN_BASE_URL，支持逗号分隔多地址按序 failover；
            // CDN_BASE_URL_FALLBACK 为列表全部失败后的最后一跳，缺省在构建脚本内兜底，
            // 详见 build.gradle.kts）。
            cdnBaseUrl = BuildConfig.CDN_BASE_URL,
            cdnBaseUrlFallback = BuildConfig.CDN_BASE_URL_FALLBACK
        )

        UpdateManager.init(this, config).setUpdateListener(object : UpdateListener {
            override fun onNewVersionAvailable(info: VersionInfo) {
                // 标记待处理更新（供前台页面检测弹窗）
                savePendingUpdate(this@ValidatorApp, info)
                _pendingUpdateFlow.value = info
                // 决策统一交给 qup 的 resolveUpdateAction，不在宿主里各解释一遍
                // （此前 isForceUpdate 在此处、autoUpdate 在 CodesScreen 被分别解释，语义错位）。
                // 只有 FORCE_DOWNLOAD 才在此自动下载；DIALOG / NOTIFY 交由前台页面按同一函数展示。
                if (resolveUpdateAction(info, config) == UpdateAction.FORCE_DOWNLOAD) {
                    startDownload(info)
                }
                // DIALOG / NOTIFY 由 CodesScreen 的 LaunchedEffect 按同一函数展示，
                // 此处不重复 toast，避免同一事件提示两次。
            }

            override fun onDownloadProgress(progress: Int, bytesDownloaded: Long, totalBytes: Long) {
                // 如需进度 UI（通知栏/对话框），可在此更新；当前仅记录日志
                QLog.d(TAG, "Download progress: $progress% ($bytesDownloaded/$totalBytes)")
            }

            override fun onDownloadComplete(file: File) {
                toast(localizedContext.getString(R.string.update_status_download_done))
                installApk(file)
            }

            override fun onError(error: UpdateError) {
                QLog.e(TAG, "Update error: $error")
                if (error is UpdateError.AllEndpointsUnavailable) {
                    // 所有地址不可达：交由前台页面展示带「官方下载」入口的引导提示，
                    // 不再用 toast（提示内已含可点击入口）。
                    _allEndpointsDownFlow.value = true
                    return
                }
                toast(
                    localizedContext.getString(
                        R.string.update_toast_failed_fmt,
                        error.localizedUpdateMessage(localizedContext)
                    )
                )
            }

            override fun onUpToDate() {
                QLog.d(TAG, "App is up to date")
            }
        })

        // 纯本地模式：不排周期任务、不做启动检查（已入队的周期任务在开启模式时已被取消）
        if (LocalOnlyPrefs.enabledNow) {
            QLog.i(TAG, "纯本地模式已开启：跳过周期版本检查调度与启动检查")
        } else {
            if (config.enableBackgroundCheck) {
                VersionCheckWorker.schedulePeriodicCheck(this, config.checkIntervalHours)
            }
            // 应用启动时主动检查一次更新（网络结果通过 listener 通知）
            appScope.launch {
                runCatching { UpdateManager.getInstance().checkUpdate() }
                    .onFailure { QLog.e(TAG, "Startup check failed", it) }
            }
        }
        QLog.i(TAG, "UpdateManager initialized, serverUrls=${config.serverUrls}")
    }

    /**
     * 应用「纯本地模式」开关（设置页在用户二次确认后调用，是模式切换的唯一入口）。
     *
     * - **开启**：取消已排队的周期版本检查与后台云备份同步。必须显式取消——
     *   否则 WorkManager 仍会在到点时唤醒它们，白白走一遍必然被闸门挡下的流程。
     *   同时把「云备份放行」复位为关闭，保证每次进入模式都要用户重新手动放行。
     * - **关闭**：恢复周期检查并主动检查一次，联网功能全部恢复；放行开关同样复位。
     *
     * 本方法**不清理**任何本机数据（登录凭证 / 云备份令牌 / 令牌库），关闭模式后即可照常使用。
     */
    override fun applyLocalOnly(on: Boolean) {
        LocalOnlyPrefs.setEnabled(on)
        LocalOnlyPrefs.setAllowCloudBackup(false)
        if (on) {
            VersionCheckWorker.cancelCheck(this)
            UdbSyncWorker.cancel(this)
            QLog.i(TAG, "纯本地模式已开启：已取消周期版本检查与后台云备份同步")
            return
        }
        if (UpdateManager.isInitialized()) {
            val cfg = UpdateManager.getInstance().getConfig()
            if (cfg.enableBackgroundCheck) {
                VersionCheckWorker.schedulePeriodicCheck(this, cfg.checkIntervalHours)
            }
            appScope.launch {
                runCatching { UpdateManager.getInstance().checkUpdate() }
                    .onFailure { QLog.e(TAG, "Resume check failed", it) }
            }
        }
        QLog.i(TAG, "纯本地模式已关闭：已恢复周期版本检查并检查一次")
    }

    /**
     * 统一下载入口：自动下载（强制升级）与用户在弹窗点「立即升级」都走这里，
     * 进度推到 [downloadProgressFlow]，完成/失败后自动清空。
     *
     * 收敛成一个入口是为了杜绝重复下载：此前手动检查会在 CodesScreen 直接弹窗，
     * 与本处的自动下载各起一次 Flow，同一版本被下载两遍。
     */
    override fun startDownload(info: VersionInfo) {
        // 纯本地模式：不进入下载流程，也不改下载状态（否则升级抽屉会停在「下载中」）
        if (!NetworkGate.allow(NetFeature.APK_DOWNLOAD)) {
            toast(localizedContext.getString(NetworkGate.blockMessageRes(NetFeature.APK_DOWNLOAD)))
            return
        }
        _downloadStatusFlow.value = DownloadUiStatus.DOWNLOADING
        appScope.launch {
            var lastUiEmitMs = 0L
            runCatching {
                UpdateManager.getInstance().download(info).collect { progress ->
                    // isComplete 的那一帧交给 onDownloadComplete（会唤起安装器），
                    // 此处置空让进度弹窗先收起。
                    if (progress.isComplete) {
                        _downloadProgressFlow.value = null
                    } else {
                        // qup 以 20ms 发射进度（约 50Hz），UI 层按 100ms 节流：
                        // 进度条仍按真实字节比例推进，同时避免 50Hz 全量重组与数字乱跳。
                        // 首帧或换源回零立即放行，避免首帧延迟、旧进度残留。
                        val now = System.currentTimeMillis()
                        if (lastUiEmitMs == 0L || now - lastUiEmitMs >= 100L ||
                            progress.bytesDownloaded == 0L
                        ) {
                            lastUiEmitMs = now
                            _downloadProgressFlow.value = progress
                        }
                    }
                }
            }.onSuccess {
                // 流正常结束 = 校验通过、即将由 onDownloadComplete 唤起安装器
                _downloadStatusFlow.value = DownloadUiStatus.COMPLETED
            }.onFailure { e ->
                _downloadProgressFlow.value = null
                _downloadStatusFlow.value = DownloadUiStatus.FAILED
                QLog.e(TAG, "Download failed", e)
                // 摘要缺失 / 非法是在下载前抛的，报「下载失败」会把排查方向带偏
                val preDownload = e is UpdateError.MissingChecksum || e is UpdateError.InvalidChecksum
                // 第三层兜底：CDN 候选列表 + 兜底基地址全部网络失败 → 引导官网下载。
                // 配置类 / 身份校验类失败（换渠道结果一样）不触发，保持 toast 定位问题。
                val networkClass = e is IOException ||
                    e is UpdateError.NetworkError ||
                    e is UpdateError.DownloadError ||
                    (e is UpdateError.ServerError && e.retryable)
                when {
                    preDownload -> toast(e.localizedUpdateMessage(localizedContext))
                    networkClass -> _downloadUnavailableFlow.value = true
                    else -> toast(
                        localizedContext.getString(
                            R.string.update_toast_download_failed_fmt,
                            e.localizedUpdateMessage(localizedContext)
                        )
                    )
                }
            }
        }
    }

    /**
     * 通过 qup 合并提供的 FileProvider 唤起系统安装界面。
     * authority 与 qup AAR 的 Manifest 声明一致：${applicationId}.qup.fileprovider
     */
    private fun installApk(file: File) {
        val uri = FileProvider.getUriForFile(this, "${packageName}.qup.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            QLog.e(TAG, "Failed to launch installer", e)
            toast(localizedContext.getString(R.string.update_toast_install_open_failed_fmt, e.message ?: e.javaClass.simpleName))
        }
    }

    private fun toast(message: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(localizedContext, message, Toast.LENGTH_LONG).show()
        }
    }

    /**
     * 消费所有待处理更新（SharedPreferences + StateFlow），返回最新的一条。
     * 应用启动时由前台页面调用，避免与 StateFlow 实时监听重复弹窗。
     */
    override fun consumePendingUpdate(): VersionInfo? {
        val spInfo = readAndClearPendingUpdate(this)
        val flowInfo = _pendingUpdateFlow.value
        _pendingUpdateFlow.value = null
        return spInfo ?: flowInfo
    }

    /**
     * 消费「所有地址不可达」事件（重置 Flow，避免重复弹窗）。前台页面展示引导提示后调用。
     */
    override fun consumeAllEndpointsDown() {
        _allEndpointsDownFlow.value = false
    }

    /**
     * 消费「下载地址全部不可用」事件（重置 Flow，避免重复弹窗）。前台页面展示兜底面板后调用。
     */
    override fun consumeDownloadUnavailable() {
        _downloadUnavailableFlow.value = false
    }

    companion object {
        private const val TAG = "ValidatorApp"

        private const val PREFS_NAME = "qup_update"
        private const val KEY_PENDING = "pending_update"

        private val json = Json { ignoreUnknownKeys = true }

        /** 保存待处理的新版本信息（后台 Worker 发现更新时写入） */
        fun savePendingUpdate(context: Context, info: VersionInfo) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PENDING, json.encodeToString(info))
                .apply()
        }

        /** 读取并清除待处理的新版本信息（前台页面启动时检测弹窗） */
        fun readAndClearPendingUpdate(context: Context): VersionInfo? {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_PENDING, null) ?: return null
            prefs.edit().remove(KEY_PENDING).apply()
            return runCatching { json.decodeFromString<VersionInfo>(raw) }.getOrNull()
        }
    }
}