package com.example.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.example.R

enum class AppIconOption(
    val aliasClassName: String,
    val titleTr: String,
    val subtitleTr: String,
    val bgHex: Long,
    val accentHex: Long,
    @param:DrawableRes val markDrawableRes: Int,
) {
    CLASSIC_BLUE(
        aliasClassName = "com.example.LauncherClassic",
        titleTr = "Klasik Mavi",
        subtitleTr = "Android Auto tarzı mavi",
        bgHex = 0xFF1567BA,
        accentHex = 0xFF80D8FF,
        markDrawableRes = R.drawable.ic_geveze_mark,
    ),
    DARK_STEALTH(
        aliasClassName = "com.example.LauncherDark",
        titleTr = "Gece Siyahı",
        subtitleTr = "Mat siyah & buz mavisi",
        bgHex = 0xFF0B1220,
        accentHex = 0xFF38BDF8,
        markDrawableRes = R.drawable.ic_geveze_mark_dark,
    ),
    EMERALD_AUTO(
        aliasClassName = "com.example.LauncherEmerald",
        titleTr = "Zümrüt Yeşil",
        subtitleTr = "Koyu yeşil & mint ok",
        bgHex = 0xFF0D6E52,
        accentHex = 0xFF6EE7B7,
        markDrawableRes = R.drawable.ic_geveze_mark_emerald,
    ),
    AMBER_SPORT(
        aliasClassName = "com.example.LauncherAmber",
        titleTr = "Ateş Turuncu",
        subtitleTr = "Sportif turuncu & altın",
        bgHex = 0xFFC84B11,
        accentHex = 0xFFFFD180,
        markDrawableRes = R.drawable.ic_geveze_mark_amber,
    ),
}

object AppIconManager {
    fun applyIcon(context: Context, selected: AppIconOption): Boolean {
        val pm = context.packageManager
        val pkg = context.packageName
        return runCatching {
            // Enable the chosen alias first so the app always keeps a valid launcher entry.
            pm.setComponentEnabledSetting(
                ComponentName(pkg, selected.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            AppIconOption.entries.forEach { option ->
                if (option != selected) {
                    pm.setComponentEnabledSetting(
                        ComponentName(pkg, option.aliasClassName),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
            true
        }.getOrDefault(false)
    }

    fun detectCurrentIcon(context: Context): AppIconOption {
        val pm = context.packageManager
        val pkg = context.packageName
        return AppIconOption.entries.firstOrNull { option ->
            runCatching {
                when (pm.getComponentEnabledSetting(ComponentName(pkg, option.aliasClassName))) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT ->
                        option == AppIconOption.CLASSIC_BLUE
                    else -> false
                }
            }.getOrDefault(false)
        } ?: AppIconOption.CLASSIC_BLUE
    }
}
