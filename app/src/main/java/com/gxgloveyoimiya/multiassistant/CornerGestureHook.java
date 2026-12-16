package com.gxgloveyoimiya.multiassistant;

import android.os.Bundle;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * 从底部角落滑动打开 Google（属于开关 Prefs.GOOGLE_ALWAYS_ON，重启生效）。
 *
 * 系统端：手势导航的角落滑动最终调 IVoiceInteractionManagerService.showSessionForActiveService，
 * 参数里 invocation_type = 1（AssistUtils.INVOCATION_TYPE_GESTURE）。这种调用交给 Google 的影子处理，
 * 其他方式（长按电源键等）仍打开默认语音助手。
 *
 * 小米桌面：FsGestureAssistEnableHelper 只在默认语音助手是 Google 时才启用角落手势
 * （AssistManager.isSupportGoogleAssist 比较包名），这里让它返回 true。
 */
final class CornerGestureHook {
    private CornerGestureHook() {
    }

    static final int INVOCATION_TYPE_GESTURE = 1;

    /** 系统端：这次调用是不是角落滑动唤起助手 */
    static boolean isCornerGesture(XC_MethodHook.MethodHookParam p) {
        if (!"showSessionForActiveService".equals(p.method.getName())) return false;
        if (p.args.length == 0 || !(p.args[0] instanceof Bundle)) return false;
        if (((Bundle) p.args[0]).getInt("invocation_type", -1) != INVOCATION_TYPE_GESTURE) return false;
        if (!logged) {
            logged = true;
            Hook.log("角落滑动交给 Google");
        }
        return true;
    }

    private static volatile boolean logged;

    static void setupHome(ClassLoader cl) {
        if (!Prefs.on(Prefs.GOOGLE_ALWAYS_ON)) return;
        try {
            Class<?> c = XposedHelpers.findClassIfExists("com.android.systemui.shared.recents.system.AssistManager", cl);
            if (c == null) {
                Hook.log("桌面里没有 AssistManager，角落手势未处理");
                return;
            }
            int n = XposedBridge.hookAllMethods(c, "isSupportGoogleAssist", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    p.setResult(true);
                }
            }).size();
            Hook.log("已启用桌面角落手势，挂钩数 " + n);
        } catch (Throwable t) {
            Hook.log("桌面角落手势挂钩失败 " + t);
        }
    }
}
