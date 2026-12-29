package com.gxgloveyoimiya.multiassistant;

import android.app.ActivityManager;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.ComponentName;
import android.content.ContentProvider;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * 米家进程，开关 Prefs.MIJIA_DEVICES。
 * 有些蓝牙设备只能由手机上的米家直接控制，小爱的云端指令到不了。这里借用米家对外的 ContentProvider 当入口，
 * 收到请求后在米家后台完成蓝牙连接和读写，不打开界面。具体设备怎么控制由插件文件决定，这里不含任何设备的信息。
 *
 * call(METHOD, 操作, extras)：
 *   操作 list：返回米家里的设备（model、name、mac）
 *   操作 connect：extras 里 model（或 mac），只连接，已连上时立即返回
 *   操作 get / set：extras 里 model（或 mac）、json（{"objects":[{siid,piid,value,type}]}）
 * 返回 Bundle：ok（boolean）、code（int）、msg（String）、data（String）
 */
final class MijiaBleHook {
    static final String AUTHORITY = "com.xiaomi.smarthome.ext_cp";
    static final String METHOD = "multiassistant";
    private static final String PROVIDER = "com.xiaomi.smarthome.framework.contentprovider.SmartHomeContentProvider";
    private static final String PLUGIN_SERVICE = "com.xiaomi.smarthome.framework.plugin.PluginService";

    /** 米家蓝牙 spec 指令编号 */
    private static final int OP_SET = 0;
    private static final int OP_GET = 2;
    private static final int OP_CONNECT = -1;       // 本模块自己的编号：只连接

    private static final Object LOCK = new Object();
    private static ClassLoader loader;
    private static Object service;      // PluginService 的本地 Binder

    /** 连上后保持一段时间，接着说下一句时不用重新登录（登录要十几秒） */
    private static final long KEEP_MS = 120_000;
    private static final int ERR_RELOGIN = -53;     // 设备认为已经登录过，断开重连即可
    private static final int MSG_A4_TIMEOUT = 569;
    private static volatile boolean connecting;     // 本模块正在连接
    private static volatile boolean started;        // 米家已经开始处理连接请求
    private static Context appContext;
    private static volatile boolean skipRead;       // 登录已成功，跳过固件版本读取
    private static final Set<String> AUTHED = ConcurrentHashMap.newKeySet();       // 已登录的设备
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static final Map<String, Runnable> DISCONNECT = new ConcurrentHashMap<>();     // 每台设备各自计时

    private MijiaBleHook() {
    }

    static void setup(ClassLoader cl) {
        loader = cl;
        Class<?> provider = XposedHelpers.findClassIfExists(PROVIDER, cl);
        if (provider == null) return;
        Prefs.init();
        try {
            XposedHelpers.findAndHookMethod(provider, "call", String.class, String.class, Bundle.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    if (!METHOD.equals(p.args[0])) return;
                    Context ctx = ((ContentProvider) p.thisObject).getContext();
                    p.setResult(handle(ctx, (String) p.args[1], (Bundle) p.args[2]));
                }
            });
            speedUp(cl);
            initSpec(cl);
        } catch (Throwable t) {
            Hook.log("米家设备控制挂钩失败 " + t);
        }
    }

    /**
     * 只在本模块自己发起的连接过程中生效，用户在米家里的操作不受影响：
     * 1. 登录成功后米家会读固件版本并联网上报，后台联网受限时要等 30 秒。读取失败时米家照样算连接成功，所以让它直接失败。
     * 2. 登录前等设备的一个可选回应，等不到要 5 秒才继续，缩短这个等待。
     */
    private static void speedUp(ClassLoader cl) throws Exception {
        Class<?> core = XposedHelpers.findClass("com.xiaomi.smarthome.core.server.CoreApiStub", cl);
        Class<?> resp = XposedHelpers.findClass("com.xiaomi.smarthome.core.server.internal.bluetooth.security.ISecureConnectResponse", cl);
        XposedBridge.hookAllMethods(core, "bleStandardAuthConnect", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                if (!connecting) return;
                started = true;
                if (p.args.length != 3 || p.args[2] == null) return;
                Object orig = p.args[2];
                p.args[2] = Proxy.newProxyInstance(loader, new Class<?>[]{resp}, (o, m, a) -> {
                    if ("onAuthResponse".equals(m.getName())) skipRead = Integer.valueOf(0).equals(a[0]);
                    if ("onLastResponse".equals(m.getName())) skipRead = false;
                    try {
                        return m.invoke(orig, a);
                    } catch (java.lang.reflect.InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
            }
        });
        XposedHelpers.findAndHookMethod(BluetoothGatt.class, "readCharacteristic", BluetoothGattCharacteristic.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                if (connecting && skipRead) p.setResult(false);
            }
        });
        XposedHelpers.findAndHookMethod(Handler.class, "sendEmptyMessageDelayed", int.class, long.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                if (connecting && (Integer) p.args[0] == MSG_A4_TIMEOUT && (Long) p.args[1] == 5000L) p.args[1] = 1500L;
            }
        });
    }

    /**
     * 米家的蓝牙指令管理器只在打开设备页面时初始化，没初始化时会悄悄丢掉指令。
     * 发指令前发现没初始化就补上。类名和方法名被混淆，从没混淆的内部类 SpecReceiver 找到外部类，再按参数类型认方法。
     */
    private static void initSpec(ClassLoader cl) throws Exception {
        Class<?> receiver = XposedHelpers.findClass("com.miot.spec.SpecManager$SpecReceiver", cl);
        Class<?> manager = null;
        for (Field f : receiver.getDeclaredFields()) {
            if (f.getType().getName().startsWith("com.miot.spec.")) manager = f.getType();
        }
        if (manager == null) throw new NoSuchFieldException("SpecManager");
        Field context = null;
        for (Field f : manager.getDeclaredFields()) {
            if (f.getType() == Context.class && Modifier.isStatic(f.getModifiers())) context = f;
        }
        Method init = null;
        for (Method m : manager.getDeclaredMethods()) {
            Class<?>[] t = m.getParameterTypes();
            if (t.length == 3 && t[0] == Context.class && t[1] == String.class) init = m;
        }
        if (context == null || init == null) throw new NoSuchMethodException("SpecManager.init");
        context.setAccessible(true);
        init.setAccessible(true);
        Field ctxField = context;
        Method initMethod = init;
        XC_MethodHook hook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) throws Throwable {
                if (appContext != null && ctxField.get(null) == null) initMethod.invoke(p.thisObject, appContext, null, null);
            }
        };
        int n = 0;
        for (Method m : manager.getDeclaredMethods()) {     // 发送指令：(mac, 数据包)
            Class<?>[] t = m.getParameterTypes();
            if (!Modifier.isStatic(m.getModifiers()) && t.length == 2 && t[0] == String.class && !t[1].isPrimitive()) {
                XposedBridge.hookMethod(m, hook);
                n++;
            }
        }
        if (n == 0) throw new NoSuchMethodException("SpecManager.send");
    }

    private static Bundle handle(Context ctx, String op, Bundle extras) {
        if (!Prefs.on(Prefs.MIJIA_DEVICES)) return result(false, -1, "开关未开启", null);
        if (!allowed(ctx, Binder.getCallingUid())) return result(false, -2, "调用方不允许", null);
        long id = Binder.clearCallingIdentity();
        appContext = ctx.getApplicationContext();
        try {
            synchronized (LOCK) {       // 同一时间只处理一条，避免蓝牙连接互相打断
                if ("list".equals(op)) return list(ctx);
                if (extras == null) return result(false, -3, "缺少参数", null);
                if ("connect".equals(op)) return operate(ctx, OP_CONNECT, extras);
                if ("get".equals(op)) return operate(ctx, OP_GET, extras);
                if ("set".equals(op)) return operate(ctx, OP_SET, extras);
                return result(false, -3, "未知操作 " + op, null);
            }
        } catch (Throwable t) {
            Hook.log("米家设备控制出错 " + t);
            return result(false, -4, String.valueOf(t), null);
        } finally {
            Binder.restoreCallingIdentity(id);
        }
    }

    /** 只接受 root（调试用）和小爱 */
    private static boolean allowed(Context ctx, int uid) {
        if (uid == 0) return true;
        String[] pkgs = ctx.getPackageManager().getPackagesForUid(uid);
        return pkgs != null && Arrays.asList(pkgs).contains(Hook.XIAOAI);
    }

    private static Bundle list(Context ctx) throws Exception {
        JSONArray out = new JSONArray();
        for (Object d : devices(ctx)) {
            String[] f = describe(d);
            if (f[0] != null) out.put(new JSONObject().put("model", f[0]).put("mac", f[1]).put("name", f[2]));
        }
        return result(true, 0, "", out.toString());
    }

    private static Bundle operate(Context ctx, int opcode, Bundle extras) throws Exception {
        String json = extras.getString("json");
        String mac = extras.getString("mac");
        String model = extras.getString("model");
        if ((json == null && opcode != OP_CONNECT) || (mac == null && model == null)) return result(false, -3, "缺少参数", null);
        if (mac == null) {
            for (Object d : devices(ctx)) {
                String[] f = describe(d);
                if (model.equals(f[0]) && f[1] != null) {
                    mac = f[1];
                    break;
                }
            }
            if (mac == null) return result(false, -5, "米家里没有这台设备", null);
        }
        Runnable pending = DISCONNECT.remove(mac);
        if (pending != null) HANDLER.removeCallbacks(pending);      // 执行期间不要断开
        try {
            return send(ctx, mac, opcode, json);
        } finally {
            scheduleDisconnect(mac, model);
        }
    }

    private static Bundle send(Context ctx, String mac, int opcode, String json) throws Exception {
        long t0 = SystemClock.uptimeMillis();
        int c = connect(ctx, mac);
        if (c == ERR_RELOGIN) {
            Thread.sleep(1500);
            c = connect(ctx, mac);
        }
        if (c != 0) return result(false, c, "连接失败", null);
        long t1 = SystemClock.uptimeMillis();
        if (opcode == OP_CONNECT) {
            if (t1 - t0 > 500) Hook.log("米家设备控制：提前连接 " + (t1 - t0) + "ms");
            return result(true, 0, "", null);
        }
        Reply rw = new Reply();
        Object cb = proxy("com.xiaomi.router.miio.miioplugin.IPluginCallback2", rw);
        XposedHelpers.callMethod(service(ctx), "bleSpecOperation", mac, opcode, json, "", cb);
        boolean replied = rw.await(10);
        if (!replied || rw.code != 0) AUTHED.remove(mac);     // 下次重新登录
        if (!replied) return result(false, -7, "设备没有回应", null);
        Hook.log("米家设备控制：连接 " + (t1 - t0) + "ms，指令 " + (SystemClock.uptimeMillis() - t1) + "ms，结果 " + rw.code);
        return result(rw.code == 0, rw.code, rw.msg, rw.data);
    }

    private static int connect(Context ctx, String mac) throws Exception {
        if (AUTHED.contains(mac) && gattConnected(ctx, mac)) return 0;
        AUTHED.remove(mac);
        Reply r = new Reply();
        connecting = true;
        try {
            Object cb = proxy("com.xiaomi.smarthome.device.api.IBleCallback", r);
            started = false;
            // 米家刚启动、内部服务还没就绪时请求会被直接丢掉，重发到它开始处理为止
            for (int i = 0; i < 20 && !started && !r.await(0); i++) {
                XposedHelpers.callMethod(service(ctx), "bleStandardAuthConnect", mac, cb);
                if (!started) Thread.sleep(500);
            }
            if (!started && !r.await(0)) return -8;
            if (!r.await(40)) return -6;
        } finally {
            connecting = false;
            skipRead = false;
        }
        if (r.code == 0) AUTHED.add(mac);
        return r.code;
    }

    private static boolean gattConnected(Context ctx, String mac) {
        try {
            BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
            return bm.getConnectionState(bm.getAdapter().getRemoteDevice(mac.toUpperCase(java.util.Locale.ROOT)), BluetoothProfile.GATT)
                    == BluetoothProfile.STATE_CONNECTED;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void scheduleDisconnect(String mac, String model) {
        Runnable task = () -> {
            // 开了“保持蓝牙连接”就不断开；用户正开着米家时也不断开，免得打断设备页面
            ActivityManager.RunningAppProcessInfo me = new ActivityManager.RunningAppProcessInfo();
            ActivityManager.getMyMemoryState(me);
            if (keep(model)
                    || me.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) {
                scheduleDisconnect(mac, model);
                return;
            }
            DISCONNECT.remove(mac);
            AUTHED.remove(mac);
            try {
                Object bm = XposedHelpers.callStaticMethod(XposedHelpers.findClass("com.xiaomi.smarthome.bluetooth.XmBluetoothManager", loader), "getInstance");
                XposedHelpers.callMethod(bm, "disconnect", mac);
            } catch (Throwable t) {
                Hook.log("米家设备断开失败 " + t);
            }
        };
        Runnable old = DISCONNECT.put(mac, task);
        if (old != null) HANDLER.removeCallbacks(old);
        HANDLER.postDelayed(task, KEEP_MS);
    }

    /** 功能关掉或插件删除后就不再保持连接 */
    private static boolean keep(String model) {
        return model != null && Prefs.on(Prefs.MIJIA_DEVICES) && Prefs.on(Prefs.MIJIA_KEEP_CONNECTED)
                && Prefs.string(Prefs.DEVICE_PLUGINS).contains("\"" + model + "\"");
    }

    /** 米家刚启动时设备列表要过一会儿才有 */
    private static List<?> devices(Context ctx) throws Exception {
        List<?> l = null;
        for (int i = 0; i < 40; i++) {
            l = (List<?>) XposedHelpers.callMethod(service(ctx), "getDeviceList");
            if (l != null && !l.isEmpty()) return l;
            Thread.sleep(250);
        }
        throw new IllegalStateException("设备列表为空");
    }

    /** DeviceStatus 的字段名被混淆，按内容认：{model, mac, name} */
    private static String[] describe(Object d) throws IllegalAccessException {
        String model = null, mac = null, name = null;
        for (Field f : d.getClass().getDeclaredFields()) {
            if (f.getType() != String.class || Modifier.isStatic(f.getModifiers())) continue;
            f.setAccessible(true);
            String v = (String) f.get(d);
            if (v == null || v.isEmpty()) continue;
            if (mac == null && v.matches("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}")) mac = v;
            else if (model == null && v.matches("[a-z0-9_-]+\\.[a-z0-9_-]+\\.[a-z0-9_-]+") && !v.startsWith("blt.")) model = v;
            else if (name == null && v.codePoints().anyMatch(Character::isIdeographic)) name = v;
        }
        return new String[]{model, mac, name};
    }

    private static Object service(Context ctx) throws Exception {
        if (service != null) return service;
        CountDownLatch latch = new CountDownLatch(1);
        Intent i = new Intent().setComponent(new ComponentName(ctx.getPackageName(), PLUGIN_SERVICE));
        ctx.getApplicationContext().bindService(i, new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName n, IBinder b) {
                service = b;
                latch.countDown();
            }

            @Override
            public void onServiceDisconnected(ComponentName n) {
                service = null;
            }
        }, Context.BIND_AUTO_CREATE);
        if (!latch.await(8, TimeUnit.SECONDS)) throw new IllegalStateException("米家服务没有启动");
        return service;
    }

    private static Object proxy(String iface, Reply r) {
        Binder token = new Binder();
        return Proxy.newProxyInstance(loader, new Class<?>[]{XposedHelpers.findClass(iface, loader)}, (o, m, a) -> {
            switch (m.getName()) {
                case "asBinder":
                    return token;
                case "onResponse":
                    r.done((Integer) a[0], null, null);
                    return null;
                case "onRequestSuccess":
                    r.done(0, "", a[0] == null ? null : json(((Intent) a[0]).getExtras()));
                    return null;
                case "onRequestFailed":
                    r.done((Integer) a[0], (String) a[1], null);
                    return null;
                case "equals":
                    return o == a[0];
                case "hashCode":
                    return System.identityHashCode(o);
                case "toString":
                    return "MultiAssistantCallback";
                default:
                    return null;
            }
        });
    }

    /** 指令结果，形如 {"objects":[{siid,piid,value,code}]} */
    private static String json(Bundle b) {
        return b == null ? null : b.getString("key_spec_json_resp");
    }

    private static Bundle result(boolean ok, int code, String msg, String data) {
        Bundle b = new Bundle();
        b.putBoolean("ok", ok);
        b.putInt("code", code);
        b.putString("msg", msg);
        b.putString("data", data);
        return b;
    }

    private static final class Reply {
        private final CountDownLatch latch = new CountDownLatch(1);
        volatile int code = -1;
        volatile String msg, data;

        void done(int c, String m, String d) {
            if (latch.getCount() == 0) return;
            code = c;
            msg = m;
            data = d;
            latch.countDown();
        }

        boolean await(int seconds) throws InterruptedException {
            return latch.await(seconds, TimeUnit.SECONDS);
        }
    }
}
