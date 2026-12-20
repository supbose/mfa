###############################################################################
#  qsc（青数身份验证器）R8 规则
#  生效范围：仅 release 构建（见 app/build.gradle.kts: isMinifyEnabled = true）
#            以及用于真机验证的 minifiedDebug 变体（同一份规则）。
#
#  策略说明（务必读完再改）：
#    本应用是安全类产品，反射面已收敛到最小集（Issue 18 收窄，原「应用包全量
#    保留」已废弃）：应用代码全部交给 R8 裁剪优化，仅保留真正被运行时反射的
#    类——Moshi 反射 DTO、Room 实体（见第 2 节）；Worker（§8）、RoomDatabase
#    子类（§3）、SQLCipher JNI（§6）与 udb/qup 序列化（§7/§9）另有规则。
#    新增任何「按字符串/类名反射」的代码时，必须同步在对应小节补 keep 规则，
#    并回归「加密数据库读写 / 备份导出导入 / 扫码登录」三条主链路。
#
#  历史收窄路径（已完成，供追溯）：
#    1. -keep → -keep,allowoptimization（允许优化/内联，仅不重命名）
#    2. → -keepclasseswithmembers 只保留真正被反射的类
#    3. → 去掉应用包整体 keep，只留反射面（当前状态）
#
#  崩溃堆栈还原（mapping 在同一次构建产物里，务必保留）：
#    retrace(.sh|.bat) -verbose build/outputs/mapping/release/mapping.txt stacktrace.txt
###############################################################################

# ---------- 1. 通用属性 ----------
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses
-keepattributes EnclosingMethod
-keepattributes Exceptions
# 保留行号 + 统一源文件名：既能还原 release 崩溃堆栈，又不暴露真实源文件
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ---------- 2. 应用自身反射面（终态：只留被反射的类，其余全交 R8）----------
# Moshi KotlinJsonAdapterFactory（反射适配器）：JSON 字段名依赖 Kotlin 属性名，
# DTO 类名与成员不能重命名（Retrofit 请求/响应体解析链路）。
-keep class com.qingshu.securitycenter.data.remote.dto.** { *; }
-keep class com.qingshu.securitycenter.data.remote.ApiEnvelope { *; }
-keep class com.qingshu.securitycenter.data.remote.ApiError { *; }
-keep class com.qingshu.securitycenter.data.remote.DeviceInfo { *; }
# Room 实体：保名兜底（列名已由 @ColumnInfo 显式指定，生成代码直接访问字段，成本可忽略）
-keep class com.qingshu.securitycenter.totp.TotpEntry { *; }

# ---------- 3. Room ----------
# room-runtime 自带 consumer 规则；生成的 _Impl 类名被 Room 反射查找
# （Class.forName("<Database>_Impl")），consumer 规则与下行显式兜底保证类名不变。
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# ---------- 4. Moshi ----------
# 项目用 moshi-kotlin 的 KotlinJsonAdapterFactory（反射适配器），DTO 已由第 2 节保留，
# 但仍需保留 Kotlin 元数据注解，否则反射适配器读不到构造函数参数名。
-keep class kotlin.Metadata { *; }
-dontnote kotlinx.metadata.**
# 自定义 FromJson/ToJson 适配器
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}

# ---------- 5. Retrofit / OkHttp ----------
# 两者均自带 consumer 规则。此处补：Service 接口上带注解的方法签名不能被优化掉
# （接口本身在应用包已保留，allowshrinking 允许未使用的接口被移除）。
-keepclassmembers,allowshrinking interface * {
    @retrofit2.http.* <methods>;
}

# ---------- 6. kotlinx.serialization（udb / qup AAR 使用）----------
# 编译期生成的 $$serializer 与 Companion.serializer() 是反射入口，必须保留。
# udb AAR 自带 proguard.txt 已覆盖部分，此处对 qup 一并兜底。
-keepclassmembers class **$$serializer { *; }
-keepclassmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-dontnote kotlinx.serialization.**

# ---------- 7. WorkManager ----------
# Worker 由框架按类名反射实例化（work spec 以类名落库），类名与构造函数都不能动。
# 命中 com.qingshu.udb.sync.UdbSyncWorker、com.qingshu.qup.VersionCheckWorker、
# com.qingshu.securitycenter.backup.BackupDirtyWorker。
-keep class * extends androidx.work.ListenableWorker
-keepclassmembers class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# ---------- 8. 自建 AAR：udb / qup / scan ----------
# udb 自带 proguard.txt（仅保留 serializer 成员），qup 完全没有规则文件，
# scan 自带 consumer-rules.pro（仅保留 model / ScanOptions / ScanException）。
# 三者内部均含反射与序列化，首版整包保留，避免备份/升级/扫码链路被误伤。
-keep class com.qingshu.udb.** { *; }
-keep class com.qingshu.qup.** { *; }
-keep class com.qingshu.scan.** { *; }

# ---------- 9. 缺失的可选依赖（仅消除 R8 的 missing class 报错）----------
# ML Kit / CameraX / Tink 会引用部分未随包引入的注解与可选组件。
# 注：SQLCipher 手写 keep 规则已删——sqlcipher-android 4.14+ AAR 自带 consumer 规则。
-dontwarn com.google.android.gms.**
-dontwarn com.google.errorprone.**
-dontwarn com.google.crypto.tink.shaded.**
-dontwarn org.checkerframework.**
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**
-dontwarn javax.naming.**
-dontwarn kotlinx.coroutines.debug.**
