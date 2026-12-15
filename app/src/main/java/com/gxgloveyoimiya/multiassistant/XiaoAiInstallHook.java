package com.gxgloveyoimiya.multiassistant;

import java.util.List;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * 小米专属，开关 Prefs.XIAOAI_FIX（系统框架，重启生效）：让超级小爱不改包就能安装。
 *
 * 冲突：小爱声明的权限（如 com.xiaomi.mihomemanager.permission.receiveBroadcast）
 * 已被签名不同的系统应用（便签）声明，InstallPackageHelper 直接报
 * INSTALL_FAILED_DUPLICATE_PERMISSION(-112)。
 * 处理：照系统对 "android" 拥有的权限的做法，丢掉新包里冲突的那条声明，继续安装；
 * 原拥有者（便签）保持不变。
 */
final class XiaoAiInstallHook {
    private XiaoAiInstallHook() {
    }

    static void setup(ClassLoader cl) {
        try {
            Class<?> c = XposedHelpers.findClass("com.android.server.pm.InstallPackageHelper", cl);
            XposedBridge.hookAllMethods(c, "doesSignatureMatchForPermissions", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        if (param.hasThrowable() || Boolean.TRUE.equals(param.getResult())) return;
                        String owner = (String) param.args[0];
                        Object pkg = param.args[1];
                        String name = (String) XposedHelpers.callMethod(pkg, "getPackageName");
                        if (!Hook.XIAOAI_PKGS.contains(name)) return;
                        if (!Prefs.on(Prefs.XIAOAI_FIX)) return;
                        Object pm = XposedHelpers.getObjectField(param.thisObject, "mPm");
                        Object permMgr = XposedHelpers.getObjectField(pm, "mPermissionManager");
                        List<?> perms = (List<?>) XposedHelpers.callMethod(pkg, "getPermissions");
                        // 当前正在检查的是“下标最大、且现有拥有者是 owner”的那条（更大的已在前面被删掉）
                        for (int i = perms.size() - 1; i >= 0; i--) {
                            String pn = (String) XposedHelpers.callMethod(perms.get(i), "getName");
                            Object existing = XposedHelpers.callMethod(permMgr, "getPermissionTEMP", pn);
                            if (existing == null) continue;
                            String eo = (String) XposedHelpers.callMethod(existing, "getPackageName");
                            if (owner.equals(eo)) {
                                XposedHelpers.callMethod(pkg, "removePermission", i);
                                Hook.log(name + " 丢弃与 " + owner + " 冲突的权限声明 " + pn);
                                param.setResult(true);
                                return;
                            }
                        }
                        // 走到这里说明是权限组冲突：同样放行（权限组只是分组展示用）
                        Hook.log(name + " 与 " + owner + " 的权限组冲突，放行");
                        param.setResult(true);
                    } catch (Throwable t) {
                        Hook.log("安装放行处理失败 " + t);
                    }
                }
            });
            Hook.log("已挂钩 InstallPackageHelper");
        } catch (Throwable t) {
            Hook.log("安装放行挂钩失败 " + t);
        }
    }
}
