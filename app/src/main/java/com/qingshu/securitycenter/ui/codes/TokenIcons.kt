package com.qingshu.securitycenter.ui.codes

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.totp.TotpEntry
import com.qingshu.securitycenter.ui.icons.AppIcons

/**
 * 手动可选头像图标库：key 存 [TotpEntry.icon]，labelRes 为选择行文案。
 * 品牌 key 走项目内 drawable，其余走 AppIcons 内联矢量，均零外部依赖。
 */
internal data class TokenIconChoice(val key: String, val labelRes: Int)

internal val TOKEN_ICON_CHOICES = listOf(
    TokenIconChoice("qingshu", R.string.codes_icon_qingshu),
    TokenIconChoice("github", R.string.codes_icon_github),
    TokenIconChoice("gitee", R.string.codes_icon_gitee),
    TokenIconChoice("google", R.string.codes_icon_google),
    TokenIconChoice("microsoft", R.string.codes_icon_microsoft),
    TokenIconChoice("amazon", R.string.codes_icon_amazon),
    TokenIconChoice("qq", R.string.codes_icon_qq),
    TokenIconChoice("volcengine", R.string.codes_icon_volcengine),
    TokenIconChoice("cloudflare", R.string.codes_icon_cloudflare),
    TokenIconChoice("netlify", R.string.codes_icon_netlify),
    TokenIconChoice("vercel", R.string.codes_icon_vercel),
    TokenIconChoice("gitlab", R.string.codes_icon_gitlab),
    TokenIconChoice("bitbucket", R.string.codes_icon_bitbucket),
    TokenIconChoice("digitalocean", R.string.codes_icon_digitalocean),
    TokenIconChoice("firebase", R.string.codes_icon_firebase),
    TokenIconChoice("supabase", R.string.codes_icon_supabase),
    TokenIconChoice("mongodb", R.string.codes_icon_mongodb),
    TokenIconChoice("postgresql", R.string.codes_icon_postgresql),
    TokenIconChoice("mysql", R.string.codes_icon_mysql),
    TokenIconChoice("redis", R.string.codes_icon_redis),
    TokenIconChoice("docker", R.string.codes_icon_docker),
    TokenIconChoice("kubernetes", R.string.codes_icon_kubernetes),
    TokenIconChoice("nginx", R.string.codes_icon_nginx),
    TokenIconChoice("nas", R.string.codes_icon_nas),
    TokenIconChoice("synology", R.string.codes_icon_synology),
    TokenIconChoice("qnap", R.string.codes_icon_qnap),
    TokenIconChoice("ugreen", R.string.codes_icon_ugreen),
    TokenIconChoice("vaultwarden", R.string.codes_icon_vaultwarden),
    TokenIconChoice("1panel", R.string.codes_icon_1panel),
    TokenIconChoice("bt_panel", R.string.codes_icon_bt_panel),
    TokenIconChoice("dnshe", R.string.codes_icon_dnshe),
    TokenIconChoice("npm", R.string.codes_icon_npm),
    TokenIconChoice("115", R.string.codes_icon_115),
    TokenIconChoice("123pan", R.string.codes_icon_123pan),
    TokenIconChoice("linux", R.string.codes_icon_linux),
    TokenIconChoice("ubuntu", R.string.codes_icon_ubuntu),
    TokenIconChoice("debian", R.string.codes_icon_debian),
    TokenIconChoice("jetbrains", R.string.codes_icon_jetbrains),
    TokenIconChoice("figma", R.string.codes_icon_figma),
    TokenIconChoice("notion", R.string.codes_icon_notion),
    TokenIconChoice("anthropic", R.string.codes_icon_anthropic),
    TokenIconChoice("zoom", R.string.codes_icon_zoom),
    TokenIconChoice("apple", R.string.codes_icon_apple),
    TokenIconChoice("meta", R.string.codes_icon_meta),
    TokenIconChoice("facebook", R.string.codes_icon_facebook),
    TokenIconChoice("instagram", R.string.codes_icon_instagram),
    TokenIconChoice("x", R.string.codes_icon_x),
    TokenIconChoice("wechat", R.string.codes_icon_wechat),
    TokenIconChoice("weibo", R.string.codes_icon_weibo),
    TokenIconChoice("bilibili", R.string.codes_icon_bilibili),
    TokenIconChoice("zhihu", R.string.codes_icon_zhihu),
    TokenIconChoice("tiktok", R.string.codes_icon_tiktok),
    TokenIconChoice("steam", R.string.codes_icon_steam),
    TokenIconChoice("discord", R.string.codes_icon_discord),
    TokenIconChoice("spotify", R.string.codes_icon_spotify),
    TokenIconChoice("alipay", R.string.codes_icon_alipay),
    TokenIconChoice("paypal", R.string.codes_icon_paypal),
    TokenIconChoice("stripe", R.string.codes_icon_stripe),
    TokenIconChoice("shopify", R.string.codes_icon_shopify),
    TokenIconChoice("wordpress", R.string.codes_icon_wordpress),
    TokenIconChoice("huawei", R.string.codes_icon_huawei),
    TokenIconChoice("xiaomi", R.string.codes_icon_xiaomi),
    TokenIconChoice("baidu", R.string.codes_icon_baidu),
    TokenIconChoice("alibaba_cloud", R.string.codes_icon_alibaba_cloud),
    TokenIconChoice("dropbox", R.string.codes_icon_dropbox),
    TokenIconChoice("openai", R.string.codes_icon_openai),
    TokenIconChoice("slack", R.string.codes_icon_slack),
    TokenIconChoice("canva", R.string.codes_icon_canva),
    TokenIconChoice("adobe", R.string.codes_icon_adobe),
    TokenIconChoice("oracle", R.string.codes_icon_oracle),
    TokenIconChoice("heroku", R.string.codes_icon_heroku),
    TokenIconChoice("microsoft_teams", R.string.codes_icon_microsoft_teams),
    TokenIconChoice("tencent_cloud", R.string.codes_icon_tencent_cloud),
    TokenIconChoice("netease", R.string.codes_icon_netease),
    TokenIconChoice("dingtalk", R.string.codes_icon_dingtalk),
    TokenIconChoice("feishu", R.string.codes_icon_feishu),
    TokenIconChoice("jd", R.string.codes_icon_jd),
    TokenIconChoice("person", R.string.codes_icon_person),
    TokenIconChoice("public", R.string.codes_icon_public),
    TokenIconChoice("shield", R.string.codes_icon_shield),
    TokenIconChoice("lock", R.string.codes_icon_lock),
    TokenIconChoice("cloud", R.string.codes_icon_cloud),
    TokenIconChoice("palette", R.string.codes_icon_palette),
    TokenIconChoice("settings", R.string.codes_icon_settings),
    TokenIconChoice("schedule", R.string.codes_icon_schedule),
    TokenIconChoice("description", R.string.codes_icon_description),
    TokenIconChoice("translate", R.string.codes_icon_translate),
    TokenIconChoice("qr", R.string.codes_icon_qr),
    TokenIconChoice("check", R.string.codes_icon_check),
)

/** 图标渲染抽象：品牌 drawable 与内联矢量统一，头像区只认这个类型。 */
internal sealed interface TokenIconGlyph {
    data class Vector(val image: ImageVector) : TokenIconGlyph
    data class Brand(@param:DrawableRes val res: Int) : TokenIconGlyph
}

/**
 * key → 可渲染图标。品牌 key 均走项目内 drawable，
 * 其余走 AppIcons 内联矢量。未知 key 返回 null——由调用方回退首字，
 * 绝不让脏 key（如手改备份）显示空白头像。
 */
internal fun glyphForKey(key: String): TokenIconGlyph? = when (key.trim().lowercase()) {
    "qingshu" -> TokenIconGlyph.Brand(R.drawable.ic_brand_qingshu)
    "github" -> TokenIconGlyph.Brand(R.drawable.ic_brand_github)
    "gitee" -> TokenIconGlyph.Brand(R.drawable.ic_brand_gitee)
    "google" -> TokenIconGlyph.Brand(R.drawable.ic_brand_google)
    "microsoft" -> TokenIconGlyph.Brand(R.drawable.ic_brand_microsoft)
    "amazon" -> TokenIconGlyph.Brand(R.drawable.ic_brand_amazon)
    "qq" -> TokenIconGlyph.Brand(R.drawable.ic_brand_qq)
    "volcengine" -> TokenIconGlyph.Brand(R.drawable.ic_brand_volcengine)
    "cloudflare" -> TokenIconGlyph.Brand(R.drawable.ic_brand_cloudflare)
    "netlify" -> TokenIconGlyph.Brand(R.drawable.ic_brand_netlify)
    "vercel" -> TokenIconGlyph.Brand(R.drawable.ic_brand_vercel)
    "gitlab" -> TokenIconGlyph.Brand(R.drawable.ic_brand_gitlab)
    "bitbucket" -> TokenIconGlyph.Brand(R.drawable.ic_brand_bitbucket)
    "digitalocean" -> TokenIconGlyph.Brand(R.drawable.ic_brand_digitalocean)
    "firebase" -> TokenIconGlyph.Brand(R.drawable.ic_brand_firebase)
    "supabase" -> TokenIconGlyph.Brand(R.drawable.ic_brand_supabase)
    "mongodb" -> TokenIconGlyph.Brand(R.drawable.ic_brand_mongodb)
    "postgresql" -> TokenIconGlyph.Brand(R.drawable.ic_brand_postgresql)
    "mysql" -> TokenIconGlyph.Brand(R.drawable.ic_brand_mysql)
    "redis" -> TokenIconGlyph.Brand(R.drawable.ic_brand_redis)
    "docker" -> TokenIconGlyph.Brand(R.drawable.ic_brand_docker)
    "kubernetes" -> TokenIconGlyph.Brand(R.drawable.ic_brand_kubernetes)
    "nginx" -> TokenIconGlyph.Brand(R.drawable.ic_brand_nginx)
    "nas" -> TokenIconGlyph.Brand(R.drawable.ic_brand_nas)
    "synology" -> TokenIconGlyph.Brand(R.drawable.ic_brand_synology)
    "qnap" -> TokenIconGlyph.Brand(R.drawable.ic_brand_qnap)
    "ugreen" -> TokenIconGlyph.Brand(R.drawable.ic_brand_ugreen)
    "vaultwarden" -> TokenIconGlyph.Brand(R.drawable.ic_brand_vaultwarden)
    "1panel" -> TokenIconGlyph.Brand(R.drawable.ic_brand_1panel)
    "bt_panel" -> TokenIconGlyph.Brand(R.drawable.ic_brand_bt_panel)
    "dnshe" -> TokenIconGlyph.Brand(R.drawable.ic_brand_dnshe)
    "npm" -> TokenIconGlyph.Brand(R.drawable.ic_brand_npm)
    "115" -> TokenIconGlyph.Brand(R.drawable.ic_brand_115)
    "123pan" -> TokenIconGlyph.Brand(R.drawable.ic_brand_123pan)
    "linux" -> TokenIconGlyph.Brand(R.drawable.ic_brand_linux)
    "ubuntu" -> TokenIconGlyph.Brand(R.drawable.ic_brand_ubuntu)
    "debian" -> TokenIconGlyph.Brand(R.drawable.ic_brand_debian)
    "jetbrains" -> TokenIconGlyph.Brand(R.drawable.ic_brand_jetbrains)
    "figma" -> TokenIconGlyph.Brand(R.drawable.ic_brand_figma)
    "notion" -> TokenIconGlyph.Brand(R.drawable.ic_brand_notion)
    "anthropic" -> TokenIconGlyph.Brand(R.drawable.ic_brand_anthropic)
    "zoom" -> TokenIconGlyph.Brand(R.drawable.ic_brand_zoom)
    "apple" -> TokenIconGlyph.Brand(R.drawable.ic_brand_apple)
    "meta" -> TokenIconGlyph.Brand(R.drawable.ic_brand_meta)
    "facebook" -> TokenIconGlyph.Brand(R.drawable.ic_brand_facebook)
    "instagram" -> TokenIconGlyph.Brand(R.drawable.ic_brand_instagram)
    "x" -> TokenIconGlyph.Brand(R.drawable.ic_brand_x)
    "wechat" -> TokenIconGlyph.Brand(R.drawable.ic_brand_wechat)
    "weibo" -> TokenIconGlyph.Brand(R.drawable.ic_brand_weibo)
    "bilibili" -> TokenIconGlyph.Brand(R.drawable.ic_brand_bilibili)
    "zhihu" -> TokenIconGlyph.Brand(R.drawable.ic_brand_zhihu)
    "tiktok" -> TokenIconGlyph.Brand(R.drawable.ic_brand_tiktok)
    "steam" -> TokenIconGlyph.Brand(R.drawable.ic_brand_steam)
    "discord" -> TokenIconGlyph.Brand(R.drawable.ic_brand_discord)
    "spotify" -> TokenIconGlyph.Brand(R.drawable.ic_brand_spotify)
    "alipay" -> TokenIconGlyph.Brand(R.drawable.ic_brand_alipay)
    "paypal" -> TokenIconGlyph.Brand(R.drawable.ic_brand_paypal)
    "stripe" -> TokenIconGlyph.Brand(R.drawable.ic_brand_stripe)
    "shopify" -> TokenIconGlyph.Brand(R.drawable.ic_brand_shopify)
    "wordpress" -> TokenIconGlyph.Brand(R.drawable.ic_brand_wordpress)
    "huawei" -> TokenIconGlyph.Brand(R.drawable.ic_brand_huawei)
    "xiaomi" -> TokenIconGlyph.Brand(R.drawable.ic_brand_xiaomi)
    "baidu" -> TokenIconGlyph.Brand(R.drawable.ic_brand_baidu)
    "alibaba_cloud" -> TokenIconGlyph.Brand(R.drawable.ic_brand_alibaba_cloud)
    "dropbox" -> TokenIconGlyph.Brand(R.drawable.ic_brand_dropbox)
    "openai" -> TokenIconGlyph.Brand(R.drawable.ic_brand_openai)
    "slack" -> TokenIconGlyph.Brand(R.drawable.ic_brand_slack)
    "canva" -> TokenIconGlyph.Brand(R.drawable.ic_brand_canva)
    "adobe" -> TokenIconGlyph.Brand(R.drawable.ic_brand_adobe)
    "oracle" -> TokenIconGlyph.Brand(R.drawable.ic_brand_oracle)
    "heroku" -> TokenIconGlyph.Brand(R.drawable.ic_brand_heroku)
    "microsoft_teams" -> TokenIconGlyph.Brand(R.drawable.ic_brand_microsoft_teams)
    "tencent_cloud" -> TokenIconGlyph.Brand(R.drawable.ic_brand_tencent_cloud)
    "netease" -> TokenIconGlyph.Brand(R.drawable.ic_brand_netease)
    "dingtalk" -> TokenIconGlyph.Brand(R.drawable.ic_brand_dingtalk)
    "feishu" -> TokenIconGlyph.Brand(R.drawable.ic_brand_feishu)
    "jd" -> TokenIconGlyph.Brand(R.drawable.ic_brand_jd)
    "person" -> TokenIconGlyph.Vector(AppIcons.Filled.Person)
    "public" -> TokenIconGlyph.Vector(AppIcons.Filled.Public)
    "shield" -> TokenIconGlyph.Vector(AppIcons.Filled.Shield)
    "lock" -> TokenIconGlyph.Vector(AppIcons.Filled.Lock)
    "cloud" -> TokenIconGlyph.Vector(AppIcons.Filled.Cloud)
    "palette" -> TokenIconGlyph.Vector(AppIcons.Filled.Palette)
    "settings" -> TokenIconGlyph.Vector(AppIcons.Filled.Settings)
    "schedule" -> TokenIconGlyph.Vector(AppIcons.Filled.Schedule)
    "description" -> TokenIconGlyph.Vector(AppIcons.Filled.Description)
    "translate" -> TokenIconGlyph.Vector(AppIcons.Filled.Translate)
    "qr" -> TokenIconGlyph.Vector(AppIcons.Filled.QrCodeScanner)
    "check" -> TokenIconGlyph.Vector(AppIcons.Filled.Check)
    else -> null
}

/**
 * issuer → 自动匹配 key（大小写不敏感、包含匹配）。
 * 只认项目里真实有品牌图标的服务；其他服务强行用通用图标近似反而误导，故回退首字。
 * 日后加品牌资源只需在此加一行。
 */
internal fun autoIconKey(issuer: String?): String? {
    val s = issuer?.lowercase()?.trim().orEmpty()
    if (s.isEmpty()) return null
    return when {
        "qingshu" in s || "青数" in s -> "qingshu"
        s == "meta" -> "meta"
        s == "x" || "twitter" in s -> "x"
        "microsoft teams" in s || s == "teams" -> "microsoft_teams"
        "京东" in s || s == "jd" -> "jd"
        "github" in s -> "github"
        "gitee" in s -> "gitee"
        "google" in s -> "google"
        "microsoft" in s || "azure" in s -> "microsoft"
        "amazon" in s || "aws" in s -> "amazon"
        "qq" in s || "腾讯qq" in s -> "qq"
        "火山" in s || "volcengine" in s || "volc" in s -> "volcengine"
        "cloudflare" in s -> "cloudflare"
        "netlify" in s -> "netlify"
        "vercel" in s -> "vercel"
        "gitlab" in s -> "gitlab"
        "bitbucket" in s -> "bitbucket"
        "digitalocean" in s -> "digitalocean"
        "firebase" in s -> "firebase"
        "supabase" in s -> "supabase"
        "mongodb" in s || "mongo" in s -> "mongodb"
        "postgresql" in s || "postgres" in s -> "postgresql"
        "mysql" in s -> "mysql"
        "redis" in s -> "redis"
        "docker" in s -> "docker"
        "kubernetes" in s || "k8s" in s -> "kubernetes"
        "nginx" in s -> "nginx"
        "synology" in s || "群晖" in s -> "synology"
        "qnap" in s || "威联通" in s -> "qnap"
        "ugreen" in s || "绿联" in s || "lulian.cn" in s -> "ugreen"
        "vaultwarden" in s -> "vaultwarden"
        "1panel" in s -> "1panel"
        "宝塔" in s || "bt.cn" in s || "bt panel" in s || "baota" in s -> "bt_panel"
        "dnshe" in s -> "dnshe"
        "npm" in s || "npmjs" in s -> "npm"
        "115.com" in s || "115网盘" in s || s == "115" -> "115"
        "123pan" in s || "123云盘" in s -> "123pan"
        "nas" in s || "unraid" in s -> "nas"
        "linux" in s -> "linux"
        "ubuntu" in s -> "ubuntu"
        "debian" in s -> "debian"
        "jetbrains" in s -> "jetbrains"
        "figma" in s -> "figma"
        "notion" in s -> "notion"
        "anthropic" in s || "claude" in s -> "anthropic"
        "zoom" in s -> "zoom"
        "apple" in s -> "apple"
        "facebook" in s -> "facebook"
        "instagram" in s -> "instagram"
        "微信" in s || "wechat" in s || "weixin" in s -> "wechat"
        "微博" in s || "weibo" in s || "sina" in s -> "weibo"
        "哔哩哔哩" in s || "bilibili" in s || "b站" in s -> "bilibili"
        "知乎" in s || "zhihu" in s -> "zhihu"
        "抖音" in s || "douyin" in s || "tiktok" in s -> "tiktok"
        "steam" in s -> "steam"
        "discord" in s -> "discord"
        "spotify" in s -> "spotify"
        "支付宝" in s || "alipay" in s -> "alipay"
        "paypal" in s -> "paypal"
        "stripe" in s -> "stripe"
        "shopify" in s -> "shopify"
        "wordpress" in s -> "wordpress"
        "华为" in s || "huawei" in s -> "huawei"
        "小米" in s || "xiaomi" in s -> "xiaomi"
        "百度" in s || "baidu" in s -> "baidu"
        "阿里云" in s || "alibaba cloud" in s || "alibabacloud" in s -> "alibaba_cloud"
        "dropbox" in s -> "dropbox"
        "openai" in s || "chatgpt" in s -> "openai"
        "slack" in s -> "slack"
        "canva" in s -> "canva"
        "adobe" in s -> "adobe"
        "oracle" in s -> "oracle"
        "heroku" in s -> "heroku"
        "腾讯云" in s || "tencent cloud" in s || "tencentcloud" in s -> "tencent_cloud"
        "网易" in s || "netease" in s -> "netease"
        "钉钉" in s || "dingtalk" in s -> "dingtalk"
        "飞书" in s || "feishu" in s || "lark" in s -> "feishu"
        else -> null
    }
}

/**
 * 令牌最终头像 key：手动 icon 有效则优先，否则按 issuer 自动匹配，再否则 null（回退首字）。
 * 手动 key 无效（如手改的备份 / 旧版本残留）时静默降级到自动，不显示空白。
 */
internal fun resolveIconKey(entry: TotpEntry): String? {
    val manual = entry.icon.trim().lowercase()
    if (manual.isNotBlank() && glyphForKey(manual) != null) return manual
    // 用 splitLabel 的 issuer：既认 otpauth URI 的 issuer 字段，也认手动输入 label「GitHub:alice」的服务名
    return autoIconKey(splitLabel(entry).first)
}

/** 统一渲染头像图标，tint 与头像配色同源（品牌图标也被染成单色，与底色成对）。 */
@Composable
internal fun TokenIconContent(glyph: TokenIconGlyph, tint: Color, modifier: Modifier = Modifier) {
    when (glyph) {
        is TokenIconGlyph.Vector -> Icon(glyph.image, contentDescription = null, tint = tint, modifier = modifier)
        is TokenIconGlyph.Brand -> Icon(
            painterResource(glyph.res), contentDescription = null, tint = tint, modifier = modifier
        )
    }
}
