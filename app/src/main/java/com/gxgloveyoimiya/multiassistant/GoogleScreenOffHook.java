package com.gxgloveyoimiya.multiassistant;

import android.content.Intent;
import android.view.Display;

import java.util.HashSet;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * 熄屏 Hey Google（原 Hey Google Fix），开关 Prefs.GOOGLE_SCREEN_OFF，Google 应用重启后生效。
 * 只在 Google 应用（com.google.android.googlequicksearchbox）的进程里生效。
 * 让 Google 应用看到的状态永远是“屏幕亮着、手机已解锁”，系统和其他应用看到的仍是真实状态。
 * 改的全是 Android 公开接口（不依赖 Google 应用内部被混淆的类名）：
 *   PowerManager.isInteractive / isScreenOn → true
 *   Display.getState（主屏）→ STATE_ON
 *   KeyguardManager.isKeyguardLocked / isDeviceLocked / inKeyguardRestrictedInputMode → false
 *   KeyguardManager.addKeyguardLockedStateListener → 不注册（不让它收到“已上锁”回调）
 *   发给它的 ACTION_SCREEN_OFF 广播 → 改成一个无意义的动作，相当于没收到
 * Google 应用是否还用别的途径判断屏幕状态：未核实（需要实测）。
 * 不联网、不写文件，只往 LSPosed 日志里写诊断信息。
 */
final class GoogleScreenOffHook {
    private static final String TAG = Hook.TAG;
    private static final Set<String> logged = new HashSet<>();
    private static String proc = "?";

    /** 每个接口在每个进程里只记一次“被调用过”，便于判断 Google 应用实际用了哪些途径 */
    private static void once(String what) {
        synchronized (logged) {
            if (!logged.add(what)) return;
        }
        XposedBridge.log(TAG + "[" + proc + "] 首次拦截 " + what);
    }

    private static XC_MethodHook constant(final String name, final Object value) {
        return new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                once(name);
                p.setResult(value);
            }
        };
    }

    static void setup(XC_LoadPackage.LoadPackageParam lp) {
        if (!Prefs.on(Prefs.GOOGLE_SCREEN_OFF)) return;
        proc = lp.processName;
        // 只在负责监听唤醒词的 :interactor 进程里伪装状态；
        // 显示 Gemini 的 :search 等进程看到真实锁屏状态，才会按“显示在锁屏上”的流程弹出
        if (proc == null || !proc.endsWith(":interactor")) return;
        XposedBridge.log(TAG + "已加载到进程 " + proc + "（伪装亮屏+已解锁）");

        try {
            XposedBridge.hookAllMethods(android.os.PowerManager.class, "isInteractive", constant("PowerManager.isInteractive", true));
            XposedBridge.hookAllMethods(android.os.PowerManager.class, "isScreenOn", constant("PowerManager.isScreenOn", true));
        } catch (Throwable t) { XposedBridge.log(t); }

        try {
            XposedBridge.hookAllMethods(Display.class, "getState", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (((Display) p.thisObject).getDisplayId() != Display.DEFAULT_DISPLAY) return;
                    once("Display.getState");
                    p.setResult(Display.STATE_ON);
                }
            });
        } catch (Throwable t) { XposedBridge.log(t); }

        try {
            Class<?> km = android.app.KeyguardManager.class;
            XposedBridge.hookAllMethods(km, "isKeyguardLocked", constant("KeyguardManager.isKeyguardLocked", false));
            XposedBridge.hookAllMethods(km, "isDeviceLocked", constant("KeyguardManager.isDeviceLocked", false));
            XposedBridge.hookAllMethods(km, "inKeyguardRestrictedInputMode", constant("KeyguardManager.inKeyguardRestrictedInputMode", false));
            XposedBridge.hookAllMethods(km, "addKeyguardLockedStateListener", constant("KeyguardManager.addKeyguardLockedStateListener", null));
        } catch (Throwable t) { XposedBridge.log(t); }

        // 因为它以为已解锁，会按普通方式启动 Gemini 界面，结果被挡在锁屏后面、屏幕也不亮。
        // 这里给语音助手相关的界面加上“可显示在锁屏上 + 打开时点亮屏幕”（Activity 公开接口）。
        // 只匹配类名含 floaty / assistant / robin / voice 的界面，其余界面不动。
        try {
            XposedHelpers.findAndHookMethod(android.app.Activity.class, "onCreate", android.os.Bundle.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    android.app.Activity a = (android.app.Activity) p.thisObject;
                    String n = a.getClass().getName().toLowerCase();
                    if (!(n.contains("floaty") || n.contains("assistant") || n.contains("robin") || n.contains("voice"))) return;
                    a.setShowWhenLocked(true);
                    a.setTurnScreenOn(true);
                    XposedBridge.log(TAG + "[" + proc + "] 允许显示在锁屏上并点亮屏幕: " + a.getClass().getName());
                }
            });
        } catch (Throwable t) { XposedBridge.log(t); }

        // 动态注册的广播接收器都经过 LoadedApk$ReceiverDispatcher.performReceive
        try {
            Class<?> rd = Class.forName("android.app.LoadedApk$ReceiverDispatcher", false, lp.classLoader);
            XposedBridge.hookAllMethods(rd, "performReceive", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    if (p.args.length == 0 || !(p.args[0] instanceof Intent)) return;
                    Intent i = (Intent) p.args[0];
                    if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                        i.setAction("com.gxgloveyoimiya.multiassistant.IGNORED_SCREEN_OFF");
                        once("熄屏广播（已屏蔽）");
                    }
                }
            });
        } catch (Throwable t) { XposedBridge.log(t); }
    }
}
