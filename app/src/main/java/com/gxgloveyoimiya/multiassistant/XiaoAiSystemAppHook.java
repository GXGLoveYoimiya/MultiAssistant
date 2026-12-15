package com.gxgloveyoimiya.multiassistant;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * 小米专属，开关 Prefs.XIAOAI_FIX。
 * system_server：MIUI 服务端很多接口用 ActivityManagerServiceImpl.isSystemApp(pid) 判断调用方
 * 是不是系统应用（例如 MiuiInputManagerService.putStringForUser：电源键/手势唤醒设置）。
 * 国行里小爱是系统应用，这里对小爱的进程返回 true。
 */
final class XiaoAiSystemAppHook {
    private XiaoAiSystemAppHook() {
    }

    static void setup(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClassIfExists("com.android.server.am.ActivityManagerServiceImpl", cl);
            if (c == null) {
                Hook.log("没有 ActivityManagerServiceImpl");
                return;
            }
            XposedBridge.hookAllMethods(c, "isSystemApp", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        if (Boolean.TRUE.equals(p.getResult())) return;
                        if (p.args.length != 1 || !(p.args[0] instanceof Integer)) return;
                        Object pkg = XposedHelpers.callMethod(p.thisObject, "getPackageNameForPid", p.args[0]);
                        if (pkg != null && Hook.XIAOAI_PKGS.contains(pkg) && Prefs.on(Prefs.XIAOAI_FIX)) p.setResult(true);
                    } catch (Throwable t) {
                        Hook.log("isSystemApp 处理失败 " + t);
                    }
                }
            });
            Hook.log("已挂钩 ActivityManagerServiceImpl.isSystemApp");
        } catch (Throwable t) {
            Hook.log("SystemAppHook 失败 " + t);
        }
    }
}
