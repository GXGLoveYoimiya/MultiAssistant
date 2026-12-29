package com.gxgloveyoimiya.multiassistant;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.os.Binder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.Settings;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * 小米专属，开关 Prefs.XIAOAI_FIX（重启生效）。
 *
 * 小爱语音唤醒（com.miui.voicetrigger）从商店装上后，MIUI“自启动”权限（MIUIOP 10008）默认是 ignore。
 * 开机后小爱去拉起它时被拦，结果重启后说“小爱同学”没反应。
 * 这里在开机完成时把它的自启动设为允许（等同于在“自启动管理”里打开）。
 * 关掉开关不会把权限改回去；需要的话可以在系统的自启动管理里手动关。
 *
 * 另外，小爱是在自己的语音助手服务（AssistInteractionService，只有它是系统默认助手时才会运行）
 * 里注册保活、拉起语音唤醒的。默认助手换成别的应用后没人拉起它，所以开机解锁后由系统直接以前台服务启动一次。
 *
 * 语音唤醒运行中也会被系统清掉（实测因内存紧张被杀后再没人拉起，“小爱同学”从此没反应，直到重启手机），
 * 所以进程结束后由系统重新启动它。用户自己强行停止的、在小爱里关掉语音唤醒的，不拉起。
 */
final class XiaoAiWakeAutoStart {
    static final int OP_AUTO_START = 10008;
    /** finishBooting 会被调用两次（实测），只处理第一次 */
    private static volatile boolean done;

    private static final long RETRY_MIN = 5_000, RETRY_MAX = 600_000;
    private static volatile Context context;
    private static volatile Handler handler;
    private static volatile long startedAt;
    private static volatile long retryDelay = RETRY_MIN;

    private XiaoAiWakeAutoStart() {
    }

    static void setup(ClassLoader cl) {
        try {
            Class<?> ams = XposedHelpers.findClass("com.android.server.am.ActivityManagerService", cl);
            XposedBridge.hookAllMethods(ams, "finishBooting", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (done || !Prefs.on(Prefs.XIAOAI_FIX)) return;
                    done = true;
                    try {
                        Context ctx = (Context) XposedHelpers.getObjectField(p.thisObject, "mContext");
                        allow(ctx, Hook.XIAOAI_WAKE);
                        startAfterUnlock(ctx);
                    } catch (Throwable t) {
                        Hook.log("设置小爱语音唤醒自启动失败 " + t);
                    }
                }
            });
            XposedBridge.hookAllMethods(ams, "handleAppDiedLocked", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    // 这里持有系统的锁，只判断进程名，其余放到主线程做
                    Handler h = handler;
                    if (h == null || p.args.length == 0 || p.args[0] == null) return;
                    try {
                        if (Hook.XIAOAI_WAKE.equals(XposedHelpers.getObjectField(p.args[0], "processName"))) {
                            h.post(XiaoAiWakeAutoStart::onWakeDied);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
            Hook.log("已挂钩开机完成（小爱语音唤醒自启动）");
        } catch (Throwable t) {
            Hook.log("小爱语音唤醒自启动挂钩失败 " + t);
        }
    }

    private static void startAfterUnlock(Context ctx) {
        Handler h = new Handler(Looper.getMainLooper());
        Object um = ctx.getSystemService("user");
        boolean unlocked = false;
        try {
            unlocked = (Boolean) XposedHelpers.callMethod(um, "isUserUnlocked", 0);
        } catch (Throwable ignored) {
        }
        if (unlocked) {
            h.postDelayed(() -> startWake(ctx), 3000);
            return;
        }
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                try {
                    ctx.unregisterReceiver(this);
                } catch (Throwable ignored) {
                }
                h.postDelayed(() -> startWake(ctx), 3000);
            }
        };
        ctx.registerReceiver(r, new IntentFilter(Intent.ACTION_USER_UNLOCKED), null, h, 0x2 /* RECEIVER_EXPORTED */);
        Hook.log("等待解锁后启动小爱语音唤醒");
    }

    private static final Runnable RESTART = () -> {
        Context ctx = context;
        try {
            if (Settings.Global.getInt(ctx.getContentResolver(), "voice_trigger_enabled", 1) == 0) return;
            ApplicationInfo ai = ctx.getPackageManager().getApplicationInfo(Hook.XIAOAI_WAKE, 0);
            if (!ai.enabled || (ai.flags & ApplicationInfo.FLAG_STOPPED) != 0) return;
            if (ShadowVisHook.findPid(ctx, Hook.XIAOAI_WAKE) > 0) return;
            startWake(ctx);
        } catch (Throwable t) {
            Hook.log("重新启动小爱语音唤醒失败 " + t);
        }
    };

    /** 启动后很快又没了就逐次加长间隔，避免反复拉起 */
    private static void onWakeDied() {
        if (!Prefs.on(Prefs.XIAOAI_FIX)) return;
        boolean quick = SystemClock.elapsedRealtime() - startedAt < 60_000;
        retryDelay = quick ? Math.min(retryDelay * 2, RETRY_MAX) : RETRY_MIN;
        Hook.log("小爱语音唤醒已退出，" + retryDelay / 1000 + " 秒后重新启动");
        handler.removeCallbacks(RESTART);
        handler.postDelayed(RESTART, retryDelay);
    }

    private static void startWake(Context ctx) {
        if (!Prefs.on(Prefs.XIAOAI_FIX)) return;
        context = ctx;
        if (handler == null) handler = new Handler(Looper.getMainLooper());
        startedAt = SystemClock.elapsedRealtime();
        long id = Binder.clearCallingIdentity();
        try {
            ctx.getPackageManager().getPackageUid(Hook.XIAOAI_WAKE, 0);
            Intent i = new Intent().setComponent(new ComponentName(Hook.XIAOAI_WAKE, Hook.XIAOAI_WAKE + ".VoiceTriggerService"));
            XposedHelpers.callMethod(ctx, "startForegroundServiceAsUser", i, XposedHelpers.getStaticObjectField(UserHandle.class, "SYSTEM"));
            Hook.log("已启动小爱语音唤醒");
        } catch (Throwable t) {
            Hook.log("启动小爱语音唤醒失败 " + t);
        } finally {
            Binder.restoreCallingIdentity(id);
        }
    }

    private static void allow(Context ctx, String pkg) throws Exception {
        int uid;
        try {
            uid = ctx.getPackageManager().getPackageUid(pkg, 0);
        } catch (Exception e) {
            Hook.log(pkg + " 未安装，跳过自启动设置");
            return;
        }
        Object aom = ctx.getSystemService(Context.APP_OPS_SERVICE);
        // 直接调服务端（客户端的 setMode 会校验操作码范围，MIUI 自有的 10008 不在 AOSP 范围内）
        Object service = XposedHelpers.getObjectField(aom, "mService");
        XposedHelpers.callMethod(service, "setMode", OP_AUTO_START, uid, pkg, 0 /* MODE_ALLOWED */);
        Hook.log("已允许 " + pkg + " 自启动（uid " + uid + "）");
    }
}
