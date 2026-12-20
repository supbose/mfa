package com.qingshu.securitycenter.ui.codes

import com.qingshu.securitycenter.totp.TotpEntry
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 令牌卡片三行文字规则（见 [cardText]）。
 *
 * 三行各自独立：大字 title、小字 original（原名称）、小字 account（账号）；
 * 有值才渲染、无值不显示也不占位。改名后有原名称行，未改名时大字本身即原名称、
 * original 恒为 null。锁住 b252040 以来「改名导致账号/原名称消失」的回归。
 * 纯函数、不测 Compose 渲染。
 */
class TokenDisplayTest {

    private fun entry(
        label: String,
        issuer: String? = null,
        alias: String = ""
    ) = TotpEntry(label = label, issuer = issuer, secret = "SECRET", alias = alias)

    private fun text(
        title: String,
        original: String? = null,
        account: String? = null
    ) = CardText(title = title, original = original, account = account)

    // ---- 未改名：大字 issuer，无原名称行，账号行有值才显示 ----

    @Test
    fun `未改名 issuer 加 label 显示 issuer 与账号`() {
        assertEquals(
            text("GitHub", account = "alice@example.com"),
            cardText(entry("alice@example.com", issuer = "GitHub"))
        )
    }

    @Test
    fun `未改名 label 内冒号拆 issuer 与账号`() {
        assertEquals(text("GitHub", account = "alice"), cardText(entry("GitHub:alice")))
    }

    @Test
    fun `未改名无账号则账号行为空`() {
        assertEquals(text("TestAccount"), cardText(entry("TestAccount")))
    }

    @Test
    fun `未改名账号与原名称相同则不重复`() {
        assertEquals(text("GitHub"), cardText(entry("GitHub", issuer = "GitHub")))
    }

    // ---- 改名后：大字别名、原名称行、账号行各占一行 ----

    @Test
    fun `改名后原名称与账号各占一行`() {
        assertEquals(
            text("MyWork", original = "GitHub", account = "alice@example.com"),
            cardText(entry("alice@example.com", issuer = "GitHub", alias = "MyWork"))
        )
    }

    @Test
    fun `改名后冒号 label 原名称与账号各占一行`() {
        assertEquals(
            text("我的工作号", original = "GitHub", account = "alice"),
            cardText(entry("GitHub:alice", alias = "我的工作号"))
        )
    }

    @Test
    fun `改名后无账号则只显示原名称行`() {
        // issuer 为空且 label 无冒号 → splitLabel 返回 label to null，account 真为 null；
        // 原名称即 label，显示 original 行、account 行不渲染。对应模拟器里的 TestAccount。
        assertEquals(
            text("Renamed", original = "TestAccount"),
            cardText(entry("TestAccount", alias = "Renamed"))
        )
    }

    @Test
    fun `改名后账号为空白则账号行不显示`() {
        assertEquals(
            text("Renamed", original = "GitHub"),
            cardText(entry("", issuer = "GitHub", alias = "Renamed"))
        )
    }

    @Test
    fun `改名后账号与原名称相同则账号行不显示`() {
        assertEquals(
            text("Renamed", original = "GitHub"),
            cardText(entry("GitHub", issuer = "GitHub", alias = "Renamed"))
        )
    }

    @Test
    fun `改名后原名称为空白则原名称行不显示`() {
        // label 为空且 issuer 为空白串：原名称行不渲染，只剩大字别名
        assertEquals(
            text("Renamed"),
            cardText(entry("", issuer = "", alias = "Renamed"))
        )
    }

    // ---- 别名是纯空白视作未改名 ----

    @Test
    fun `别名纯空白视作未改名`() {
        assertEquals(text("GitHub", account = "alice"), cardText(entry("GitHub:alice", alias = "   ")))
    }

    @Test
    fun `别名首尾空格被 trim`() {
        assertEquals(
            text("MyWork", original = "GitHub", account = "alice"),
            cardText(entry("GitHub:alice", alias = "  MyWork  "))
        )
    }
}
