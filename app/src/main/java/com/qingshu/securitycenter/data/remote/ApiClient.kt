package com.qingshu.securitycenter.data.remote

import com.qingshu.securitycenter.BuildConfig
import com.qingshu.securitycenter.QLog
import com.qingshu.securitycenter.data.local.TokenStore
import com.qingshu.securitycenter.data.remote.dto.RefreshRequest
import com.qingshu.securitycenter.network.NetFeature
import com.qingshu.securitycenter.network.NetworkGateInterceptor
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Authenticator
import okhttp3.logging.HttpLoggingInterceptor
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

/**
 * 网络层单例：统一构造 Retrofit / OkHttp，注入访问令牌、处理 4001 自动刷新。
 * tokenStore 必须在首次访问 [retrofit] 之前由 [AppContainer] 赋值。
 */
object ApiClient {
    lateinit var tokenStore: TokenStore

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    val retrofit: Retrofit by lazy {
        val builder = OkHttpClient.Builder()
            // 纯本地模式闸门置于最外层：被拦截时不构造请求、不注入令牌，也不触发 401 刷新
            .addInterceptor(NetworkGateInterceptor(NetFeature.AUTH))
            .addInterceptor(AuthInterceptor(tokenStore))
            .authenticator(RefreshTokenAuthenticator { tokenStore })
            .addInterceptor(ErrorEnvelopeInterceptor())
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
        // 日志拦截器仅 Debug 挂载：BASIC 级用 android.util.Log 直打请求 URL，
        // release 保留会绕过「日志必须走 QLog 门面、release 自动消除」的约束，
        // 在 logcat 泄漏账号相关接口路径。
        if (BuildConfig.DEBUG) {
            builder.addInterceptor(
                HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
            )
        }
        Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(builder.build())
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
    }
}

/**
 * 错误信封透传：后端业务错误返回「非 2xx + JSON 信封」（如 HTTP 400 +
 * {ok:false, error:{code:4000, message:"请求参数非法: 该通道未绑定…"}}），
 * 而 Retrofit 对 suspend 非 2xx 响应直接抛 HttpException（message 为
 * "HTTP 400 Bad Request"），后端真实原因被吞掉。
 * 本拦截器把非 2xx 的 JSON 响应改写为 200，交给 Moshi 解析信封，
 * 由 unwrap() 抛出带真实 code/message 的 ApiException。
 * 注意：OkHttp Authenticator 位于更内层（chain.proceed 内），401 的刷新重试
 * 先于本改写完成，改写不影响刷新链路；刷新失败后到达这里的 401 会转成
 * ApiException(4001)，各 VM 可按业务码处理。
 */
class ErrorEnvelopeInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val resp = chain.proceed(chain.request())
        if (resp.isSuccessful) return resp
        val contentType = resp.header("Content-Type") ?: return resp
        if (!contentType.contains("json", ignoreCase = true)) return resp
        // 上限 64KB：错误信封是小 JSON，给足冗余即可；无上限 peekBody 会把异常巨大的
        // JSON 响应整份读进内存。超限时内容被截断，Moshi 解析失败走既有异常分支，
        // 不会 OOM，也不会误吞正常的小错误信封。
        val body = resp.peekBody(64 * 1024)
        return resp.newBuilder().code(200).message("OK").body(body).build()
    }
}

/** 注入 Bearer 访问令牌；刷新接口自身不带令牌。 */
class AuthInterceptor(private val tokenStore: TokenStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath
        val reqBuilder = original.newBuilder()
        if (!path.endsWith("/auth/refresh")) {
            val access = tokenStore.accessToken
            if (!access.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $access")
            }
        }
        return chain.proceed(reqBuilder.build())
    }
}

/**
 * 访问令牌过期（HTTP 401 / 业务码 4001）时用 refresh token 换新并重试一次。
 * - synchronized：refresh token 为一次性轮换，必须串行刷新，否则并发 401 会导致重放（4005）误登出；
 * - 刷新成功必须 saveLogin 持久化轮换后的新令牌对，否则下次仍用旧值必然重放。
 */
class RefreshTokenAuthenticator(
    private val tokenStoreProvider: () -> TokenStore
) : Authenticator {

    companion object {
        private const val TAG = "RefreshTokenAuth"

        /**
         * 刷新请求的兜底超时。OkHttp 侧 connect/read 各 15s 是主防线，
         * 这个值是最后一道：宁可让这次刷新失败（用户重登），也不让线程永久挂着。
         */
        private const val REFRESH_TIMEOUT_MS = 20_000L
    }

    @Synchronized
    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.url.encodedPath.endsWith("/auth/refresh")) return null
        val tokenStore = tokenStoreProvider()
        val rt = tokenStore.refreshToken ?: return null
        // 另一个并发请求可能已刷新过令牌：若 access token 已变化，直接用新值重试，不再刷新
        if (tokenStore.accessToken != null && response.request.header("Authorization") != "Bearer ${tokenStore.accessToken}") {
            return response.request.newBuilder()
                .header("Authorization", "Bearer ${tokenStore.accessToken}")
                .build()
        }
        // OkHttp 的 Authenticator 是**同步**接口，没有挂起版本，阻塞无法完全消除；
        // 能做的是把它的影响压到最小：
        //  1. 显式 Dispatchers.IO —— 不继承调用线程的协程上下文（调用方若带 Job，
        //     取消事件会串到这里，让刷新半途被取消而令牌状态不明）；
        //  2. withTimeout 兜底 —— OkHttp 的 connect/read 超时是主防线，这里防的是
        //     主防线之外的挂起（DNS 卡死、拦截器里的同步 IO）。没有它，一个挂死的
        //     刷新会永久占住这条 OkHttp 调度线程，正是「连接池饥饿」的成因。
        // 阻塞范围已被 @Synchronized 限制为串行，同一时刻最多一个线程在此等待。
        val fresh = runBlocking(Dispatchers.IO) {
            try {
                withTimeout(REFRESH_TIMEOUT_MS) {
                    ApiClient.retrofit.create(AuthService::class.java)
                        .refresh(RefreshRequest(rt))
                        .unwrap()
                }
            } catch (e: Exception) {
                // 必须留痕：这里一旦静默，表现只是「用户莫名其妙被登出」，
                // 事后完全无从判断是网络不通、refresh 被重放（4005），还是服务端改了协议。
                QLog.e(TAG, "刷新令牌失败，将清空登录态回到登录页", e)
                null
            }
        }
        if (fresh == null) {
            // 刷新失败（含一次性 token 被重用）：清空令牌，回到登录页
            tokenStore.clear()
            return null
        }
        tokenStore.saveLogin(fresh)
        return response.request.newBuilder()
            .header("Authorization", "Bearer ${fresh.accessToken}")
            .build()
    }
}
