package com.gxgloveyoimiya.multiassistant

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.activity.ComponentActivity

/**
 * 模块界面语言：跟随系统，或固定为简体中文 / 日本語 / English。
 * Android 13+ 用系统的「单个应用语言」（与系统设置里的应用语言是同一个设置，系统负责保存和刷新界面）；
 * Android 12 没有这个接口，自己存在 SharedPreferences 里，由 [LocalizedActivity] 在每个页面启动时套用。
 */
object AppLanguage {
    /** 选项顺序：跟随系统，然后是 [NATIVE_NAMES] 里的 11 种语言 */
    const val SYSTEM = 0
    private val TAGS = listOf("", "zh-CN", "zh-TW", "zh-HK", "ja", "en", "ko", "es", "fr", "de", "ru", "pt")

    /** 语言名用各自的写法，不随界面语言变化 */
    val NATIVE_NAMES = listOf(
        "简体中文",
        "繁體中文（台灣）",
        "繁體中文（香港）",
        "日本語",
        "English",
        "한국어",
        "Español",
        "Français",
        "Deutsch",
        "Русский",
        "Português",
    )

    private const val PREFS = "app_language"
    private const val KEY = "tag"

    private fun legacyPrefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun current(ctx: Context): Int {
        val tag = if (Build.VERSION.SDK_INT >= 33) {
            val list = ctx.getSystemService(LocaleManager::class.java)?.applicationLocales
            if (list == null || list.isEmpty) "" else list.get(0).toLanguageTag()
        } else {
            legacyPrefs(ctx).getString(KEY, "") ?: ""
        }
        return indexOf(tag)
    }

    /** 选完立即生效：13+ 由系统重建页面；12 自己重建当前页面 */
    fun set(activity: Activity, index: Int) {
        val tag = TAGS.getOrElse(index) { "" }
        if (Build.VERSION.SDK_INT >= 33) {
            val lm = activity.getSystemService(LocaleManager::class.java) ?: return
            lm.applicationLocales = if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            legacyPrefs(activity).edit().putString(KEY, tag).commit()
            activity.recreate()
        }
    }

    /** Android 12 用：按保存的语言包装页面的 Context；13+ 原样返回 */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = legacyPrefs(base).getString(KEY, "") ?: ""
        if (tag.isEmpty()) return base
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList.forLanguageTags(tag))
        return base.createConfigurationContext(config)
    }

    private fun indexOf(tag: String): Int {
        if (tag.isEmpty()) return SYSTEM
        val loc = java.util.Locale.forLanguageTag(tag)
        return when (loc.language) {
            "zh" -> when {
                loc.country.equals("HK", true) || loc.country.equals("MO", true) -> 3
                loc.country.equals("TW", true) || loc.script.equals("Hant", true) -> 2
                else -> 1
            }
            "ja" -> 4
            "en" -> 5
            "ko" -> 6
            "es" -> 7
            "fr" -> 8
            "de" -> 9
            "ru" -> 10
            "pt" -> 11
            else -> SYSTEM
        }
    }
}

/** 所有页面的基类：Android 12 上套用模块里选的语言 */
open class LocalizedActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }
}
