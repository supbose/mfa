package com.qingshu.securitycenter.ui.scan

import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.qingshu.securitycenter.data.repository.AuthRepository
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.data.repository.QrRepository
import com.qingshu.securitycenter.data.repository.TotpRepository
import com.qingshu.securitycenter.QLog
import com.qingshu.securitycenter.auth.AppLock
import com.qingshu.securitycenter.ui.common.copySensitive
import com.qingshu.securitycenter.ui.common.resolve
import com.qingshu.securitycenter.ui.navigation.Routes
import com.qingshu.securitycenter.ui.theme.BrandTopAppBar
import com.qingshu.scan.ScanException
import com.qingshu.scan.ScanMode
import com.qingshu.scan.ScanOptions
import com.qingshu.scan.ScanPolicy
import com.qingshu.scan.listener.ScanListener
import com.qingshu.scan.model.ScanResult
import com.qingshu.scan.model.ScanSource
import com.qingshu.scan.model.ScanType
import com.qingshu.scan.view.ScanView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 取景框边长（dp）—— **单一事实源**。
 *
 * 该尺寸要同时喂给 scan 库的 [com.qingshu.scan.view.ScanView.viewfinderSideDp]
 * 与本文件自绘的 ViewfinderOverlay。此前两处各写一个 `240`，靠注释「必须一致，
 * 显式声明以防漂移」来约束 —— 注释约束不住编译器，改一处就会框与取景框错位。
 */
private const val VIEWFINDER_SIDE_DP = 240

/** 通用结果面板中的一项识别结果。 */
private data class ScanItem(val value: String, val kind: ItemKind)

private enum class ItemKind { QR, BARCODE, OTPAUTH }

private class ScanVmFactory(
    private val qrRepo: QrRepository,
    private val totpRepo: TotpRepository,
    private val authRepo: AuthRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
        ScanViewModel(qrRepo, totpRepo, authRepo) as T
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    navController: NavController,
    qrRepository: QrRepository,
    totpRepository: TotpRepository,
    authRepository: AuthRepository
) {
    val vm: ScanViewModel = viewModel(factory = ScanVmFactory(qrRepository, totpRepository, authRepository))
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var cameraGranted by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // 权限弹窗属「瞬时离开」：结果回调（同步/异步两条路径都会走到）清除等待标记，
        // 避免返回本页时被应用锁误锁
        AppLock.onExternalResult()
        cameraGranted = it
    }
    // 权限弹窗走 ActivityCompat.requestPermissions，无法像 startActivityForResult 那样统一拦截，
    // 故在调用点显式上报「应用主动外跳」。
    LaunchedEffect(Unit) {
        AppLock.onExternalLaunch()
        permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    // 从登录页返回时自动复位 NEED_LOGIN（登录成功后 popBackStack 回到本页，直接可再次扫码）
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && vm.uiState.status == ScanStatus.NEED_LOGIN) vm.reset()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // 通用扫描状态：结果面板数据
    val scanItems = remember { mutableStateListOf<ScanItem>() }
    val scanViewRef = remember { mutableStateOf<ScanView?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // 实时相机已处理过的结果 id：引擎对每个码只确认一次（单码自动 / 多码点选后），
    // 这里防止选择变化回调里重复处理同一条（取消选择再被引擎自动重选也不会重复触发）。
    val handledLiveIds = remember { mutableSetOf<String>() }

    // 导入图片：多选后交给库的静态识别通道（来源会被标记为 IMPORTED_IMAGE，统一进结果面板）。
    // 用 GetMultipleContents（系统文档选择器，按 image/* 过滤）替代 Photo Picker 的 PickVisualMedia，
    // 避免对 activity 版本中 PickVisualMedia* 包路径的耦合。
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) scanViewRef.value?.importImages(uris)
    }

    val ui = vm.uiState
    // 仅在待扫码/扫码中明确展示相机；进入确认或结果态后隐藏相机，避免重复触发。
    val scanning = ui.status == ScanStatus.IDLE || ui.status == ScanStatus.SCANNING

    // 单条结果路由：
    //  - 导入图片：otpauth 自动入库 + 全部进结果面板；
    //  - 实时相机二维码：登录专用二维码（otpauth:// 或带 qrid 的 http(s) 链接）仍走登录/绑定确认流
    //    （保留防钓鱼守卫）；一般的二维码（网址、纯文本等）像导入/文字一样显示在识别结果区域，不触发登录流。
    fun processOne(r: ScanResult) {
        val v = r.rawValue
        if (v.isBlank()) return
        when {
            r.source == ScanSource.IMPORTED_IMAGE -> {
                if (v.startsWith("otpauth://", ignoreCase = true)) {
                    addToken(scope, snackbar, ctx, totpRepository, v)
                }
                addItem(scanItems, v, r.type)
            }
            r.type == ScanType.QR_CODE -> {
                val isLoginQr = v.startsWith("otpauth://", ignoreCase = true) ||
                    ((v.startsWith("http://", ignoreCase = true) || v.startsWith("https://", ignoreCase = true)) && parseQr(v) != null)
                if (isLoginQr) vm.onQrDetected(v) else addItem(scanItems, v, r.type)
            }
            else -> { /* 实时相机非 QR 结果忽略（G1） */ }
        }
    }

    // 实时相机路径走库原生的点选模式：单码在稳定后自动确认，此时库**不画检测框**
    //（直接对准扫即可，无需框）；多码（count >= 2）才在预览上画框等待用户点选。
    // 选中/确认的结果经 onSelectionChanged 流出后再进业务路由。
    fun buildListener() = object : ScanListener {
        override fun onDetected(results: List<ScanResult>) {
            // 仅处理导入图片：otpauth 自动入库 + 全部进面板（导入不自动走登录流）。
            // 实时相机结果一律等 onSelectionChanged（单码自动确认 / 多码用户点选框）。
            results.filter { it.source == ScanSource.IMPORTED_IMAGE }.forEach { imp ->
                if (imp.rawValue.startsWith("otpauth://", ignoreCase = true)) {
                    addToken(scope, snackbar, ctx, totpRepository, imp.rawValue)
                }
                addItem(scanItems, imp.rawValue, imp.type)
            }
        }

        override fun onSelectionChanged(selected: List<ScanResult>) {
            selected
                .filter { it.source == ScanSource.LIVE_CAMERA && handledLiveIds.add(it.id) }
                .forEach(::processOne)
        }

        override fun onError(error: ScanException) {
            QLog.w("[ScanQr]", "scan engine error: ${error.message}")
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BrandTopAppBar(
                title = stringResource(R.string.scan_title),
                onBack = { navController.popBackStack() },
                // 图片导入入口固定在顶部右上角（v2 扫一扫稿）：不随结果卡出现/消失
                actions = {
                    IconButton(onClick = { importLauncher.launch("image/*") }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_image),
                            contentDescription = stringResource(R.string.scan_import_image)
                        )
                    }
                }
            )
            if (scanning) {
                // 相机预览区占满 topBar 以下全部空间；识别结果按设计稿（.scan-res）
                // 浮出为**底部结果卡**：14dp 顶角、surface 底、内边距 18/20/28，
                // 不再内嵌占位——无结果时卡片不出现，相机完整可见。
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    if (cameraGranted) {
                        // 候选缩略卡强调色跟随主题主色（选中描边 + 序号角标底）
                        val accentArgb = MaterialTheme.colorScheme.primary.toArgb()
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { context ->
                                ScanView(context).also { sv ->
                                    scanViewRef.value = sv
                                    // 每次（重）创建视图都初始化引擎：含「扫码 → 确认 → 返回继续扫码」的重建路径，
                                    // 保证新视图一定带引擎。
                                    handledLiveIds.clear()
                                    sv.setup(
                                        ScanOptions(
                                            modes = setOf(ScanMode.QR),
                                            policy = ScanPolicy.SINGLE_AUTO
                                        ),
                                        buildListener(),
                                        lifecycleOwner
                                    )
                                }
                            },
                            update = { sv ->
                                sv.accentColor = accentArgb
                                sv.viewfinderSideDp = VIEWFINDER_SIDE_DP.toFloat()
                            },
                            onRelease = { it.release() }
                        )
                        // v2 取景框样式：240dp 圆角框挖空遮罩 + 主色四角括号 + 往复扫描线。
                        // scan 库不绘制取景框（只画多码检测框），此样式由宿主侧叠加，不侵入库；
                        // 无 pointerInput 不参与命中测试，相机点选不受影响
                        ViewfinderOverlay()
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.scan_camera_permission))
                        }
                    }
                    // 底部浮出结果卡：有结果才出现；最高 240dp，给相机中部留出取景空间
                    if (scanItems.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 28.dp)
                            ) {
                                Text(
                                    stringResource(R.string.scan_result_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                LazyColumn(
                                    Modifier.fillMaxWidth().heightIn(max = 240.dp)
                                ) {
                                    // key 取内容本身：唯一性由 addItem 的去重保证，缺了它重复值会让 Compose 直接崩
                                    items(scanItems, key = { it.value }) { item ->
                                        ResultRow(
                                            item = item,
                                            onCopy = {
                                                // 走 copySensitive：扫码结果是**来源不可知的载荷**——可能是
                                                // otpauth://…?secret=XXXX（明文长期滞留系统剪贴板即等于长期泄漏），
                                                // 也可能是 WiFi 口令、一次性链接。统一打上 EXTRA_IS_SENSITIVE
                                                // 并 30 秒后自动清理（见 SecureClipboard.kt），与验证码/设备码同一通道。
                                                copySensitive(ctx, item.value)
                                                scope.launch { snackbar.showSnackbar(ctx.getString(R.string.scan_copied)) }
                                            },
                                            onAddToken = if (item.kind == ItemKind.OTPAUTH) {
                                                {
                                                    addToken(scope, snackbar, ctx, totpRepository, item.value)
                                                }
                                            } else null
                                        )
                                    }
                                }
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    TextButton(onClick = {
                                        copySensitive(ctx, scanItems.joinToString("\n") { it.value })
                                        scope.launch { snackbar.showSnackbar(ctx.getString(R.string.scan_copied)) }
                                    }) { Text(stringResource(R.string.scan_copy_all)) }
                                    TextButton(onClick = { exportResults(ctx, scanItems, scope, snackbar) }) {
                                        Text(stringResource(R.string.scan_export))
                                    }
                                    TextButton(onClick = { scanItems.clear() }) { Text(stringResource(R.string.scan_clear)) }
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().weight(1f).padding(16.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    when (ui.status) {
                        ScanStatus.AWAIT_CONFIRM -> ConfirmCard(ui, vm)
                        ScanStatus.CONFIRMING -> Text(stringResource(R.string.scan_confirming), Modifier.padding(16.dp))
                        ScanStatus.SUCCESS -> Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.scan_confirmed), color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { navController.popBackStack() }) { Text(stringResource(R.string.common_done)) }
                        }
                        ScanStatus.ADDED -> Column(Modifier.padding(16.dp)) {
                            Text(
                                stringResource(R.string.scan_added_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                ui.message?.resolve()
                                    ?: stringResource(R.string.scan_added_totp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(12.dp))
                            Row {
                                Button(onClick = { navController.popBackStack() }) { Text(stringResource(R.string.common_done)) }
                                Spacer(Modifier.width(12.dp))
                                OutlinedButton(onClick = { vm.reset() }) { Text(stringResource(R.string.scan_continue)) }
                            }
                        }
                        ScanStatus.NEED_LOGIN -> Column(Modifier.padding(16.dp)) {
                            val appName = stringResource(R.string.app_name)
                            Text(
                                stringResource(R.string.scan_need_login_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.scan_need_login_desc, appName),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ui.origin?.let {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    stringResource(R.string.scan_origin_label, displayOrigin(it, appName)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(20.dp))
                            Button(onClick = { navController.navigate(Routes.LOGIN) }) {
                                Text(stringResource(R.string.auth_go_login))
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { vm.reset() }) {
                                Text(stringResource(R.string.scan_back_to_scan))
                            }
                        }
                        ScanStatus.REJECTED -> Column(Modifier.padding(16.dp)) {
                            Text(
                                ui.message?.resolve() ?: stringResource(R.string.scan_rejected_default),
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { vm.reset() }) { Text(stringResource(R.string.scan_rescan)) }
                        }
                        ScanStatus.ERROR -> Column(Modifier.padding(16.dp)) {
                            Text(
                                ui.message?.resolve() ?: stringResource(R.string.scan_failed_generic),
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { vm.reset() }) { Text(stringResource(R.string.scan_rescan)) }
                        }
                        else -> Unit
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * v2 取景框叠加层（对齐设计稿「④ 扫一扫 v2」）：
 * 全屏半透明黑遮罩、中央 240dp 圆角框（16dp 圆角）挖空、四角主色括号（3dp 圆头、臂长 28dp、
 * 沿圆角走线）、框内往复扫描线（2.6s 单程，与 v1 设计稿 scanY 节奏一致）。
 * 仅绘制、无 pointerInput，不参与命中测试——多码点选（scan 库检测框）不受影响。
 */
@Composable
private fun ViewfinderOverlay() {
    val bracketColor = MaterialTheme.colorScheme.primary
    // 遮罩走主题 scrim 而非写死的半透明黑：与 BottomSheetOverlay 等覆盖层同一口径，
    // 深色主题若调整 scrim 值（比如加深到 0.7）这里会跟着变，不必回来改第二处。
    val scrimColor = MaterialTheme.colorScheme.scrim
    val transition = rememberInfiniteTransition(label = "scanline")
    val lineProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanline"
    )
    Canvas(Modifier.fillMaxSize()) {
        val side = VIEWFINDER_SIDE_DP.dp.toPx()
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        val corner = 16.dp.toPx()
        // 遮罩：全屏半透明黑，中央挖空圆角取景框（even-odd）
        val scrim = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            addRoundRect(RoundRect(left, top, left + side, top + side, CornerRadius(corner)))
        }
        drawPath(scrim, scrimColor)
        // 四角括号：3dp 圆头描边，沿 16dp 圆角转折
        val arm = 28.dp.toPx()
        val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        fun cornerPath(cx: Float, cy: Float, dx: Float, dy: Float): Path = Path().apply {
            // (cx, cy) = 框角点；dx/dy = 括号臂延伸方向（±1）
            moveTo(cx, cy + dy * (corner + arm))
            lineTo(cx, cy + dy * corner)
            quadraticBezierTo(cx, cy, cx + dx * corner, cy)
            lineTo(cx + dx * (corner + arm), cy)
        }
        drawPath(cornerPath(left, top, 1f, 1f), bracketColor, style = stroke)
        drawPath(cornerPath(left + side, top, -1f, 1f), bracketColor, style = stroke)
        drawPath(cornerPath(left, top + side, 1f, -1f), bracketColor, style = stroke)
        drawPath(cornerPath(left + side, top + side, -1f, -1f), bracketColor, style = stroke)
        // 扫描线：框内上下往复，左右各留 12dp
        val lineY = top + corner + (side - 2 * corner) * lineProgress
        drawLine(
            bracketColor.copy(alpha = 0.9f),
            Offset(left + 12.dp.toPx(), lineY),
            Offset(left + side - 12.dp.toPx(), lineY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/** 扫码登录二次确认页（防钓鱼 M1/M3）：向用户展示 PC 来源并要求显式确认。 */
@Composable
private fun ConfirmCard(ui: ScanUiState, vm: ScanViewModel) {
    val appName = stringResource(R.string.app_name)
    val originLabel = ui.origin?.let { displayOrigin(it, appName) } ?: ""
    Column(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.scan_confirm_login), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.scan_confirm_intro, appName), style = MaterialTheme.typography.bodyMedium)
        Text(
            originLabel,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.scan_confirm_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { vm.cancel() },
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.common_cancel)) }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = { vm.confirm() },
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.scan_confirm_login)) }
        }
    }
}

/** 通用结果面板中的单条结果卡片。 */
@Composable
private fun ResultRow(item: ScanItem, onCopy: () -> Unit, onAddToken: (() -> Unit)?) {
    val uriHandler = LocalUriHandler.current
    val urls = remember(item.value) { extractUrls(item.value) }
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(
                item.value,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            // 内容中提取到的 URL：在卡片内渲染为蓝色下划线可点击超链接，点击在默认浏览器打开。
            if (urls.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.scan_links_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                urls.forEach { url ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        url,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { runCatching { uriHandler.openUri(url) } }
                            .padding(vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(kindLabelRes(item.kind)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    if (onAddToken != null) {
                        TextButton(onClick = onAddToken) { Text(stringResource(R.string.scan_add_token)) }
                    }
                    TextButton(onClick = onCopy) { Text(stringResource(R.string.scan_copy)) }
                }
            }
        }
    }
}

private fun kindLabelRes(kind: ItemKind): Int = when (kind) {
    ItemKind.QR -> R.string.scan_kind_qr
    ItemKind.BARCODE -> R.string.scan_kind_barcode
    ItemKind.OTPAUTH -> R.string.scan_kind_otpauth
}

/**
 * 把一条识别结果加入面板；otpauth 按内容判类型。
 *
 * **按内容去重**：下面列表以 `item.value` 作 LazyColumn 的 key，而 key 必须唯一，
 * 否则 Compose 直接抛 `IllegalArgumentException: Key "…" was already used` 崩掉整页。
 * 重复的三条实际路径：同一张图被重复导入、结果面板所在视图重建后重扫同一个码
 *（`handledLiveIds` 随视图重建而清空）、实时相机连续多帧识别到同一个码。
 * 去重比「改用递增 id 作 key」更贴近语义：它同时修掉「同一条结果堆成多行」的观感问题。
 */
private fun addItem(list: MutableList<ScanItem>, value: String, type: ScanType) {
    if (list.any { it.value == value }) return
    val kind = when {
        value.startsWith("otpauth://", ignoreCase = true) -> ItemKind.OTPAUTH
        type == ScanType.BARCODE -> ItemKind.BARCODE
        else -> ItemKind.QR
    }
    list.add(ScanItem(value, kind))
}

// 复制统一走 ui/common/SecureClipboard.kt 的 copySensitive()：原先这里另有一份
// 裸 ClipboardManager 实现（setPrimaryClip 后内容永久留在系统剪贴板），
// 与工程既有的敏感内容通道重复且更弱，已删除并改为复用。

/**
 * 从一段文本中提取所有 http(s) URL。
 *
 * 输入内容来源 / 扫描范围 / 输出格式（本功能三要素）：
 *  - 来源：复用扫描页「识别结果」面板里已有的每条结果文本（来自两路：① 相机实时扫码、
 *         ② 导入图片识别），不新增输入 UI。
 *  - 扫描范围：对每条结果的原始内容逐条做 URL 抽取；登录码相关 URL（能被 [parseQr] 解析出
 *         qrid 的 http(s) 链接，即 PC 扫码登录专用地址）一律排除，仅保留一般网址。
 *  - 输出格式：每个提取到的 URL 在结果卡片内渲染为蓝色下划线可点击超链接，点击经
 *         [androidx.compose.ui.platform.LocalUriHandler] 在默认浏览器打开。
 */
private val URL_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

/** 提取文本中的全部 http(s) URL，排除登录码相关链接（parseQr 能解析出 qrid 的地址）。 */
private fun extractUrls(text: String): List<String> {
    return URL_REGEX.findAll(text)
        .map { it.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'') }
        .filter { it.length > "https://".length }
        .filter { parseQr(it) == null } // 登录码专用 URL 排除
        .toList()
}

/** otpauth 结果「添加令牌」：本地入库（与登录流程解耦，不影响防钓鱼逻辑）。 */
private fun addToken(
    scope: kotlinx.coroutines.CoroutineScope,
    snackbar: SnackbarHostState,
    ctx: Context,
    repo: TotpRepository,
    value: String
) {
    scope.launch {
        val msg = when (repo.addFromUri(value)) {
            TotpRepository.AddUriResult.ADDED -> R.string.scan_add_token_ok
            TotpRepository.AddUriResult.DUPLICATE -> R.string.scan_add_token_dup
            TotpRepository.AddUriResult.INVALID -> R.string.scan_add_token_fail
        }
        snackbar.showSnackbar(ctx.getString(msg))
    }
}

/**
 * 导出：写入 app 私有外部存储的 .txt（无需 FileProvider），Snackbar 提示路径。
 *
 * 调用点在按钮 `onClick`（主线程），而 `getExternalFilesDir` 与 `writeText` 都是磁盘 I/O，
 * 因此整段放进 [scope] 并切到 [Dispatchers.IO]，不阻塞主线程。
 */
private fun exportResults(
    ctx: Context,
    scanItems: List<ScanItem>,
    scope: kotlinx.coroutines.CoroutineScope,
    snackbar: SnackbarHostState
) {
    val text = scanItems.joinToString("\n") { it.value }
    scope.launch {
        val written = withContext(Dispatchers.IO) {
            runCatching {
                val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
                File(dir, "scan_export_${ts()}.txt").also { it.writeText(text) }
            }.getOrNull()
        }
        if (written == null) {
            snackbar.showSnackbar(ctx.getString(R.string.scan_add_token_fail))
            return@launch
        }
        snackbar.showSnackbar(ctx.getString(R.string.scan_exported, written.absolutePath))
    }
}

private fun ts(): String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
