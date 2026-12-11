package com.polishboard.ime.ime

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import com.polishboard.ime.data.ThemeMode

data class KeyboardThemeColors(
    val background: Int,
    val keyBg: Int,
    val keySpecialBg: Int,
    val keyText: Int,
    val keyAccentBg: Int,
    val keyAccentText: Int,
    val stripBg: Int,
    val divider: Int,
    val subText: Int
) {
    companion object {
        fun resolve(context: Context, mode: ThemeMode): KeyboardThemeColors {
            val isDark = when (mode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> {
                    val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                    night == Configuration.UI_MODE_NIGHT_YES
                }
            }
            return if (isDark) {
                KeyboardThemeColors(
                    background = Color.parseColor("#18191C"),
                    keyBg = Color.parseColor("#2B2D33"),
                    keySpecialBg = Color.parseColor("#202227"),
                    keyText = Color.parseColor("#F1F3F4"),
                    keyAccentBg = Color.parseColor("#1A73E8"),
                    keyAccentText = Color.WHITE,
                    stripBg = Color.parseColor("#1F2125"),
                    divider = Color.parseColor("#303238"),
                    subText = Color.parseColor("#9AA0A6")
                )
            } else {
                KeyboardThemeColors(
                    background = Color.parseColor("#ECEFF4"),
                    keyBg = Color.WHITE,
                    keySpecialBg = Color.parseColor("#D8DEE9"),
                    keyText = Color.parseColor("#1F2328"),
                    keyAccentBg = Color.parseColor("#1A73E8"),
                    keyAccentText = Color.WHITE,
                    stripBg = Color.parseColor("#E5E9F0"),
                    divider = Color.parseColor("#CBD5E1"),
                    subText = Color.parseColor("#57606A")
                )
            }
        }
    }
}
