package com.qingshu.securitycenter.ui.navigation

object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val CODES = "codes"
    const val SCAN = "scan"

    /** 云备份首页：已添加的备份仓库列表。 */
    const val BACKUP = "backup"

    /** 云备份帮助页：使用守则 + JSON 配置示例 + 字段说明。（独立前缀，避免与 backup/{id} 匹配歧义） */
    const val BACKUP_HELP = "backup_help"

    /** 开源许可页：全部第三方组件与其开源协议清单。 */
    const val LICENSES = "licenses"

    /** 帮助页：高频问题速查（FAQ），入口在「我的 → 关于」。 */
    const val HELP = "help"

    /**
     * 应用配置查看页（隐藏入口）：列出全部构建期与运行时配置项，敏感字段脱敏。
     * 入口在「我的 → 关于」长按 10 秒，普通点击仍跳转开源许可页。
     */
    const val CONFIG_VIEWER = "config_viewer"

    /** 令牌编辑页（{id} = 令牌 id）：从令牌卡片点按进入，独立全屏页面。 */
    const val TOKEN_EDIT = "token_edit/{id}"

    /** 令牌编辑页路由。 */
    fun editRoute(id: Long): String = "token_edit/$id"

    /** 某个备份仓库的备份列表页（{id} = 仓库配置 id）。 */
    const val BACKUP_DETAIL = "backup/{id}"

    /** 某个备份仓库的配置页（名称 / 仓库 / 授权 / 密码 / 启用）。 */
    const val BACKUP_CONFIG = "backup/{id}/config"

    /** 仓库备份列表页路由。 */
    fun detailRoute(id: String): String = "backup/$id"

    /** 仓库配置页路由。 */
    fun configRoute(id: String): String = "backup/$id/config"
}
