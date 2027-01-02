package com.gxgloveyoimiya.multiassistant;

import de.robv.android.xposed.XSharedPreferences;

/**
 * 模块设置。界面用 MODE_WORLD_READABLE 写，被挂钩的进程里用 XSharedPreferences 读。
 * 每项功能一个开关，功能全部默认关闭。
 */
final class Prefs {
    static final String PKG = "com.gxgloveyoimiya.multiassistant";
    static final String FILE = "settings";

    // ---- 通用（所有机型） ----
    /** Google 唤醒常驻：默认助手不是 Google 时，另外保持 Google 语音服务运行（Hey Google 照常可用）。系统框架，重启生效 */
    static final String GOOGLE_ALWAYS_ON = "google_always_on";
    /** 熄屏/锁屏也能说 Hey Google（原 Hey Google Fix）。Google 应用，重启 Google 应用后生效 */
    static final String GOOGLE_SCREEN_OFF = "google_screen_off";

    // ---- 小米专属 ----
    /** 修复超级小爱：允许安装并授予系统权限、系统应用身份（电源键等唤醒设置）、开机自动启动语音唤醒、识屏与画圈权限。系统框架+小爱进程，重启生效 */
    static final String XIAOAI_FIX = "xiaoai_fix";
    /**
     * 小爱与其他唤醒词共用麦克风：不是 Xposed 功能，由 KernelSU/Magisk 模块在开机时覆盖音频配置
     * （concurrent_capture=true）。这里只存界面状态，真正的开关是 /data/adb/multiassistant/mic_share_off 文件（存在即关闭）。
     */
    static final String XIAOAI_MIC_SHARE = "xiaoai_mic_share";

    /** 拦掉小爱与功能无关的统计、日志、广告上报，以及通话频率上传。小爱进程，重启小爱后完全生效 */
    static final String XIAOAI_PRIVACY = "xiaoai_privacy";
    /** 不把联系人上传到小米服务器（可能影响按名字打电话）。小爱进程 */
    static final String XIAOAI_NO_CONTACTS = "xiaoai_no_contacts";

    /** 对小爱说“打开软件”加名字时，直接打开手机里同名的应用（含自己装的、商店里没有的）。小爱进程 */
    static final String XIAOAI_OPEN_APPS = "xiaoai_open_apps";

    /** 用小爱控制只能由米家蓝牙控制的设备，具体设备由插件文件描述。米家+小爱进程 */
    static final String MIJIA_DEVICES = "mijia_devices";
    /** 控制过的米家设备一直保持蓝牙连接 */
    static final String MIJIA_KEEP_CONNECTED = "mijia_keep_connected";
    /** 已导入的设备插件，JSON 数组 */
    static final String DEVICE_PLUGINS = "device_plugins";

    /** 打开小爱或 Google 应用主界面时检查模块更新。唯一默认开启的开关 */
    static final String AUTO_UPDATE = "auto_update";

    private static XSharedPreferences xsp;
    private static long lastCheck;

    private Prefs() {
    }

    private static synchronized XSharedPreferences get() {
        if (xsp == null) xsp = new XSharedPreferences(PKG, FILE);
        long now = android.os.SystemClock.uptimeMillis();
        if (now - lastCheck > 500) {          // 最多半秒检查一次文件变化
            lastCheck = now;
            if (xsp.hasFileChanged()) xsp.reload();
        }
        return xsp;
    }

    /** 进程启动时就建好：要用到模块安装包的位置，等模块更新后再建会找不到旧安装包，读不到设置 */
    static void init() {
        try {
            get();
        } catch (Throwable ignored) {
        }
    }

    static String string(String key) {
        try {
            return get().getString(key, "");
        } catch (Throwable t) {
            return "";
        }
    }

    static boolean on(String key) {
        return on(key, false);
    }

    static boolean on(String key, boolean def) {
        try {
            return get().getBoolean(key, def);
        } catch (Throwable t) {
            return def;
        }
    }
}
