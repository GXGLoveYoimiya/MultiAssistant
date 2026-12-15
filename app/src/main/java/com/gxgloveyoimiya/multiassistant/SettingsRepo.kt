package com.gxgloveyoimiya.multiassistant

import android.content.Context
import android.content.SharedPreferences

/**
 * 模块设置仓库：以 MODE_WORLD_READABLE 读写 SharedPreferences("settings")。
 */
class SettingsRepo private constructor(
    private val sp: SharedPreferences,
    val shared: Boolean,
) {
    fun getBool(key: String, default: Boolean = false): Boolean = try {
        sp.getBoolean(key, default)
    } catch (_: ClassCastException) {
        default
    }

    fun setBool(key: String, value: Boolean) {
        sp.edit().putBoolean(key, value).apply()
    }

    fun getString(key: String, default: String): String = try {
        sp.getString(key, default) ?: default
    } catch (_: ClassCastException) {
        default
    }

    fun setString(key: String, value: String) {
        sp.edit().putString(key, value).apply()
    }

    companion object {
        @Suppress("DEPRECATION")
        fun open(context: Context): SettingsRepo {
            val (sp, shared) = try {
                context.getSharedPreferences(Prefs.FILE, Context.MODE_WORLD_READABLE) to true
            } catch (_: SecurityException) {
                context.getSharedPreferences(Prefs.FILE, Context.MODE_PRIVATE) to false
            }
            return SettingsRepo(sp, shared)
        }
    }
}
