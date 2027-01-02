package com.gxgloveyoimiya.multiassistant;

import android.app.Application;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

/**
 * 小爱进程，开关 Prefs.MIJIA_DEVICES（设备控制）、XIAOAI_OPEN_APPS（按名字打开应用）、XIAOAI_FIX（去掉多余的浏览器检查）。
 * 小爱服务器发来的每条指令都是一段 JSON，由 APIUtils.readInstruction(String) 解析。这里先看语音识别结果，
 * 与设备插件里的说法匹配时，让米家在后台控制设备（见 MijiaBleHook），并把同一轮对话里服务器的“暂不支持”换成插件的回答。
 * 服务器的语音是直接发来的音频，改文字没用，所以跳过它，改让小爱念插件的回答；执行失败时再念一次原因。
 * 没有匹配的话不做任何改动。
 */
final class XiaoAiDeviceHook {
    private static final Uri MIJIA_URI = Uri.parse("content://" + MijiaBleHook.AUTHORITY);
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();

    private static ClassLoader loader;
    private static List<DevicePlugin> plugins;
    private static String pluginsJson;

    /** 保持连接：每分钟检查一次；连不上（比如人不在家）时逐次放慢，最慢十分钟一次 */
    private static final long KEEP_CHECK_S = 60, KEEP_CHECK_MAX_S = 600;
    private static final ScheduledExecutorService KEEPER = Executors.newSingleThreadScheduledExecutor();
    private static volatile boolean connected;

    /** 一轮对话。连续对话时，上一轮的回答还没到，下一轮的聆听就已经开始，所以要分开记 */
    private static final class Turn {
        String text = "";
        boolean decided, spoken, aboutDevice;
        /** 由模块接手时要说的话；null 表示交给服务器 */
        String reply;
    }

    /** 说完一句后，这段时间内可以省掉设备名接着说 */
    private static final long FOLLOW_UP_MS = 60_000;
    private static DevicePlugin.Match last;
    private static long lastTime;

    /** 只表示对话进度、不会执行动作的指令，由插件处理的对话里也照常放行 */
    private static final List<String> PASS_NAMESPACES = Arrays.asList("Nlp", "Dialog", "General", "Offline", "SpeechRecognizer");

    private static final int MAX_TURNS = 20;
    private static final Map<String, Turn> TURNS = new LinkedHashMap<String, Turn>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Turn> eldest) {
            return size() > MAX_TURNS;
        }
    };

    private XiaoAiDeviceHook() {
    }

    static void setup(ClassLoader cl, boolean mainProcess) {
        loader = cl;
        Prefs.init();
        try {
            Class<?> api = XposedHelpers.findClassIfExists("com.xiaomi.ai.api.common.APIUtils", cl);
            if (api == null) return;
            XposedHelpers.findAndHookMethod(api, "readInstruction", String.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    if (p.args[0] == null) return;
                    try {
                        String changed = onInstruction((String) p.args[0]);
                        if (changed != null) p.args[0] = changed;
                    } catch (Throwable t) {
                        Hook.log("小爱设备控制出错 " + t);
                    }
                }
            });
        } catch (Throwable t) {
            Hook.log("小爱设备控制挂钩失败 " + t);
            return;
        }
        if (mainProcess) KEEPER.schedule(() -> keepConnected(KEEP_CHECK_S), 3, TimeUnit.SECONDS);
    }

    /** 返回改写后的指令；不需要改时返回 null */
    private static synchronized String onInstruction(String json) throws JSONException {
        if (!json.contains("\"header\"")) return null;
        JSONObject o = new JSONObject(json);
        JSONObject header = o.optJSONObject("header");
        JSONObject payload = o.optJSONObject("payload");
        if (header == null) return null;
        String name = header.optString("namespace") + "." + header.optString("name"), id = header.optString("dialog_id");

        if ("SpeechRecognizer.RecognizeResult".equals(name)) {
            if (payload == null || !(Prefs.on(Prefs.MIJIA_DEVICES) || Prefs.on(Prefs.XIAOAI_OPEN_APPS))) return null;
            Turn turn = TURNS.get(id);
            if (turn == null) {
                TURNS.put(id, turn = new Turn());
                if (!connected) KEEPER.execute(XiaoAiDeviceHook::connectAll);     // 刚开始听就先连，不等说完
            }
            if (turn.decided) return null;
            JSONArray results = payload.optJSONArray("results");
            turn.text = results == null || results.length() == 0 ? "" : results.getJSONObject(0).optString("text");
            if (payload.optBoolean("is_final")) decide(turn);
            return null;
        }
        Turn turn = TURNS.get(id);
        boolean fixed = "Launcher.LaunchApp".equals(name) && Prefs.on(Prefs.XIAOAI_FIX)
                && XiaoAiLaunch.fixBrowser(app(), header, payload);
        if (turn == null) return fixed ? o.toString() : null;
        // 识别结果不一定带 is_final，服务器开始回答就说明识别已经结束
        if (name.startsWith("Nlp.") || name.startsWith("Template.") || name.startsWith("SpeechSynthesizer.")) decide(turn);
        if (turn.reply == null) {
            // 说的是插件里的设备，但没有听懂：保留服务器的回答，不让它误开应用（比如浏览器）
            if (!turn.aboutDevice || !"Launcher.LaunchApp".equals(name)) return fixed ? o.toString() : null;
            header.put("name", "Ignored");
            return o.toString();
        }
        switch (name) {
            case "Template.Toast":
                if (payload == null) return null;
                payload.put("text", turn.reply);
                return o.toString();
            case "SpeechSynthesizer.Speak":
                if (payload == null) return null;
                // 文字留空，小爱会直接跳过这一步；有文字时它会先停掉所有播放，把 speak() 念的回答掐断
                payload.put("text", "").put("text_only", true).remove("url");
                speakReply(turn);
                return o.toString();
            case "Dialog.Finish":       // 服务器没有给出语音回答时，在这里补上
                speakReply(turn);
                return null;
            case "Template.Query":
            case "Template.ResultOperationInfo":
            case "Template.SetDisplayProperty":
            case "SpeechSynthesizer.FinishSpeakStream":
                return null;
            default:
                if (PASS_NAMESPACES.contains(header.optString("namespace"))) return null;
                // 服务器可能把这句话理解成别的意思，带上打开应用、播放语音等动作。换成小爱不认识的名字，让它不执行
                header.put("name", "Ignored");
                return o.toString();
        }
    }

    private static void speakReply(Turn turn) {
        if (turn.spoken) return;
        turn.spoken = true;
        speak(turn.reply);
    }

    private static void decide(Turn turn) {
        if (turn.decided) return;
        turn.decided = true;
        if (turn.text.isEmpty()) return;        // 连续对话时没说话的一轮
        if (Prefs.on(Prefs.XIAOAI_OPEN_APPS) && (turn.reply = XiaoAiLaunch.openByName(app(), turn.text)) != null) {
            last = null;
            return;
        }
        if (!Prefs.on(Prefs.MIJIA_DEVICES)) return;
        List<DevicePlugin> all = plugins();
        DevicePlugin.Match m = DevicePlugin.match(all, turn.text);
        long now = SystemClock.elapsedRealtime();
        if (last != null && (!all.contains(last.plugin) || now - lastTime >= FOLLOW_UP_MS)) last = null;
        if (m == null && last != null) m = DevicePlugin.matchFollowUp(last, turn.text);
        if (m == null) m = DevicePlugin.matchWords(all, turn.text, last);
        if (m == null) {
            for (DevicePlugin p : all) turn.aboutDevice |= p.mentions(turn.text, last);
        }
        last = m;       // 中间说了别的就不再接着算
        lastTime = now;
        if (m == null) return;
        turn.reply = m.reply;
        Hook.log("小爱设备控制：匹配到插件 " + m.plugin.model);
        DevicePlugin.Match task = m;
        WORKER.execute(() -> run(task));
    }

    /** 开了“保持蓝牙连接”时提前连好，说话时不用等连接。米家没在运行时会由系统启动 */
    private static void keepConnected(long delay) {
        connectAll();
        long next = connected || !Prefs.on(Prefs.MIJIA_KEEP_CONNECTED) ? KEEP_CHECK_S : Math.min(delay * 2, KEEP_CHECK_MAX_S);
        KEEPER.schedule(() -> keepConnected(next), next, TimeUnit.SECONDS);
    }

    private static void connectAll() {
        try {
            if (!Prefs.on(Prefs.MIJIA_DEVICES) || !Prefs.on(Prefs.MIJIA_KEEP_CONNECTED)) return;
            boolean ok = true;
            for (DevicePlugin p : plugins()) {
                Bundle in = new Bundle();
                in.putString("model", p.model);
                Bundle b = app().getContentResolver().call(MIJIA_URI, MijiaBleHook.METHOD, "connect", in);
                ok &= b != null && b.getBoolean("ok");
            }
            connected = ok;
        } catch (Throwable t) {
            connected = false;
        }
    }

    private static Application app() {
        return (Application) XposedHelpers.callStaticMethod(
                XposedHelpers.findClass("android.app.ActivityThread", null), "currentApplication");
    }

    private static synchronized List<DevicePlugin> plugins() {
        String json = Prefs.string(Prefs.DEVICE_PLUGINS);
        if (plugins == null || !json.equals(pluginsJson)) {
            plugins = DevicePlugin.parseAll(json);
            pluginsJson = json;
        }
        return plugins;
    }

    static void run(DevicePlugin.Match m) {
        Application app = app();
        String error;
        try {
            error = set(app, m.plugin.model, m.set);
            if (error == null && m.adjust != null) error = adjust(app, m);
        } catch (Throwable t) {
            error = String.valueOf(t);
        }
        if (error == null) return;
        speak(m.plugin.name + error);
        Hook.log("小爱设备控制失败：" + error);
        String msg = m.plugin.name + "：" + error;
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(app, msg, Toast.LENGTH_LONG).show());
    }

    /** 用小爱自己的声音念出来（遵守小爱的静音设置）。类名被混淆，其他版本找不到时只显示文字 */
    private static void speak(String text) {
        try {
            Class<?> player = XposedHelpers.findClassIfExists("lh0.u", loader);
            if (player == null) return;
            for (Method f : player.getDeclaredMethods()) {
                Class<?>[] t = f.getParameterTypes();
                if ("speakTts".equals(f.getName()) && t.length == 2 && t[0] == String.class) {
                    new Handler(Looper.getMainLooper()).post(() -> {
                        try {
                            f.invoke(null, text, null);
                        } catch (Throwable e) {
                            Hook.log("小爱朗读失败 " + e);
                        }
                    });
                    return;
                }
            }
        } catch (Throwable t) {
            Hook.log("小爱朗读失败 " + t);
        }
    }

    /** 最近写成功的值和时间，只在 WORKER 线程里用 */
    private static final Map<String, Long> WRITTEN = new HashMap<>();

    /** 按顺序逐个写入：有些设备收到“开关 + 档位”合在一条里的指令时，会忽略档位却照样回复成功 */
    private static String set(Context ctx, String model, JSONArray objects) throws JSONException {
        if (objects == null) return null;
        // 刚写过同样的值（比如刚开过灯）先跳过：能快一步，而且有些设备重复收到“开”会把档位重置
        long now = SystemClock.elapsedRealtime();
        List<JSONObject> todo = new ArrayList<>();
        JSONArray skipped = new JSONArray();
        for (int i = 0; i < objects.length(); i++) {
            JSONObject o = objects.getJSONObject(i);
            Long time = WRITTEN.get(model + o);
            if (time != null && now - time < FOLLOW_UP_MS) skipped.put(o);
            else todo.add(o);
        }
        String error = write(ctx, model, todo);
        if (error != null || skipped.length() == 0) return error;
        // 事后核对跳过的，对不上（比如有人按了设备上的按钮）就全部重写
        Answer current = call(ctx, "get", model, skipped);
        boolean same = current.error == null && current.objects.length() == skipped.length();
        for (int i = 0; same && i < skipped.length(); i++) {
            same = String.valueOf(current.objects.getJSONObject(i).opt("value")).equals(String.valueOf(skipped.getJSONObject(i).opt("value")));
        }
        if (same) return null;
        todo.clear();
        for (int i = 0; i < objects.length(); i++) todo.add(objects.getJSONObject(i));
        return write(ctx, model, todo);
    }

    private static String write(Context ctx, String model, List<JSONObject> objects) throws JSONException {
        for (JSONObject o : objects) {
            boolean toggle = o.opt("value") instanceof Boolean;     // 开关一动，其他属性可能跟着变
            String property = toggle ? model : model + "{\"siid\":" + o.getInt("siid") + ",\"piid\":" + o.getInt("piid") + ",";
            WRITTEN.keySet().removeIf(k -> k.startsWith(property));
            String error = call(ctx, "set", model, new JSONArray().put(o)).error;
            if (error != null) return error;
            WRITTEN.put(model + o, SystemClock.elapsedRealtime());
        }
        return null;
    }

    /** 先读当前值，加减后写回，不超出插件写的范围 */
    private static String adjust(Context ctx, DevicePlugin.Match m) throws JSONException {
        Answer now = call(ctx, "get", m.plugin.model, m.adjust);
        if (now.error != null) return now.error;
        JSONArray set = new JSONArray();
        for (int i = 0; i < m.adjust.length(); i++) {
            JSONObject a = m.adjust.getJSONObject(i);
            for (int j = 0; j < now.objects.length(); j++) {
                JSONObject v = now.objects.getJSONObject(j);
                if (v.optInt("siid") != a.getInt("siid") || v.optInt("piid") != a.getInt("piid")) continue;
                int next = Math.max(a.getInt("min"), Math.min(a.getInt("max"), v.getInt("value") + a.getInt("by")));
                set.put(new JSONObject().put("siid", a.getInt("siid")).put("piid", a.getInt("piid"))
                        .put("type", a.getInt("type")).put("value", next));
            }
        }
        return set.length() == 0 ? "读不到当前状态" : set(ctx, m.plugin.model, set);
    }

    private static final class Answer {
        String error;
        JSONArray objects = new JSONArray();
    }

    private static Answer call(Context ctx, String op, String model, JSONArray objects) throws JSONException {
        Bundle in = new Bundle();
        in.putString("model", model);
        in.putString("json", new JSONObject().put("objects", objects).toString());
        Bundle b = ctx.getContentResolver().call(MIJIA_URI, MijiaBleHook.METHOD, op, in);
        Answer a = new Answer();
        if (b == null) {
            a.error = "米家没有响应";
        } else if (!b.getBoolean("ok")) {
            a.error = b.getString("msg") + "（" + b.getInt("code") + "）";
        } else {
            String data = b.getString("data");
            JSONArray r = data == null ? null : new JSONObject(data).optJSONArray("objects");
            if (r != null) a.objects = r;
            for (int i = 0; i < a.objects.length(); i++) {
                int code = a.objects.getJSONObject(i).optInt("code");
                if (code != 0) a.error = "设备不接受这条指令（" + code + "）";
            }
        }
        return a;
    }
}
