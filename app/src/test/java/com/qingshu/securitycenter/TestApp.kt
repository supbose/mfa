package com.qingshu.securitycenter

/**
 * 仅测试使用：robolectric.properties 全局指定的测试 Application。
 * 开启 isIncludeAndroidResources 后 Robolectric 会实例化 manifest 声明的
 * ValidatorApp，其 onCreate 的 System.loadLibrary("sqlcipher") 在 JVM 无
 * native 库必然 UnsatisfiedLinkError——测试环境不需要这些初始化，替换为空实现。
 */
class TestApp : android.app.Application()
