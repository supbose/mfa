package com.qingshu.securitycenter

import android.util.Log

/**
 * 统一日志门面（P2-10）：业务日志一律经此输出，便于集中管控级别。
 *
 * release 包静默 d/i——诊断日志只对开发有价值，且备份链路的 repo/key 等敏感上下文
 * 都打在 d/i 级，收紧后可减少 release 包的信息暴露面；w/e 保留，异常堆栈是线上
 * 问题（配合 mapping.txt retrace）唯一的定位手段。
 *
 * `BuildConfig.DEBUG` 是编译期常量：R8 内联后 release 里 d/i 调用点为不可达分支，
 * 会连同字符串参数求值一并消除，运行时零开销。
 */
object QLog {

    fun d(tag: String, msg: String) {
        if (BuildConfig.DEBUG) Log.d(tag, msg)
    }

    fun i(tag: String, msg: String) {
        if (BuildConfig.DEBUG) Log.i(tag, msg)
    }

    fun w(tag: String, msg: String, tr: Throwable? = null) {
        if (tr == null) Log.w(tag, msg) else Log.w(tag, msg, tr)
    }

    fun e(tag: String, msg: String, tr: Throwable? = null) {
        if (tr == null) Log.e(tag, msg) else Log.e(tag, msg, tr)
    }
}
