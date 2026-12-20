package com.qingshu.securitycenter.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.data.repository.AuthRepository
import com.qingshu.securitycenter.ui.auth.AuthChannelCard
import com.qingshu.securitycenter.ui.auth.AuthErrorBar
import com.qingshu.securitycenter.ui.auth.AuthPrimaryButton
import com.qingshu.securitycenter.ui.auth.AuthScaffold
import com.qingshu.securitycenter.ui.auth.maskTarget
import com.qingshu.securitycenter.ui.auth.RESEND_COUNTDOWN_SEC
import com.qingshu.securitycenter.ui.auth.rememberCountdown
import com.qingshu.securitycenter.ui.common.resolve
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.navigation.Routes

private class LoginVmFactory(private val repo: AuthRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
        LoginViewModel(repo) as T
}

@Composable
fun LoginScreen(navController: NavController, authRepository: AuthRepository) {
    val vm: LoginViewModel = viewModel(factory = LoginVmFactory(authRepository))
    val ui = vm.uiState
    val countdown = rememberCountdown()
    var showPassword by remember { mutableStateOf(false) }
    val onSuccess: () -> Unit = {
        // 登录成功返回令牌首页（CODES 位于返回栈底）
        navController.popBackStack()
    }

    // 进入二次验证或切换通道时自动发送验证码
    LaunchedEffect(ui.needVerify, ui.selectedChannel) {
        if (ui.needVerify) {
            vm.sendVerifyCode()
            countdown.start(RESEND_COUNTDOWN_SEC)
        }
    }

    AuthScaffold(
        title = if (ui.needVerify) stringResource(R.string.auth_verify_title) else stringResource(R.string.app_name),
        subtitle = if (ui.needVerify) stringResource(R.string.auth_verify_subtitle) else stringResource(R.string.auth_app_subtitle),
        showLogo = !ui.needVerify
    ) {
        if (!ui.needVerify) {
            // 第一步：账号 + 密码
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.auth_welcome_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.auth_welcome_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedTextField(
                value = ui.account,
                onValueChange = { vm.update { copy(account = it) } },
                label = { Text(stringResource(R.string.auth_account_label)) },
                singleLine = true,
                leadingIcon = { Icon(AppIcons.Filled.Person, contentDescription = null) },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = ui.password,
                onValueChange = { vm.update { copy(password = it) } },
                label = { Text(stringResource(R.string.auth_password_label)) },
                singleLine = true,
                leadingIcon = { Icon(AppIcons.Filled.Lock, contentDescription = null) },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) AppIcons.Filled.VisibilityOff else AppIcons.Filled.Visibility,
                            // 无障碍：这是纯图标交互控件，必须给出功能标签（与 AddEntrySheet 同类按钮一致）
                            contentDescription = if (showPassword) stringResource(R.string.auth_hide_password)
                            else stringResource(R.string.auth_show_password)
                        )
                    }
                },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            )
            ui.error?.let { AuthErrorBar(it.resolve()) }
            AuthPrimaryButton(
                text = if (ui.loading) stringResource(R.string.auth_login_ing) else stringResource(R.string.auth_login_btn),
                loading = ui.loading,
                onClick = { vm.login(onSuccess) }
            )
            // 没有账号？去注册 先注释掉注册，不允许注册。
            // Row(
            //     Modifier.fillMaxWidth(),
            //     horizontalArrangement = Arrangement.Center,
            //     verticalAlignment = Alignment.CenterVertically
            // ) {
            //     Text(
            //         "没有账号？",
            //         style = MaterialTheme.typography.bodySmall,
            //         color = MaterialTheme.colorScheme.onSurfaceVariant
            //     )
            //     TextButton(onClick = { navController.navigate(Routes.REGISTER) }) {
            //         Text("去注册", style = MaterialTheme.typography.bodySmall)
            //     }
            // }
        } else {
            // 第二步：二次验证（仅 email / phone，TOTP 恒排除）
            val selected = ui.methods.firstOrNull { it.method == ui.selectedChannel }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(
                        AppIcons.Filled.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp).size(22.dp)
                    )
                }
                Column {
                    Text(
                        stringResource(R.string.auth_code_sent_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        stringResource(
                            R.string.auth_code_sent_to,
                            maskTarget(ui.selectedChannel, selected?.to, stringResource(R.string.auth_unbound))
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ui.methods.filter { it.available }.forEach { m ->
                    AuthChannelCard(
                        title = if (m.method == "phone") stringResource(R.string.auth_channel_phone) else stringResource(R.string.auth_channel_email),
                        caption = maskTarget(m.method, m.to, stringResource(R.string.auth_unbound)),
                        selected = ui.selectedChannel == m.method,
                        onClick = { vm.update { copy(selectedChannel = m.method) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            OutlinedTextField(
                value = ui.code,
                onValueChange = { vm.update { copy(code = it.filter(Char::isLetterOrDigit).take(8)) } },
                label = { Text(stringResource(R.string.auth_code_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                textStyle = LocalTextStyle.current.copy(
                    textAlign = TextAlign.Center,
                    letterSpacing = 6.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            )
            ui.error?.let { AuthErrorBar(it.resolve()) }
            AuthPrimaryButton(
                text = if (ui.loading) stringResource(R.string.auth_verify_ing) else stringResource(R.string.auth_verify_btn),
                loading = ui.loading,
                onClick = { vm.verify(onSuccess) }
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        countdown.start(RESEND_COUNTDOWN_SEC)
                        vm.sendVerifyCode()
                    },
                    enabled = countdown.seconds == 0
                ) {
                    Text(
                        if (countdown.seconds > 0) stringResource(R.string.auth_resend_countdown, countdown.seconds)
                        else stringResource(R.string.auth_resend),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    "·",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { vm.update { copy(needVerify = false, error = null, code = "") } }) {
                    Text(
                        stringResource(R.string.auth_back),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
