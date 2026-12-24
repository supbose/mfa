package com.qingshu.securitycenter.ui.navigation

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.qingshu.securitycenter.AppContainer
import com.qingshu.securitycenter.BuildConfig
import com.qingshu.securitycenter.auth.AppLock
import com.qingshu.securitycenter.auth.AppLockOverlay
import com.qingshu.securitycenter.ui.about.LicensesScreen
import com.qingshu.securitycenter.ui.help.HelpScreen
import com.qingshu.securitycenter.ui.backup.BackupHelpScreen
import com.qingshu.securitycenter.ui.backup.BackupSettingsScreen
import com.qingshu.securitycenter.ui.backup.ProviderBackupScreen
import com.qingshu.securitycenter.ui.backup.ProviderConfigScreen
import com.qingshu.securitycenter.ui.codes.CodesScreen
import com.qingshu.securitycenter.ui.codes.TokenEditScreen
import com.qingshu.securitycenter.ui.login.LoginScreen
import com.qingshu.securitycenter.ui.register.RegisterScreen
import com.qingshu.securitycenter.ui.scan.ScanScreen
import com.qingshu.securitycenter.ui.settings.ConfigViewerScreen

@Composable
fun AppNav(container: AppContainer, allowAutoVerify: Boolean = true) {
    val nav = rememberNavController()

    // 令牌页截图防护（P1-4）：窗口 FLAG_SECURE 按当前路由动态开关——
    // 截图/录屏得到黑屏，最近任务缩略图显示空白，防止令牌码经系统级界面明文泄露；
    // 离开令牌页立即恢复，不影响其它页面正常截屏。
    // 令牌编辑页同样受保护：它原本是 CODES 页内的弹窗，迁出为独立路由后须显式纳入，
    // 否则截图会露出令牌名称 / 标签等元数据（route 是带参数的模板串，比较用常量前缀）。
    val activity = LocalContext.current as? Activity
    val backStackEntry by nav.currentBackStackEntryAsState()
    DisposableEffect(backStackEntry?.destination?.route) {
        val window = activity?.window
        val route = backStackEntry?.destination?.route.orEmpty()
        // QSC_ALLOW_SCREENSHOT=true 时全应用解除防护：任意路由都不加 FLAG_SECURE，
        // 并主动清一次（覆盖从防护态切到放行态时残留的旧 flag）。默认 false 行为不变。
        val protect = !BuildConfig.ALLOW_SCREENSHOT &&
            (route == Routes.CODES || route.startsWith("token_edit"))
        if (protect) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose { }
    }

    // 顶层 Surface：给没有自带背景的页面（如扫一扫）铺一层跟随主题的底色，
    // 同时把 LocalContentColor 设为 onBackground。否则窗口会漏出 XML 主题的
    // windowBackground —— 它按「系统」深浅解析，应用内强制深色而系统为浅色时
    // 会露出白底（同刘海区域是同一类问题）。
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(Modifier.fillMaxSize()) {
            // 令牌页为首页：令牌功能无需登录即可使用，登录仅作为可选操作
            NavHost(
                navController = nav,
                startDestination = Routes.CODES
            ) {
                composable(Routes.LOGIN) {
                    LoginScreen(navController = nav, authRepository = container.authRepository)
                }
                composable(Routes.REGISTER) {
                    RegisterScreen(navController = nav, authRepository = container.authRepository)
                }
                composable(Routes.CODES) {
                    CodesScreen(navController = nav, container = container)
                }
                composable(Routes.TOKEN_EDIT) { entry ->
                    val id = entry.arguments?.getString("id")?.toLongOrNull()
                    if (id == null) nav.popBackStack()
                    else TokenEditScreen(navController = nav, container = container, tokenId = id)
                }
                composable(Routes.SCAN) {
                    ScanScreen(
                        navController = nav,
                        qrRepository = container.qrRepository,
                        totpRepository = container.totpRepository,
                        authRepository = container.authRepository
                    )
                }
                composable(Routes.BACKUP) {
                    BackupSettingsScreen(navController = nav, container = container)
                }
                composable(Routes.BACKUP_HELP) {
                    BackupHelpScreen(navController = nav)
                }
                composable(Routes.LICENSES) {
                    LicensesScreen(navController = nav)
                }
                composable(Routes.HELP) {
                    HelpScreen(navController = nav)
                }
                composable(Routes.CONFIG_VIEWER) {
                    ConfigViewerScreen(navController = nav)
                }
                composable(Routes.BACKUP_DETAIL) { entry ->
                    val id = entry.arguments?.getString("id").orEmpty()
                    if (id.isBlank()) nav.popBackStack()
                    else ProviderBackupScreen(navController = nav, container = container, configId = id)
                }
                composable(Routes.BACKUP_CONFIG) { entry ->
                    val id = entry.arguments?.getString("id").orEmpty()
                    if (id.isBlank()) nav.popBackStack()
                    else ProviderConfigScreen(navController = nav, container = container, configId = id)
                }
            }
            // 应用锁：锁定态全屏不透明覆盖，验证通过前不展示/不可交互任何应用内容
            if (AppLock.locked) {
                AppLockOverlay(allowAutoVerify = allowAutoVerify)
            }
        }
    }
}
