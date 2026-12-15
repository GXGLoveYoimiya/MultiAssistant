package com.gxgloveyoimiya.multiassistant;

import android.content.Context;
import android.os.Binder;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * 小米专属，开关 Prefs.XIAOAI_FIX。
 * system_server：小爱识屏/画圈前会调 SecurityManagerService.accessAppsContentEnable / accessAppsControlEnable
 * 这两个“AI 隐私”接口，它们第一句是 enforceNotInternationalBuild()，国际版（含 xiaomi.eu）直接抛 SecurityException，
 * 小爱拿不到结果就当作没权限、直接退出。
 * 国际版上 SecurityManagerService 根本不创建 AgentPrivacyService（mAiPrivacy 为 null，实测），
 * 所以对小爱的调用直接返回它的默认结果“全部允许”；若某些系统有这个服务，就交给它的 accessAppsEnable 处理。
 *
 * 注意：不能只挂 enforceNotInternationalBuild。它是很短的私有方法，系统预编译时会被内联进调用方，挂了也不生效（实测）。
 */
final class XiaoAiScreenContentHook {
    private XiaoAiScreenContentHook() {
    }

    static void setup(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists("com.miui.server.SecurityManagerService", cl);
            if (c == null) {
                Hook.log("没有 SecurityManagerService");
                return;
            }
            int n = hook(c, "accessAppsContentEnable", 0) + hook(c, "accessAppsControlEnable", 1);
            // 系统预编译时，binder 入口 onTransact 可能把这两个方法直接内联进去，挂钩就不生效（实测），
            // 所以把 onTransact 反优化，让它重新按正常调用走到被挂钩的方法。
            Class<?> stub = c.getSuperclass();
            int d = stub == null ? 0 : deoptimizeAll(stub, "onTransact");
            Hook.log("识屏权限挂钩数 " + n + "，反优化 " + d);
        } catch (Throwable t) {
            Hook.log("ScreenContentHook 失败 " + t);
        }
    }

    /** type：0 = 读取屏幕内容，1 = 操作应用（与 AgentPrivacyService.accessAppsEnable 的第一个参数一致） */
    private static int hook(Class<?> c, String name, int type) {
        return XposedBridge.hookAllMethods(c, name, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                try {
                    boolean on = Prefs.on(Prefs.XIAOAI_FIX);
                    boolean xiaoai = p.args.length == 3 && isXiaoAiCaller(p.thisObject);
                    Object privacy = XposedHelpers.getObjectField(p.thisObject, "mAiPrivacy");
                    if (LOGGED.add(name + Binder.getCallingUid())) {
                        Hook.log(name + " 首次调用：uid=" + Binder.getCallingUid() + " 开关=" + on
                                + " 是小爱=" + xiaoai + " 有服务=" + (privacy != null));
                    }
                    if (!on || !xiaoai) return;
                    if (privacy == null) {
                        // 国际版不会创建 AgentPrivacyService（构造里 IS_INTERNATIONAL_BUILD 直接返回），
                        // 就照它 createDefaultAllowResult 的样子直接返回“全部允许”
                        p.setResult(allowAll(p.args[0], p.args[1], p.args[2]));
                        return;
                    }
                    long id = Binder.clearCallingIdentity();
                    try {
                        p.setResult(XposedHelpers.callMethod(privacy, "accessAppsEnable", type, p.args[0], p.args[1], p.args[2]));
                    } finally {
                        Binder.restoreCallingIdentity(id);
                    }
                } catch (Throwable t) {
                    Hook.log(name + " 处理失败 " + t);
                }
            }
        }).size();
    }

    /** 与 AgentPrivacyService.createDefaultAllowResult 相同：有列表就每项 "1"，否则 包名~uid → "1" */
    static java.util.Map<String, String> allowAll(Object pkg, Object uid, Object list) {
        java.util.Map<String, String> r = new java.util.HashMap<>();
        if (list instanceof java.util.List && !((java.util.List<?>) list).isEmpty()) {
            for (Object k : (java.util.List<?>) list) r.put(String.valueOf(k), "1");
        } else {
            r.put(pkg + "~" + uid, "1");
        }
        return r;
    }

    /** 每个调用方每个接口只记一次 */
    private static final java.util.Set<String> LOGGED = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    private static int deoptimizeAll(Class<?> c, String name) {
        int n = 0;
        for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
            if (!m.getName().equals(name)) continue;
            try {
                XposedBridge.class.getMethod("deoptimizeMethod", java.lang.reflect.Member.class).invoke(null, m);
                n++;
            } catch (Throwable t) {
                Hook.log("反优化失败 " + t);
            }
        }
        return n;
    }

    private static boolean isXiaoAiCaller(Object service) {
        Context ctx = (Context) XposedHelpers.getObjectField(service, "mContext");
        String[] pkgs = ctx.getPackageManager().getPackagesForUid(Binder.getCallingUid());
        if (pkgs == null) return false;
        for (String s : pkgs) {
            if (Hook.XIAOAI_PKGS.contains(s)) return true;
        }
        return false;
    }
}
