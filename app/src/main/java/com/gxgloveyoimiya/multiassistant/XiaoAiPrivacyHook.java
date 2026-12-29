package com.gxgloveyoimiya.multiassistant;

import android.app.Service;

import java.lang.reflect.Method;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * 小爱和小爱语音唤醒进程，开关 Prefs.XIAOAI_PRIVACY（减少上报）和 Prefs.XIAOAI_NO_CONTACTS（不上传联系人）。
 * 只拦与功能无关的上报，识别、回答、控制手机用到的服务器不动。按 7.13.40 的代码核对过：
 *   1. 只用来收统计、日志、广告的服务器：在解析域名时当作不存在，不依赖被混淆的类名
 *   2. OneTrack 统计：不记录，也就没有东西可发
 *   3. 音频播放进度上报：和正常接口在同一个服务器上，只能单独拦这个服务
 *   4. 通话频率（最近一年和谁通过话、各多少次）
 *   5. 小爱会把服务器上的“上传日志”设置自动改成开启
 */
final class XiaoAiPrivacyHook {
    /** 域名本身和它的子域名都算 */
    private static final String[] BLOCKED = {
            // 小米：小爱的使用与性能统计、日志上传，OneTrack 统计，广告
            "tracker.xiaomixiaoai.com", "log.xiaomixiaoai.com", "tracking.miui.com", "tracking.rus.miui.com",
            "tracking.intl.miui.com", "data.mistat.xiaomi.com", "ad.xiaomi.com", "ad.intl.xiaomi.com",
            // 小爱内置的第三方组件：字节跳动的广告和性能统计、腾讯灯塔、高德的数据收集
            "apmplus.volces.com", "log.snssdk.com", "rtlog.snssdk.com", "applog.snssdk.com", "rtapplog.snssdk.com",
            "toblog-alink.ctobsnssdk.com", "pangolin-sdk-toutiao.com", "beacon.qq.com", "cgicol.amap.com",
    };
    private static final String CONTACTS = "com.xiaomi.voiceassistant.initialize.internal.aftercta.ContactsUploadInitializer";
    private static final String LOG_SWITCH = "com.xiaomi.voiceassistant.initialize.internal.aftercta.LogUploadSwitchInitializer";
    private static final Set<String> LOGGED = Collections.synchronizedSet(new HashSet<>());

    private XiaoAiPrivacyHook() {
    }

    static void setup(ClassLoader cl) {
        Prefs.init();
        // 各项互不影响：小爱更新后某一项找不到时，其余照常
        step("域名", XiaoAiPrivacyHook::hosts);
        step("OneTrack", () -> oneTrack(cl));
        step("播放进度", () -> media(cl));
        step("联系人", () -> contacts(cl));
        step("日志设置", () -> logSwitch(cl));
    }

    private interface Step {
        void run() throws Throwable;
    }

    private static void step(String name, Step s) {
        try {
            s.run();
        } catch (Throwable t) {
            Hook.log("减少上报：" + name + "挂钩失败 " + t);
        }
    }

    static boolean blocked(String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.ROOT);
        for (String b : BLOCKED) {
            if (h.equals(b) || h.endsWith("." + b)) return true;
        }
        return false;
    }

    private static void hosts() throws Throwable {
        // Java 层的域名解析最终都经过这里（包括指定网络的）
        int n = XposedBridge.hookAllMethods(Class.forName("java.net.Inet6AddressImpl"), "lookupAllHostAddr", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                String host = (String) p.args[0];
                if (!blocked(host) || !Prefs.on(Prefs.XIAOAI_PRIVACY)) return;
                once(host);
                p.setThrowable(new UnknownHostException(host));
            }
        }).size();
        if (n == 0) throw new NoSuchMethodException("lookupAllHostAddr");
    }

    private static void oneTrack(ClassLoader cl) {
        Class<?> c = XposedHelpers.findClassIfExists("com.xiaomi.onetrack.OneTrack", cl);
        if (c == null) return;
        XC_MethodHook skip = skip("OneTrack", null);
        for (Method m : c.getDeclaredMethods()) {
            String n = m.getName();
            if (m.getReturnType() == void.class && (n.startsWith("track") || n.equals("adTrack")
                    || n.equals("setUserProfile") || n.equals("userProfileIncrement"))) {
                XposedBridge.hookMethod(m, skip);
            }
        }
    }

    private static void media(ClassLoader cl) {
        Class<?> c = XposedHelpers.findClassIfExists("com.xiaomi.voiceassist.engine.media.MediaTrackerService", cl);
        if (c != null) XposedBridge.hookAllMethods(c, "onStartCommand", skip("播放进度", Service.START_NOT_STICKY));
    }

    private static void contacts(ClassLoader cl) throws NoSuchMethodException {
        Class<?> c = XposedHelpers.findClassIfExists(CONTACTS, cl);
        if (c == null) return;
        int n = 0;
        // 上传方法在它的一个内部类里，从属关系在打包时被抹掉了，只能按名字逐个找
        for (char ch = 'a'; ch <= 'z'; ch++) {
            Class<?> inner = XposedHelpers.findClassIfExists(CONTACTS + "$" + ch, cl);
            if (inner == null) continue;
            for (Method m : inner.getDeclaredMethods()) {
                if (!"onUploader".equals(m.getName())) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam p) {
                        boolean calls = isCallFrequency(p.args[0]);
                        if (!Prefs.on(calls ? Prefs.XIAOAI_PRIVACY : Prefs.XIAOAI_NO_CONTACTS)) return;
                        once(calls ? "通话频率" : "联系人");
                        p.setResult(null);
                    }
                });
                n++;
            }
        }
        if (n == 0) throw new NoSuchMethodException("onUploader");
    }

    /** 联系人和通话频率共用一个上传方法，按类型区分 */
    private static boolean isCallFrequency(Object data) {
        try {
            Object type = XposedHelpers.callMethod(data, "getUploadContactsInfoType");
            return (Boolean) XposedHelpers.callMethod(type, "isPresent")
                    && "CONTACTS_FREQUENCY".equals(((Enum<?>) XposedHelpers.callMethod(type, "get")).name());
        } catch (Throwable t) {
            return false;
        }
    }

    private static void logSwitch(ClassLoader cl) {
        Class<?> c = XposedHelpers.findClassIfExists(LOG_SWITCH, cl);
        if (c != null) XposedBridge.hookAllMethods(c, "initLoadSwitchInfo", skip("自动开启上传日志", null));
    }

    private static XC_MethodHook skip(String what, Object result) {
        return new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                if (!Prefs.on(Prefs.XIAOAI_PRIVACY)) return;
                once(what);
                p.setResult(result);
            }
        };
    }

    /** 每个进程里每一项只记一次日志 */
    private static void once(String what) {
        if (LOGGED.add(what)) Hook.log("减少上报：已拦截 " + what);
    }
}
