package com.binolus.mideaacmonitor.data

import android.content.Context

data class StripPrefs(
    val showT1: Boolean = true,
    val showTarget: Boolean = true,
    val showWatt: Boolean = true,
    val showHz: Boolean = true,
    val showRpm: Boolean = true
)

data class AppPrefs(
    val primaryUrl: String = "http://192.168.1.1:14123",
    val fallbackUrl: String = "",
    val lang: String = "id", // "id" | "en"
    val themeMode: String = "system", // "system" | "light" | "dark"
    val dynamicColor: Boolean = true, // Material You (Android 12+)
    val strip: StripPrefs = StripPrefs(),
    val configured: Boolean = false
)

object PrefsStore {
    private const val FILE = "midea_ac_prefs"

    fun load(ctx: Context): AppPrefs {
        val sp = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return AppPrefs(
            primaryUrl = sp.getString("primary_url", "http://192.168.1.1:14123").orEmpty().ifBlank { "http://192.168.1.1:14123" },
            fallbackUrl = sp.getString("fallback_url", "").orEmpty(),
            lang = sp.getString("lang", "id") ?: "id",
            themeMode = sp.getString("theme_mode", "system") ?: "system",
            dynamicColor = sp.getBoolean("dynamic_color", true),
            strip = StripPrefs(
                showT1 = sp.getBoolean("strip_t1", true),
                showTarget = sp.getBoolean("strip_target", true),
                showWatt = sp.getBoolean("strip_watt", true),
                showHz = sp.getBoolean("strip_hz", true),
                showRpm = sp.getBoolean("strip_rpm", true)
            ),
            configured = sp.getBoolean("configured", false)
        )
    }

    fun save(ctx: Context, prefs: AppPrefs) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString("primary_url", prefs.primaryUrl.trim().trimEnd('/'))
            .putString("fallback_url", prefs.fallbackUrl.trim().trimEnd('/'))
            .putString("lang", prefs.lang)
            .putString("theme_mode", prefs.themeMode)
            .putBoolean("dynamic_color", prefs.dynamicColor)
            .putBoolean("strip_t1", prefs.strip.showT1)
            .putBoolean("strip_target", prefs.strip.showTarget)
            .putBoolean("strip_watt", prefs.strip.showWatt)
            .putBoolean("strip_hz", prefs.strip.showHz)
            .putBoolean("strip_rpm", prefs.strip.showRpm)
            .putBoolean("configured", prefs.configured)
            .apply()
    }
}
