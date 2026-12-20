package com.qingshu.securitycenter.data.local.db

import androidx.room.TypeConverter
import com.qingshu.securitycenter.totp.HashAlgorithm
import com.qingshu.securitycenter.totp.TotpType

/**
 * Room 类型转换器：枚举字段（[TotpType] / [HashAlgorithm]）以 name 字符串落库，读回时还原。
 * 注册于 [TotpDatabase]（数据库级），对全部实体生效。
 */
class DbConverters {

    @TypeConverter
    fun totpTypeToString(value: TotpType): String = value.name

    @TypeConverter
    fun stringToTotpType(value: String): TotpType = TotpType.valueOf(value)

    @TypeConverter
    fun hashAlgorithmToString(value: HashAlgorithm): String = value.name

    @TypeConverter
    fun stringToHashAlgorithm(value: String): HashAlgorithm = HashAlgorithm.valueOf(value)
}
