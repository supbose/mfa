package com.qingshu.securitycenter.backup

import com.qingshu.securitycenter.ui.common.UiError
import java.io.IOException

/**
 * 底层抛给 ViewModel 的用户可见消息异常：携带本地化词条（[UiError.Res]）而非字符串，
 * VM 捕获后直接把 [ui] 放进消息状态展示。
 *
 * 用于 [BackupTokenCheck] / [BackupManager] 等无 Context 的底层组件：
 * 它们知道「失败语义」（令牌过期 / 只读 / 分支不存在…），由词条资源负责翻译。
 * `message` 仅用于日志，不展示给用户。
 */
class BackupMessageException(val ui: UiError) : IOException(ui.toString())
