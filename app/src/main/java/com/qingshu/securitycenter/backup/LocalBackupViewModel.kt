package com.qingshu.securitycenter.backup

import android.app.Application
import android.net.Uri
import com.qingshu.securitycenter.QLog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.data.repository.TotpRepository
import com.qingshu.securitycenter.ui.common.UiError
import com.qingshu.securitycenter.ui.update.withAppLocale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Logcat 过滤标签：`adb logcat -s [Backup]`。 */
private const val TAG = "[Backup]"

/**
 * 本机文件备份使用的密码槽位。
 *
 * 本机导出不依赖任何云端仓库，所以用一个固定 id 单独存密码；
 * 与各仓库配置的 id（`cxxxxxxxxxx`）不会冲突。
 */
const val LOCAL_BACKUP_ID = "local-file"

/** 需要用户输入密码的本机文件操作。 */
enum class LocalPasswordOp { EXPORT, IMPORT }

/**
 * 本机文件备份（`.qsc`）ViewModel：把令牌导出成一个加密文件，或从文件恢复。
 *
 * 与云端备份**共用同一套加密信封格式**（[BackupCrypto]），因此两边的备份文件可以互认：
 * 云端下载下来的 `.qsc` 也能用这里恢复，反之亦然。
 *
 * 密码策略与云端一致：第一次导出时设置一次，之后加密保存在本机（[BackupSecrets]），
 * 导入时默认使用本机密码；解不开（换机 / 别人给的备份）才改为询问用户。
 */
class LocalBackupViewModel(
    app: Application,
    private val manager: BackupManager,
    private val totpRepository: TotpRepository,
) : AndroidViewModel(app) {

    var busy by mutableStateOf(false)
        private set

    /** 本机导入/导出进度：非空时 UI 弹模态进度框，结束（成败皆可）置空。 */
    var progress by mutableStateOf<BackupProgress?>(null)
        private set

    /** 已保存密码槽位是否存在（构造时只查键存在性，不触发解密）。 */
    var passwordSaved by mutableStateOf(manager.secrets.contains(LOCAL_BACKUP_ID))
        private set

    /** 需要用户输入密码的操作；UI 据此弹密码框。 */
    var passwordOp by mutableStateOf<LocalPasswordOp?>(null)
        private set

    /** 密码框里的提示词条。 */
    var passwordHintRes by mutableStateOf<Int?>(null)
        private set

    /** 建议的导出文件名；非 null 时 UI 打开「保存文件」选择器。 */
    var exportRequest by mutableStateOf<String?>(null)

    /** 递增即触发 UI 打开「选择文件」选择器（用计数器避免重复 Uri 相等时不刷新）。 */
    var importRequest by mutableStateOf(0)
        private set

    private val _message = MutableStateFlow<UiError?>(null)
    val message: StateFlow<UiError?> = _message.asStateFlow()

    fun clearMessage() { _message.value = null }

    /** 待导出的密码：先确定密码，等用户在系统选择器里选好位置再写文件。 */
    private var pendingPassword: CharArray? = null

    /** 待导入的文件；本机没有密码时先弹框，输入后再读。 */
    private var pendingUri: Uri? = null

    /** 最近一次导入是否用的是本机保存的密码（用于决定失败后是否改问用户）。 */
    private var importUsedSavedPassword = false

    // ---- 导出 ----

    /** 「导出到本机」：已存密码直接用，否则先弹框设置一次。 */
    fun requestExport() {
        viewModelScope.launch {
            // getPassword 触发 Keystore 解密，下沉 IO 线程
            val saved = withContext(Dispatchers.IO) { manager.secrets.getPassword(LOCAL_BACKUP_ID) }
            if (saved != null) {
                pendingPassword = saved
                exportRequest = backupFileName()
                QLog.d(TAG, "本机导出 使用本机密码，等待用户选择保存位置 建议文件名=$exportRequest")
            } else {
                passwordHintRes = R.string.backup_local_pwd_hint_export
                passwordOp = LocalPasswordOp.EXPORT
                QLog.d(TAG, "本机导出 本机无密码，先询问用户")
            }
        }
    }

    /** 用户在「保存文件」选择器里选定目标（取消时传 null）。 */
    fun onExportTarget(uri: Uri?) {
        exportRequest = null
        // 交出 pendingPassword 所有权：取出后原字段立即置空，pwd 由本方法负责擦除
        val pwd = pendingPassword
        pendingPassword = null
        if (uri == null || pwd == null) {
            QLog.d(TAG, "本机导出 取消（目标=${uri != null} 密码已就绪=${pwd != null}）")
            pwd?.fill('\u0000')
            return
        }
        viewModelScope.launch {
            busy = true
            try {
                progress = BackupProgress(R.string.backup_progress_prepare, 0.2f)
                val tokens = totpRepository.getAllEntries()
                progress = BackupProgress(R.string.backup_progress_encrypt_write, 0.55f)
                // PBKDF2 派生 + 写文件整体下沉 IO，避免主线程卡顿
                withContext(Dispatchers.IO) { manager.exportToUri(uri, tokens, pwd) }
                progress = null
                val name = manager.displayName(uri).ifBlank {
                    getApplication<Application>().withAppLocale().getString(R.string.backup_local_file_fallback)
                }
                QLog.d(TAG, "本机导出成功 文件=$name 令牌=${tokens.size}")
                _message.value = UiError.Res(R.string.backup_local_exported_fmt, tokens.size, name)
            } catch (e: BackupMessageException) {
                QLog.e(TAG, "本机导出失败", e)
                _message.value = e.ui
            } catch (e: Exception) {
                QLog.e(TAG, "本机导出失败", e)
                _message.value = UiError.Res(R.string.backup_local_export_failed_fmt, e.message ?: e.javaClass.simpleName)
            } finally {
                pwd.fill('\u0000')
                progress = null
                busy = false
            }
        }
    }

    // ---- 导入 ----

    /** 「从本机文件恢复」：先让用户选文件，再按需询问密码。 */
    fun requestImport() {
        QLog.d(TAG, "本机导入 请求选择文件")
        importRequest++
    }

    /** 用户在「选择文件」选择器里选定文件（取消时传 null）。 */
    fun onImportFile(uri: Uri?) {
        if (uri == null) {
            QLog.d(TAG, "本机导入 取消")
            return
        }
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { manager.secrets.getPassword(LOCAL_BACKUP_ID) }
            if (saved != null) {
                importUsedSavedPassword = true
                doImport(uri, saved)
            } else {
                importUsedSavedPassword = false
                pendingUri = uri
                passwordHintRes = R.string.backup_pwd_hint_restore
                passwordOp = LocalPasswordOp.IMPORT
                QLog.d(TAG, "本机导入 本机无密码，改为询问用户 file=${manager.displayName(uri)}")
            }
        }
    }

    /** 密码框确认。 */
    fun submitPassword(pwd: CharArray) {
        val op = passwordOp
        passwordOp = null
        when (op) {
            LocalPasswordOp.EXPORT -> {
                // 首次设置：加密保存在本机，之后导出不再询问。
                // 这里必须留一份副本：密码框交出来的数组可能在调用方用完就被擦除。
                manager.secrets.savePassword(LOCAL_BACKUP_ID, pwd)
                passwordSaved = true
                pendingPassword = pwd.copyOf()
                // 副本已交给 pendingPassword（由 onExportTarget 擦除），入参 pwd 就地擦除
                pwd.fill('\u0000')
                exportRequest = backupFileName()
                QLog.d(TAG, "本机导出密码已加密保存，等待用户选择保存位置 建议文件名=$exportRequest")
            }
            LocalPasswordOp.IMPORT -> {
                val uri = pendingUri
                pendingUri = null
                if (uri != null) doImport(uri, pwd) else pwd.fill('\u0000')
            }
            null -> pwd.fill('\u0000')
        }
    }

    fun dismissPasswordPrompt() {
        passwordOp = null
        pendingUri = null
        // 用户放弃输入：清掉可能已就绪的待导出密码，避免明文滞留
        pendingPassword?.fill('\u0000')
        pendingPassword = null
        QLog.d(TAG, "本机文件 密码框取消")
    }

    /** 清除本机保存的导出密码。 */
    fun clearSavedPassword() {
        manager.secrets.clearPassword(LOCAL_BACKUP_ID)
        passwordSaved = false
        _message.value = UiError.Res(R.string.backup_local_pwd_cleared)
    }

    private fun doImport(uri: Uri, password: CharArray) {
        viewModelScope.launch {
            busy = true
            try {
                progress = BackupProgress(R.string.backup_progress_read_file, 0.25f)
                // 读文件 + PBKDF2 解密整体下沉 IO（importFromUri 内部读文件已走 IO，
                // 解密在调用线程执行，这里统一包一层）
                val imported = withContext(Dispatchers.IO) { manager.importFromUri(uri, password) }
                progress = BackupProgress(R.string.backup_progress_restore, 0.8f)
                val added = totpRepository.importEntries(imported.entries)
                // 解密成功说明密码正确，记到本机，下次直接用
                manager.secrets.savePassword(LOCAL_BACKUP_ID, password)
                passwordSaved = true
                progress = null
                QLog.d(TAG, "本机导入成功 文件内=${imported.entries.size} 跳过=${imported.skipped} 本地新增=$added 密码已存本机")
                _message.value = when {
                    imported.entries.isEmpty() -> UiError.Res(R.string.backup_local_file_no_tokens)
                    added > 0 -> if (imported.skipped > 0) {
                        UiError.Res(R.string.backup_restore_skipped, added, imported.skipped)
                    } else {
                        UiError.Res(R.string.backup_restore_done, added)
                    }
                    else -> UiError.Res(R.string.backup_restore_nothing_new)
                }
            } catch (e: BackupMessageException) {
                QLog.e(TAG, "本机导入失败", e)
                _message.value = e.ui
            } catch (e: Exception) {
                QLog.e(TAG, "本机导入失败", e)
                when {
                    e is javax.crypto.AEADBadTagException && importUsedSavedPassword -> {
                        // 本机那份密码解不开这个文件：清掉并问用户
                        importUsedSavedPassword = false
                        manager.secrets.clearPassword(LOCAL_BACKUP_ID)
                        passwordSaved = false
                        pendingUri = uri
                        QLog.w(TAG, "本机保存的密码无法解密该文件，已清除并改由用户输入")
                        _message.value = UiError.Res(R.string.backup_saved_pwd_not_match)
                        passwordHintRes = R.string.backup_pwd_hint_restore_other
                        passwordOp = LocalPasswordOp.IMPORT
                    }
                    e is javax.crypto.AEADBadTagException ->
                        _message.value = UiError.Res(R.string.backup_restore_wrong_pwd)
                    e is BackupFormatException ->
                        _message.value = UiError.Res(R.string.backup_format_unsupported)
                    else ->
                        _message.value = UiError.Res(R.string.backup_restore_failed_fmt, e.message ?: e.javaClass.simpleName)
                }
            } finally {
                password.fill('\u0000')
                progress = null
                busy = false
            }
        }
    }
}

/** 工厂：从 AppContainer 注入 BackupManager 与 TotpRepository。 */
class LocalBackupVmFactory(
    private val app: Application,
    private val manager: BackupManager,
    private val totpRepository: TotpRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        LocalBackupViewModel(app, manager, totpRepository) as T
}
