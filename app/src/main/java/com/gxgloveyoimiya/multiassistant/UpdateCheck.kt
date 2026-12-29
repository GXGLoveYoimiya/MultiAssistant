package com.gxgloveyoimiya.multiassistant

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** 查 GitHub 上最新的 Release：设置页的“检查更新”，以及打开小爱或 Google 应用时的自动检查（UpdatePrompt）。 */
object UpdateCheck {
    private const val API = "https://api.github.com/repos/GXGLoveYoimiya/MultiAssistant/releases/latest"
    private const val RELEASES = MainActivity.REPO + "/releases/latest"

    class Release(val version: String, val url: String, val body: String)

    fun fetchLatest(): Release {
        val c = URL(API).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("User-Agent", "MultiAssistant-UpdateCheck")
        val body = try {
            c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            c.disconnect()
        }
        val j = JSONObject(body)
        val latest = j.optString("tag_name", "").replaceFirst(Regex("^[vV]"), "")
        if (latest.isEmpty()) throw IOException("Release tag_name is empty")
        return Release(latest, j.optString("html_url", RELEASES), j.optString("body", ""))
    }

    /**
     * 从 Release 说明里取当前语言那一段，去掉 Markdown 记号。说明按
     * “**简体中文** / **繁體中文** / **日本語** / **English**”分段写；繁体缺失时用简体，
     * 其他语言或缺少对应段落时用英文，没有分段就整段显示。
     */
    fun notes(body: String?, loc: Locale): String {
        if (body.isNullOrBlank()) return ""
        val hant = loc.script == "Hant" || loc.country in setOf("TW", "HK", "MO")
        val want = when (loc.language) {
            "zh" -> if (hant) "zh-Hant" else "zh"
            "ja" -> "ja"
            else -> "en"
        }
        val parts = HashMap<String, StringBuilder>()
        var cur: StringBuilder? = null
        for (line in body.replace("\r", "").split("\n")) {
            val t = line.trim()
            if (t.startsWith("**") && t.endsWith("**") && t.length > 4) {
                val h = t.substring(2, t.length - 2)
                val k = when {
                    h.contains("繁體") || h.contains("繁体") -> "zh-Hant"
                    h.contains("中文") -> "zh"
                    h.contains("日本語") -> "ja"
                    h.contains("English") -> "en"
                    else -> null
                }
                if (k != null) {
                    cur = StringBuilder().also { parts[k] = it }
                    continue
                }
            }
            cur?.append(line)?.append('\n')
        }
        val pick: CharSequence = parts[want] ?: (if (want == "zh-Hant") parts["zh"] else null) ?: parts["en"] ?: body
        return pick.toString().replace(Regex("(?m)^\\s*[-*]\\s+"), "• ").replace("**", "").replace("`", "").trim()
    }

    /** 按点分的数字比较版本号（1.10 > 1.9）。 */
    fun compare(a: String, b: String): Int {
        val x = a.split("."); val y = b.split(".")
        for (i in 0 until maxOf(x.size, y.size)) {
            val p = num(x.getOrElse(i) { "0" }); val q = num(y.getOrElse(i) { "0" })
            if (p != q) return p.compareTo(q)
        }
        return 0
    }

    private fun num(s: String): Int = s.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
}
