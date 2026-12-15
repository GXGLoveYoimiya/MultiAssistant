package com.gxgloveyoimiya.multiassistant;


import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * 小米专属，开关 Prefs.XIAOAI_FIX。
 * 小爱进程内：国行里小爱是系统应用，MIUI 框架的一些接口在客户端先查 isSystemApp()。
 * MiuiInputManager.isLegalPerPermission()：电源键/手势唤醒设置（putStringForUser）要求调用方是系统应用。
 *
 * 另有开关 Prefs.XIAOAI_FIX 的客户端兜底：小爱识屏/画圈前调 SecurityManager.accessAppsContentEnable 等，
 * 国际版服务端直接抛异常（见 XiaoAiScreenContentHook）。这里若调用出错，就返回国际版服务端本该返回的结果：
 * 全部允许（与 AgentPrivacyService.createDefaultAllowResult 相同，值 "1"）。
 */
final class XiaoAiAppHook {
    private XiaoAiAppHook() {
    }

    static void setup(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists("miui.hardware.input.MiuiInputManager", cl);
            if (c != null) {
                XposedBridge.hookAllMethods(c, "isLegalPerPermission", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam p) {
                        if (Prefs.on(Prefs.XIAOAI_FIX)) p.setResult(true);
                    }
                });
                Hook.log("已放行 MiuiInputManager 系统应用检查");
            }
        } catch (Throwable t) {
            Hook.log("AppHook 失败 " + t);
        }
        try {
            Class<?> sm = XposedHelpers.findClassIfExists("miui.security.SecurityManager", cl);
            if (sm != null) {
                XC_MethodHook fallback = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam p) {
                        if (!p.hasThrowable() || !Prefs.on(Prefs.XIAOAI_FIX) || p.args.length != 3) return;
                        Throwable t = p.getThrowable();
                        if (!logged) {
                            logged = true;
                            Hook.log("AI 隐私接口出错，按国际版默认全部允许：" + t);
                            XposedBridge.log(t);
                        }
                        p.setResult(XiaoAiScreenContentHook.allowAll(p.args[0], p.args[1], p.args[2]));
                    }
                };
                int n = XposedBridge.hookAllMethods(sm, "accessAppsContentEnable", fallback).size()
                        + XposedBridge.hookAllMethods(sm, "accessAppsControlEnable", fallback).size();
                Hook.log("识屏权限客户端兜底挂钩数 " + n);
            }
        } catch (Throwable t) {
            Hook.log("识屏权限客户端兜底失败 " + t);
        }
    }

    private static volatile boolean logged;
}
