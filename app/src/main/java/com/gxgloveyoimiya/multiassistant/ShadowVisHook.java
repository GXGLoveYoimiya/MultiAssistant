package com.gxgloveyoimiya.multiassistant;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ServiceInfo;
import android.os.Binder;
import android.os.Handler;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Google 唤醒常驻（开关 Prefs.GOOGLE_ALWAYS_ON，系统框架，重启生效）。
 *
 * 系统只给“默认助手”建一个 VoiceInteractionManagerServiceImpl（mImpl），
 * Google 不是默认助手时它的语音服务（Hey Google 在里面监听）就被解绑。
 * 这里在默认助手不是 Google 时，另建一个 Google 专用的 Impl（影子）并保持绑定；
 * Google 调用系统语音接口时，临时把 mImpl 指向影子，调完换回。
 * 唤醒后 Google 自己弹出浮窗，不经过默认助手的界面，所以默认助手设成谁都不受影响。
 * 另外，从底部角落滑动唤起助手的请求也交给影子，打开 Google（见 CornerGestureHook）。
 */
final class ShadowVisHook {
    static final ComponentName GSA = new ComponentName("com.google.android.googlequicksearchbox",
            "com.google.android.voiceinteraction.GsaVoiceInteractionService");
    static final String PKG = "com.android.server.voiceinteraction.";

    static volatile Object shadow;

    /** 影子是跟着哪个默认助手实现建的，默认助手实现换了就重建影子 */
    private static Object shadowFor;
    static volatile int shadowUid = -1;
    static Class<?> implClass;

    static void setup(ClassLoader cl) {
        try {
            Class<?> stubClass = XposedHelpers.findClass(PKG + "VoiceInteractionManagerService$VoiceInteractionManagerServiceStub", cl);
            implClass = XposedHelpers.findClass(PKG + "VoiceInteractionManagerServiceImpl", cl);

            // 1. 默认助手实现切换完后，按需建立/拆除影子
            XposedBridge.hookAllMethods(stubClass, "switchImplementationIfNeededNoTracingLocked", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        ensureShadow(p.thisObject);
                    } catch (Throwable t) {
                        Hook.log("影子建立失败");
                        XposedBridge.log(t);
                    }
                }
            });

            // 1b. 用户解锁时再检查一次（开机后第一次解锁前不会建影子）
            Class<?> vims = XposedHelpers.findClass(PKG + "VoiceInteractionManagerService", cl);
            XC_MethodHook onUnlock = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        Object stub = XposedHelpers.getObjectField(p.thisObject, "mServiceStub");
                        synchronized (stub) {
                            ensureShadow(stub);
                        }
                    } catch (Throwable t) {
                        Hook.log("解锁后建立影子失败");
                        XposedBridge.log(t);
                    }
                }
            };
            int unlockHooks = XposedBridge.hookAllMethods(vims, "onUserUnlocking", onUnlock).size()
                    + XposedBridge.hookAllMethods(vims, "onUserUnlocked", onUnlock).size();
            Hook.log("解锁钩子数 " + unlockHooks);

            // 2. Google 调用系统语音接口时，临时把 mImpl 换成影子
            Class<?> iface = XposedHelpers.findClass("com.android.internal.app.IVoiceInteractionManagerService", cl);
            Set<String> names = new HashSet<>();
            for (Method m : iface.getMethods()) names.add(m.getName());
            XC_MethodHook swap = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) throws Throwable {
                    Object sh = shadow;
                    if (sh == null) return;
                    if (Binder.getCallingUid() != shadowUid && !CornerGestureHook.isCornerGesture(p)) return;
                    Object stub = p.thisObject;
                    synchronized (stub) {
                        Object cur = XposedHelpers.getObjectField(stub, "mImpl");
                        if (cur == sh) return;
                        XposedHelpers.setObjectField(stub, "mImpl", sh);
                        try {
                            p.setResult(XposedBridge.invokeOriginalMethod(p.method, stub, p.args));
                        } catch (InvocationTargetException e) {
                            p.setThrowable(e.getCause());
                        } finally {
                            if (XposedHelpers.getObjectField(stub, "mImpl") == sh) {
                                XposedHelpers.setObjectField(stub, "mImpl", cur);
                            }
                        }
                    }
                }
            };
            int n = 0;
            for (Method m : stubClass.getDeclaredMethods()) {
                if (!names.contains(m.getName()) || Modifier.isStatic(m.getModifiers())) continue;
                XposedBridge.hookMethod(m, swap);
                n++;
            }

            // 3. 唤醒沙盒进程的身份（录音权限归属）：默认助手没有时用影子的
            Class<?> local = XposedHelpers.findClassIfExists(PKG + "VoiceInteractionManagerService$LocalService", cl);
            if (local != null) {
                XposedBridge.hookAllMethods(local, "getHotwordDetectionServiceIdentity", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam p) {
                        Object sh = shadow;
                        if (sh == null || p.getResult() != null) return;
                        Object conn = XposedHelpers.getObjectField(sh, "mHotwordDetectionConnection");
                        if (conn != null) p.setResult(XposedHelpers.getObjectField(conn, "mIdentity"));
                    }
                });
            }
            Hook.log("Google 唤醒常驻已挂钩，接口方法 " + n + " 个");
        } catch (Throwable t) {
            Hook.log("Google 唤醒常驻挂钩失败");
            XposedBridge.log(t);
        }
    }

    static void ensureShadow(Object stub) throws Exception {
        if (!Prefs.on(Prefs.GOOGLE_ALWAYS_ON)) {
            stopShadow("开关已关闭");
            return;
        }
        int user = XposedHelpers.getIntField(stub, "mCurUser");
        Object impl = XposedHelpers.getObjectField(stub, "mImpl");
        boolean implIsGsa = impl != null && GSA.equals(XposedHelpers.getObjectField(impl, "mComponent"));
        if (implIsGsa) {
            stopShadow("默认助手就是 Google");
            return;
        }
        // 默认助手还没建好（开机未解锁等）时不抢先建，免得系统之后不再补建默认助手
        if (impl == null) return;
        Object sh = shadow;
        Context ctx = null;
        for (Field f : stub.getClass().getDeclaredFields()) {
            if (f.getType().getName().equals(PKG + "VoiceInteractionManagerService")) {
                f.setAccessible(true);
                ctx = (Context) XposedHelpers.callMethod(f.get(stub), "getContext");
                break;
            }
        }
        if (ctx == null) throw new IllegalStateException("找不到 Context");
        Handler h = (Handler) Class.forName("com.android.server.UiThread", false, stub.getClass().getClassLoader())
                .getMethod("getHandler").invoke(null);
        watchForceStop(ctx, h, stub);
        // 开机后还没解锁时，Google 读不到自己的设置，建了影子也不会开始监听“Hey Google”，
        // 而且之后不会再自己补上。所以解锁前不建，等解锁时（onUserUnlocking 钩子）再建。
        Object um = ctx.getSystemService("user");
        if (!(Boolean) XposedHelpers.callMethod(um, "isUserUnlockingOrUnlocked", user)) {
            if (sh != null) stopShadow("用户未解锁");
            Hook.log("用户 " + user + " 还没解锁，解锁后再建立 Google 常驻语音服务");
            return;
        }
        // 系统重建了默认助手（换默认助手、强制重建）时，影子也跟着重建
        if (sh != null && XposedHelpers.getIntField(sh, "mUser") == user && shadowFor == impl) return;
        stopShadow("默认助手已重建");
        shadowFor = impl;
        Object s = XposedHelpers.newInstance(implClass, ctx, h, stub, user, GSA);
        if (!XposedHelpers.getBooleanField(s, "mValid")) {
            Hook.log("Google 语音服务无效，不建影子");
            return;
        }
        XposedHelpers.callMethod(s, "startLocked");
        ServiceInfo si = (ServiceInfo) XposedHelpers.callMethod(XposedHelpers.getObjectField(s, "mInfo"), "getServiceInfo");
        shadowUid = si.applicationInfo.uid;
        shadow = s;
        Hook.log("已为 Google 建立常驻语音服务，uid=" + shadowUid + "，默认助手="
                + XposedHelpers.getObjectField(impl, "mComponent"));
        scheduleCheck(ctx, h, s, 0);
    }

    private static volatile boolean forceStopWatched;

    /**
     * Google 被强行停止（本应用的“重启 Google”按钮、系统设置里的强行停止）时，系统会断开所有绑定，
     * 只会给默认助手重新绑定，不会管影子，Hey Google 就一直不可用直到重启手机。这里收到强行停止后重建影子。
     */
    private static void watchForceStop(Context ctx, Handler h, Object stub) {
        if (forceStopWatched) return;
        forceStopWatched = true;
        android.content.IntentFilter f = new android.content.IntentFilter(android.content.Intent.ACTION_PACKAGE_RESTARTED);
        f.addDataScheme("package");
        ctx.registerReceiver(new android.content.BroadcastReceiver() {
            @Override
            public void onReceive(Context c, android.content.Intent i) {
                if (i.getData() == null || !GSA.getPackageName().equals(i.getData().getSchemeSpecificPart())) return;
                try {
                    synchronized (stub) {
                        if (shadow == null) return;
                        stopShadow("Google 被强行停止，重建");
                        shadowFor = null;
                        ensureShadow(stub);
                    }
                } catch (Throwable t) {
                    Hook.log("强行停止后重建影子失败 " + t);
                }
            }
        }, f, null, h, 0x2 /* RECEIVER_EXPORTED */);
    }

    static final String GSA_INTERACTOR = "com.google.android.googlequicksearchbox:interactor";

    /**
     * 自愈：开机时服务起得太早，Google 偶尔会绑上了却不开始监听“Hey Google”（实测，原因在 Google 内部，日志被脱敏）。
     * 影子建好 30 秒后看 Google 有没有建好唤醒沙盒（HotwordDetectionService 连接）；没有就杀掉它的 :interactor 进程，
     * 系统会因绑定而自动重启它（与手动重启效果相同）。最多重试 2 次。
     * 注意：不能用 AudioManager.getActiveRecordingConfigurations 判断，Google 的热词录音在隔离沙盒里，
     * 不在那个列表里（实测列表为空时 Google 实际在录），会误判成没在听。
     */
    private static void scheduleCheck(Context ctx, Handler h, Object forShadow, int tries) {
        h.postDelayed(() -> {
            try {
                if (shadow != forShadow || !Prefs.on(Prefs.GOOGLE_ALWAYS_ON)) return;
                if (isGoogleListening(forShadow)) {
                    if (tries > 0) Hook.log("Google 已开始监听 Hey Google（重启语音进程 " + tries + " 次后）");
                    return;
                }
                if (tries >= 2) {
                    Hook.log("Google 仍未开始监听 Hey Google，不再重试");
                    return;
                }
                int pid = findPid(ctx, GSA_INTERACTOR);
                if (pid <= 0) return;
                Hook.log("Google 未开始监听 Hey Google，重启它的语音进程");
                android.os.Process.killProcess(pid);
                scheduleCheck(ctx, h, forShadow, tries + 1);
            } catch (Throwable t) {
                Hook.log("检查 Google 监听状态失败 " + t);
            }
        }, 30000);
    }

    private static boolean isGoogleListening(Object shadowImpl) {
        return XposedHelpers.getObjectField(shadowImpl, "mHotwordDetectionConnection") != null;
    }

    private static int findPid(Context ctx, String process) {
        android.app.ActivityManager am = ctx.getSystemService(android.app.ActivityManager.class);
        List<android.app.ActivityManager.RunningAppProcessInfo> list = am.getRunningAppProcesses();
        if (list == null) return -1;
        for (android.app.ActivityManager.RunningAppProcessInfo i : list) {
            if (process.equals(i.processName)) return i.pid;
        }
        return -1;
    }

    static void stopShadow(String why) {
        Object sh = shadow;
        if (sh == null) return;
        shadow = null;
        shadowUid = -1;
        try {
            XposedHelpers.callMethod(sh, "shutdownLocked");
        } catch (Throwable t) {
            XposedBridge.log(t);
        }
        Hook.log("拆除 Google 常驻语音服务：" + why);
    }
}
