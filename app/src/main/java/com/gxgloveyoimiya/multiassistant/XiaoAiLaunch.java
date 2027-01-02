package com.gxgloveyoimiya.multiassistant;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 小爱进程，由 XiaoAiDeviceHook 调用：按名字打开手机里的应用；修正服务器“打开应用”指令里的多余前提。 */
final class XiaoAiLaunch {
    private static final String CN_BROWSER = "com.android.browser";
    private static final Pattern OPEN = Pattern.compile("^(?:小爱同学|小爱)?(?:请|麻烦|你|帮我|给我)*(?:打开|启动|运行)(?:一下)?(.+)$");
    private static final Pattern COMPONENT = Pattern.compile(";component=([^/;]+)/");

    private XiaoAiLaunch() {
    }

    /**
     * “打开（软件）某某”里的名字和用户自己装的某个桌面图标完全相同时打开它，返回要说的话；否则返回 null，交给服务器。
     * 系统自带的应用服务器都认识，不用管。
     */
    static String openByName(Context ctx, String spoken) {
        Matcher m = OPEN.matcher(clean(spoken));
        if (!m.matches()) return null;
        String name = m.group(1), bare = name.replaceFirst("^(软件|应用程序|应用|程序|app)", "");
        PackageManager pm = ctx.getPackageManager();
        ResolveInfo found = null;
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            if ((r.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            String label = clean(String.valueOf(r.loadLabel(pm)));
            if (label.isEmpty()) continue;
            if (label.equals(name)) {
                found = r;
                break;
            }
            if (label.equals(bare)) found = r;
        }
        if (found == null) return null;
        if (ctx.getSystemService(KeyguardManager.class).isKeyguardLocked()) return "请先解锁手机";
        String label = String.valueOf(found.loadLabel(pm));
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(found.activityInfo.packageName, found.activityInfo.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                ctx.startActivity(intent);
                Hook.log("小爱打开应用：" + intent.getComponent());
            } catch (Throwable t) {
                Hook.log("小爱打开应用失败 " + t);
            }
        });
        return "好的，打开" + label;
    }

    private static String clean(String s) {
        return s.replaceAll("[\\p{P}\\p{S}\\s]", "").toLowerCase(Locale.ROOT);
    }

    /**
     * 服务器按国行系统要求先装有小米浏览器（com.android.browser），哪怕要打开的是小爱自己的页面；
     * 国际版没有这个包，于是总说“你还没有安装浏览器”。改成真正要打开的应用，网页则用默认浏览器。
     * 返回是否改过。
     */
    static boolean fixBrowser(Context ctx, JSONObject header, JSONObject payload) throws JSONException {
        JSONObject intent = payload == null ? null : payload.optJSONObject("intent");
        if (intent == null || !CN_BROWSER.equals(intent.optString("pkg_name")) || installed(ctx, CN_BROWSER)) return false;
        String uri = intent.optString("uri");
        if (uri.contains("/ai-iot-introduce")) {        // 没听懂时推的“小爱能控制什么”介绍页，不是用户要的
            header.put("name", "Ignored");
            return true;
        }
        Matcher m = COMPONENT.matcher(uri);
        if (m.find() && !CN_BROWSER.equals(m.group(1)) && installed(ctx, m.group(1))) {
            intent.put("pkg_name", m.group(1));
            return true;
        }
        ResolveInfo browser = ctx.getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE),
                PackageManager.MATCH_DEFAULT_ONLY);
        if (browser == null) return false;
        intent.put("pkg_name", browser.activityInfo.packageName);
        intent.put("uri", uri.replaceAll(";(package|component)=com\\.android\\.browser[^;]*", ""));
        return true;
    }

    private static boolean installed(Context ctx, String pkg) {
        try {
            ctx.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }
}
