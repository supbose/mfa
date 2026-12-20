package com.qingshu.securitycenter.data.local

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.qingshu.securitycenter.data.remote.dto.LoginResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [TokenStore] 的落盘语义（C-6）。
 *
 * 核心断言是**提交次数**：清单 P2-5 曾据 `putAll` 的注释认定「saveLogin 已是单次事务」，
 * 而实测实现是四个 setter 逐条赋值 → 4 次独立 `commit()`。次数本身无法从外部状态观察
 * （4 次 commit 后的最终值与 1 次的最终值完全一样），所以只能由「包装 Context 计数」来测。
 * 若不计数，退化成 4 次提交的回归永远测不出来。
 *
 * 加解密用恒等映射注入，绕开 AndroidKeyStore——该 provider 只在 Android 运行时存在，
 * JVM 环境构造不出来（见 [TokenStore] 构造函数的 encrypt / decrypt 两个接缝参数）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TokenStoreTest {

    /**
     * 计数用的 Editor 包装。
     *
     * **必须把链式方法也接住**（`clear()` / `remove()` / `putString()` 都返回 `Editor`）：
     * 只包装 `commit()` 的话，`prefs.edit().clear().commit()` 里的 `commit()` 是**底层对象**上的，
     * 计数会漏成 0——`TokenStore.clear()` 正是这个写法，第一版测试替身就栽在这里。
     */
    private class CountingEditor(
        private val delegate: SharedPreferences.Editor,
        private val onCommit: () -> Unit,
        private val onApply: () -> Unit,
    ) : SharedPreferences.Editor by delegate {

        override fun commit(): Boolean {
            onCommit()
            return delegate.commit()
        }

        override fun apply() {
            onApply()
            delegate.apply()
        }

        override fun clear(): SharedPreferences.Editor {
            delegate.clear()
            return this
        }

        override fun remove(key: String?): SharedPreferences.Editor {
            delegate.remove(key)
            return this
        }

        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
            delegate.putString(key, value)
            return this
        }
    }

    /** 包装 Context，统计 SharedPreferences 的提交次数。 */
    private class CountingContext(base: Context) : ContextWrapper(base) {
        var commits = 0
        var applies = 0

        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences {
            val real = super.getSharedPreferences(name, mode)
            return object : SharedPreferences by real {
                override fun edit(): SharedPreferences.Editor =
                    CountingEditor(real.edit(), { commits++ }, { applies++ })
            }
        }
    }

    private lateinit var ctx: CountingContext

    @Before
    fun setUp() {
        ctx = CountingContext(ApplicationProvider.getApplicationContext())
        // 清掉上一轮遗留（Robolectric 每个测试方法有独立沙盒，这里只是防御）
        ctx.getSharedPreferences("validator_tokens", Context.MODE_PRIVATE).edit().clear().commit()
        ctx.commits = 0
        ctx.applies = 0
    }

    private fun newStore() = TokenStore(
        ctx,
        encrypt = { String(it, Charsets.UTF_8) },
        decrypt = { it.toByteArray(Charsets.UTF_8) },
    )

    @Test
    fun `saveLogin 四个字段共用一个事务（只提交一次）`() {
        val store = newStore()
        store.saveLogin(
            LoginResult(
                accessToken = "acc-1",
                refreshToken = "ref-1",
                deviceUid = "dev-1",
                expiresAt = 1_700_000_000_000L,
            )
        )

        // 这一条是本次修复的核心：4 个字段必须落在同一个 editor.commit() 里，
        // 否则中途被杀会留下「新 access + 旧 refresh」的必然重放失败组合。
        assertEquals("saveLogin 应当只提交一次事务", 1, ctx.commits)
        assertEquals(0, ctx.applies)
        assertEquals("acc-1", store.accessToken)
        assertEquals("ref-1", store.refreshToken)
        assertEquals("dev-1", store.deviceUid)
        assertEquals(1_700_000_000_000L, store.expiresAt)
    }

    @Test
    fun `saveLogin 走同步提交而非 apply`() {
        val store = newStore()
        store.saveLogin(LoginResult(accessToken = "a", refreshToken = "r"))

        // 写常发生在 OkHttp 后台线程，apply 的异步落盘会让进程被杀时的读回退到旧值。
        assertEquals(1, ctx.commits)
        assertEquals("不得使用 apply 落盘", 0, ctx.applies)
    }

    @Test
    fun `saveLogin 的空值字段落盘为删除`() {
        val store = newStore()
        store.saveLogin(LoginResult(accessToken = "acc", refreshToken = null, deviceUid = null, expiresAt = null))

        assertEquals(1, ctx.commits)
        assertEquals("acc", store.accessToken)
        assertNull(store.refreshToken)
        assertNull(store.deviceUid)
        assertEquals("expiresAt 缺省落为 0", 0L, store.expiresAt)
        // 半截登录态：只有 access 没有 refresh，isLoggedIn 必须为 false
        assertEquals(false, store.isLoggedIn)
    }

    @Test
    fun `clear 同步落盘并清空全部字段`() {
        val store = newStore()
        store.saveLogin(LoginResult(accessToken = "acc", refreshToken = "ref", deviceUid = "dev"))
        ctx.commits = 0

        var cleared = false
        store.onCleared = { cleared = true }
        store.clear()

        assertEquals(1, ctx.commits)
        assertNull(store.accessToken)
        assertNull(store.refreshToken)
        assertEquals(true, cleared)
        assertEquals(false, store.isLoggedIn)
    }

    @Test
    fun `单字段 setter 仍可独立使用`() {
        val store = newStore()
        store.accessToken = "only-access"

        assertEquals(1, ctx.commits)
        assertEquals("only-access", store.accessToken)
    }
}
