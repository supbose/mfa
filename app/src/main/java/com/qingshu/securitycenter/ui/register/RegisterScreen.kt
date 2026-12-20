package com.qingshu.securitycenter.ui.register

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.qingshu.securitycenter.ui.auth.AuthSectionTitle
import com.qingshu.securitycenter.ui.auth.PasswordStrengthMeter
import com.qingshu.securitycenter.ui.auth.RESEND_COUNTDOWN_SEC
import com.qingshu.securitycenter.ui.auth.rememberCountdown
import com.qingshu.securitycenter.ui.common.resolve
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.navigation.Routes

private class RegisterVmFactory(private val repo: AuthRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
        RegisterViewModel(repo) as T
}

@Composable
fun RegisterScreen(navController: NavController, authRepository: AuthRepository) {
    val vm: RegisterViewModel = viewModel(factory = RegisterVmFactory(authRepository))
    val ui = vm.uiState
    val countdown = rememberCountdown()
    var showPassword by remember { mutableStateOf(false) }
    var showExtra by remember { mutableStateOf(false) }
    val onSuccess: () -> Unit = {
        // 注册即登录，返回令牌首页（CODES 位于返回栈底）
        navController.popBackStack()
    }

    AuthScaffold(
        title = stringResource(R.string.auth_register_title),
        subtitle = stringResource(R.string.auth_register_subtitle)
    ) {
        // ---- 基本信息 ----
        AuthSectionTitle(stringResource(R.string.auth_register_section_basic))
        OutlinedTextField(
            value = ui.username,
            onValueChange = { vm.update { copy(username = it) } },
            label = { Text(stringResource(R.string.auth_username_label)) },
            singleLine = true,
            leadingIcon = { Icon(AppIcons.Filled.Person, contentDescription = null) },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
            PasswordStrengthMeter(ui.password)
        }

        // ---- 验证方式 ----
        AuthSectionTitle(stringResource(R.string.auth_register_section_verify))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AuthChannelCard(
                title = stringResource(R.string.auth_channel_phone),
                caption = stringResource(R.string.auth_channel_phone_caption),
                selected = ui.channel == "phone",
                onClick = { vm.update { copy(channel = "phone") } },
                modifier = Modifier.weight(1f)
            )
            AuthChannelCard(
                title = stringResource(R.string.auth_channel_email),
                caption = stringResource(R.string.auth_channel_email_caption),
                selected = ui.channel == "email",
                onClick = { vm.update { copy(channel = "email") } },
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OutlinedTextField(
                value = ui.target,
                onValueChange = { vm.update { copy(target = it) } },
                label = { Text(stringResource(if (ui.channel == "phone") R.string.auth_phone_no else R.string.auth_channel_email)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (ui.channel == "phone") KeyboardType.Phone else KeyboardType.Email
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = {
                    countdown.start(RESEND_COUNTDOWN_SEC)
                    vm.sendCode()
                },
                enabled = countdown.seconds == 0 && !ui.loading && ui.target.isNotBlank()
            ) {
                Text(
                    // 与登录页共用 auth_resend_countdown：此前这里硬编码 "${s}s"，
                    // 英文界面只剩裸数字、缺「Resend」语义，与登录页不一致。
                    if (countdown.seconds > 0) stringResource(R.string.auth_resend_countdown, countdown.seconds)
                    else stringResource(R.string.auth_get_code),
                    style = MaterialTheme.typography.labelMedium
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

        // ---- 备用联系方式（可选，默认折叠）----
        if (!showExtra) {
            Surface(
                onClick = { showExtra = true },
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.auth_extra_contact),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        stringResource(R.string.auth_expand),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        } else {
            OutlinedTextField(
                value = ui.extraContact,
                onValueChange = { vm.update { copy(extraContact = it) } },
                label = { Text(stringResource(R.string.auth_extra_contact)) },
                singleLine = true,
                trailingIcon = {
                    TextButton(onClick = {
                        vm.update { copy(extraContact = "") }
                        showExtra = false
                    }) { Text(stringResource(R.string.auth_collapse), style = MaterialTheme.typography.labelMedium) }
                },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        ui.error?.let { AuthErrorBar(it.resolve()) }
        AuthPrimaryButton(
            text = if (ui.loading) stringResource(R.string.auth_register_ing) else stringResource(R.string.auth_register_btn),
            loading = ui.loading,
            onClick = { vm.register(onSuccess) }
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.auth_has_account),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { navController.popBackStack() }) {
                Text(stringResource(R.string.auth_go_login), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
