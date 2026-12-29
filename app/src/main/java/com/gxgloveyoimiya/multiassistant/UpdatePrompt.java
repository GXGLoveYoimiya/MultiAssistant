package com.gxgloveyoimiya.multiassistant;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

/**
 * 小爱和 Google 应用进程，开关 Prefs.AUTO_UPDATE（设置页，默认开启）。
 * 打开主界面时查 GitHub 上有没有新版本，有就在界面上弹窗，可以直接打开下载页。
 * 语音唤醒弹出的浮窗不算主界面，不在那里弹，免得打断说话。
 */
final class UpdatePrompt {
    /** 主界面：Google 应用首页、全屏的 Gemini、小爱首页 */
    private static final List<String> MAIN_PAGES = Arrays.asList(
            "com.google.android.apps.search.googleapp.activity.GoogleAppActivity",
            "com.google.android.apps.search.assistant.surfaces.voice.robin.main.MainActivity",
            "com.xiaomi.voiceassistant.TabHostMainActivity");
    /** 同一个进程里查过后，隔这么久再查；没查成的下次打开时重试 */
    private static final long INTERVAL_MS = 12 * 3600_000L;
    private static final long SHOW_DELAY_MS = 1000;

    static String modulePath;

    // 以下除 running、checkedAt 外都只在主线程用
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static WeakReference<Activity> page = new WeakReference<>(null);
    private static volatile UpdateCheck.Release pending;       // 查到、用户还没看过的新版本
    private static volatile boolean running;
    private static volatile long checkedAt;
    private static AlertDialog showing;
    private static Activity showingOn;

    private UpdatePrompt() {
    }

    static void setup() {
        Prefs.init();
        try {
            XposedHelpers.findAndHookMethod(Activity.class, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    Activity a = (Activity) p.thisObject;
                    if (MAIN_PAGES.contains(a.getClass().getName())) onOpened(a);
                }
            });
            XposedHelpers.findAndHookMethod(Activity.class, "onPause", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    Activity a = (Activity) p.thisObject;
                    if (page.get() == a) page = new WeakReference<>(null);
                }
            });
            XposedHelpers.findAndHookMethod(Activity.class, "onDestroy", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    // 界面没了弹窗也要收起，留到下次打开时再弹
                    if (showing == null || showingOn != p.thisObject) return;
                    try {
                        showing.dismiss();
                    } catch (Throwable ignored) {
                    }
                    showing = null;
                    showingOn = null;
                }
            });
        } catch (Throwable t) {
            Hook.log("更新提示挂钩失败 " + t);
        }
    }

    private static void onOpened(Activity a) {
        page = new WeakReference<>(a);
        if (!Prefs.on(Prefs.AUTO_UPDATE, true)) return;
        if (pending != null) {
            MAIN.postDelayed(UpdatePrompt::show, SHOW_DELAY_MS);
            return;
        }
        if (running || checkedAt != 0 && SystemClock.elapsedRealtime() - checkedAt < INTERVAL_MS) return;
        running = true;
        Context app = a.getApplicationContext();
        Thread t = new Thread(() -> {
            try {
                check(app);
            } catch (Throwable e) {
                Hook.log("检查更新失败 " + e);
            } finally {
                running = false;
            }
        }, "MultiAssistant-update");
        t.setDaemon(true);
        t.start();
    }

    private static void check(Context app) {
        // 模块刚更新过、本进程还在用旧版时，安装包已经不在原来的位置，不用再提示
        if (!new File(modulePath).exists()) return;
        String current = module(app).versionName;
        UpdateCheck.Release r = UpdateCheck.INSTANCE.fetchLatest();
        checkedAt = SystemClock.elapsedRealtime();
        boolean newer = UpdateCheck.INSTANCE.compare(r.getVersion(), current) > 0;
        Hook.log("检查更新：当前 " + current + "，最新 " + r.getVersion());
        if (!newer) return;
        pending = r;
        MAIN.postDelayed(UpdatePrompt::show, SHOW_DELAY_MS);
    }

    private static PackageInfo module(Context c) {
        PackageInfo pi = c.getPackageManager().getPackageArchiveInfo(modulePath, 0);
        if (pi == null) throw new IllegalStateException("读不到模块安装包");
        return pi;
    }

    /** 文字取自模块自己的词条，跟随所在应用的语言 */
    @SuppressWarnings("deprecation")
    private static Resources resources(Context c, PackageInfo pi) throws Exception {
        ApplicationInfo ai = pi.applicationInfo;
        ai.sourceDir = ai.publicSourceDir = modulePath;
        Resources r = c.getPackageManager().getResourcesForApplication(ai);
        r.updateConfiguration(c.getResources().getConfiguration(), c.getResources().getDisplayMetrics());
        return r;
    }

    private static void show() {
        UpdateCheck.Release r = pending;
        Activity a = page.get();
        if (r == null || a == null || a.isFinishing() || a.isDestroyed() || showing != null) return;
        try {
            PackageInfo pi = module(a);
            Resources res = resources(a, pi);
            Configuration conf = a.getResources().getConfiguration();
            boolean night = (conf.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            Locale locale = conf.getLocales().get(0);
            String text = res.getString(R.string.update_text, pi.versionName);
            String notes = UpdateCheck.INSTANCE.notes(r.getBody(), locale);
            AlertDialog d = new AlertDialog.Builder(a, night ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                    : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                    // 弹在别的应用里，标题要写明是哪个模块的更新
                    .setTitle(res.getString(R.string.app_name) + " · " + res.getString(R.string.update_title, r.getVersion()))
                    .setMessage(notes.isEmpty() ? text : text + "\n\n" + notes)
                    .setPositiveButton(res.getString(R.string.update_download), (x, w) -> {
                        pending = null;
                        try {
                            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(r.getUrl())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                        } catch (Throwable e) {
                            Hook.log("打开下载页失败 " + e);
                        }
                    })
                    .setNegativeButton(res.getString(R.string.update_later), (x, w) -> pending = null)
                    .setOnCancelListener(x -> pending = null)
                    .create();
            d.setCanceledOnTouchOutside(false);
            d.setOnDismissListener(x -> {
                showing = null;
                showingOn = null;
            });
            showing = d;
            showingOn = a;
            d.show();
        } catch (Throwable t) {
            showing = null;
            showingOn = null;
            Hook.log("弹出更新提示失败 " + t);
        }
    }
}
