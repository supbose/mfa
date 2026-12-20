package com.qingshu.securitycenter.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.qingshu.securitycenter.R

/** 深浅模式选择。labelRes 为显示名资源，语言切换后随重组生效。 */
enum class ThemeMode(@param:StringRes val labelRes: Int) {
    SYSTEM(R.string.theme_mode_system),
    LIGHT(R.string.theme_mode_light),
    DARK(R.string.theme_mode_dark)
}

/** 内置主题预设（种子色，由 MaterialKolor 展开为完整配色）。labelRes 为色名显示资源。 */
data class ThemePreset(@param:StringRes val labelRes: Int, val color: Color)

/**
 * 主题偏好：内存态 Compose 状态 + SharedPreferences 持久化。
 * 进程内单例，MainActivity.onCreate 里调 [init] 一次即可。
 */
object ThemePrefs {
    private const val FILE = "theme_prefs"
    private const val KEY_SEED = "seed_argb"
    private const val KEY_MODE = "mode"

    private const val DEFAULT_SEED = 0xFF0F9D8F.toInt() // 青书青

    /** 内置色板：默认青书青 + 常用色相 + 十二季节色（设计稿 docs/UI设计稿.html），由 MaterialKolor 展开为完整配色。 */
    val presets = listOf(
        ThemePreset(R.string.theme_preset_qingshu, Color(0xFF0F9D8F)),
        ThemePreset(R.string.theme_preset_indigo, Color(0xFF3B5BDB)),
        ThemePreset(R.string.theme_preset_sky, Color(0xFF0EA5E9)),
        ThemePreset(R.string.theme_preset_violet, Color(0xFF8B5CF6)),
        ThemePreset(R.string.theme_preset_rose, Color(0xFFE11D6F)),
        ThemePreset(R.string.theme_preset_forest, Color(0xFF166534)),
        // —— 十二季节色 ——
        ThemePreset(R.string.theme_preset_willow, Color(0xFFA3C65C)),    // 柳绿
        ThemePreset(R.string.theme_preset_peach, Color(0xFFE88BA5)),    // 桃夭
        ThemePreset(R.string.theme_preset_jade, Color(0xFF3FA48C)),     // 青碧
        ThemePreset(R.string.theme_preset_bamboo, Color(0xFF4D9E6E)),   // 竹青
        ThemePreset(R.string.theme_preset_azure, Color(0xFF35A3DB)),    // 晴空
        ThemePreset(R.string.theme_preset_lilac, Color(0xFF9B6FC3)),    // 紫薇
        ThemePreset(R.string.theme_preset_amber, Color(0xFFD2A24C)),    // 桂金
        ThemePreset(R.string.theme_preset_maple, Color(0xFFC75B39)),    // 枫赤
        ThemePreset(R.string.theme_preset_chestnut, Color(0xFF8A6642)), // 栗褐
        ThemePreset(R.string.theme_preset_frost, Color(0xFF6E8CA8)),    // 霜蓝
        ThemePreset(R.string.theme_preset_slate, Color(0xFF33608C)),    // 黛青
        ThemePreset(R.string.theme_preset_charcoal, Color(0xFF55616E))  // 玄灰
    )

    private val _seed = mutableStateOf(Color(DEFAULT_SEED))
    private val _mode = mutableStateOf(ThemeMode.SYSTEM)

    val seed: Color @Composable get() = _seed.value
    val mode: ThemeMode @Composable get() = _mode.value

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs = p
        val savedSeed = p.getInt(KEY_SEED, DEFAULT_SEED)
        _seed.value = Color(savedSeed)
        _mode.value = runCatching { ThemeMode.valueOf(p.getString(KEY_MODE, ThemeMode.SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    fun setSeed(color: Color) {
        _seed.value = color
        prefs?.edit()?.putInt(KEY_SEED, color.toArgb())?.apply()
    }

    fun setMode(m: ThemeMode) {
        _mode.value = m
        prefs?.edit()?.putString(KEY_MODE, m.name)?.apply()
    }
}
