package com.qingshu.securitycenter.ui.codes

import com.qingshu.securitycenter.totp.TotpEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 头像图标选取规则（见 [TokenIcons]）：手动 key 优先、自动匹配、脏 key 降级、回退首字。
 * 只测纯函数（key 映射，不构造 ImageVector / 渲染），品牌 key 验证返回类型即可。
 */
class TokenIconTest {

    private fun entry(issuer: String? = null, icon: String = "") = TotpEntry(
        label = "x", issuer = issuer, secret = "SECRET", icon = icon
    )

    // ---- 自动匹配：只认真实品牌图标，大小写不敏感、包含匹配 ----

    @Test
    fun `自动匹配全部品牌图标`() {
        val brandKeys = listOf("qingshu", "github", "gitee", "google", "microsoft", "amazon", "qq", "volcengine", "cloudflare", "netlify", "vercel", "gitlab", "bitbucket", "digitalocean", "firebase", "supabase", "mongodb", "postgresql", "mysql", "redis", "docker", "kubernetes", "nginx", "nas", "synology", "qnap", "ugreen", "vaultwarden", "1panel", "bt_panel", "dnshe", "npm", "115", "123pan", "linux", "ubuntu", "debian", "jetbrains", "figma", "notion", "anthropic", "zoom", "apple", "meta", "facebook", "instagram", "x", "wechat", "weibo", "bilibili", "zhihu", "tiktok", "steam", "discord", "spotify", "alipay", "paypal", "stripe", "shopify", "wordpress", "huawei", "xiaomi", "baidu", "alibaba_cloud", "dropbox", "openai", "slack", "canva", "adobe", "oracle", "heroku", "microsoft_teams", "tencent_cloud", "netease", "dingtalk", "feishu", "jd")
        brandKeys.forEach { key ->
            assertTrue("missing brand glyph for $key", glyphForKey(key) is TokenIconGlyph.Brand)
        }
        assertEquals("qingshu", autoIconKey("青数身份验证器"))
        assertEquals("qingshu", autoIconKey("Qingshu Auth"))
        assertEquals("github", autoIconKey("GitHub"))
        assertEquals("gitee", autoIconKey("GITEE"))
        assertEquals("google", autoIconKey("Google"))
        assertEquals("microsoft", autoIconKey("Azure AD"))
        assertEquals("amazon", autoIconKey("AWS"))
        assertEquals("qq", autoIconKey("QQ"))
        assertEquals("volcengine", autoIconKey("火山引擎"))
        assertEquals("cloudflare", autoIconKey("Cloudflare"))
        assertEquals("netlify", autoIconKey("Netlify"))
        assertEquals("vercel", autoIconKey("Vercel"))
        assertEquals("gitlab", autoIconKey("GitLab"))
        assertEquals("digitalocean", autoIconKey("DigitalOcean"))
        assertEquals("firebase", autoIconKey("Firebase"))
        assertEquals("supabase", autoIconKey("Supabase"))
        assertEquals("mongodb", autoIconKey("MongoDB"))
        assertEquals("postgresql", autoIconKey("PostgreSQL"))
        assertEquals("mysql", autoIconKey("MySQL"))
        assertEquals("redis", autoIconKey("Redis"))
        assertEquals("docker", autoIconKey("Docker"))
        assertEquals("kubernetes", autoIconKey("Kubernetes"))
        assertEquals("nginx", autoIconKey("NGINX"))
        assertEquals("nas", autoIconKey("NAS"))
        assertEquals("nas", autoIconKey("TrueNAS"))
        assertEquals("nas", autoIconKey("MyNAS"))
        assertEquals("nas", autoIconKey("Unraid"))
        assertEquals("synology", autoIconKey("Synology NAS"))
        assertEquals("synology", autoIconKey("群晖"))
        assertEquals("qnap", autoIconKey("威联通 QNAP"))
        assertEquals("ugreen", autoIconKey("绿联 UGREEN NAS"))
        assertEquals("ugreen", autoIconKey("https://www.lulian.cn/"))
        assertEquals("vaultwarden", autoIconKey("Vaultwarden"))
        assertEquals("1panel", autoIconKey("1Panel"))
        assertEquals("1panel", autoIconKey("https://1panel.cn/"))
        assertEquals("bt_panel", autoIconKey("宝塔面板"))
        assertEquals("bt_panel", autoIconKey("https://www.bt.cn/new/index.html/"))
        assertEquals("dnshe", autoIconKey("DNShe"))
        assertEquals("dnshe", autoIconKey("https://www.dnshe.com/"))
        assertEquals("npm", autoIconKey("npm"))
        assertEquals("115", autoIconKey("https://115.com/"))
        assertEquals("115", autoIconKey("115网盘"))
        assertEquals("123pan", autoIconKey("https://www.123pan.com/"))
        assertEquals("tiktok", autoIconKey("https://www.douyin.com/"))
        assertEquals("netlify", autoIconKey("Netlify"))
        assertEquals("microsoft", autoIconKey("Microsoft"))
        assertEquals("ubuntu", autoIconKey("Ubuntu"))
        assertEquals("debian", autoIconKey("Debian"))
        assertEquals("jetbrains", autoIconKey("JetBrains"))
        assertEquals("figma", autoIconKey("Figma"))
        assertEquals("notion", autoIconKey("Notion"))
        assertEquals("anthropic", autoIconKey("Claude"))
        assertEquals("zoom", autoIconKey("Zoom"))
        assertEquals("apple", autoIconKey("Apple"))
        assertEquals("facebook", autoIconKey("Facebook"))
        assertEquals("instagram", autoIconKey("Instagram"))
        assertEquals("x", autoIconKey("Twitter"))
        assertEquals("wechat", autoIconKey("微信"))
        assertEquals("weibo", autoIconKey("微博"))
        assertEquals("bilibili", autoIconKey("哔哩哔哩"))
        assertEquals("zhihu", autoIconKey("知乎"))
        assertEquals("tiktok", autoIconKey("抖音"))
        assertEquals("steam", autoIconKey("Steam"))
        assertEquals("discord", autoIconKey("Discord"))
        assertEquals("spotify", autoIconKey("Spotify"))
        assertEquals("alipay", autoIconKey("支付宝"))
        assertEquals("paypal", autoIconKey("PayPal"))
        assertEquals("stripe", autoIconKey("Stripe"))
        assertEquals("shopify", autoIconKey("Shopify"))
        assertEquals("wordpress", autoIconKey("WordPress"))
        assertEquals("huawei", autoIconKey("华为"))
        assertEquals("xiaomi", autoIconKey("小米"))
        assertEquals("baidu", autoIconKey("百度"))
        assertEquals("alibaba_cloud", autoIconKey("阿里云"))
        assertEquals("dropbox", autoIconKey("Dropbox"))
        assertEquals("openai", autoIconKey("ChatGPT"))
        assertEquals("slack", autoIconKey("Slack"))
        assertEquals("canva", autoIconKey("Canva"))
        assertEquals("adobe", autoIconKey("Adobe"))
        assertEquals("oracle", autoIconKey("Oracle"))
        assertEquals("heroku", autoIconKey("Heroku"))
        assertEquals("microsoft_teams", autoIconKey("Microsoft Teams"))
        assertEquals("tencent_cloud", autoIconKey("腾讯云"))
        assertEquals("netease", autoIconKey("网易"))
        assertEquals("dingtalk", autoIconKey("钉钉"))
        assertEquals("feishu", autoIconKey("飞书"))
        assertEquals("jd", autoIconKey("京东"))
        assertNull(autoIconKey("MetaMask"))
        assertNull(autoIconKey("Xbox"))
        assertNull(autoIconKey("JDoodle"))
    }

    @Test
    fun `自动匹配无品牌或服务为空则返回null`() {
        assertNull(autoIconKey("TestAccount"))
        assertNull(autoIconKey("示例服务"))
        assertNull(autoIconKey(null))
        assertNull(autoIconKey("   "))
    }

    // ---- 手动 key 优先于自动 ----

    @Test
    fun `手动图标优先于issuer自动匹配`() {
        assertEquals("shield", resolveIconKey(entry(issuer = "GitHub", icon = "shield")))
    }

    @Test
    fun `手动图标大小写与空格被归一`() {
        assertEquals("person", resolveIconKey(entry(icon = "  PERSON  ")))
    }

    // ---- 脏 key 降级：无效手动 key 回退自动，再无效回退 null（首字）----

    @Test
    fun `无效手动key回退issuer自动匹配`() {
        assertEquals("github", resolveIconKey(entry(issuer = "GitHub", icon = "no-such-icon")))
    }

    @Test
    fun `无效手动key且无品牌则回退null显示首字`() {
        assertNull(resolveIconKey(entry(issuer = "TestAccount", icon = "no-such-icon")))
    }

    @Test
    fun `空手动key走自动匹配`() {
        assertEquals("gitee", resolveIconKey(entry(issuer = "Gitee", icon = "")))
        assertNull(resolveIconKey(entry(issuer = "TestAccount", icon = "")))
    }

    @Test
    fun `手动输入label冒号形式的服务名也能自动匹配`() {
        // 无 issuer 字段、label="GitHub:alice" → splitLabel 得 issuer="GitHub"，自动匹配品牌图标
        val e = TotpEntry(label = "GitHub:alice", issuer = null, secret = "SECRET")
        assertEquals("github", resolveIconKey(e))
    }

    // ---- glyphForKey 覆盖全部手动选项 ----

    @Test
    fun `全部手动选项都有对应图标`() {
        TOKEN_ICON_CHOICES.forEach { choice ->
            assertTrue("missing glyph for ${choice.key}", glyphForKey(choice.key) != null)
        }
    }

    @Test
    fun `未知key返回null`() {
        assertNull(glyphForKey("unknown"))
        assertNull(glyphForKey(""))
    }
}
