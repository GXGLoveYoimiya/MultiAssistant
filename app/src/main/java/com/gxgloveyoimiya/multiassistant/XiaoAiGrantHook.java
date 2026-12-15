package com.gxgloveyoimiya.multiassistant;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * 小米专属，开关 Prefs.XIAOAI_FIX（与安装放行同一个开关，重启生效）。
 * system_server：把小爱当成系统特权应用，给它申请的 signature / privileged 权限放行。
 * 国行系统里小爱是 /product/priv-app 的特权应用，很多功能（如 START_TASKS_FROM_RECENTS、
 * 录音唤醒、读取通知等）依赖这类权限。做法同 Hyper Market Fix：签名判断对目标包返回 true。
 * 权限在开机和应用安装/更新时重新计算。
 */
final class XiaoAiGrantHook {
    static final String NEW_CLASS = "com.android.server.permission.access.permission.AppIdPermissionPolicy";
    static final String OLD_CLASS = "com.android.server.pm.permission.PermissionManagerServiceImpl";

    private XiaoAiGrantHook() {
    }

    static void setup(ClassLoader cl) {
        int n = 0;
        Class<?> c = XposedHelpers.findClassIfExists(NEW_CLASS, cl);
        if (c != null) {
            n += XposedBridge.hookAllMethods(c, "shouldGrantPermissionBySignature", new Grant(1, 2)).size();
            deoptimizeAll(c, "evaluatePermissionState");
        }
        c = XposedHelpers.findClassIfExists(OLD_CLASS, cl);
        if (c != null) {
            n += XposedBridge.hookAllMethods(c, "shouldGrantPermissionBySignature", new Grant(0, 1)).size();
            deoptimizeAll(c, "restorePermissionState");
        }
        Hook.log("权限挂钩数 " + n);
    }

    private static void deoptimizeAll(Class<?> c, String name) {
        for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
            if (!m.getName().equals(name)) continue;
            try {
                XposedBridge.class.getMethod("deoptimizeMethod", java.lang.reflect.Member.class).invoke(null, m);
            } catch (Throwable t) {
                Hook.log("反优化失败 " + t);
            }
        }
    }

    /** 同一权限开机时会被检查多次，日志只记一次 */
    private static final java.util.Set<String> LOGGED = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    private static final class Grant extends XC_MethodHook {
        private final int pkgArg;
        private final int permArg;

        Grant(int pkgArg, int permArg) {
            this.pkgArg = pkgArg;
            this.permArg = permArg;
        }

        @Override
        protected void afterHookedMethod(MethodHookParam p) {
            if (Boolean.TRUE.equals(p.getResult())) return;
            try {
                Object pkg = p.args[pkgArg];
                Object perm = p.args[permArg];
                if (pkg == null || perm == null) return;
                Object name = XposedHelpers.callMethod(pkg, "getPackageName");
                if (!Hook.XIAOAI_PKGS.contains(name) || !Prefs.on(Prefs.XIAOAI_FIX)) return;
                p.setResult(true);
                String pn = name + " " + permName(perm);
                if (LOGGED.add(pn)) Hook.log("授予 " + pn);
            } catch (Throwable t) {
                XposedBridge.log(t);
            }
        }

        private static String permName(Object perm) {
            try {
                Object info = XposedHelpers.callMethod(perm, "getPermissionInfo");
                return (String) XposedHelpers.getObjectField(info, "name");
            } catch (Throwable t) {
                return String.valueOf(XposedHelpers.callMethod(perm, "getName"));
            }
        }
    }
}
