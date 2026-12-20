package com.qingshu.securitycenter.ui.codes

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.qingshu.securitycenter.AppContainer
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.data.repository.TotpRepository
import com.qingshu.securitycenter.settings.LocalOnlyPrefs
import com.qingshu.securitycenter.totp.TotpEntry
import com.qingshu.securitycenter.ui.backup.ConfirmDialog
import com.qingshu.securitycenter.ui.common.copySensitive
import com.qingshu.securitycenter.ui.common.resolve
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.navigation.Routes
import com.qingshu.securitycenter.ui.settings.SettingsPage
import com.qingshu.securitycenter.ui.theme.ThemeSettingsDialog
import com.qingshu.securitycenter.ui.update.UpdateOverlay
import com.qingshu.securitycenter.ui.update.UpdateViewModel
import com.qingshu.securitycenter.ui.update.updateVmFactory
import kotlinx.coroutines.launch

private class CodesVmFactory(private val repo: TotpRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
        CodesViewModel(repo) as T
}

/** issuer 头像配色 / label 拆分辅助已抽至 ui/codes/TokenListTab.kt（P1-1 第 2 步）。 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodesScreen(navController: NavController, container: AppContainer) {
    val vm: CodesViewModel = viewModel(factory = CodesVmFactory(container.totpRepository))
    val entries by vm.entries.collectAsState()
    val fatalError by vm.fatalError.collectAsState()
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val loggedIn by container.authRepository.loginState.collectAsState()

    // 应用锁已上移至 AppNav 顶层全局覆盖层（auth/AppLock.kt）：
    // 进程级前后台监听 + 全屏遮挡，验证通过前任何页面都不可见。本页不再承担锁定逻辑。

    var showAdd by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    // 标签筛选：null = 全部。用 rememberSaveable 让从子页面返回时保留筛选选择
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }
    // 页签用 rememberSaveable：从子页面（云备份 / 开源许可等）返回时停留在原页签，
    // 否则会退回默认的「令牌」页。0=令牌，其余=我的（旧版 1=帮助已迁「我的→关于」，
    // 底部栏选中态按 tab!=0 收敛，历史存档值不会产生空选状态）
    var tab by rememberSaveable { mutableStateOf(0) }
    var showThemeSettings by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    // 升级链路（抽屉/进度/兜底引导 + 检查更新）全部状态与逻辑在 UpdateViewModel（P1-1），
    // 依赖经 container 注入 UpdateGateway 接口，UI 层不接触 Application（P1-2）。
    val updateVm: UpdateViewModel = viewModel(factory = updateVmFactory(container))
    // Compose 状态委托 getter：读取处自动订阅重组，无需再 by
    val localOnly = updateVm.localOnly
    val cloudBackupAllowed by LocalOnlyPrefs.allowCloudBackup.collectAsState()
    // 非空表示正在等待用户确认的目标状态（true = 开启，false = 关闭）
    var pendingLocalOnly by remember { mutableStateOf<Boolean?>(null) }

    // 搜索 + 标签过滤（tick 订阅放在列表内以保证每秒重绘）
    val defaultTag = stringResource(R.string.codes_tag_default)
    // 三条派生规则（聚合 / 回落 / 过滤）已抽为 TagFilter.kt 的纯函数，便于单测覆盖
    val tags = remember(entries, defaultTag) { aggregateTags(entries, defaultTag) }
    val activeTag = resolveActiveTag(selectedTag, tags)
    // remember：令牌列表每秒出码会触发整屏重组，过滤是纯派生计算，
    // 仅在依赖变化时重算，避免每秒全量 trim+contains
    val filtered = remember(entries, query, activeTag, defaultTag) {
        filterEntries(entries, query, activeTag, defaultTag)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        topBar = {
            // 搜索框 / 扫码 / 添加入口只属于令牌页；帮助与「我的」tab 只保留品牌标题条
            if (tab == 0) {
                BrandHeader(
                    query = query,
                    onQueryChange = { query = it },
                    onAdd = { showAdd = true }
                )
            } else {
                BrandTitleBar(onHelp = { navController.navigate(Routes.HELP) })
            }
        }
    ) { padding ->
        // 底栏是**悬浮覆盖层**（不再用 Scaffold bottomBar 槽位——那样内容视口被截在栏上方，
        // 栏后半透明永远只露出纯色底，谈不上透明）。内容占满全屏，列表 / 卡片滚动能真实地
        // 穿过半透明栏体；底部只留「导航条 + 栏高 54dp + 凸出 13dp」的滚动余量，
        // 末项能滚到完全离开栏区，滚动过程中则从半透明栏后经过。
        Box(Modifier.fillMaxSize()) {
            val layoutDir = LocalLayoutDirection.current
            val barClearance = WindowInsets.navigationBars.asPaddingValues()
                .calculateBottomPadding() + 54.dp + 13.dp
            val contentPad = PaddingValues(
                start = padding.calculateStartPadding(layoutDir),
                top = padding.calculateTopPadding(),
                end = padding.calculateEndPadding(layoutDir),
                bottom = barClearance
            )
            when (tab) {
                0 -> TokenList(
                    entries = filtered,
                    tags = tags,
                    selectedTag = activeTag,
                    onSelectTag = { selectedTag = it },
                    allCount = entries.size,
                    onClearFilters = { query = ""; selectedTag = null },
                    padding = contentPad,
                    vm = vm,
                    onCopy = { entry, code ->
                        copySensitive(ctx, code)
                        Toast.makeText(ctx, R.string.codes_copied, Toast.LENGTH_SHORT).show()
                    },
                    onConsume = { entry ->
                        scope.launch {
                            val used = vm.consumeHotp(entry)
                            copySensitive(ctx, used)
                            Toast.makeText(ctx, R.string.codes_copied_hotp, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onEdit = { entry -> navController.navigate(Routes.editRoute(entry.id)) },
                    onScanAdd = { navController.navigate(Routes.SCAN) },
                    onManualAdd = { showAdd = true }
                )
                else -> SettingsPage(
                    modifier = Modifier.padding(
                        start = contentPad.calculateStartPadding(layoutDir),
                        top = contentPad.calculateTopPadding(),
                        end = contentPad.calculateEndPadding(layoutDir)
                    ),
                    contentBottomPadding = barClearance,
                    loggedIn = loggedIn,
                    checkingUpdate = updateVm.checkingUpdate,
                    hasUpdate = updateVm.hasNewVersion,
                    localOnly = localOnly,
                    cloudBackupAllowed = cloudBackupAllowed,
                    onAppearance = { showThemeSettings = true },
                    onLogin = { navController.navigate(Routes.LOGIN) },
                    onLogout = { showLogoutConfirm = true },
                    onBackup = { navController.navigate(Routes.BACKUP) },
                    onLicenses = { navController.navigate(Routes.LICENSES) },
                    onOpenConfigViewer = { navController.navigate(Routes.CONFIG_VIEWER) },
                    onCheckUpdate = { updateVm.checkUpdate() },
                    // 开关只记录「想切到哪个状态」，真正的写入与副作用在二次确认后执行
                    onToggleLocalOnly = { target -> pendingLocalOnly = target }
                )
            }
            Box(Modifier.align(Alignment.BottomCenter)) {
                BottomNav(
                    tab = tab,
                    onSelect = { tab = it },
                    onScan = { navController.navigate(Routes.SCAN) }
                )
            }
        }
    }

    if (showAdd) {
        AddEntrySheet(
            onDismiss = { showAdd = false },
            onAddUri = { uri ->
                vm.addFromUri(uri) ?: run { showAdd = false; null }
            },
            onAddManual = { label, secret, algo, digits, period, type ->
                vm.addManual(label, secret, algo, digits, period, type) ?: run { showAdd = false; null }
            }
        )
    }

    if (showThemeSettings) {
        ThemeSettingsDialog(onDismiss = { showThemeSettings = false })
    }

    // 升级链路 UI（升级抽屉 / 兜底引导 / 独立进度弹窗）统一在 UpdateOverlay（P1-1）
    UpdateOverlay(updateVm)

    // 数据库打开失败（缺迁移等）：弹窗明确告知，绝不静默清库兜底（见 TotpDatabase KDoc）
    fatalError?.let { err ->
        AlertDialog(
            onDismissRequest = { vm.dismissFatalError() },
            title = { Text(stringResource(R.string.codes_fatal_title)) },
            text = { Text(err.resolve()) },
            confirmButton = {
                TextButton(onClick = { vm.dismissFatalError() }) { Text(stringResource(R.string.common_got_it)) }
            }
        )
    }

    // 退出登录确认（登出后停留在本页，令牌功能无需登录）
    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text(stringResource(R.string.settings_logout_title)) },
            text = { Text(stringResource(R.string.codes_logout_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutConfirm = false
                    container.authRepository.logout()
                }) {
                    Text(stringResource(R.string.settings_logout_title), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showLogoutConfirm = false }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }

    // 纯本地模式切换确认：开启 / 关闭都会改变应用的联网行为，必须让用户明确知情后再落库
    pendingLocalOnly?.let { target ->
        val onTitle = stringResource(R.string.codes_local_only_on_title)
        val offTitle = stringResource(R.string.codes_local_only_off_title)
        val onDesc = stringResource(R.string.codes_local_only_on_desc)
        val offDesc = stringResource(R.string.codes_local_only_off_desc)
        val confirmOn = stringResource(R.string.codes_local_only_confirm_on)
        val confirmOff = stringResource(R.string.codes_local_only_confirm_off)
        AlertDialog(
            onDismissRequest = { pendingLocalOnly = null },
            title = { Text(if (target) onTitle else offTitle) },
            text = { Text(if (target) onDesc else offDesc) },
            confirmButton = {
                TextButton(onClick = {
                    pendingLocalOnly = null
                    container.localOnlyController.applyLocalOnly(target)
                    Toast.makeText(
                        ctx,
                        if (target) R.string.codes_local_only_on_toast
                        else R.string.codes_local_only_off_toast,
                        Toast.LENGTH_LONG
                    ).show()
                }) {
                    Text(
                        if (target) confirmOn else confirmOff,
                        color = if (target) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )
                }
            },
            dismissButton = { TextButton(onClick = { pendingLocalOnly = null }) { Text(stringResource(R.string.common_cancel)) } }
        )
    }
}

// ---------- 底部导航 ----------

/**
 * 底部导航（方案 B · 经典凸起）：令牌 / 我的 两个常规标签 + 居中凸起的圆形扫描按钮。
 *
 * 结构三层（外层 [Box]）：
 * 1. 贴边白色栏体（自绘 [Row] 三等分 weight，任何屏宽下扫描钮严格居中）；
 * 2. 栏沿 1dp 细分隔线（浅色模式栏体与正文同为浅底，靠线切开；配色沿用 BrandHeader 深色模式惯例）；
 * 3. 扫描钮 54dp，**上凸 13dp** 悬在栏沿上——凸出部分用 surface 色描边与页面内容隔开，
 *    深浅模式下都是「主色圆 + 白圈」的效果；凸出高度已通过 [PaddingValues] 补进内容底部。
 * 选中样式复刻 NavigationBarItem：选中项胶囊 indicator + 主色图标文字。
 */
@Composable
private fun BottomNav(tab: Int, onSelect: (Int) -> Unit, onScan: () -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        // 1. 栏体：不透明。透明只发生在扫描钮凸出段的左右两侧——内容经悬浮覆盖层
        //    滚到栏顶之上，从凸出的圆钮旁边露出来（见下方覆盖层注释）
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(60.dp)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    selected = tab == 0,
                    onClick = { onSelect(0) },
                    icon = AppIcons.Filled.Shield,
                    label = stringResource(R.string.nav_tokens),
                    selectedColor = MaterialTheme.colorScheme.primary,
                    selectedContainer = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                )
                // 中间槽位留给凸起的扫描钮
                Spacer(Modifier.weight(1f))
                BottomNavItem(
                    selected = tab != 0,
                    onClick = { onSelect(1) },
                    icon = AppIcons.Filled.Person,
                    label = stringResource(R.string.nav_me),
                    selectedColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedContainer = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        // 2. 栏沿细分隔线（盖在栏体上沿）
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        )
        // 3. 居中扫描按钮（对齐设计稿 .scanbtn）：54dp、上凸 13dp，3dp surface 描边把
        //    凸出段与页面内容隔开，深浅模式下都是「主色圆 + 白圈」；再叠轻阴影增强浮起感
        Surface(
            onClick = onScan,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            border = BorderStroke(3.dp, MaterialTheme.colorScheme.surface),
            shadowElevation = 3.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-13).dp)
                .size(54.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    AppIcons.Filled.QrCodeScanner,
                    contentDescription = stringResource(R.string.scan_title),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/** 底部导航常规标签：图标（选中带胶囊 indicator）+ 文字，颜色随选中态切换。 */
@Composable
private fun BottomNavItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    selectedColor: Color,
    selectedContainer: Color,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) selectedColor else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .fillMaxHeight()
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 32.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(if (selected) selectedContainer else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1)
    }
}

// ---------- 令牌列表 / 品牌头部：已抽至 ui/codes/TokenListTab.kt（P1-1 第 2 步） ----------
