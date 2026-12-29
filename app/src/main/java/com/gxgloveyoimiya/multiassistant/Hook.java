package com.gxgloveyoimiya.multiassistant;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.IXposedHookZygoteInit;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * 入口：按进程分发。
 *   系统框架（android）：Google 唤醒常驻；小米：小爱安装/权限、系统应用身份、语音唤醒自启动
 *   Google 应用：熄屏 Hey Google
 *   小爱 / 小爱语音唤醒：系统应用身份（客户端检查）；小爱：按设备插件控制米家设备
 *   小爱 / 小爱语音唤醒：减少上报
 *   米家：在后台通过蓝牙读写设备
 *   Google 应用 / 小爱：打开主界面时提示模块更新
 * 每个功能在自己的代码里读开关，开关关闭时不改变任何行为。
 */
public class Hook implements IXposedHookLoadPackage, IXposedHookZygoteInit {
    static final String TAG = "MultiAssistant: ";
    static final String GSA = "com.google.android.googlequicksearchbox";
    static final String XIAOAI = "com.miui.voiceassist";
    static final String HOME = "com.miui.home";
    static final String MIJIA = "com.xiaomi.smarthome";
    static final String XIAOAI_WAKE = "com.miui.voicetrigger";
    /** 模块安装包的位置 */
    static String modulePath;
    static final Set<String> XIAOAI_PKGS = new HashSet<>(Arrays.asList(XIAOAI, XIAOAI_WAKE));

    @Override
    public void initZygote(StartupParam p) {
        modulePath = p.modulePath;      // 这时主线程还没准备好，不能碰其他类
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        String pkg = lp.packageName;
        if ("android".equals(pkg)) {
            ShadowVisHook.setup(lp.classLoader);
            if (Xiaomi.isXiaomi()) {
                XiaoAiInstallHook.setup(lp.classLoader);
                XiaoAiGrantHook.setup(lp.classLoader);
                XiaoAiSystemAppHook.setup(lp.classLoader);
                XiaoAiWakeAutoStart.setup(lp.classLoader);
                XiaoAiScreenContentHook.setup(lp.classLoader);
            }
        } else if (GSA.equals(pkg)) {
            GoogleScreenOffHook.setup(lp);
            UpdatePrompt.setup();
        } else if (HOME.equals(pkg)) {
            if (Xiaomi.isXiaomi()) CornerGestureHook.setupHome(lp.classLoader);
        } else if (MIJIA.equals(pkg)) {
            // 米家有多个进程，入口 ContentProvider 只在主进程
            if (MIJIA.equals(lp.processName)) MijiaBleHook.setup(lp.classLoader);
        } else if (XIAOAI_PKGS.contains(pkg)) {
            XiaoAiAppHook.setup(lp.classLoader);
            XiaoAiPrivacyHook.setup(lp.classLoader);
            if (XIAOAI.equals(pkg)) {
                XiaoAiDeviceHook.setup(lp.classLoader, XIAOAI.equals(lp.processName));
                UpdatePrompt.setup();
            }
        }
    }

    static void log(String s) {
        XposedBridge.log(TAG + s);
    }
}
