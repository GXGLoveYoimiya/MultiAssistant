package com.gxgloveyoimiya.multiassistant;

/** 机型判断：小米专属功能只在小米系统（MIUI / HyperOS）上挂钩、在界面上显示 */
final class Xiaomi {
    private Xiaomi() {
    }

    static boolean isXiaomi() {
        String v = prop("ro.miui.ui.version.code");
        if (v != null && !v.isEmpty()) return true;
        v = prop("ro.mi.os.version.code");
        return v != null && !v.isEmpty();
    }

    private static String prop(String key) {
        try {
            Class<?> c = Class.forName("android.os.SystemProperties");
            return (String) c.getMethod("get", String.class).invoke(null, key);
        } catch (Throwable t) {
            return null;
        }
    }
}
